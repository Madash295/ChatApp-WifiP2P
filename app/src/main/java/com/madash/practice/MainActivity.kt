package com.madash.practice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.net.wifi.WpsInfo
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.lifecycle.lifecycleScope
import com.madash.practice.Sockets.SocketConnectionStatus
import com.madash.practice.Sockets.SocketManager
import com.madash.practice.Sockets.SocketMessage
import kotlinx.coroutines.launch
import com.madash.practice.WifiDirect.WifiDirectBroadCastReceiver
import com.madash.practice.WifiDirect.WifiDirectActionListner
import com.madash.practice.WifiDirect.intentfilter

import com.madash.practice.ui.theme.PracticeTheme

class MainActivity : ComponentActivity() {

    private lateinit var wifiP2pManager: WifiP2pManager
    private lateinit var wifiP2pChannel: WifiP2pManager.Channel
    private lateinit var receiver: WifiDirectBroadCastReceiver
    private lateinit var socketManager: SocketManager

    private val peers = mutableStateListOf<WifiP2pDevice>()
    private val chatMessages = mutableStateListOf<SocketMessage>()

    // UI States
    private var connectionStatus by mutableStateOf("Disconnected")
    private var socketConnectionStatus by mutableStateOf("Not Connected")
    private var currentScreen by mutableStateOf(Screen.CONNECTION)
    private var isGroupOwner by mutableStateOf(false)
    private var serverAddress by mutableStateOf("")
    private var deviceName by mutableStateOf("Unknown Device")

    enum class Screen {
        CONNECTION,
        CHAT
    }

    private val permissionList = buildList {
        add(Manifest.permission.INTERNET)
        add(Manifest.permission.ACCESS_WIFI_STATE)
        add(Manifest.permission.CHANGE_WIFI_STATE)
        add(Manifest.permission.ACCESS_NETWORK_STATE)
        add(Manifest.permission.CHANGE_NETWORK_STATE)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }.toTypedArray()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.all { it.value }) {
            Log.d("MainActivity", "All permissions granted")
        } else {
            Log.d("MainActivity", "Some permissions denied")
            Toast.makeText(this, "Permissions required for app functionality", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        initializeWifiDirect()
        initializeSocketManager()
        requestPermissionLauncher.launch(permissionList)

        enableEdgeToEdge()
        setContent {
            PracticeTheme {
                when (currentScreen) {
                    Screen.CONNECTION -> {
                        ChooseConnection(
                            peers = peers,
                            connectionStatus = "$connectionStatus\nSocket: $socketConnectionStatus",
                            onCreateClicked = { createConnection() },
                            onJoinClicked = { joinConnection() },
                            onPeerSelected = { device -> connectToDevice(device) }
                        )
                    }
                    Screen.CHAT -> {
                        ChatScreen(
                            messages = chatMessages,
                            deviceName = deviceName,
                            onSendMessage = { message -> sendChatMessage(message) },
                            onBackPressed = { currentScreen = Screen.CONNECTION }
                        )
                    }
                }
            }
        }
    }

    private fun initializeWifiDirect() {
        wifiP2pManager = getSystemService(Context.WIFI_P2P_SERVICE) as WifiP2pManager
        wifiP2pChannel = wifiP2pManager.initialize(this, mainLooper, null)

        receiver = WifiDirectBroadCastReceiver(
            wifiP2pManager,
            wifiP2pChannel,
            object : WifiDirectActionListner {
                override fun wifiP2pEnabled(isEnabled: Boolean) {
                    Log.d("MainActivity", "WiFi Direct enabled: $isEnabled")
                }

                override fun onConnectionInfoAvailable(wifiP2pInfo: WifiP2pInfo) {
                    connectionStatus = if (wifiP2pInfo.groupFormed) {
                        if (wifiP2pInfo.isGroupOwner) {
                            isGroupOwner = true
                            serverAddress = wifiP2pInfo.groupOwnerAddress.hostAddress ?: ""
                            startSocketServer()
                            "Connected (Group Owner)"
                        } else {
                            isGroupOwner = false
                            serverAddress = wifiP2pInfo.groupOwnerAddress.hostAddress ?: ""
                            connectToSocketServer()
                            "Connected (Client)"
                        }
                    } else {
                        "Disconnected"
                    }
                    Log.d("MainActivity", "Connection info: $wifiP2pInfo")
                }

                override fun onDisconnection() {
                    connectionStatus = "Disconnected"
                    socketManager.disconnect()
                    socketConnectionStatus = "Disconnected"
                    currentScreen = Screen.CONNECTION
                    Log.d("MainActivity", "Disconnected")
                }

                override fun onSelfDeviceAvailable(device: WifiP2pDevice) {
                    deviceName = device.deviceName
                    Log.d("MainActivity", "This device: ${device.deviceName}")
                }

                override fun onPeersAvailable(devices: List<WifiP2pDevice>) {
                    peers.clear()
                    peers.addAll(devices)
                    Log.d("MainActivity", "Peers updated: ${devices.map { it.deviceName }}")
                }

                override fun onChannelDisconnected() {
                    connectionStatus = "Channel disconnected"
                    socketManager.disconnect()
                    Log.d("MainActivity", "Channel disconnected")
                }
            }
        )
    }

    private fun initializeSocketManager() {
        socketManager = SocketManager()

        socketManager.onMessageReceived = { message ->
            lifecycleScope.launch {
                chatMessages.add(message)
                Log.d("MainActivity", "Message received: ${message.content}")
            }
        }

        socketManager.onConnectionStatusChanged = { status ->
            lifecycleScope.launch {
                socketConnectionStatus = when (status) {
                    is SocketConnectionStatus.SERVER_STARTED -> {
                        "Server Started"
                    }
                    is SocketConnectionStatus.CONNECTED -> {
                        currentScreen = Screen.CHAT
                        "Connected to Server"
                    }
                    is SocketConnectionStatus.DISCONNECTED -> {
                        currentScreen = Screen.CONNECTION
                        "Socket Disconnected"
                    }
                    is SocketConnectionStatus.ERROR -> {
                        "Error: ${status.message}"
                    }
                }
            }
        }

        socketManager.onClientConnected = { clientId ->
            lifecycleScope.launch {
                val message = SocketMessage.createSystemMessage("Client connected: $clientId")
                chatMessages.add(message)

                // If we have clients, switch to chat screen
                if (isGroupOwner && socketManager.getConnectedClients().isNotEmpty()) {
                    currentScreen = Screen.CHAT
                }
            }
        }

        socketManager.onClientDisconnected = { clientId ->
            lifecycleScope.launch {
                val message = SocketMessage.createSystemMessage("Client disconnected: $clientId")
                chatMessages.add(message)
            }
        }
    }

    private fun startSocketServer() {
        lifecycleScope.launch {
            try {
                socketManager.startServer()
            } catch (e: Exception) {
                Log.e("MainActivity", "Failed to start server: ${e.message}")
                socketConnectionStatus = "Server failed: ${e.message}"
            }
        }
    }

    private fun connectToSocketServer() {
        lifecycleScope.launch {
            try {
                socketManager.connectToServer(serverAddress)
            } catch (e: Exception) {
                Log.e("MainActivity", "Failed to connect to server: ${e.message}")
                socketConnectionStatus = "Connection failed: ${e.message}"
            }
        }
    }

    private fun sendChatMessage(messageText: String) {
        lifecycleScope.launch {
            val message = SocketMessage.createChatMessage(messageText, deviceName)

            // Add to our own chat (for immediate feedback)
            chatMessages.add(message.copy(senderId = "self"))

            // Send to server/clients
            socketManager.sendMessage(message)
        }
    }

    override fun onResume() {
        super.onResume()
        registerReceiver(receiver, intentfilter.getIntentFilter())
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(receiver)
    }

    override fun onDestroy() {
        super.onDestroy()
        socketManager.disconnect()
    }

    private fun createConnection() {
        // Always remove any existing group first
        wifiP2pManager.removeGroup(wifiP2pChannel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                Log.d("MainActivity", "Previous group removed before creating new one")
                doCreateGroup()
            }

            override fun onFailure(reason: Int) {
                Log.e("MainActivity", "Failed to remove group: $reason, retrying anyway")
                doCreateGroup()
            }
        })
    }

    private fun doCreateGroup() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED || ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        wifiP2pManager.createGroup(wifiP2pChannel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                connectionStatus = "Group created (Hosting)"
                Log.d("MainActivity", "Group created successfully")
            }

            override fun onFailure(reason: Int) {
                connectionStatus = "Failed to create group ($reason)"
                Log.e("MainActivity", "Failed to create group: $reason")
            }
        })
    }

    private fun joinConnection() {
        // Remove any existing group before starting discovery
        wifiP2pManager.removeGroup(wifiP2pChannel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                Log.d("MainActivity", "Previous group removed before joining")
                doDiscoverPeers()
            }

            override fun onFailure(reason: Int) {
                Log.e("MainActivity", "Failed to remove group: $reason, retrying discovery anyway")
                doDiscoverPeers()
            }
        })
    }

    private fun doDiscoverPeers() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED || ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        wifiP2pManager.discoverPeers(wifiP2pChannel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                connectionStatus = "Discovering peers..."
                Log.d("MainActivity", "Discovery started")
            }

            override fun onFailure(reason: Int) {
                connectionStatus = "Discovery failed ($reason)"
                Log.e("MainActivity", "Discovery failed: $reason")
            }
        })
    }

    private fun connectToDevice(device: WifiP2pDevice) {
        val config = WifiP2pConfig().apply {
            deviceAddress = device.deviceAddress
            wps.setup = WpsInfo.PBC
        }

        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED || ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        wifiP2pManager.connect(wifiP2pChannel, config, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                connectionStatus = "Connecting to ${device.deviceName}..."
                Log.d("MainActivity", "Connecting to ${device.deviceName}")
            }

            override fun onFailure(reason: Int) {
                connectionStatus = "Failed to connect ($reason)"
                Log.e("MainActivity", "Failed to connect: $reason")
            }
        })
    }
}