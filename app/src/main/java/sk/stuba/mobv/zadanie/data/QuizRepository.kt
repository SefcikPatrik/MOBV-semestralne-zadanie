package sk.stuba.mobv.zadanie.data

import androidx.core.text.HtmlCompat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import sk.stuba.mobv.zadanie.data.local.AnswerEntity
import sk.stuba.mobv.zadanie.data.local.CategoryEntity
import sk.stuba.mobv.zadanie.data.local.QuizLocalDataSource
import sk.stuba.mobv.zadanie.data.local.QuizResultEntity
import sk.stuba.mobv.zadanie.data.remote.TriviaRemoteDataSource
import sk.stuba.mobv.zadanie.domain.Answer
import sk.stuba.mobv.zadanie.domain.Category
import sk.stuba.mobv.zadanie.domain.HistorySort
import sk.stuba.mobv.zadanie.domain.Question
import sk.stuba.mobv.zadanie.domain.QuizConfig
import sk.stuba.mobv.zadanie.domain.QuizResult
import sk.stuba.mobv.zadanie.domain.Streak
import sk.stuba.mobv.zadanie.domain.calculateStreak
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Jediný zdroj pravdy pre kvízové dáta – UI číta z Room, sieť databázu len dopĺňa. */
class QuizRepository(
    private val local: QuizLocalDataSource,
    private val remote: TriviaRemoteDataSource
) {
    val categories: Flow<List<Category>> = local.categories().map { list -> list.map { Category(it.id, it.name) } }

    suspend fun refreshCategories(): Result<Unit> = runCatching {
        local.saveCategories(remote.categories().map { CategoryEntity(it.id, it.name) })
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

    /** Uloží hru a vráti jej id. */
    suspend fun saveGame(config: QuizConfig, answers: List<Answer>, durationMillis: Long): Long {
        val correct = answers.count { it.isCorrect }
        val result = QuizResultEntity(
            playedAt = Instant.now(),
            categoryId = config.category.id,
            categoryName = config.category.name,
            difficulty = config.difficulty,
            mode = config.mode,
            durationMillis = durationMillis,
            total = answers.size,
            correct = correct,
            wrong = answers.size - correct
        )
        return local.saveGame(result, answers.mapIndexed { i, a ->
            AnswerEntity(
                position = i + 1,
                question = a.question.text,
                options = a.question.options,
                correctAnswer = a.question.correctAnswer,
                selected = a.selected,
                timeMillis = a.timeMillis
            )
        })
    }

    fun history(categoryId: Int?, sort: HistorySort): Flow<List<QuizResult>> =
        local.results(categoryId, sort.name).map { list -> list.map { it.toDomain() } }

    /** Výsledok spolu s odpoveďami (relácia 1:N). */
    fun detail(id: Long): Flow<Pair<QuizResult, List<AnswerEntity>>?> =
        local.resultWithAnswers(id).map { it?.let { r -> r.result.toDomain() to r.answers.sortedBy { a -> a.position } } }

    val playedCategories: Flow<List<Category>> =
        local.playedCategories().map { list -> list.map { Category(it.id, it.name) } }

    val streak: Flow<Streak> = local.qualifiedGameTimes().map { times ->
        calculateStreak(times.map { it.atZone(ZoneId.systemDefault()).toLocalDate() }.toSet(), LocalDate.now())
    }

    suspend fun currentStreak(): Streak = streak.first()

    val marathonBest: Flow<Int> = local.marathonBestFlow().map { it ?: 0 }

    suspend fun marathonBestExcept(resultId: Long): Int = local.marathonBest(resultId) ?: 0

    suspend fun lastPlayedAt(): Instant? = local.lastPlayedAt()

    private fun decode(text: String) = HtmlCompat.fromHtml(text, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()

    private fun QuizResultEntity.toDomain() =
        QuizResult(id, playedAt.toEpochMilli(), categoryName, difficulty, mode, durationMillis, total, correct)
}
