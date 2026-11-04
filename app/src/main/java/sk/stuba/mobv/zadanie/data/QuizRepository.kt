package sk.stuba.mobv.zadanie.data

import sk.stuba.mobv.zadanie.data.remote.TriviaRemoteDataSource
import sk.stuba.mobv.zadanie.domain.Category
import sk.stuba.mobv.zadanie.domain.Question
import sk.stuba.mobv.zadanie.domain.QuizConfig

class QuizRepository(private val remote: TriviaRemoteDataSource) {

    suspend fun fetchQuestions(config: QuizConfig, amount: Int): Result<List<Question>> = runCatching {
        remote.questions(
            amount = amount,
            category = config.category.id.takeIf { it != Category.ANY.id },
            difficulty = config.difficulty.apiValue,
            type = config.type.apiValue
        ).map { dto ->
            Question(
                text = dto.question,
                correctAnswer = dto.correctAnswer,
                options = (dto.incorrectAnswers + dto.correctAnswer).shuffled()
            )
        }
    }
}
