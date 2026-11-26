package week11.st306580.finalproject.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

data class StudySession(
    @DocumentId
    val id: String = "",
    val subject: String = "",
    val topic: String = "",
    val durationMinutes: Int = 0,
    val completedAt: Timestamp = Timestamp.now()
)
