package sk.stuba.mobv.zadanie.ui

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

// Typovo bezpečné trasy navigácie
@Serializable object LobbyRoute
@Serializable object HistoryRoute
@Serializable data class GameRoute(val categoryId: Int, val categoryName: String, val difficulty: String, val type: String, val mode: String)
@Serializable data class ResultRoute(val id: Long)

val CorrectColor = Color(0xFF2E7D32)
val WrongColor = Color(0xFFC62828)
