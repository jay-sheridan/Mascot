package week11.st306580.finalproject.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import week11.st306580.finalproject.data.model.ChatMessage
import week11.st306580.finalproject.data.model.ChatSession

class ChatRepository {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private fun getUserId(): String {
        return auth.currentUser?.uid ?: throw Exception("No user logged in")
    }

    suspend fun createChat(title: String): Result<String> {
        return try {
            val uid = getUserId()
            val chatMap = hashMapOf(
                "title" to title.trim(),
                "createdAt" to Timestamp.now(),
                "updatedAt" to Timestamp.now()
            )
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("aiChats")
                .add(chatMap)
                .await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addMessage(chatId: String, sender: String, text: String): Result<Unit> {
        return try {
            val uid = getUserId()
            val chatRef = firestore.collection("users")
                .document(uid)
                .collection("aiChats")
                .document(chatId)

            val messageMap = hashMapOf(
                "sender" to sender,
                "messageText" to text,
                "timestamp" to Timestamp.now()
            )

            val batch = firestore.batch()

            // 1. Add message document
            val messageRef = chatRef.collection("messages").document()
            batch.set(messageRef, messageMap)

            // 2. Update chat updatedAt
            batch.update(chatRef, "updatedAt", Timestamp.now())

            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeMessages(chatId: String): Flow<List<ChatMessage>> = callbackFlow {
        val uid = try {
            getUserId()
        } catch (e: Exception) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = firestore.collection("users")
            .document(uid)
            .collection("aiChats")
            .document(chatId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val messages = snapshot.toObjects(ChatMessage::class.java)
                    trySend(messages)
                } else {
                    trySend(emptyList())
                }
            }

        awaitClose { listener.remove() }
    }

    fun observeChats(): Flow<List<ChatSession>> = callbackFlow {
        val uid = try {
            getUserId()
        } catch (e: Exception) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = firestore.collection("users")
            .document(uid)
            .collection("aiChats")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val chats = snapshot.toObjects(ChatSession::class.java)
                    trySend(chats)
                } else {
                    trySend(emptyList())
                }
            }

        awaitClose { listener.remove() }
    }
}
