package sk.stuba.mobv.zadanie.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import sk.stuba.mobv.zadanie.data.ProfileRepository
import sk.stuba.mobv.zadanie.data.QuizRepository
import sk.stuba.mobv.zadanie.domain.Category
import sk.stuba.mobv.zadanie.domain.Difficulty
import sk.stuba.mobv.zadanie.domain.GameMode
import sk.stuba.mobv.zadanie.domain.QuestionType
import sk.stuba.mobv.zadanie.domain.QuizConfig

class LobbyViewModel(private val repository: QuizRepository, profileRepository: ProfileRepository) : ViewModel() {

    val config = MutableStateFlow(QuizConfig())
    val error = MutableStateFlow<String?>(null)

    val categories = repository.categories.map { listOf(Category.ANY) + it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), listOf(Category.ANY))
    val profile = profileRepository.profile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            error.value = repository.refreshCategories().exceptionOrNull()?.message
        }
    }

    fun update(transform: (QuizConfig) -> QuizConfig) = config.update(transform)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LobbyScreen(onStart: (QuizConfig) -> Unit, viewModel: LobbyViewModel = koinViewModel()) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            profile?.let { Avatar(it.avatar) }
            Spacer(Modifier.width(12.dp))
            Text("Ahoj, ${profile?.name.orEmpty()}!", style = MaterialTheme.typography.headlineSmall)
        }

        Text("Kategória", style = MaterialTheme.typography.titleMedium)
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = config.category.name,
                onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                categories.forEach { category ->
                    DropdownMenuItem(text = { Text(category.name) }, onClick = {
                        viewModel.update { it.copy(category = category) }
                        expanded = false
                    })
                }
            }
        }
        error?.let {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                TextButton(onClick = viewModel::refresh) { Text("Znova") }
            }
        }

        Text("Náročnosť", style = MaterialTheme.typography.titleMedium)
        ChipRow(Difficulty.entries, config.difficulty, { it.label }) { d -> viewModel.update { it.copy(difficulty = d) } }

        Text("Typ otázok", style = MaterialTheme.typography.titleMedium)
        ChipRow(QuestionType.entries, config.type, { it.label }) { t -> viewModel.update { it.copy(type = t) } }

        Text("Herný mód", style = MaterialTheme.typography.titleMedium)
        ChipRow(GameMode.entries, config.mode, { it.label }) { m -> viewModel.update { it.copy(mode = m) } }
        Text(
            if (config.mode == GameMode.CLASSIC) "10 otázok, na konci štatistika." else "Hráš, kým neodpovieš nesprávne.",
            style = MaterialTheme.typography.bodySmall
        )
        Text("Na každú otázku máš 15 sekúnd.", style = MaterialTheme.typography.bodySmall)

        Button(onClick = { onStart(config) }, modifier = Modifier.fillMaxWidth()) { Text("Spustiť kvíz") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipRow(items: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    // FlowRow zalomí čipy na úzkom displeji namiesto orezania
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            FilterChip(selected = item == selected, onClick = { onSelect(item) }, label = { Text(label(item)) })
        }
    }
}
