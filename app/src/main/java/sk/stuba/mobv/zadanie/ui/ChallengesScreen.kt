package sk.stuba.mobv.zadanie.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import org.koin.androidx.compose.koinViewModel
import sk.stuba.mobv.zadanie.data.QuizRepository
import sk.stuba.mobv.zadanie.domain.STREAK_DAYS
import sk.stuba.mobv.zadanie.domain.STREAK_MIN_PERCENT
import sk.stuba.mobv.zadanie.domain.Streak

class ChallengesViewModel(repository: QuizRepository) : ViewModel() {
    val streak = repository.streak.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Streak(0, false))
    val marathonBest = repository.marathonBest.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}

@Composable
fun ChallengesScreen(viewModel: ChallengesViewModel = koinViewModel()) {
    val streak by viewModel.streak.collectAsStateWithLifecycle()
    val best by viewModel.marathonBest.collectAsStateWithLifecycle()

    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Výzvy", style = MaterialTheme.typography.headlineMedium)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🔥 7 in a row: ${streak.progress} / $STREAK_DAYS", style = MaterialTheme.typography.titleLarge)
                LinearProgressIndicator(
                    progress = { streak.progress / STREAK_DAYS.toFloat() },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Každý deň aspoň jedna hra s úspešnosťou $STREAK_MIN_PERCENT %. Vynechaný deň sériu vynuluje.")
                Text(
                    when {
                        streak.progress == STREAK_DAYS -> "Výzva splnená! 🎉"
                        streak.doneToday -> "Dnes splnené ✔"
                        else -> "Dnes ešte nesplnené."
                    }
                )
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("🏆 Marathon Personal Best", style = MaterialTheme.typography.titleLarge)
                Text("Najviac správnych odpovedí v rade: $best")
            }
        }
    }
}
