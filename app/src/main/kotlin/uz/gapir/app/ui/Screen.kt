package uz.gapir.app.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import uz.gapir.app.AppContainer
import uz.gapir.app.R
import uz.gapir.app.ui.home.Home
import uz.gapir.app.ui.languages.Languages
import uz.gapir.app.ui.note.NoteDetails
import uz.gapir.app.ui.settings.SettingsContent

/** A screen of the app: add one here and it gets a route (and a button in the home navigation bar if it has an icon). */
class Screen(
    val route: String,
    @StringRes val title: Int,
    val icon: ImageVector? = null,
    val content: @Composable (Navigator, NavBackStackEntry) -> Unit,
)

val HomeScreen = Screen("home", R.string.recordings) { navigator, _ -> Home(navigator) }
val LanguagesScreen = Screen("languages", R.string.languages) { navigator, _ -> Languages(navigator) }
val SettingsScreen = Screen("settings", R.string.settings, AppIcons.Settings) { navigator, _ -> SettingsContent(navigator) }
val NoteScreen = Screen("note/{id}", R.string.note) { navigator, entry ->
    NoteDetails(navigator, entry.arguments?.getString("id").orEmpty())
}

val screens: List<Screen> = listOf(HomeScreen, LanguagesScreen, SettingsScreen, NoteScreen)

class Navigator(private val nav: NavController) {
    fun open(screen: Screen) = nav.navigate(screen.route) { launchSingleTop = true }

    fun openNote(id: String) {
        if (nav.currentBackStackEntry?.arguments?.getString("id") == id) return
        nav.navigate(NoteScreen.route.replace("{id}", id)) { launchSingleTop = true }
    }

    fun back() {
        nav.popBackStack()
    }
}

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("no AppContainer") }
