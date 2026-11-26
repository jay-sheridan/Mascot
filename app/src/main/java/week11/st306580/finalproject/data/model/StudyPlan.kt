package week11.st306580.finalproject.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

data class StudyPlan(
    @DocumentId
    val id: String = "",
    val title: String = "",
    val subject: String = "",
    val topic: String = "",
    val studyDate: Timestamp = Timestamp.now(),
    val durationMinutes: Int = 30,
    val status: String = "pending",
    val createdAt: Timestamp = Timestamp.now()
)
