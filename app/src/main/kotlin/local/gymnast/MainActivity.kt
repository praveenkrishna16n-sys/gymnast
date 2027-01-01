package local.gymnast

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        setContent { val store = app.store; val dark = isSystemInDarkTheme(); val whiteIcons = heroIcons ?: dark
            SideEffect { WindowCompat.getInsetsController(window, window.decorView).run { isAppearanceLightNavigationBars = !dark; isAppearanceLightStatusBars = !whiteIcons } }
            Theme(store.state.wallpaper) { Surface(Modifier.fillMaxSize()) { Root(store) } } }
    }
    override fun onResume() { super.onResume(); visible = true; today = LocalDate.now() }
    override fun onPause() { visible = false; super.onPause() }
    companion object { @Volatile var visible = false }
}

/** Set while a hero lies under the status bar: true asks for white icons there. */
var heroIcons by mutableStateOf<Boolean?>(null)

private val TABS = listOf("today" to "Today", "week" to "Week", "skills" to "Skills", "library" to "Library", "progress" to "Progress")
private fun tabIcon(k: String) = when (k) { "today" -> Icons.today; "week" -> Icons.week; "skills" -> Icons.skills; "library" -> Icons.library; else -> Icons.progress }

@Composable private fun Root(store: Store) {
    var stack by rememberSaveable { mutableStateOf(arrayListOf("today")) }
    val keep = rememberSaveableStateHolder()
    val go = { to: String -> if (stack.last() != to) stack = ArrayList(stack + to) }
    val back = { if (stack.size > 1) { keep.removeState(stack.last()); stack = ArrayList(stack.dropLast(1)) } }
    val train = { stack = ArrayList(stack.filter { it != "workout" } + "workout") }
    // The workout can end while its screen is open somewhere below
    LaunchedEffect(store.state.active == null) { if (store.state.active == null) stack = ArrayList(stack.filter { it != "workout" && it != "day:${Rules.PRACTICE}" }) }
    BackHandler(stack.size > 1 || stack.last() != "today") { if (stack.size > 1) back() else stack = arrayListOf("today") }

    store.problem?.let { p -> AlertDialog({ store.problem = null }, { TextButton({ store.problem = null }) { Text("OK") } }, title = { Text("Your data") }, text = { Text(p) }) }
    if (!store.state.ready) { Setup(store); return }
    val under = rememberGraphicsLayer(); val tab = TABS.indexOfFirst { it.first == stack.last() }; val floating = !wide
    Box(Modifier.fillMaxSize()) {
    AnimatedContent(stack.toList(), Modifier.underGlass(under) { floating && tab >= 0 }, contentKey = { it.last() }, transitionSpec = {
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
    var last by remember { mutableIntStateOf(0) }; if (tab >= 0) last = tab
    if (floating) AnimatedVisibility(tab >= 0, Modifier.align(Alignment.BottomCenter), slideInVertically { it } + fadeIn(), slideOutVertically { it } + fadeOut(tween(100))) {
        val s = store.state
        Tint(if (last == 0) s.active?.let { a -> a.day.takeIf { it != Rules.PRACTICE } ?: store.plan.dayOf(a.item.move) } ?: store.rules.nextDay(s, today) else null) {
            Dock(TABS.map { (k, n) -> Triple(k, n, tabIcon(k)) }, last, under, Modifier) { stack = arrayListOf(it) }
        }
    }
    }
}

@Composable private fun Tabs(at: String, to: (String) -> Unit, content: @Composable () -> Unit) {
    if (wide) Row(Modifier.ambient()) {
        NavigationRail(containerColor = androidx.compose.ui.graphics.Color.Transparent) { Spacer(Modifier.weight(1f)); TABS.forEach { (k, n) -> NavigationRailItem(at == k, { to(k) }, { Icon(tabIcon(k), null) }, label = { TabName(n) }) }; Spacer(Modifier.weight(1f)) }
        Box(Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End))) { content() }
    } else content()
}

/** Five names side by side fit up to 1.2 times the normal text size. */
@Composable private fun TabName(n: String) { val d = LocalDensity.current; CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(1.2f))) { Text(n, maxLines = 1, softWrap = false) } }

fun openLink(c: android.content.Context, url: String) { runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
