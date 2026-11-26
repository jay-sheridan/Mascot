package week11.st306580.finalproject.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

data class QuizAttempt(
    @DocumentId
    val id: String = "",
    val subject: String = "",
    val topic: String = "",
    val score: Int = 0,
    val totalQuestions: Int = 0,
    val correctAnswers: Int = 0,
    val completedAt: Timestamp = Timestamp.now()
)
