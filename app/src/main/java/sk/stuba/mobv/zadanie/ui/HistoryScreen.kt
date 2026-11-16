package sk.stuba.mobv.zadanie.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import org.koin.androidx.compose.koinViewModel
import sk.stuba.mobv.zadanie.data.QuizRepository
import sk.stuba.mobv.zadanie.domain.HistorySort
import sk.stuba.mobv.zadanie.domain.formatDuration
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(repository: QuizRepository) : ViewModel() {
    val sort = MutableStateFlow(HistorySort.NEWEST)
    val categoryId = MutableStateFlow<Int?>(null)

    // Pri zmene filtra sa prepne na nový Room dopyt
    val results = combine(sort, categoryId, ::Pair)
        .flatMapLatest { (s, c) -> repository.history(c, s) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val categories = repository.playedCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(onOpen: (Long) -> Unit, viewModel: HistoryViewModel = koinViewModel()) {
    val results by viewModel.results.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val categoryId by viewModel.categoryId.collectAsStateWithLifecycle()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("História", style = MaterialTheme.typography.headlineMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistorySort.entries.forEach {
                    FilterChip(sort == it, { viewModel.sort.value = it }, { Text(it.label) })
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(categoryId == null, { viewModel.categoryId.value = null }, { Text("Všetky kategórie") })
                categories.forEach {
                    FilterChip(categoryId == it.id, { viewModel.categoryId.value = it.id }, { Text(it.name) })
                }
            }
            if (results.isEmpty()) Text("Zatiaľ žiadne odohrané hry.")
        }
        items(results, key = { it.id }) { result ->
            Card(onClick = { onOpen(result.id) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(result.categoryName, style = MaterialTheme.typography.titleMedium)
                        Text("${result.mode.label} · ${result.difficulty.label}")
                        Text("${DateFormat.getDateTimeInstance().format(Date(result.playedAt))} · ${formatDuration(result.durationMillis)}")
                    }
                    Text("${result.correct}/${result.total}", style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}
