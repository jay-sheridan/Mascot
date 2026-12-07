package week11.st306580.finalproject.data.repository

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import org.json.JSONObject
import week11.st306580.finalproject.data.model.ChatMessage
import week11.st306580.finalproject.data.model.QuizQuestion
import week11.st306580.finalproject.data.model.WeakTopic

class AIRepository {

    companion object {
        private const val MODEL_NAME = "gemini-3.5-flash"
        private const val SYSTEM_INSTRUCTION = "You are MASCOT, a friendly study coach. Only help with studying, learning and education topics. Explain in clear, simple language with short examples. If asked something unrelated, politely redirect to studying."
    }

    private val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        modelName = MODEL_NAME,
        systemInstruction = content {
            text(SYSTEM_INSTRUCTION)
        }
    )

    suspend fun askQuestion(history: List<ChatMessage>, question: String): Result<String> {
        return try {
            val sdkHistory = history.map { msg ->
                val role = if (msg.sender == "assistant" || msg.sender == "model") "model" else "user"
                content(role = role) {
                    text(msg.messageText)
                }
            }

            val chat = model.startChat(history = sdkHistory)
            val response = chat.sendMessage(question)
            val replyText = response.text ?: "No response generated."
            Result.success(replyText)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun breakDownTopic(topic: String): Result<String> {
        return try {
            val prompt = "Please break down the topic '$topic' into 4-6 smaller subtopics with a suggested study order."
            val response = model.generateContent(prompt)
            val replyText = response.text ?: "No response generated."
            Result.success(replyText)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getStudySuggestions(
        weakTopics: List<WeakTopic>,
        recentActivitySummary: String
    ): Result<String> {
        return try {
            val topicsStr = if (weakTopics.isNotEmpty()) {
                weakTopics.joinToString(", ") { "${it.topic} (avg score: ${it.averageScore.toInt()}%)" }
            } else {
                "None"
            }

            val prompt = """
                Based on the student's weak topics: [$topicsStr] and recent activity summary: "$recentActivitySummary", 
                please provide 3 short, specific, actionable study suggestions to help them improve. Keep it encouraging and concise.
            """.trimIndent()

            val response = model.generateContent(prompt)
            val replyText = response.text ?: "No suggestions generated."
            Result.success(replyText)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generateQuiz(
        subject: String,
        topic: String,
        difficulty: String,
        count: Int
    ): Result<List<QuizQuestion>> {
        return try {
            val jsonSchema = Schema.obj(
                mapOf(
                    "questions" to Schema.array(
                        Schema.obj(
                            mapOf(
                                "question" to Schema.string(),
                                "options" to Schema.array(Schema.string()),
                                "correctIndex" to Schema.integer(),
                                "explanation" to Schema.string()
                            )
                        )
                    )
                )
            )

            val quizModel = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = MODEL_NAME,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = jsonSchema
                },
                systemInstruction = content {
                    text(SYSTEM_INSTRUCTION)
                }
            )

            val prompt = "Generate $count multiple-choice quiz questions about subject '$subject', topic '$topic' at '$difficulty' difficulty level. Each question must have exactly 4 options, a 0-based correctIndex, and a short explanation."
            val response = quizModel.generateContent(prompt)
            val jsonText = response.text ?: throw Exception("No response generated.")

            val questions = parseQuizJson(jsonText)
            if (questions.isEmpty()) {
                return Result.failure(Exception("Invalid or incomplete quiz JSON response."))
            }

            Result.success(questions)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseQuizJson(jsonText: String): List<QuizQuestion> {
        val list = mutableListOf<QuizQuestion>()
        try {
            val rootObj = JSONObject(jsonText)
            val jsonArray = rootObj.getJSONArray("questions")
            for (i in 0 until jsonArray.length()) {
                val item = jsonArray.getJSONObject(i)
                val question = item.getString("question")
                val optionsArr = item.getJSONArray("options")
                val options = mutableListOf<String>()
                for (j in 0 until optionsArr.length()) {
                    options.add(optionsArr.getString(j))
                }
                val correctIndex = item.getInt("correctIndex")
                val explanation = item.optString("explanation", "")

                if (question.isNotBlank() && options.size == 4 && correctIndex in 0..3) {
                    list.add(
                        QuizQuestion(
                            question = question,
                            options = options,
                            correctIndex = correctIndex,
                            explanation = explanation
                        )
                    )
                }
            }
        } catch (e: Exception) {
            // Invalid JSON or schema mismatch
        }
        return list
    }
}
