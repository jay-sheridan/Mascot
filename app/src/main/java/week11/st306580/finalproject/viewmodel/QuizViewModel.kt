package week11.st306580.finalproject.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import week11.st306580.finalproject.data.model.QuizAttempt
import week11.st306580.finalproject.data.model.QuizQuestion
import week11.st306580.finalproject.data.repository.AIRepository
import week11.st306580.finalproject.data.repository.QuizRepository
import week11.st306580.finalproject.data.repository.UserRepository

enum class QuizState {
    SETUP,
    LOADING,
    IN_PROGRESS,
    FINISHED,
    ERROR
}

data class QuizUiState(
    val state: QuizState = QuizState.SETUP,
    val subject: String = "",
    val topic: String = "",
    val difficulty: String = "Medium",
    val count: Int = 5,
    val userSubjects: List<String> = emptyList(),
    val questions: List<QuizQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    val answerRevealed: Boolean = false,
    val score: Int = 0,
    val correctAnswersCount: Int = 0,
    val errorMessage: String? = null
)

class QuizViewModel : ViewModel() {

    private val aiRepository = AIRepository()
    private val quizRepository = QuizRepository()
    private val userRepository = UserRepository()

    private val _uiState = MutableStateFlow(QuizUiState())
    val uiState: StateFlow<QuizUiState> = _uiState.asStateFlow()

    init {
        loadUserProfile()
    }

    private fun loadUserProfile() {
        viewModelScope.launch {
            userRepository.getProfile().collect { profile ->
                if (profile != null) {
                    _uiState.update {
                        it.copy(
                            userSubjects = profile.selectedSubjects,
                            difficulty = if (profile.preferredDifficulty.isNotBlank()) profile.preferredDifficulty else it.difficulty
                        )
                    }
                }
            }
        }
    }

    fun startQuiz(
        subject: String,
        topic: String,
        difficulty: String,
        count: Int
    ) {
        if (subject.isBlank() || topic.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Subject and topic cannot be blank.", state = QuizState.ERROR) }
            return
        }

        _uiState.update {
            it.copy(
                state = QuizState.LOADING,
                subject = subject,
                topic = topic,
                difficulty = difficulty,
                count = count,
                errorMessage = null,
                selectedAnswers = emptyMap(),
                currentIndex = 0,
                answerRevealed = false
            )
        }

        viewModelScope.launch {
            val result = aiRepository.generateQuiz(subject, topic, difficulty, count)
            result.onSuccess { questions ->
                if (questions.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            state = QuizState.ERROR,
                            errorMessage = "Failed to generate valid quiz questions. Please try again."
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            state = QuizState.IN_PROGRESS,
                            questions = questions,
                            currentIndex = 0,
                            selectedAnswers = emptyMap(),
                            answerRevealed = false
                        )
                    }
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        state = QuizState.ERROR,
                        errorMessage = error.message ?: "Failed to generate quiz."
                    )
                }
            }
        }
    }

    fun selectAnswer(optionIndex: Int) {
        val currentState = _uiState.value
        if (currentState.state != QuizState.IN_PROGRESS) return

        val currentIndex = currentState.currentIndex
        val updatedAnswers = currentState.selectedAnswers.toMutableMap()
        updatedAnswers[currentIndex] = optionIndex

        _uiState.update {
            it.copy(
                selectedAnswers = updatedAnswers,
                answerRevealed = true
            )
        }
    }

    fun next() {
        val currentState = _uiState.value
        if (currentState.state != QuizState.IN_PROGRESS) return

        val nextIndex = currentState.currentIndex + 1
        if (nextIndex < currentState.questions.size) {
            _uiState.update {
                it.copy(
                    currentIndex = nextIndex,
                    answerRevealed = it.selectedAnswers.containsKey(nextIndex)
                )
            }
        } else {
            finish()
        }
    }

    fun finish() {
        val currentState = _uiState.value
        val questions = currentState.questions
        if (questions.isEmpty()) return

        var correctCount = 0
        questions.forEachIndexed { index, question ->
            val selected = currentState.selectedAnswers[index]
            if (selected == question.correctIndex) {
                correctCount++
            }
        }

        val scorePercentage = ((correctCount.toDouble() / questions.size) * 100).toInt()

        _uiState.update {
            it.copy(
                state = QuizState.FINISHED,
                score = scorePercentage,
                correctAnswersCount = correctCount
            )
        }

        viewModelScope.launch {
            val attempt = QuizAttempt(
                subject = currentState.subject,
                topic = currentState.topic,
                score = scorePercentage,
                totalQuestions = questions.size,
                correctAnswers = correctCount,
                completedAt = Timestamp.now()
            )
            quizRepository.saveAttempt(attempt)
        }
    }

    fun resetToSetup() {
        _uiState.update { QuizUiState(state = QuizState.SETUP, userSubjects = it.userSubjects, difficulty = it.difficulty) }
    }
}
