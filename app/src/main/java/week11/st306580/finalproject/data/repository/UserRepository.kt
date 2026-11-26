package week11.st306580.finalproject.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import week11.st306580.finalproject.data.model.UserProfile

class UserRepository {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    fun getProfile(): Flow<UserProfile?> = callbackFlow {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val listener = firestore.collection("users")
            .document(currentUser.uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    val profile = snapshot.toObject(UserProfile::class.java)
                    trySend(profile)
                } else {
                    trySend(null)
                }
            }

        awaitClose { listener.remove() }
    }

    suspend fun updateProfile(
        fullName: String,
        dailyStudyGoalMinutes: Int,
        preferredDifficulty: String,
        selectedSubjects: List<String>
    ): Result<Unit> {
        return try {
            val currentUser = auth.currentUser ?: throw Exception("No user logged in")
            val updates = mapOf(
                "fullName" to fullName,
                "dailyStudyGoalMinutes" to dailyStudyGoalMinutes,
                "preferredDifficulty" to preferredDifficulty,
                "selectedSubjects" to selectedSubjects
            )
            firestore.collection("users")
                .document(currentUser.uid)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
