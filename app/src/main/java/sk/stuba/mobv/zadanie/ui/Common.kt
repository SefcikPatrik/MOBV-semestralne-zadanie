package sk.stuba.mobv.zadanie.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.serialization.Serializable
import java.io.File

// Typovo bezpečné trasy navigácie
@Serializable object OnboardingRoute
@Serializable object LobbyRoute
@Serializable object HistoryRoute
@Serializable object ChallengesRoute
@Serializable object ProfileRoute
@Serializable data class GameRoute(val categoryId: Int, val categoryName: String, val difficulty: String, val type: String, val mode: String)
@Serializable data class ResultRoute(val id: Long, val newRecord: Boolean = false)

val CorrectColor = Color(0xFF2E7D32)
val WrongColor = Color(0xFFC62828)

val PresetAvatars = listOf("🦊", "🐼", "🐸", "🦉", "🐙", "🐧")

/** Avatar je buď predpripravený ("preset:N"), alebo fotka z galérie (cesta k súboru). */
@Composable
fun Avatar(avatar: String, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    val shape = modifier.size(size).clip(CircleShape).background(Color(0xFFE0E0F0))
    if (avatar.startsWith("preset:")) {
        Box(shape, contentAlignment = Alignment.Center) {
            Text(PresetAvatars[avatar.removePrefix("preset:").toInt()], fontSize = (size.value / 2).sp)
        }
    } else {
        AsyncImage(model = File(avatar), contentDescription = null, contentScale = ContentScale.Crop, modifier = shape)
    }
}

fun Context.share(text: String) {
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(intent, "Zdieľať výsledok"))
}
