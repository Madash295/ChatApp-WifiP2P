package com.madash.practice.Sockets



import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json


@Serializable
data class SocketMessage(
    val type: MessageType,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    var senderId: String = "",
    val senderName: String = "",
    val fileName: String? = null,
    val fileSize: Long? = null,
    val metadata: Map<String, String> = emptyMap()
) {
    fun toJson(): String {
        return try {
            Json.encodeToString(this)
        } catch (e: Exception) {
            ""
        }
    }

    companion object {
        fun fromJson(json: String): SocketMessage? {
            return try {
                Json.decodeFromString<SocketMessage>(json)
            } catch (e: Exception) {
                null
            }
        }

        // Factory methods for different message types
        fun createChatMessage(content: String, senderName: String): SocketMessage {
            return SocketMessage(
                type = MessageType.CHAT,
                content = content,
                senderName = senderName
            )
        }

        fun createFileTransferMessage(fileName: String, fileSize: Long, senderName: String): SocketMessage {
            return SocketMessage(
                type = MessageType.FILE_TRANSFER,
                content = "Sending file: $fileName",
                senderName = senderName,
                fileName = fileName,
                fileSize = fileSize
            )
        }

        fun createSystemMessage(content: String): SocketMessage {
            return SocketMessage(
                type = MessageType.SYSTEM,
                content = content,
                senderName = "System"
            )
        }

        fun createUserJoinMessage(userName: String): SocketMessage {
            return SocketMessage(
                type = MessageType.USER_JOIN,
                content = "$userName joined the chat",
                senderName = "System"
            )
        }

        fun createUserLeaveMessage(userName: String): SocketMessage {
            return SocketMessage(
                type = MessageType.USER_LEAVE,
                content = "$userName left the chat",
                senderName = "System"
            )
        }

        fun createCustomMessage(content: String, senderName: String, metadata: Map<String, String>): SocketMessage {
            return SocketMessage(
                type = MessageType.CUSTOM,
                content = content,
                senderName = senderName,
                metadata = metadata
            )
        }
    }
}

@Serializable
enum class MessageType {
    CHAT,           // Regular chat messages
    FILE_TRANSFER,  // File transfer messages
    SYSTEM,         // System messages (server notifications)
    USER_JOIN,      // User joined notification
    USER_LEAVE,     // User left notification
    HEARTBEAT,      // Keep-alive messages
    CUSTOM          // Custom message types for extensibility
}