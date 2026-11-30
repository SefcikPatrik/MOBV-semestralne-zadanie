package sk.stuba.mobv.zadanie

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.first
import org.koin.android.ext.android.inject
import sk.stuba.mobv.zadanie.data.ProfileRepository
import sk.stuba.mobv.zadanie.ui.ChallengesRoute
import sk.stuba.mobv.zadanie.ui.ChallengesScreen
import sk.stuba.mobv.zadanie.ui.GameRoute
import sk.stuba.mobv.zadanie.ui.GameScreen
import sk.stuba.mobv.zadanie.ui.HistoryRoute
import sk.stuba.mobv.zadanie.ui.HistoryScreen
import sk.stuba.mobv.zadanie.ui.LobbyRoute
import sk.stuba.mobv.zadanie.ui.LobbyScreen
import sk.stuba.mobv.zadanie.ui.OnboardingRoute
import sk.stuba.mobv.zadanie.ui.ProfileRoute
import sk.stuba.mobv.zadanie.ui.ProfileScreen
import sk.stuba.mobv.zadanie.ui.ResultRoute
import sk.stuba.mobv.zadanie.ui.ResultScreen
import sk.stuba.mobv.zadanie.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    private val profileRepository: ProfileRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        setContent {
            MyApplicationTheme {
                // Pri prvom spustení (bez profilu) začíname onboardingom
                var start by remember { mutableStateOf<Any?>(null) }
                LaunchedEffect(Unit) {
                    start = if (profileRepository.profile.first() == null) OnboardingRoute else LobbyRoute
                }
                start?.let { QuizApp(it) }
            }
        }
    }
}

private val tabs = listOf(
    Triple(LobbyRoute, "Kvíz", Icons.Default.Home),
    Triple(HistoryRoute, "História", Icons.Default.DateRange),
    Triple(ChallengesRoute, "Výzvy", Icons.Default.Star),
    Triple(ProfileRoute, "Profil", Icons.Default.Person)
)

@Composable
private fun QuizApp(startDestination: Any) {
    val navController = rememberNavController()
    val destination = navController.currentBackStackEntryAsState().value?.destination

    Scaffold(
        bottomBar = {
            val current = tabs.firstOrNull { destination?.hasRoute(it.first::class) == true }
            if (current != null) NavigationBar {
                tabs.forEach { (route, label, icon) ->
                    NavigationBarItem(
                        selected = current.first == route,
                        onClick = { navController.navigate(route) { popUpTo(LobbyRoute); launchSingleTop = true } },
                        icon = { Icon(icon, null) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(navController, startDestination, Modifier.padding(padding)) {
            composable<OnboardingRoute> {
                ProfileScreen("Vitaj v Trivia Quiz!", "Začať", onSaved = {
                    navController.navigate(LobbyRoute) { popUpTo(OnboardingRoute) { inclusive = true } }
                })
            }
            composable<LobbyRoute> {
                LobbyScreen(onStart = { c ->
                    navController.navigate(GameRoute(c.category.id, c.category.name, c.difficulty.name, c.type.name, c.mode.name))
                })
            }
            composable<GameRoute> {
                GameScreen(
                    onFinished = { id, record ->
                        navController.navigate(ResultRoute(id, record)) { popUpTo<GameRoute> { inclusive = true } }
                    },
                    onBack = navController::popBackStack
                )
            }
            composable<ResultRoute> { ResultScreen(onBack = navController::popBackStack) }
            composable<HistoryRoute> { HistoryScreen(onOpen = { navController.navigate(ResultRoute(it)) }) }
            composable<ChallengesRoute> { ChallengesScreen() }
            composable<ProfileRoute> { ProfileScreen("Profil", "Uložiť", onSaved = {}) }
        }
    }
}
