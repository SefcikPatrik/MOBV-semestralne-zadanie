package sk.stuba.mobv.zadanie.domain

data class Category(val id: Int, val name: String) {
    companion object {
        val ANY = Category(0, "Ľubovoľná kategória")
    }
}

enum class Difficulty(val apiValue: String?, val label: String) {
    ANY(null, "Ľubovoľná"), EASY("easy", "Ľahká"), MEDIUM("medium", "Stredná"), HARD("hard", "Ťažká")
}

enum class QuestionType(val apiValue: String, val label: String) {
    MULTIPLE("multiple", "4 možnosti"), BOOLEAN("boolean", "Pravda / Nepravda")
}

enum class GameMode(val label: String) {
    CLASSIC("Klasický kvíz"), MARATHON("Maratón")
}

data class QuizConfig(
    val category: Category = Category.ANY,
    val difficulty: Difficulty = Difficulty.ANY,
    val type: QuestionType = QuestionType.MULTIPLE,
    val mode: GameMode = GameMode.CLASSIC
)

/** Otázka s dekódovaným textom a zamiešanými možnosťami. */
data class Question(
    val text: String,
    val correctAnswer: String,
    val options: List<String>
)

/** Odpoveď na otázku; [selected] = null znamená vypršaný čas. */
data class Answer(
    val question: Question,
    val selected: String?,
    val timeMillis: Long
) {
    val isCorrect get() = selected == question.correctAnswer
}

/** Uložená hra (súhrn pre históriu a výsledky). */
data class QuizResult(
    val id: Long,
    val playedAt: Long,
    val categoryName: String,
    val difficulty: Difficulty,
    val mode: GameMode,
    val durationMillis: Long,
    val total: Int,
    val correct: Int
) {
    val wrong get() = total - correct
    val percent get() = if (total == 0) 0 else correct * 100 / total
}

enum class HistorySort(val label: String) {
    NEWEST("Najnovšie"), BEST("Najlepšie skóre"), FASTEST("Najrýchlejšie")
}

data class Profile(
    val name: String,
    /** "preset:N" alebo cesta k fotke v internom úložisku */
    val avatar: String
)

/** Chyby siete preložené pre používateľa. */
class DataError(message: String) : Exception(message) {
    companion object {
        val OFFLINE = DataError("Nie ste pripojený k internetu.")
        val TIMEOUT = DataError("Server neodpovedal včas.")
        val NOT_ENOUGH = DataError("Pre zvolené nastavenie nie je dostatok otázok.")
        fun server(code: Int) = DataError("Chyba servera ($code).")
    }
}

fun formatDuration(millis: Long): String = "%d:%02d".format(millis / 60_000, millis / 1000 % 60)

fun shareText(result: QuizResult, playerName: String): String = buildString {
    appendLine("🧠 $playerName – Trivia Quiz (${result.mode.label})")
    appendLine("Skóre: ${result.correct}/${result.total} (${result.percent} %)")
    appendLine("Kategória: ${result.categoryName}")
    appendLine("Čas: ${formatDuration(result.durationMillis)}")
    append("#TriviaQuiz")
}
