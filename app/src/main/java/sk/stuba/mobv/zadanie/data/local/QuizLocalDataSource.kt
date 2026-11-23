package sk.stuba.mobv.zadanie.data.local

/** Lokálny zdroj dát – izoluje Room DAO od repozitára. */
class QuizLocalDataSource(private val dao: QuizDao) {
    fun categories() = dao.categories()

    suspend fun saveCategories(categories: List<CategoryEntity>) = dao.insertCategories(categories)

    suspend fun saveGame(result: QuizResultEntity, answers: List<AnswerEntity>) = dao.insertGame(result, answers)

    fun results(categoryId: Int?, sort: String) = dao.results(categoryId, sort)

    fun resultWithAnswers(id: Long) = dao.resultWithAnswers(id)

    fun playedCategories() = dao.playedCategories()

    fun qualifiedGameTimes() = dao.qualifiedGameTimes()

    suspend fun marathonBest(excludeId: Long) = dao.marathonBest(excludeId)

    fun marathonBestFlow() = dao.marathonBestFlow()

    suspend fun lastPlayedAt() = dao.lastPlayedAt()
}
