package week11.st306580.finalproject.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import week11.st306580.finalproject.data.model.StudyPlan
import week11.st306580.finalproject.data.repository.StudyRepository
import week11.st306580.finalproject.data.repository.UserRepository
import java.util.Calendar
import java.util.Date

data class PlannerUiState(
    val selectedDate: Date = Date(),
    val weekDays: List<Date> = emptyList(),
    val plans: List<StudyPlan> = emptyList(),
    val userSubjects: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class PlannerViewModel : ViewModel() {

    private val studyRepository = StudyRepository()
    private val userRepository = UserRepository()

    private val _uiState = MutableStateFlow(PlannerUiState())
    val uiState: StateFlow<PlannerUiState> = _uiState.asStateFlow()

    private var plansJob: Job? = null

    init {
        loadUserProfile()
        updateWeekDays(Date())
        selectDate(Date())
    }

    private fun loadUserProfile() {
        viewModelScope.launch {
            userRepository.getProfile().collect { profile ->
                if (profile != null) {
                    _uiState.update { it.copy(userSubjects = profile.selectedSubjects) }
                }
            }
        }
    }

    private fun updateWeekDays(date: Date) {
        val calendar = Calendar.getInstance().apply {
            time = date
            firstDayOfWeek = Calendar.SUNDAY
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val days = mutableListOf<Date>()
        for (i in 0..6) {
            days.add(calendar.time)
            calendar.add(Calendar.DAY_OF_MONTH, 1)
        }
        _uiState.update { it.copy(weekDays = days) }
    }

    fun selectDate(date: Date) {
        _uiState.update { it.copy(selectedDate = date) }
        loadPlansForDate(date)
    }

    fun nextWeek() {
        val calendar = Calendar.getInstance().apply {
            time = _uiState.value.selectedDate
            add(Calendar.WEEK_OF_YEAR, 1)
        }
        val newDate = calendar.time
        updateWeekDays(newDate)
        selectDate(newDate)
    }

    fun previousWeek() {
        val calendar = Calendar.getInstance().apply {
            time = _uiState.value.selectedDate
            add(Calendar.WEEK_OF_YEAR, -1)
        }
        val newDate = calendar.time
        updateWeekDays(newDate)
        selectDate(newDate)
    }

    private fun loadPlansForDate(date: Date) {
        plansJob?.cancel()
        plansJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            studyRepository.getPlansForDate(date).collect { plans ->
                _uiState.update {
                    it.copy(
                        plans = plans,
                        isLoading = false,
                        errorMessage = null
                    )
                }
            }
        }
    }

    fun addPlan(
        title: String,
        subject: String,
        topic: String,
        studyDate: Timestamp,
        durationMinutes: Int
    ) {
        if (title.isBlank() || subject.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Title and subject cannot be blank.") }
            return
        }
        if (durationMinutes <= 0) {
            _uiState.update { it.copy(errorMessage = "Duration must be greater than 0 minutes.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val newPlan = StudyPlan(
                title = title.trim(),
                subject = subject.trim(),
                topic = topic.trim(),
                studyDate = studyDate,
                durationMinutes = durationMinutes,
                status = "pending"
            )
            val result = studyRepository.addPlan(newPlan)
            result.onSuccess {
                _uiState.update { it.copy(isLoading = false, successMessage = "Study plan added successfully!") }
            }.onFailure { error ->
                _uiState.update { it.copy(isLoading = false, errorMessage = error.message ?: "Failed to add study plan.") }
            }
        }
    }

    fun updatePlan(plan: StudyPlan) {
        if (plan.title.isBlank() || plan.subject.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Title and subject cannot be blank.") }
            return
        }
        if (plan.durationMinutes <= 0) {
            _uiState.update { it.copy(errorMessage = "Duration must be greater than 0 minutes.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = studyRepository.updatePlan(plan)
            result.onSuccess {
                _uiState.update { it.copy(isLoading = false, successMessage = "Study plan updated successfully!") }
            }.onFailure { error ->
                _uiState.update { it.copy(isLoading = false, errorMessage = error.message ?: "Failed to update study plan.") }
            }
        }
    }

    fun deletePlan(planId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = studyRepository.deletePlan(planId)
            result.onSuccess {
                _uiState.update { it.copy(isLoading = false, successMessage = "Study plan deleted successfully!") }
            }.onFailure { error ->
                _uiState.update { it.copy(isLoading = false, errorMessage = error.message ?: "Failed to delete study plan.") }
            }
        }
    }

    fun toggleComplete(plan: StudyPlan) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = if (plan.status != "completed") {
                studyRepository.markCompleted(plan)
            } else {
                studyRepository.updatePlan(plan.copy(status = "pending"))
            }
            result.onSuccess {
                _uiState.update { it.copy(isLoading = false) }
            }.onFailure { error ->
                _uiState.update { it.copy(isLoading = false, errorMessage = error.message ?: "Failed to update plan status.") }
            }
        }
    }
}
