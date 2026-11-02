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

data class QuizConfig(
    val category: Category = Category.ANY,
    val difficulty: Difficulty = Difficulty.ANY,
    val type: QuestionType = QuestionType.MULTIPLE
)

/** Otázka s dekódovaným textom a zamiešanými možnosťami. */
data class Question(
    val text: String,
    val correctAnswer: String,
    val options: List<String>
)

/** Odpoveď na otázku. */
data class Answer(
    val question: Question,
    val selected: String?,
    val timeMillis: Long
) {
    val isCorrect get() = selected == question.correctAnswer
}
