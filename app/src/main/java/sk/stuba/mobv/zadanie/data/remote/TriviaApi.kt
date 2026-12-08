package sk.stuba.mobv.zadanie.data.remote

import kotlinx.coroutines.delay
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.HttpException
import retrofit2.http.GET
import retrofit2.http.Query
import sk.stuba.mobv.zadanie.domain.DataError
import java.io.IOException
import java.io.InterruptedIOException

@Serializable
data class CategoriesDto(@SerialName("trivia_categories") val categories: List<CategoryDto>)

@Serializable
data class CategoryDto(val id: Int, val name: String)

@Serializable
data class QuestionsDto(@SerialName("response_code") val code: Int, val results: List<QuestionDto> = emptyList())

@Serializable
data class QuestionDto(
    val question: String,
    @SerialName("correct_answer") val correctAnswer: String,
    @SerialName("incorrect_answers") val incorrectAnswers: List<String>
)

@Serializable
data class TokenDto(val token: String? = null)

interface TriviaApi {
    @GET("api_category.php")
    suspend fun categories(): CategoriesDto

    @GET("api.php")
    suspend fun questions(
        @Query("amount") amount: Int,
        @Query("category") category: Int?,
        @Query("difficulty") difficulty: String?,
        @Query("type") type: String?,
        @Query("token") token: String?
    ): QuestionsDto

    @GET("api_token.php?command=request")
    suspend fun newToken(): TokenDto

    companion object {
        const val BASE_URL = "https://opentdb.com/"
    }
}

/**
 * Sieťový zdroj dát – preklad výnimiek na [DataError] a obsluha návratových kódov API:
 * 1 = málo otázok, 3/4 = neplatný/vyčerpaný token, 5 (alebo HTTP 429) = limit 1 požiadavka za 5 s.
 */
class TriviaRemoteDataSource(private val api: TriviaApi) {

    // Session token zabezpečí, že sa v maratóne otázky neopakujú
    private var token: String? = null

    suspend fun categories(): List<CategoryDto> = safeCall { api.categories().categories }

    suspend fun questions(amount: Int, category: Int?, difficulty: String?, type: String, useToken: Boolean): List<QuestionDto> {
        repeat(MAX_ATTEMPTS) {
            // Nový token ešte nevydal žiadne otázky – kód 4 na ňom znamená, že kategória ich má menej, než pýtame
            val freshToken = useToken && token == null
            val currentToken = if (useToken) token ?: safeCall { api.newToken().token }.also { token = it } else null
            val response = safeCall {
                try {
                    api.questions(amount, category, difficulty, type, currentToken)
                } catch (e: HttpException) {
                    // OpenTDB pri prekročení limitu vracia HTTP 429 – spracujeme ho ako kód 5 (počkať a skúsiť znova)
                    if (e.code() == 429) QuestionsDto(code = 5) else throw e
                }
            }
            when (response.code) {
                0 -> return response.results
                1 -> throw DataError.NOT_ENOUGH
                3, 4 -> {
                    if (response.code == 4 && freshToken) throw DataError.NOT_ENOUGH
                    token = null
                    delay(RATE_LIMIT_MILLIS) // ďalšia požiadavka skôr ako o 5 s by skončila HTTP 429
                }
                5 -> delay(RATE_LIMIT_MILLIS)
                else -> throw DataError.server(response.code)
            }
        }
        throw DataError.server(5)
    }

    private suspend fun <T> safeCall(block: suspend () -> T): T = try {
        block()
    } catch (e: InterruptedIOException) {
        throw DataError.TIMEOUT
    } catch (e: IOException) {
        throw DataError.OFFLINE
    } catch (e: HttpException) {
        throw DataError.server(e.code())
    }

    private companion object {
        const val MAX_ATTEMPTS = 4
        const val RATE_LIMIT_MILLIS = 5_000L
    }
}
