package sk.stuba.mobv.zadanie

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.room.Room
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import sk.stuba.mobv.zadanie.data.ProfileRepository
import sk.stuba.mobv.zadanie.data.QuizRepository
import sk.stuba.mobv.zadanie.data.local.QuizDatabase
import sk.stuba.mobv.zadanie.data.local.QuizLocalDataSource
import sk.stuba.mobv.zadanie.data.remote.TriviaApi
import sk.stuba.mobv.zadanie.data.remote.TriviaRemoteDataSource
import sk.stuba.mobv.zadanie.ui.ChallengesViewModel
import sk.stuba.mobv.zadanie.ui.GameViewModel
import sk.stuba.mobv.zadanie.ui.HistoryViewModel
import sk.stuba.mobv.zadanie.ui.LobbyViewModel
import sk.stuba.mobv.zadanie.ui.ProfileViewModel
import sk.stuba.mobv.zadanie.ui.ResultViewModel
import java.util.concurrent.TimeUnit

/** Dependency Injection (Koin) – jedno miesto, kde sa skladajú všetky vrstvy. */
val appModule = module {
    single {
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
        Retrofit.Builder()
            .baseUrl(TriviaApi.BASE_URL)
            .client(client)
            .addConverterFactory(Json { ignoreUnknownKeys = true; coerceInputValues = true }.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TriviaApi::class.java)
    }
    single { Room.databaseBuilder(androidContext(), QuizDatabase::class.java, "quiz.db").build().quizDao() }
    single { QuizLocalDataSource(get()) }
    single { TriviaRemoteDataSource(get()) }
    single { QuizRepository(get(), get()) }
    single { ProfileRepository(androidContext()) }

    viewModelOf(::ProfileViewModel)
    viewModelOf(::LobbyViewModel)
    viewModelOf(::GameViewModel)
    viewModelOf(::ResultViewModel)
    viewModelOf(::HistoryViewModel)
    viewModelOf(::ChallengesViewModel)
}

class QuizApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@QuizApplication)
            modules(appModule)
        }
        createNotificationChannel(this)
        ReminderWorker.schedule(this)

        // Zaznamenanie otvorenia aplikácie (pre pripomienku po dlhšej nečinnosti)
        val profileRepository: ProfileRepository = get()
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                owner.lifecycleScope.launch { profileRepository.recordAppOpen() }
            }
        })
    }
}
