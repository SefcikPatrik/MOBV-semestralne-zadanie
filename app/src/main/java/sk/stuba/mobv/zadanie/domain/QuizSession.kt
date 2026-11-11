package sk.stuba.mobv.zadanie.domain

/**
 * Herná logika bez závislosti od Androidu.
 * Klasický kvíz končí po 10 otázkach, maratón pri prvej nesprávnej odpovedi.
 */
class QuizSession(val mode: GameMode) {

    private val queue = ArrayDeque<Question>()
    private val seen = mutableSetOf<String>()
    val answers = mutableListOf<Answer>()

    var current: Question? = null
        private set
    var isFinished = false
        private set

    val correctCount get() = answers.count { it.isCorrect }

    /** Pridá otázky do zásobníka (duplicity preskočí). */
    fun add(questions: List<Question>) {
        questions.filter { seen.add(it.text) }.forEach(queue::addLast)
    }

    /** Maratón si pýta ďalšiu dávku, keď v zásobníku zostáva málo otázok. */
    fun needsMore() = mode == GameMode.MARATHON && !isFinished && queue.size <= PREFETCH_THRESHOLD

    /** @return ďalšia otázka alebo null, ak je zásobník prázdny */
    fun next(): Question? {
        current = queue.removeFirstOrNull()
        return current
    }

    fun answer(selected: String?, timeMillis: Long): Answer {
        val answer = Answer(checkNotNull(current), selected, timeMillis)
        answers += answer
        current = null
        isFinished = when (mode) {
            GameMode.CLASSIC -> answers.size >= CLASSIC_COUNT
            GameMode.MARATHON -> !answer.isCorrect
        }
        return answer
    }

    fun finish() {
        isFinished = true
    }

    companion object {
        const val CLASSIC_COUNT = 10
        const val BATCH_SIZE = 50
        const val PREFETCH_THRESHOLD = 10
        const val TIME_LIMIT_MILLIS = 15_000L
    }
}
