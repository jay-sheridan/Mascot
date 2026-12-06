package week11.st306580.finalproject.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import week11.st306580.finalproject.data.model.QuizAttempt
import week11.st306580.finalproject.data.model.StudySession
import week11.st306580.finalproject.data.model.WeakTopic
import week11.st306580.finalproject.data.repository.AIRepository
import week11.st306580.finalproject.data.repository.QuizRepository
import week11.st306580.finalproject.data.repository.StudyRepository
import java.text.SimpleDateFormat
import java.util.*

data class DailyStudyMinutes(
    val date: Date,
    val dayLabel: String,
    val minutes: Int
)

data class ProgressUiState(
    val totalHoursStudied: Double = 0.0,
    val averageQuizScore: Double = 0.0,
    val minutesStudiedPerDay: List<DailyStudyMinutes> = emptyList(),
    val needsMorePracticeTopics: List<WeakTopic> = emptyList(),
    val studySuggestions: String = "",
    val isSuggestionsLoading: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class ProgressViewModel : ViewModel() {

    private val studyRepository = StudyRepository()
    private val quizRepository = QuizRepository()
    private val aiRepository = AIRepository()

    private val _uiState = MutableStateFlow(ProgressUiState())
    val uiState: StateFlow<ProgressUiState> = _uiState.asStateFlow()

    init {
        loadProgressData()
    }

    private fun loadProgressData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val calendar = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -7)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val sevenDaysAgo = calendar.time

            coroutineScope {
                launch {
                    studyRepository.getSessions(sevenDaysAgo).collect { sessions ->
                        processSessions(sessions)
                    }
                }
                launch {
                    quizRepository.getAttempts().collect { attempts ->
                        processAttempts(attempts)
                    }
                }
            }
        }
    }

    private var latestSessions: List<StudySession> = emptyList()
    private var latestAttempts: List<QuizAttempt> = emptyList()

    @Synchronized
    private fun processSessions(sessions: List<StudySession>) {
        latestSessions = sessions
        computeMetrics()
    }

    @Synchronized
    private fun processAttempts(attempts: List<QuizAttempt>) {
        latestAttempts = attempts
        computeMetrics()
    }

    private fun computeMetrics() {
        val sessions = latestSessions
        val attempts = latestAttempts

        val totalMinutes = sessions.sumOf { it.durationMinutes }
        val totalHours = totalMinutes / 60.0

        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -7) }
        val recentAttempts = attempts.filter { it.completedAt.toDate().after(cal.time) }
        val attemptsToAvg = if (recentAttempts.isNotEmpty()) recentAttempts else attempts
        val avgScore = if (attemptsToAvg.isNotEmpty()) {
            attemptsToAvg.map { it.score }.average()
        } else {
            0.0
        }

        val dateFormat = SimpleDateFormat("EEE", Locale.getDefault())
        val dayList = mutableListOf<DailyStudyMinutes>()
        for (i in 6 downTo 0) {
            val dayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -i) }
            val date = dayCal.time
            val label = dateFormat.format(date)
            val dayMinutes = sessions.filter { session ->
                isSameDay(session.completedAt.toDate(), date)
            }.sumOf { it.durationMinutes }
            dayList.add(DailyStudyMinutes(date = date, dayLabel = label, minutes = dayMinutes))
        }

        val topicMap = mutableMapOf<String, MutableList<Int>>()
        attempts.forEach { attempt ->
            val topic = attempt.topic.ifBlank { attempt.subject.ifBlank { "General" } }
            topicMap.getOrPut(topic) { mutableListOf() }.add(attempt.score)
        }

        val needsPractice = topicMap.map { (topic, scores) ->
            val avg = scores.average()
            WeakTopic(topic = topic, averageScore = avg, attemptCount = scores.size)
        }.filter { it.averageScore < 60.0 }
         .sortedBy { it.averageScore }

        _uiState.update {
            it.copy(
                totalHoursStudied = totalHours,
                averageQuizScore = avgScore,
                minutesStudiedPerDay = dayList,
                needsMorePracticeTopics = needsPractice,
                isLoading = false
            )
        }

        loadStudySuggestions()
    }

    fun loadStudySuggestions() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSuggestionsLoading = true) }
            val weakTopics = _uiState.value.needsMorePracticeTopics
            val summary = "Total hours studied: ${_uiState.value.totalHoursStudied}, Avg score: ${_uiState.value.averageQuizScore}%"
            val result = aiRepository.getStudySuggestions(weakTopics, summary)
            result.onSuccess { suggestions ->
                _uiState.update { it.copy(studySuggestions = suggestions, isSuggestionsLoading = false) }
            }.onFailure {
                val fallback = if (weakTopics.isNotEmpty()) {
                    "Spend more time on ${weakTopics.first().topic} to boost your score."
                } else {
                    "Keep up the great work and maintain your study streak!"
                }
                _uiState.update { it.copy(studySuggestions = fallback, isSuggestionsLoading = false) }
            }
        }
    }

    private fun isSameDay(date1: Date, date2: Date): Boolean {
        val cal1 = Calendar.getInstance().apply { time = date1 }
        val cal2 = Calendar.getInstance().apply { time = date2 }
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
                cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
    }
}
