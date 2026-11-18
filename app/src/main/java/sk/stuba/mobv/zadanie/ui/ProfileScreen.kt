package sk.stuba.mobv.zadanie.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import sk.stuba.mobv.zadanie.data.ProfileRepository
import sk.stuba.mobv.zadanie.domain.Profile

class ProfileViewModel(private val repository: ProfileRepository) : ViewModel() {

    private val _state = MutableStateFlow(Profile("", "preset:0"))
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch { repository.profile.first()?.let { _state.value = it } }
    }

    fun setName(name: String) = _state.update { it.copy(name = name.take(20)) }

    fun setAvatar(avatar: String) = _state.update { it.copy(avatar = avatar) }

    fun pickPhoto(uri: Uri?) {
        if (uri != null) viewModelScope.launch { setAvatar(repository.importPhoto(uri)) }
    }

    fun save(onSaved: () -> Unit) {
        viewModelScope.launch {
            repository.save(_state.value.copy(name = _state.value.name.trim()))
            onSaved()
        }
    }
}

/** Onboarding (prvé spustenie) aj úprava profilu – rovnaký formulár. */
@Composable
fun ProfileScreen(title: String, buttonText: String, onSaved: () -> Unit, viewModel: ProfileViewModel = koinViewModel()) {
    val profile by viewModel.state.collectAsStateWithLifecycle()
    val photoPicker = rememberLauncherForActivityResult(PickVisualMedia(), viewModel::pickPhoto)

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Avatar(profile.avatar, size = 96.dp)
        OutlinedTextField(
            value = profile.name,
            onValueChange = viewModel::setName,
            label = { Text("Meno") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PresetAvatars.indices.forEach { i ->
                Avatar("preset:$i", Modifier.clickable { viewModel.setAvatar("preset:$i") })
            }
        }
        OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }) {
            Text("Vybrať fotku z galérie")
        }
        Button(
            onClick = { viewModel.save(onSaved) },
            enabled = profile.name.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text(buttonText) }
    }
}
