package local.gymnast

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        setContent { val store = app.store; val dark = isSystemInDarkTheme()
            SideEffect { WindowCompat.getInsetsController(window, window.decorView).run { isAppearanceLightNavigationBars = !dark; isAppearanceLightStatusBars = !dark } }
            Theme(store.state.wallpaper) { Surface(Modifier.fillMaxSize()) { Root(store) } } }
    }
    override fun onResume() { super.onResume(); visible = true; today = LocalDate.now() }
    override fun onPause() { visible = false; super.onPause() }
    companion object { @Volatile var visible = false }
}

private val TABS = listOf("today" to "Today", "week" to "Week", "skills" to "Skills", "library" to "Library", "progress" to "Progress")
private fun tabIcon(k: String) = when (k) { "today" -> Icons.today; "week" -> Icons.week; "skills" -> Icons.skills; "library" -> Icons.library; else -> Icons.progress }

@Composable private fun Root(store: Store) {
    var stack by rememberSaveable { mutableStateOf(arrayListOf("today")) }
    val keep = rememberSaveableStateHolder()
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val go = { to: String -> if (stack.last() != to) stack = ArrayList(stack + to) }
    val back = { if (stack.size > 1) { keep.removeState(stack.last()); stack = ArrayList(stack.dropLast(1)) } }
    val train = { ask.launch(Manifest.permission.POST_NOTIFICATIONS); stack = ArrayList(stack.filter { it != "workout" } + "workout") }
    // The workout can end while its screen is open somewhere below
    LaunchedEffect(store.state.active == null) { if (store.state.active == null) stack = ArrayList(stack.filter { it != "workout" && it != "day:${Rules.PRACTICE}" }) }
    BackHandler(stack.size > 1 || stack.last() != "today") { if (stack.size > 1) back() else stack = arrayListOf("today") }

    if (!store.state.ready) { Setup(store); return }
    AnimatedContent(stack.toList(), contentKey = { it.last() }, transitionSpec = {
        val dir = if (targetState.size > initialState.size) 1 else if (targetState.size < initialState.size) -1 else 0
        (fadeIn(tween(200)) + slideInHorizontally(tween(200)) { it / 12 * dir }) togetherWith fadeOut(tween(100))
    }, label = "screen") { now ->
        val at = now.last()
        keep.SaveableStateProvider(at) {
            val arg = at.substringAfter(":", "")
            val s = store.state; val kind = at.substringBefore(":")
            Tint(when (kind) {
                "today", "workout" -> s.active?.let { a -> a.day.takeIf { it != Rules.PRACTICE } ?: store.plan.dayOf(a.item.move) } ?: store.rules.nextDay(s, today)
                "day" -> arg
                "path", "form" -> store.plan.dayOf(arg)
                "video" -> store.plan.dayOf(arg.substringBeforeLast(":"))
                else -> null
            }) { when (kind) {
                "day" -> DayScreen(store, arg, go, train, back)
                "workout" -> WorkoutScreen(store, go, back)
                "path" -> PathScreen(store, arg, go, train, back)
                "form" -> FormScreen(store, arg, go, back)
                "video" -> VideoScreen(store, arg.substringBeforeLast(":"), arg.substringAfterLast(":").toInt(), back)
                "body" -> BodyScreen(store, go, back)
                "settings" -> SettingsScreen(store, back)
                else -> Tabs(at, { stack = arrayListOf(it) }) {
                    when (at) { "today" -> TodayScreen(store, go, train); "week" -> WeekScreen(store, go); "skills" -> SkillsScreen(store, go); "library" -> LibraryScreen(store, go); else -> ProgressScreen(store, go) }
                }
            } }
        }
    }
    store.problem?.let { p -> AlertDialog({ store.problem = null }, { TextButton({ store.problem = null }) { Text("OK") } }, title = { Text("Your data") }, text = { Text(p) }) }
}

@Composable private fun Tabs(at: String, to: (String) -> Unit, content: @Composable () -> Unit) {
    if (wide) Row {
        NavigationRail { Spacer(Modifier.weight(1f)); TABS.forEach { (k, n) -> NavigationRailItem(at == k, { to(k) }, { Icon(tabIcon(k), null) }, label = { TabName(n) }) }; Spacer(Modifier.weight(1f)) }
        Box(Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End))) { content() }
    } else Scaffold(bottomBar = { NavigationBar { TABS.forEach { (k, n) -> NavigationBarItem(at == k, { to(k) }, { Icon(tabIcon(k), null) }, label = { TabName(n) }) } } }) { p -> Box(Modifier.padding(p)) { content() } }
}

/** Five names side by side fit up to 1.2 times the normal text size. */
@Composable private fun TabName(n: String) { val d = LocalDensity.current; CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(1.2f))) { Text(n, maxLines = 1, softWrap = false) } }

fun openLink(c: android.content.Context, url: String) { runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
