package sk.stuba.mobv.zadanie.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import org.koin.androidx.compose.koinViewModel
import sk.stuba.mobv.zadanie.data.ProfileRepository
import sk.stuba.mobv.zadanie.data.QuizRepository
import sk.stuba.mobv.zadanie.data.local.AnswerEntity
import sk.stuba.mobv.zadanie.domain.formatDuration
import sk.stuba.mobv.zadanie.domain.shareText

class ResultViewModel(savedStateHandle: SavedStateHandle, repository: QuizRepository, profileRepository: ProfileRepository) : ViewModel() {
    val route = savedStateHandle.toRoute<ResultRoute>()
    val detail = repository.detail(route.id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val profile = profileRepository.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** Vyhodnotenie hry aj detail z histórie – súhrn, zdieľanie a rozbor všetkých odpovedí. */
@Composable
fun ResultScreen(onBack: () -> Unit, viewModel: ResultViewModel = koinViewModel()) {
    val detail by viewModel.detail.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val (result, answers) = detail ?: return

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onBack) { Text("← Späť", style = MaterialTheme.typography.titleLarge) }
                Text("${result.correct} / ${result.total}", style = MaterialTheme.typography.displayMedium)
                if (viewModel.route.newRecord) Text("🏆 Nový osobný rekord v maratóne!", color = CorrectColor)
                Text("${result.mode.label} · ${result.categoryName} · ${result.difficulty.label}")
                Text("Správne: ${result.correct}   Nesprávne: ${result.wrong}   Úspešnosť: ${result.percent} %")
                Text("Celkový čas: ${formatDuration(result.durationMillis)}")
                Button(
                    onClick = { context.share(shareText(result, profile?.name.orEmpty())) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                ) { Text("Zdieľať výsledok") }
            }
        }
        items(answers, key = { it.id }) { AnswerCard(it) }
    }
}

@Composable
private fun AnswerCard(answer: AnswerEntity) {
    val correct = answer.selected == answer.correctAnswer
    OutlinedCard(border = BorderStroke(1.dp, if (correct) CorrectColor else WrongColor)) {
        Column(Modifier.padding(12.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "${answer.position}. ${answer.question}",
                style = MaterialTheme.typography.titleSmall
            )
            answer.options.forEach { option ->
                val color = when (option) {
                    answer.correctAnswer -> CorrectColor
                    answer.selected -> WrongColor
                    else -> MaterialTheme.colorScheme.onSurface
                }
                val mark = if (option == answer.selected) " ← tvoja odpoveď" else ""
                Text("• $option$mark", color = color)
            }
            Text(
                if (answer.selected == null) "Čas vypršal" else "Čas: %.1f s".format(answer.timeMillis / 1000.0),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
