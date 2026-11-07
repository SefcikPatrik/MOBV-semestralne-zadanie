package sk.stuba.mobv.zadanie

import android.app.Application
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import sk.stuba.mobv.zadanie.data.QuizRepository
import sk.stuba.mobv.zadanie.data.remote.TriviaApi
import sk.stuba.mobv.zadanie.data.remote.TriviaRemoteDataSource
import sk.stuba.mobv.zadanie.ui.GameViewModel
import sk.stuba.mobv.zadanie.ui.LobbyViewModel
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
    single { TriviaRemoteDataSource(get()) }
    single { QuizRepository(get()) }

    viewModelOf(::LobbyViewModel)
    viewModelOf(::GameViewModel)
}

class QuizApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@QuizApplication)
            modules(appModule)
        }
    }
}
