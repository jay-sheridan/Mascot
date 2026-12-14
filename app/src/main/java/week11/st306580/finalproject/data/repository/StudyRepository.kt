package week11.st306580.finalproject.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import week11.st306580.finalproject.data.model.StudyPlan
import week11.st306580.finalproject.data.model.StudySession
import java.util.Calendar
import java.util.Date

class StudyRepository {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private fun getUserId(): String {
        return auth.currentUser?.uid ?: throw Exception("No user logged in")
    }

    fun getPlansForDate(date: Date): Flow<List<StudyPlan>> = callbackFlow {
        val uid = try {
            getUserId()
        } catch (e: Exception) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val cal = Calendar.getInstance().apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = cal.time
        cal.add(Calendar.DAY_OF_MONTH, 1)
        val endOfDay = cal.time

        val startTimestamp = Timestamp(startOfDay)
        val endTimestamp = Timestamp(endOfDay)

        val listener = firestore.collection("users")
            .document(uid)
            .collection("studyPlans")
            .whereGreaterThanOrEqualTo("studyDate", startTimestamp)
            .whereLessThan("studyDate", endTimestamp)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val plans = snapshot.toObjects(StudyPlan::class.java)
                    trySend(plans)
                } else {
                    trySend(emptyList())
                }
            }

        awaitClose { listener.remove() }
    }

    suspend fun addPlan(plan: StudyPlan): Result<Unit> {
        return try {
            val uid = getUserId()
            val planMap = hashMapOf(
                "title" to plan.title,
                "subject" to plan.subject,
                "topic" to plan.topic,
                "studyDate" to plan.studyDate,
                "durationMinutes" to plan.durationMinutes,
                "status" to plan.status,
                "createdAt" to Timestamp.now()
            )
            firestore.collection("users")
                .document(uid)
                .collection("studyPlans")
                .add(planMap)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePlan(plan: StudyPlan): Result<Unit> {
        return try {
            val uid = getUserId()
            if (plan.id.isBlank()) throw Exception("Plan ID cannot be blank")
            val updates = mapOf(
                "title" to plan.title,
                "subject" to plan.subject,
                "topic" to plan.topic,
                "studyDate" to plan.studyDate,
                "durationMinutes" to plan.durationMinutes,
                "status" to plan.status
            )
            firestore.collection("users")
                .document(uid)
                .collection("studyPlans")
                .document(plan.id)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }


    suspend fun deletePlan(planId: String): Result<Unit> {
        return try {
            val uid = getUserId()

            if (planId.isBlank()) {
                throw Exception("Plan ID cannot be blank")
            }

            val batch = firestore.batch()

            val planRef = firestore.collection("users")
                .document(uid)
                .collection("studyPlans")
                .document(planId)

            val sessionRef = firestore.collection("users")
                .document(uid)
                .collection("studySessions")
                .document(planId)

            // Delete both the study plan and its associated study session
            batch.delete(planRef)
            batch.delete(sessionRef)

            batch.commit().await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }


    suspend fun markCompleted(plan: StudyPlan): Result<Unit> {
        return try {
            val uid = getUserId()
            if (plan.id.isBlank()) throw Exception("Plan ID cannot be blank")

            val batch = firestore.batch()

            val planRef = firestore.collection("users")
                .document(uid)
                .collection("studyPlans")
                .document(plan.id)

            val sessionRef = firestore.collection("users")
                .document(uid)
                .collection("studySessions")
                .document(plan.id)

            batch.update(planRef, "status", "completed")

            val sessionMap = hashMapOf(
                "subject" to plan.subject,
                "topic" to plan.topic,
                "durationMinutes" to plan.durationMinutes,
                "completedAt" to Timestamp.now()
            )

            batch.set(sessionRef, sessionMap)

            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }


    suspend fun markPending(plan: StudyPlan): Result<Unit> {
        return try {
            val uid = getUserId()
            if (plan.id.isBlank()) throw Exception("Plan ID cannot be blank")

            val batch = firestore.batch()

            val planRef = firestore.collection("users")
                .document(uid)
                .collection("studyPlans")
                .document(plan.id)

            val sessionRef = firestore.collection("users")
                .document(uid)
                .collection("studySessions")
                .document(plan.id)

            batch.update(planRef, "status", "pending")
            batch.delete(sessionRef)

            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }


    fun getSessions(sinceDate: Date): Flow<List<StudySession>> = callbackFlow {
        val uid = try {
            getUserId()
        } catch (e: Exception) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val sinceTimestamp = Timestamp(sinceDate)

        val listener = firestore.collection("users")
            .document(uid)
            .collection("studySessions")
            .whereGreaterThanOrEqualTo("completedAt", sinceTimestamp)
            .orderBy("completedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val sessions = snapshot.toObjects(StudySession::class.java)
                    trySend(sessions)
                } else {
                    trySend(emptyList())
                }
            }

        awaitClose { listener.remove() }
    }
}
