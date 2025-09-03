package com.madash.practice.Sockets



import kotlinx.coroutines.*
import java.io.*
import java.net.*
import java.util.concurrent.ConcurrentHashMap

class SocketManager {
    companion object {
        const val SERVER_PORT = 8888
        const val BUFFER_SIZE = 1024
    }

    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var isRunning = false
    private val clients = ConcurrentHashMap<String, ClientConnection>()

    // Callbacks for different message types
    var onMessageReceived: ((SocketMessage) -> Unit)? = null
    var onClientConnected: ((String) -> Unit)? = null
    var onClientDisconnected: ((String) -> Unit)? = null
    var onConnectionStatusChanged: ((SocketConnectionStatus) -> Unit)? = null

    /**
     * Start server (for Group Owner)
     */
    suspend fun startServer() = withContext(Dispatchers.IO) {
        try {
            serverSocket = ServerSocket(SERVER_PORT)
            isRunning = true
            onConnectionStatusChanged?.invoke(SocketConnectionStatus.SERVER_STARTED)

            println("Server started on port $SERVER_PORT")

            // Accept incoming connections
            while (isRunning && serverSocket?.isClosed == false) {
                try {
                    val socket = serverSocket?.accept()
                    socket?.let { handleNewClient(it) }
                } catch (e: Exception) {
                    if (isRunning) {
                        println("Error accepting client: ${e.message}")
                    }
                }
            }
        } catch (e: Exception) {
            onConnectionStatusChanged?.invoke(SocketConnectionStatus.ERROR(e.message ?: "Server error"))
            println("Server error: ${e.message}")
        }
    }

    /**
     * Connect to server (for clients)
     */
    suspend fun connectToServer(serverAddress: String) = withContext(Dispatchers.IO) {
        try {
            clientSocket = Socket(serverAddress, SERVER_PORT)
            onConnectionStatusChanged?.invoke(SocketConnectionStatus.CONNECTED)

            println("Connected to server: $serverAddress")

            // Start listening for messages
            startClientListening()

        } catch (e: Exception) {
            onConnectionStatusChanged?.invoke(SocketConnectionStatus.ERROR(e.message ?: "Connection error"))
            println("Connection error: ${e.message}")
        }
    }

    /**
     * Handle new client connection (server side)
     */
    private suspend fun handleNewClient(socket: Socket) = withContext(Dispatchers.IO) {
        val clientId = "${socket.inetAddress.hostAddress}:${socket.port}"
        val clientConnection = ClientConnection(clientId, socket)
        clients[clientId] = clientConnection

        onClientConnected?.invoke(clientId)
        println("New client connected: $clientId")

        // Start listening to this client
        launch {
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                while (isRunning && !socket.isClosed) {
                    val messageJson = reader.readLine()
                    if (messageJson != null) {
                        val message = SocketMessage.fromJson(messageJson)
                        message?.let {
                            it.senderId = clientId
                            onMessageReceived?.invoke(it)
                            // Broadcast to other clients
                            if (it.type == MessageType.CHAT) {
                                broadcastMessage(it, excludeClient = clientId)
                            }
                        }
                    } else {
                        break
                    }
                }
            } catch (e: Exception) {
                println("Client $clientId disconnected: ${e.message}")
            } finally {
                clients.remove(clientId)
                onClientDisconnected?.invoke(clientId)
                try { socket.close() } catch (e: Exception) { }
            }
        }
    }

    /**
     * Start listening for messages (client side)
     */
    private suspend fun startClientListening() = withContext(Dispatchers.IO) {
        try {
            val reader = BufferedReader(InputStreamReader(clientSocket?.getInputStream()))
            while (isRunning && clientSocket?.isClosed == false) {
                val messageJson = reader.readLine()
                if (messageJson != null) {
                    val message = SocketMessage.fromJson(messageJson)
                    message?.let { onMessageReceived?.invoke(it) }
                } else {
                    break
                }
            }
        } catch (e: Exception) {
            if (isRunning) {
                onConnectionStatusChanged?.invoke(SocketConnectionStatus.DISCONNECTED)
                println("Disconnected from server: ${e.message}")
            }
        }
    }

    /**
     * Send message to server (client) or broadcast to all clients (server)
     */
    suspend fun sendMessage(message: SocketMessage) = withContext(Dispatchers.IO) {
        try {
            if (clientSocket != null && !clientSocket!!.isClosed) {
                // Client sending to server
                val writer = PrintWriter(clientSocket!!.getOutputStream(), true)
                writer.println(message.toJson())
            } else {
                // Server broadcasting to all clients
                broadcastMessage(message)
            }
        } catch (e: Exception) {
            println("Error sending message: ${e.message}")
        }
    }

    /**
     * Broadcast message to all connected clients (server only)
     */
    private suspend fun broadcastMessage(message: SocketMessage, excludeClient: String? = null) = withContext(Dispatchers.IO) {
        clients.values.forEach { client ->
            if (client.id != excludeClient) {
                try {
                    val writer = PrintWriter(client.socket.getOutputStream(), true)
                    writer.println(message.toJson())
                } catch (e: Exception) {
                    println("Error broadcasting to client ${client.id}: ${e.message}")
                }
            }
        }
    }

    /**
     * Send file to specific client or server
     */
    suspend fun sendFile(file: File, targetClientId: String? = null) = withContext(Dispatchers.IO) {
        try {
            val fileMessage = SocketMessage(
                type = MessageType.FILE_TRANSFER,
                content = file.name,
                fileName = file.name,
                fileSize = file.length()
            )

            // First send file info
            sendMessage(fileMessage)

            // Then send file data
            val socket = if (targetClientId != null) {
                clients[targetClientId]?.socket
            } else {
                clientSocket
            }

            socket?.let {
                val fileInputStream = FileInputStream(file)
                val outputStream = it.getOutputStream()
                val buffer = ByteArray(BUFFER_SIZE)
                var bytesRead: Int

                while (fileInputStream.read(buffer).also { bytesRead = it } != -1) {
                    outputStream.write(buffer, 0, bytesRead)
                }

                fileInputStream.close()
                outputStream.flush()
            }

        } catch (e: Exception) {
            println("Error sending file: ${e.message}")
        }
    }

    /**
     * Get list of connected clients (server only)
     */
    fun getConnectedClients(): List<String> {
        return clients.keys.toList()
    }

    /**
     * Disconnect and cleanup
     */
    fun disconnect() {
        isRunning = false

        // Close all client connections
        clients.values.forEach { client ->
            try { client.socket.close() } catch (e: Exception) { }
        }
        clients.clear()

        // Close server socket
        try { serverSocket?.close() } catch (e: Exception) { }

        // Close client socket
        try { clientSocket?.close() } catch (e: Exception) { }

        onConnectionStatusChanged?.invoke(SocketConnectionStatus.DISCONNECTED)
    }

    /**
     * Check if connected
     */
    fun isConnected(): Boolean {
        return (clientSocket?.isConnected == true && !clientSocket!!.isClosed) ||
                (serverSocket?.isBound == true && !serverSocket!!.isClosed && clients.isNotEmpty())
    }

    /**
     * Check if server is running
     */
    fun isServerRunning(): Boolean {
        return serverSocket?.isBound == true && !serverSocket!!.isClosed
    }
}

/**
 * Data class to represent a client connection
 */
data class ClientConnection(
    val id: String,
    val socket: Socket
)

/**
 * Sealed class for connection status
 */
sealed class SocketConnectionStatus {
    object SERVER_STARTED : SocketConnectionStatus()
    object CONNECTED : SocketConnectionStatus()
    object DISCONNECTED : SocketConnectionStatus()
    data class ERROR(val message: String) : SocketConnectionStatus()
}