package sk.stuba.mobv.zadanie.data.remote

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

interface TriviaApi {
    @GET("api_category.php")
    suspend fun categories(): CategoriesDto

    @GET("api.php")
    suspend fun questions(
        @Query("amount") amount: Int,
        @Query("category") category: Int?,
        @Query("difficulty") difficulty: String?,
        @Query("type") type: String?
    ): QuestionsDto

    companion object {
        const val BASE_URL = "https://opentdb.com/"
    }
}

/** Sieťový zdroj dát – preklad výnimiek na [DataError] a obsluha návratových kódov API. */
class TriviaRemoteDataSource(private val api: TriviaApi) {

    suspend fun categories(): List<CategoryDto> = safeCall { api.categories().categories }

    suspend fun questions(amount: Int, category: Int?, difficulty: String?, type: String): List<QuestionDto> {
        val response = safeCall { api.questions(amount, category, difficulty, type) }
        return when (response.code) {
            0 -> response.results
            1 -> throw DataError.NOT_ENOUGH
            else -> throw DataError.server(response.code)
        }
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
}
