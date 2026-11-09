package sk.stuba.mobv.zadanie.domain

/**
 * Herná logika bez závislosti od Androidu.
 * Klasický kvíz končí po 10 otázkach.
 */
class QuizSession {

    private val queue = ArrayDeque<Question>()
    val answers = mutableListOf<Answer>()

    var current: Question? = null
        private set
    var isFinished = false
        private set

    val correctCount get() = answers.count { it.isCorrect }

    fun add(questions: List<Question>) {
        queue.addAll(questions)
    }

    /** @return ďalšia otázka alebo null, ak je zásobník prázdny */
    fun next(): Question? {
        current = queue.removeFirstOrNull()
        return current
    }

    fun answer(selected: String?, timeMillis: Long): Answer {
        val answer = Answer(checkNotNull(current), selected, timeMillis)
        answers += answer
        current = null
        isFinished = answers.size >= CLASSIC_COUNT
        return answer
    }

    fun finish() {
        isFinished = true
    }

    companion object {
        const val CLASSIC_COUNT = 10
        const val TIME_LIMIT_MILLIS = 15_000L
    }
}
