package week11.st306580.finalproject.data.repository

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import week11.st306580.finalproject.data.model.ChatMessage

class AIRepository {

    companion object {
        private const val MODEL_NAME = "gemini-2.5-flash"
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
}
