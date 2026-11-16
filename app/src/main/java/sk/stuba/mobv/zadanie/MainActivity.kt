package sk.stuba.mobv.zadanie

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import sk.stuba.mobv.zadanie.ui.GameRoute
import sk.stuba.mobv.zadanie.ui.GameScreen
import sk.stuba.mobv.zadanie.ui.HistoryRoute
import sk.stuba.mobv.zadanie.ui.HistoryScreen
import sk.stuba.mobv.zadanie.ui.LobbyRoute
import sk.stuba.mobv.zadanie.ui.LobbyScreen
import sk.stuba.mobv.zadanie.ui.ResultRoute
import sk.stuba.mobv.zadanie.ui.ResultScreen
import sk.stuba.mobv.zadanie.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                QuizApp()
            }
        }
    }
}

private val tabs = listOf(
    Triple(LobbyRoute, "Kvíz", Icons.Default.Home),
    Triple(HistoryRoute, "História", Icons.Default.DateRange)
)

@Composable
private fun QuizApp() {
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
        NavHost(navController, LobbyRoute, Modifier.padding(padding)) {
            composable<LobbyRoute> {
                LobbyScreen(onStart = { c ->
                    navController.navigate(GameRoute(c.category.id, c.category.name, c.difficulty.name, c.type.name, c.mode.name))
                })
            }
            composable<GameRoute> {
                GameScreen(
                    onFinished = { id ->
                        navController.navigate(ResultRoute(id)) { popUpTo<GameRoute> { inclusive = true } }
                    },
                    onBack = navController::popBackStack
                )
            }
            composable<ResultRoute> { ResultScreen() }
            composable<HistoryRoute> { HistoryScreen(onOpen = { navController.navigate(ResultRoute(it)) }) }
        }
    }
}
