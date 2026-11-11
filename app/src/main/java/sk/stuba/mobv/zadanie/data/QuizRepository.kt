package sk.stuba.mobv.zadanie.data

import androidx.core.text.HtmlCompat
import sk.stuba.mobv.zadanie.data.remote.TriviaRemoteDataSource
import sk.stuba.mobv.zadanie.domain.Category
import sk.stuba.mobv.zadanie.domain.Question
import sk.stuba.mobv.zadanie.domain.QuizConfig

class QuizRepository(private val remote: TriviaRemoteDataSource) {

    suspend fun categories(): Result<List<Category>> = runCatching {
        remote.categories().map { Category(it.id, it.name) }.sortedBy { it.name }
    }

    /** @param useToken maratón – každá ďalšia dávka obsahuje nové otázky */
    suspend fun fetchQuestions(config: QuizConfig, amount: Int, useToken: Boolean): Result<List<Question>> = runCatching {
        remote.questions(
            amount = amount,
            category = config.category.id.takeIf { it != Category.ANY.id },
            difficulty = config.difficulty.apiValue,
            type = config.type.apiValue,
            useToken = useToken
        ).map { dto ->
            val correct = decode(dto.correctAnswer)
            Question(
                text = decode(dto.question),
                correctAnswer = correct,
                options = (dto.incorrectAnswers.map(::decode) + correct).shuffled()
            )
        }
    }

    private fun decode(text: String) = HtmlCompat.fromHtml(text, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
}
