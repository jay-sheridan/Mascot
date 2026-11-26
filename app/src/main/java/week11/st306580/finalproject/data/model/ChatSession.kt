package week11.st306580.finalproject.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

data class ChatSession(
    @DocumentId
    val id: String = "",
    val title: String = "",
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now()
)
