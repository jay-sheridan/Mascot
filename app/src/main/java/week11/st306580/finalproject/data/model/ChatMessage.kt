package week11.st306580.finalproject.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

data class ChatMessage(
    @DocumentId
    val id: String = "",
    val sender: String = "user",
    val messageText: String = "",
    val timestamp: Timestamp = Timestamp.now()
)
