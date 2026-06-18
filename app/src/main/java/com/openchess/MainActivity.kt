package com.openchess

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.openchess.app.data.Prefs
import com.openchess.app.data.UiSettings
import com.openchess.app.ui.*
import com.openchess.app.util.OpenChessTheme
import com.openchess.app.util.Sfx
import com.openchess.vm.MainViewModel
import com.openchess.vm.UiEvent
import kotlinx.coroutines.launch

sealed class Screen(val route: String, val label: String, val icon: ImageVector) {
    object Play : Screen("play", "Play", Icons.Outlined.SportsEsports)
    object Analyze : Screen("analyze", "Analyze", Icons.Outlined.BarChart)
    object Saved : Screen("saved", "Saved", Icons.Outlined.Bookmark)
    object Openings : Screen("openings", "Openings", Icons.AutoMirrored.Filled.ListAlt)
    object Puzzles : Screen("puzzles", "Puzzles", Icons.Outlined.Extension)
    object Import : Screen("import", "Import", Icons.Outlined.Download)
    object Settings : Screen("settings", "Settings", Icons.Outlined.Settings)
}

private val navItems = listOf(
    Screen.Play,
    Screen.Analyze,
    Screen.Saved,
    Screen.Openings,
    Screen.Puzzles,
    Screen.Import,
    Screen.Settings
)

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Sfx.load(this)
        setContent {
            var settings by remember { mutableStateOf<UiSettings?>(null) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(Unit) {
                settings = Prefs.load(this@MainActivity)
                Sfx.enabled = settings?.sounds == true
            }

            settings?.let { loadedSettings ->
                OpenChessTheme(darkTheme = loadedSettings.themeDark) {
                    App(
                        vm = vm,
                        settings = loadedSettings,
                        onUpdate = { newSettings ->
                            settings = newSettings
                            Sfx.enabled = newSettings.sounds
                            scope.launch {
                                Prefs.save(this@MainActivity, newSettings)
                            }
                        }
                    )
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(
    vm: MainViewModel,
    settings: UiSettings,
    onUpdate: (UiSettings) -> Unit
) {
    var currentScreen by remember { mutableStateOf<Screen>(Screen.Play) }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        vm.uiEvents.collect { event ->
            when (event) {
                is UiEvent.Info -> Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                is UiEvent.Error -> Toast.makeText(context, "Error: ${event.message}", Toast.LENGTH_LONG).show()
                else -> {}
            }
        }
    }

    Scaffold(
        topBar = {
            // Only show the default TopAppBar for screens OTHER THAN PlayScreen
            if (currentScreen != Screen.Play) {
                TopAppBar(
                    title = { Text(currentScreen.label) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        },
        bottomBar = {
            NavigationBar {
                navItems.forEach { screen ->
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = screen.label) },
                        label = { Text(screen.label) },
                        selected = currentScreen == screen,
                        onClick = { currentScreen = screen }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(Modifier.padding(innerPadding)) {
            when (currentScreen) {
                Screen.Play -> PlayScreen(vm, settings)
                Screen.Analyze -> AnalyzeScreen(vm, settings, onUpdate)
                Screen.Saved -> SavedGamesScreen(vm, onGameSelected = { currentScreen = Screen.Analyze })
                Screen.Openings -> OpeningsScreen(vm, settings)
                Screen.Puzzles -> PuzzlesScreen(vm, settings)
                Screen.Import -> ImportScreenUI(
                    vm = vm,
                    onImportComplete = { currentScreen = Screen.Analyze }
                )
                Screen.Settings -> SettingsScreen(settings, onUpdate)
            }
        }
    }
}

