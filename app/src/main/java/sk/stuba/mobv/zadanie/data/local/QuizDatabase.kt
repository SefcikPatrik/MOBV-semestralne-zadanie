package sk.stuba.mobv.zadanie.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import sk.stuba.mobv.zadanie.domain.Difficulty
import sk.stuba.mobv.zadanie.domain.GameMode
import java.time.Instant

@Entity(tableName = "categories")
data class CategoryEntity(@PrimaryKey val id: Int, val name: String)

@Entity(
    tableName = "quiz_results",
    indices = [Index("played_at"), Index("category_id")]
)
data class QuizResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "played_at") val playedAt: Instant,
    @ColumnInfo(name = "category_id") val categoryId: Int,
    @ColumnInfo(name = "category_name") val categoryName: String,
    val difficulty: Difficulty,
    val mode: GameMode,
    @ColumnInfo(name = "duration_millis") val durationMillis: Long,
    val total: Int,
    val correct: Int,
    val wrong: Int
)

/** Jedna položená otázka – dieťa relácie 1:N, pri zmazaní hry sa zmaže tiež. */
@Entity(
    tableName = "answers",
    foreignKeys = [ForeignKey(
        entity = QuizResultEntity::class,
        parentColumns = ["id"],
        childColumns = ["result_id"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("result_id")]
)
data class AnswerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "result_id") val resultId: Long = 0,
    val position: Int,
    val question: String,
    val options: List<String>,
    @ColumnInfo(name = "correct_answer") val correctAnswer: String,
    /** null = vypršal čas */
    val selected: String?,
    @ColumnInfo(name = "time_millis") val timeMillis: Long
)

data class QuizWithAnswers(
    @Embedded val result: QuizResultEntity,
    @Relation(parentColumn = "id", entityColumn = "result_id")
    val answers: List<AnswerEntity>
)

class Converters {
    @TypeConverter
    fun fromInstant(value: Instant): Long = value.toEpochMilli()

    @TypeConverter
    fun toInstant(value: Long): Instant = Instant.ofEpochMilli(value)

    @TypeConverter
    fun fromList(value: List<String>): String = Json.encodeToString(value)

    @TypeConverter
    fun toList(value: String): List<String> = Json.decodeFromString(value)
}

@Dao
abstract class QuizDao {
    @Query("SELECT * FROM categories ORDER BY name")
    abstract fun categories(): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert
    protected abstract suspend fun insertResult(result: QuizResultEntity): Long

    @Insert
    protected abstract suspend fun insertAnswers(answers: List<AnswerEntity>)

    /** Atomický zápis – výsledok aj všetky odpovede v jednej transakcii. */
    @Transaction
    open suspend fun insertGame(result: QuizResultEntity, answers: List<AnswerEntity>): Long {
        val id = insertResult(result)
        insertAnswers(answers.map { it.copy(resultId = id) })
        return id
    }

    /** História s filtrom kategórie a radením priamo v SQL. */
    @Query(
        """
        SELECT * FROM quiz_results
        WHERE :categoryId IS NULL OR category_id = :categoryId
        ORDER BY
          CASE WHEN :sort = 'BEST' THEN correct END DESC,
          CASE WHEN :sort = 'FASTEST' THEN duration_millis END ASC,
          played_at DESC
        """
    )
    abstract fun results(categoryId: Int?, sort: String): Flow<List<QuizResultEntity>>

    @Transaction
    @Query("SELECT * FROM quiz_results WHERE id = :id")
    abstract fun resultWithAnswers(id: Long): Flow<QuizWithAnswers?>

    @Query("SELECT DISTINCT category_id AS id, category_name AS name FROM quiz_results ORDER BY name")
    abstract fun playedCategories(): Flow<List<CategoryEntity>>

    /** Časy hier s úspešnosťou aspoň 80 % (pre 7-dňovú výzvu); maratón sa ráta až od 9 správnych odpovedí. */
    @Query("SELECT played_at FROM quiz_results WHERE total > 0 AND correct * 100 >= 80 * total AND (mode = 'CLASSIC' OR correct > 8)")
    abstract fun qualifiedGameTimes(): Flow<List<Instant>>

    @Query("SELECT MAX(correct) FROM quiz_results WHERE mode = 'MARATHON' AND id != :excludeId")
    abstract suspend fun marathonBest(excludeId: Long = 0): Int?

    @Query("SELECT MAX(correct) FROM quiz_results WHERE mode = 'MARATHON'")
    abstract fun marathonBestFlow(): Flow<Int?>

    @Query("SELECT MAX(played_at) FROM quiz_results")
    abstract suspend fun lastPlayedAt(): Instant?
}

@Database(entities = [CategoryEntity::class, QuizResultEntity::class, AnswerEntity::class], version = 1)
@TypeConverters(Converters::class)
abstract class QuizDatabase : RoomDatabase() {
    abstract fun quizDao(): QuizDao
}
