package sk.stuba.mobv.zadanie.ui

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import sk.stuba.mobv.zadanie.data.QuizRepository
import sk.stuba.mobv.zadanie.domain.Category
import sk.stuba.mobv.zadanie.domain.DataError
import sk.stuba.mobv.zadanie.domain.Difficulty
import sk.stuba.mobv.zadanie.domain.GameMode
import sk.stuba.mobv.zadanie.domain.Question
import sk.stuba.mobv.zadanie.domain.QuestionType
import sk.stuba.mobv.zadanie.domain.QuizConfig
import sk.stuba.mobv.zadanie.domain.QuizSession
import sk.stuba.mobv.zadanie.domain.formatDuration
import sk.stuba.mobv.zadanie.notify

data class GameState(
    val loading: Boolean = true,
    val error: String? = null,
    val question: Question? = null,
    val number: Int = 0,
    val correct: Int = 0,
    val remainingMillis: Long = QuizSession.TIME_LIMIT_MILLIS,
    val elapsedMillis: Long = 0,
    /** Po odpovedi sa zobrazí vyhodnotenie (null v selected = vypršal čas). */
    val answered: Boolean = false,
    val selected: String? = null,
    /** Po uložení hry – obrazovka naviguje na výsledok. */
    val resultId: Long? = null,
    val newRecord: Boolean = false
)

class GameViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: QuizRepository,
    private val app: Application
) : ViewModel() {

    val config = savedStateHandle.toRoute<GameRoute>().let {
        QuizConfig(
            Category(it.categoryId, it.categoryName),
            Difficulty.valueOf(it.difficulty),
            QuestionType.valueOf(it.type),
            GameMode.valueOf(it.mode)
        )
    }
    private val marathon = config.mode == GameMode.MARATHON
    private val session = QuizSession(config.mode)
    private val startedAt = System.currentTimeMillis()
    private var questionStartedAt = 0L
    private var timerJob: Job? = null
    private var prefetchJob: Job? = null
    private var noMoreQuestions = false

    private val _state = MutableStateFlow(GameState())
    val state = _state.asStateFlow()

    init {
        loadNext()
    }

    /** Načíta ďalšiu dávku (prvú pri štarte, v maratóne aj počas hry na pozadí). */
    private fun fetchBatch(): Job = viewModelScope.launch {
        val amount = if (marathon) QuizSession.BATCH_SIZE else QuizSession.CLASSIC_COUNT
        var result = repository.fetchQuestions(config, amount, useToken = marathon)
        // Malá kategória nemusí mať 50 otázok (API vráti kód 1) – maratón skúsi menšiu dávku
        if (marathon && result.exceptionOrNull() === DataError.NOT_ENOUGH) {
            result = repository.fetchQuestions(config, QuizSession.CLASSIC_COUNT, useToken = true)
        }
        result
            .onSuccess { if (it.isEmpty()) noMoreQuestions = true else session.add(it) }
            .onFailure { e ->
                when {
                    // maratón vyčerpal všetky otázky danej kategórie – hra normálne skončí
                    e === DataError.NOT_ENOUGH && session.answers.isNotEmpty() -> noMoreQuestions = true
                    _state.value.loading -> _state.update { it.copy(error = e.message) }
                }
            }
    }

    /** Zobrazí ďalšiu otázku; ak zásobník došiel, počká na dávku z API. */
    fun loadNext() {
        viewModelScope.launch {
            _state.update { it.copy(error = null) }
            var question = session.next()
            if (question == null && !noMoreQuestions && (session.answers.isEmpty() || marathon)) {
                _state.update { it.copy(loading = true) }
                (prefetchJob?.takeIf { it.isActive } ?: fetchBatch()).join()
                if (_state.value.error != null) return@launch
                question = session.next()
            }
            if (question == null) return@launch finish()

            questionStartedAt = System.currentTimeMillis()
            _state.update {
                it.copy(loading = false, question = question, number = session.answers.size + 1, answered = false, selected = null)
            }
            if (session.needsMore() && prefetchJob?.isActive != true) prefetchJob = fetchBatch()
            startTimer()
        }
    }

    private fun startTimer() {
        timerJob = viewModelScope.launch {
            while (true) {
                val remaining = QuizSession.TIME_LIMIT_MILLIS - (System.currentTimeMillis() - questionStartedAt)
                _state.update { it.copy(remainingMillis = remaining.coerceAtLeast(0), elapsedMillis = System.currentTimeMillis() - startedAt) }
                if (remaining <= 0) return@launch answer(null) // vypršaný čas = nesprávna odpoveď
                delay(100)
            }
        }
    }

    fun answer(option: String?) {
        if (_state.value.answered) return
        timerJob?.cancel()
        session.answer(option, (System.currentTimeMillis() - questionStartedAt).coerceAtMost(QuizSession.TIME_LIMIT_MILLIS))
        _state.update { it.copy(answered = true, selected = option, correct = session.correctCount) }

        viewModelScope.launch {
            // Maratón po chybe končí okamžite, inak krátko ukážeme správnu odpoveď
            if (session.isFinished && marathon) return@launch finish()
            delay(1_000)
            if (session.isFinished) finish() else loadNext()
        }
    }

    private suspend fun finish() {
        session.finish()
        val correct = session.correctCount
        val id = repository.saveGame(config, session.answers, System.currentTimeMillis() - startedAt)
        val newRecord = marathon && correct > 0 && correct > repository.marathonBestExcept(id)
        if (newRecord) notify(app, "🏆 Nový osobný rekord", "Správne odpovede v rade: $correct")
        _state.update { it.copy(resultId = id, newRecord = newRecord) }
    }
}

@Composable
fun GameScreen(onFinished: (Long, Boolean) -> Unit, onBack: () -> Unit, viewModel: GameViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.resultId) {
        state.resultId?.let { onFinished(it, state.newRecord) }
    }

    when {
        state.error != null -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
        ) {
            Text(state.error!!, color = MaterialTheme.colorScheme.error)
            Button(onClick = viewModel::loadNext) { Text("Skúsiť znova") }
            OutlinedButton(onClick = onBack) { Text("Späť") }
        }
        state.loading || state.question == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        else -> QuestionContent(state, viewModel.config.mode, viewModel::answer)
    }
}

@Composable
private fun QuestionContent(state: GameState, mode: GameMode, onAnswer: (String) -> Unit) {
    val question = state.question!!
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row {
            val total = if (mode == GameMode.CLASSIC) " / ${QuizSession.CLASSIC_COUNT}" else ""
            Text("Otázka ${state.number}$total", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text("✔ ${state.correct}   ⏱ ${formatDuration(state.elapsedMillis)}")
        }
        LinearProgressIndicator(
            progress = { state.remainingMillis.toFloat() / QuizSession.TIME_LIMIT_MILLIS },
            modifier = Modifier.fillMaxWidth()
        )
        Text("${(state.remainingMillis + 999) / 1000} s", style = MaterialTheme.typography.bodySmall)
        Text(question.text, style = MaterialTheme.typography.titleLarge)

        question.options.forEach { option ->
            // Po odpovedi: správna možnosť zelená, zvolená nesprávna červená
            val color = when {
                !state.answered -> MaterialTheme.colorScheme.outline
                option == question.correctAnswer -> CorrectColor
                option == state.selected -> WrongColor
                else -> MaterialTheme.colorScheme.outlineVariant
            }
            OutlinedButton(
                onClick = { onAnswer(option) },
                enabled = !state.answered,
                border = BorderStroke(2.dp, color),
                modifier = Modifier.fillMaxWidth()
            ) { Text(option, color = MaterialTheme.colorScheme.onSurface) }
        }
        if (state.answered && state.selected == null) Text("Čas vypršal!", color = WrongColor)
    }
}
