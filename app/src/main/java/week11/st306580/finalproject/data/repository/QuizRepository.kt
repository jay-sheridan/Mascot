package week11.st306580.finalproject.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import week11.st306580.finalproject.data.model.QuizAttempt

class QuizRepository {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private fun getUserId(): String {
        return auth.currentUser?.uid ?: throw Exception("No user logged in")
    }

    suspend fun saveAttempt(attempt: QuizAttempt): Result<Unit> {
        return try {
            val uid = getUserId()
            val attemptMap = hashMapOf(
                "subject" to attempt.subject,
                "topic" to attempt.topic,
                "score" to attempt.score,
                "totalQuestions" to attempt.totalQuestions,
                "correctAnswers" to attempt.correctAnswers,
                "completedAt" to attempt.completedAt
            )
            firestore.collection("users")
                .document(uid)
                .collection("quizAttempts")
                .add(attemptMap)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getAttempts(): Flow<List<QuizAttempt>> = callbackFlow {
        val uid = try {
            getUserId()
        } catch (e: Exception) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = firestore.collection("users")
            .document(uid)
            .collection("quizAttempts")
            .orderBy("completedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val attempts = snapshot.toObjects(QuizAttempt::class.java)
                    trySend(attempts)
                } else {
                    trySend(emptyList())
                }
            }

        awaitClose { listener.remove() }
    }
}
