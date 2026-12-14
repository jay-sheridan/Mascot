package week11.st306580.finalproject.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import week11.st306580.finalproject.data.model.StudyPlan
import week11.st306580.finalproject.data.model.StudySession
import week11.st306580.finalproject.data.repository.StudyRepository
import week11.st306580.finalproject.data.repository.UserRepository
import java.util.Calendar
import java.util.Date

data class HomeUiState(
    val firstName: String = "",
    val todayPlans: List<StudyPlan> = emptyList(),
    val studyStreak: Int = 0,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class HomeViewModel : ViewModel() {

    private val studyRepository = StudyRepository()
    private val userRepository = UserRepository()

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadUserProfile()
        loadTodayPlans()
        loadStudyStreak()
    }

    private fun loadUserProfile() {
        viewModelScope.launch {
            userRepository.getProfile().collect { profile ->
                if (profile != null) {
                    val firstName = profile.fullName.trim().split(" ").firstOrNull() ?: profile.fullName
                    _uiState.update { it.copy(firstName = firstName) }
                }
            }
        }
    }

    private fun loadTodayPlans() {
        viewModelScope.launch {
            studyRepository.getPlansForDate(Date()).collect { plans ->
                _uiState.update { it.copy(todayPlans = plans) }
            }
        }
    }

    private fun loadStudyStreak() {
        viewModelScope.launch {
            val calendar = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -60)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            studyRepository.getSessions(calendar.time).collect { sessions ->
                val streak = calculateStreak(sessions)
                _uiState.update { it.copy(studyStreak = streak) }
            }
        }
    }

    private fun calculateStreak(sessions: List<StudySession>): Int {
        if (sessions.isEmpty()) return 0

        val sessionDays = sessions.map { session ->
            Calendar.getInstance().apply {
                time = session.completedAt.toDate()
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }.toSet()

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        var streak = 0
        val checkToday = calendar.timeInMillis
        if (!sessionDays.contains(checkToday)) {
            calendar.add(Calendar.DAY_OF_YEAR, -1)
        }

        while (true) {
            val dayMillis = calendar.timeInMillis
            if (sessionDays.contains(dayMillis)) {
                streak++
                calendar.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }

        return streak
    }

    fun toggleComplete(plan: StudyPlan) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, errorMessage = null)
            }

            val result = if (plan.status != "completed") {
                studyRepository.markCompleted(plan)
            } else {
                studyRepository.markPending(plan)
            }

            result.onSuccess {
                _uiState.update { it.copy(isLoading = false) }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message
                            ?: "Failed to update plan status."
                    )
                }
            }
        }
    }
}
