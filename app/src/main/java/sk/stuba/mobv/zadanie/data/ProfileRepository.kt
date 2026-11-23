package sk.stuba.mobv.zadanie.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import sk.stuba.mobv.zadanie.domain.Profile
import java.io.File
import java.time.LocalDate

private val Context.dataStore by preferencesDataStore(name = "settings")

/** Profil a stav pripomienok v DataStore Preferences. */
class ProfileRepository(private val context: Context) {

    private object Keys {
        val NAME = stringPreferencesKey("name")
        val AVATAR = stringPreferencesKey("avatar")
        val LAST_OPEN = longPreferencesKey("last_open")
        val LAST_REMINDER = stringPreferencesKey("last_reminder_day")
    }

    /** null = prvé spustenie (profil ešte neexistuje) */
    val profile: Flow<Profile?> = context.dataStore.data.map { prefs ->
        prefs[Keys.NAME]?.let { Profile(it, prefs[Keys.AVATAR] ?: "preset:0") }
    }

    suspend fun save(profile: Profile) {
        context.dataStore.edit {
            it[Keys.NAME] = profile.name
            it[Keys.AVATAR] = profile.avatar
        }
    }

    /** Fotku z Photo Pickera skopírujeme k sebe – URI z pickera platí len dočasne. */
    suspend fun importPhoto(uri: Uri): String = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, "avatar_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)!!.use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        file.absolutePath
    }

    suspend fun recordAppOpen() {
        context.dataStore.edit { it[Keys.LAST_OPEN] = System.currentTimeMillis() }
    }

    suspend fun lastAppOpen(): Long? = context.dataStore.data.first()[Keys.LAST_OPEN]

    suspend fun lastReminderDay(): LocalDate? =
        context.dataStore.data.first()[Keys.LAST_REMINDER]?.let(LocalDate::parse)

    suspend fun setLastReminderDay(day: LocalDate) {
        context.dataStore.edit { it[Keys.LAST_REMINDER] = day.toString() }
    }
}
