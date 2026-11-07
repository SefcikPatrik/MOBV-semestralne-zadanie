package sk.stuba.mobv.zadanie.ui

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import sk.stuba.mobv.zadanie.data.QuizRepository
import sk.stuba.mobv.zadanie.domain.Category
import sk.stuba.mobv.zadanie.domain.Difficulty
import sk.stuba.mobv.zadanie.domain.Question
import sk.stuba.mobv.zadanie.domain.QuestionType
import sk.stuba.mobv.zadanie.domain.QuizConfig
import sk.stuba.mobv.zadanie.domain.QuizSession

data class GameState(
    val loading: Boolean = true,
    val error: String? = null,
    val question: Question? = null,
    val number: Int = 0,
    val correct: Int = 0,
    /** Po odpovedi sa zobrazí vyhodnotenie. */
    val answered: Boolean = false,
    val selected: String? = null,
    val finished: Boolean = false
)

class GameViewModel(savedStateHandle: SavedStateHandle, private val repository: QuizRepository) : ViewModel() {

    val config = savedStateHandle.toRoute<GameRoute>().let {
        QuizConfig(Category(it.categoryId, it.categoryName), Difficulty.valueOf(it.difficulty), QuestionType.valueOf(it.type))
    }
    private val session = QuizSession()
    private var questionStartedAt = 0L

    private val _state = MutableStateFlow(GameState())
    val state = _state.asStateFlow()

    init {
        start()
    }

    /** Stiahne 10 otázok z API a spustí hru. */
    fun start() {
        _state.update { it.copy(error = null) }
        viewModelScope.launch {
            repository.fetchQuestions(config, QuizSession.CLASSIC_COUNT)
                .onSuccess { session.add(it); showNext() }
                .onFailure { e -> _state.update { it.copy(error = e.message) } }
        }
    }

    private fun showNext() {
        val question = session.next() ?: return finish()
        questionStartedAt = System.currentTimeMillis()
        _state.update {
            it.copy(loading = false, question = question, number = session.answers.size + 1, answered = false, selected = null)
        }
    }

    fun answer(option: String) {
        if (_state.value.answered) return
        session.answer(option, System.currentTimeMillis() - questionStartedAt)
        _state.update { it.copy(answered = true, selected = option, correct = session.correctCount) }

        viewModelScope.launch {
            // Krátko ukážeme správnu odpoveď
            delay(1_000)
            if (session.isFinished) finish() else showNext()
        }
    }

    private fun finish() {
        session.finish()
        _state.update { it.copy(finished = true) }
    }
}

@Composable
fun GameScreen(onBack: () -> Unit, viewModel: GameViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    when {
        state.error != null -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
        ) {
            Text(state.error!!, color = MaterialTheme.colorScheme.error)
            Button(onClick = viewModel::start) { Text("Skúsiť znova") }
            OutlinedButton(onClick = onBack) { Text("Späť") }
        }
        state.finished -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
        ) {
            Text("${state.correct} / ${QuizSession.CLASSIC_COUNT}", style = MaterialTheme.typography.displayMedium)
            Text("${viewModel.config.category.name} · ${viewModel.config.difficulty.label}")
            Button(onClick = onBack) { Text("Späť do lobby") }
        }
        state.loading || state.question == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        else -> QuestionContent(state, viewModel::answer)
    }
}

@Composable
private fun QuestionContent(state: GameState, onAnswer: (String) -> Unit) {
    val question = state.question!!
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row {
            Text("Otázka ${state.number} / ${QuizSession.CLASSIC_COUNT}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text("✔ ${state.correct}")
        }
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
    }
}
