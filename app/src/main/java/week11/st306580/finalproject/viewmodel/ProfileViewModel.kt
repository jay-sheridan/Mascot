package week11.st306580.finalproject.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import week11.st306580.finalproject.data.local.ReminderPreferences
import week11.st306580.finalproject.data.model.UserProfile
import week11.st306580.finalproject.data.repository.AuthRepository
import week11.st306580.finalproject.data.repository.UserRepository
import week11.st306580.finalproject.worker.StudyReminderWorker

data class ProfileUiState(
    val isLoading: Boolean = false,
    val profile: UserProfile? = null,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val errorMessage: String? = null,
    val isSaved: Boolean = false
)

class ProfileViewModel : ViewModel() {

    private val userRepository = UserRepository()
    private val authRepository = AuthRepository()

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        observeProfile()
    }

    private fun observeProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            userRepository.getProfile().collect { profile ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        profile = profile,
                        errorMessage = null
                    )
                }
            }
        }
    }

    fun loadReminderSettings(context: Context) {
        viewModelScope.launch {
            val prefs = ReminderPreferences(context)
            prefs.reminderFlow.collect { settings ->
                _uiState.update {
                    it.copy(
                        reminderEnabled = settings.enabled,
                        reminderHour = settings.hour,
                        reminderMinute = settings.minute
                    )
                }
            }
        }
    }

    fun updateReminderSettings(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            val prefs = ReminderPreferences(context)
            prefs.saveReminderSettings(enabled, hour, minute)
            StudyReminderWorker.scheduleReminder(context, enabled, hour, minute)
            _uiState.update {
                it.copy(
                    reminderEnabled = enabled,
                    reminderHour = hour,
                    reminderMinute = minute
                )
            }
        }
    }

    fun updateProfile(
        fullName: String,
        dailyStudyGoalMinutes: Int,
        preferredDifficulty: String,
        selectedSubjects: List<String>
    ) {
        if (fullName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Full name cannot be blank.", isSaved = false) }
            return
        }

        if (dailyStudyGoalMinutes !in 10..600) {
            _uiState.update { it.copy(errorMessage = "Daily study goal must be between 10 and 600 minutes.", isSaved = false) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, isSaved = false) }
            val result = userRepository.updateProfile(
                fullName.trim(),
                dailyStudyGoalMinutes,
                preferredDifficulty,
                selectedSubjects
            )
            result.onSuccess {
                _uiState.update { it.copy(isLoading = false, isSaved = true, errorMessage = null) }
            }.onFailure { error ->
                _uiState.update { it.copy(isLoading = false, errorMessage = error.message ?: "Failed to update profile.", isSaved = false) }
            }
        }
    }

    fun logout() {
        authRepository.logoutUser()
    }
}
