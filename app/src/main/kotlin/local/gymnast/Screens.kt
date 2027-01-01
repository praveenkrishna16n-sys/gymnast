package local.gymnast

import android.annotation.SuppressLint
import android.graphics.Region
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.floor

private val PARTS = listOf("Warm-up", "Skill", "Heavy lift", "Strength", "Conditioning", "Cool-down", "Long stretch")
/** Sideways the tabs stand beside the page, which then keeps clear of the status bar itself. */
private val topInset @Composable get() = if (wide) 0.dp else WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
/** Room for the floating tab bar: content passes under it, but can always be scrolled clear of it. */
private val dockSpace @Composable get() = if (wide) 0.dp else 80.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
/** Keeps the clock readable once the page has scrolled under it. */
@Composable private fun Shade(shown: () -> Boolean) { val c = MaterialTheme.colorScheme.background.copy(alpha = .88f); Box(Modifier.fillMaxWidth().height(topInset).drawBehind { if (shown()) drawRect(c) }) }

/** A tab: [hero] reaches the edges, the rest scrolls below it, [bottom] floats above the tab bar. */
@Composable private fun Col(bottom: (@Composable ColumnScope.() -> Unit)? = null, hero: (@Composable (Modifier) -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxSize().ambient()) {
    val scroll = rememberScrollState(); var tall by remember { mutableIntStateOf(0) }; var foot by remember { mutableIntStateOf(0) }
    val top = topInset; val bar = with(LocalDensity.current) { top.roundToPx() }
    Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
        hero?.invoke(Modifier.onSizeChanged { tall = it.height })
        Column(Modifier.padding(16.dp, if (hero == null) top + 16.dp else 16.dp, 16.dp, 16.dp + if (bottom == null) dockSpace else with(LocalDensity.current) { foot.toDp() }), Arrangement.spacedBy(16.dp), content = body)
    }
    val under by remember(hero != null) { derivedStateOf { hero != null && scroll.value < tall - bar } }
    if (hero != null) { val white = MaterialTheme.colorScheme.onPrimary.luminance() > .5f || !LocalWallpaper.current; DisposableEffect(under, white) { heroIcons = if (under) white else null; onDispose { heroIcons = null } } }
    Shade { if (hero == null) scroll.value > 0 else !under }
    if (bottom != null) { val b = MaterialTheme.colorScheme.background
        Column(Modifier.align(Alignment.BottomCenter).onSizeChanged { foot = it.height }.fillMaxWidth().background(Brush.verticalGradient(0f to b.copy(alpha = 0f), .3f to b.copy(alpha = .94f), 1f to b.copy(alpha = .94f))).padding(16.dp, 16.dp, 16.dp, dockSpace + if (wide) 16.dp else 4.dp), content = bottom) }
}
private fun nameOf(d: LocalDate) = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
private fun goal(store: Store, i: Item): String {
    val m = store.plan.move(i.move); val st = store.state.stepOf(i, m)
    return sets(i.sets.toDouble()) + " of " + (if (i.lo == i.hi) "${i.hi}" else "${i.lo}-${i.hi}") + (if (m.secsAt(st)) " s" else "") + if (m.eachAt(st)) " each side" else ""
}

@Composable fun TodayScreen(store: Store, go: (String) -> Unit, train: () -> Unit) {
    val s = store.state; val r = store.rules
    val day = s.active?.day ?: r.nextDay(s, today)
    var cardio by rememberSaveable { mutableStateOf(false) }
    val items = s.active?.items ?: r.begin(s, day).active!!.items
    val lift = store.plan.heavy[day]; val closed = items.count { it.closed }
    val facts = listOfNotNull("About ${r.minutes(items, day)} min", if (closed > 0) "$closed of ${items.size} done" else "${items.size} exercises", lift?.let { "Heavy: ${store.plan.move(it).title}" })
    Col({ Main(if (s.active != null) "Continue workout" else "Start workout", progress = if (closed > 0) closed / items.size.toFloat() else null) { if (s.active == null) store.set { begin(it, day) }; train() } },
        { BigHero(day, nameOf(today), facts, lift ?: items[0].move, topInset, it) { go("day:$day") } }) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            val mon = r.monday(today)
            for (n in 0L..6L) { val d = mon.plusDays(n); val done = s.sessions.lastOrNull { it.first == d }?.second; val did = done != null; val c = MaterialTheme.colorScheme
                Column(Modifier.semantics(true) { contentDescription = nameOf(d) + ", " + (if (d == today) "today, " else "") + if (did) "trained" else "not trained" }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(nameOf(d).take(1), color = soft, style = MaterialTheme.typography.labelMedium)
                    Box(Modifier.padding(top = 4.dp).size(40.dp).clip(CircleShape).background(if (did) dayColour(done) else if (d == today) c.primaryContainer else Color.Transparent), Alignment.Center) {
                        Text("${d.dayOfMonth}", color = if (did) c.onPrimary else if (d == today) c.onPrimaryContainer else c.onSurface, style = MaterialTheme.typography.labelLarge) }
                } }
        }
        val tired = r.tired(s, day, today)
        if (s.active == null && tired.isNotEmpty()) Box20(warm = true) { Text("${cap(tired.joinToString(", "))} worked hard yesterday. Another day may suit better: pick one under Week.") }
        coachClip(day)?.let { v -> Box20(onClick = { go("video:$v:-1") }) { Text("See the style first", color = soft); Sub("Watch the coach, 50 seconds") } }
        Box20(onClick = { go("day:$day") }) {
            PARTS.filter { p -> items.any { it.part == p } }.forEachIndexed { n, p ->
                val x = items.filter { it.part == p }; val names = x.map { store.plan.move(it.move).title }.distinct()
                Line(p, when (p) { "Warm-up" -> "${x.size} mobility drills"; "Cool-down", "Long stretch" -> "${x.size} stretches"; else -> names.joinToString(", ") },
                    "${r.minutes(p, items, day)} min", n == 0)
            }
        }
        cardioTip(day)?.let { Box20 { Sub("Cardio " + if (day == "Chest") "after, optional" else "after"); Text(it, color = soft) } }
        val min = r.cardioMinutes(s, today)
        Box20(onClick = { cardio = true }) { Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Sub("Cardio this week"); Text("$min of 150 easy minutes. Tap to add.", color = soft) }
            Ring(min / 150f, MaterialTheme.colorScheme.tertiary, 5.dp, Modifier.size(44.dp))
        } }
    }
    if (cardio) CardioDialog(store) { cardio = false }
}
/** The coach has short clips only for pulling days. */
private fun coachClip(day: String) = if (day == "Back" || day == "Biceps + abs") "mK2nj8zBruo" else null

@Composable private fun CardioDialog(store: Store, close: () -> Unit) {
    var min by rememberSaveable { mutableIntStateOf(30) }; var hard by rememberSaveable { mutableStateOf(false) }
    AlertDialog(close, title = { Text("Add cardio") }, text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Stepper("Minutes", "$min", { min = (min - 5).coerceAtLeast(5) }, { min = (min + 5).coerceAtMost(300) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Pick("Easy, can talk", !hard) { hard = false }; Pick("Hard", hard) { hard = true } }
        Text("Hard minutes count twice.", color = soft)
        store.state.cardio.lastOrNull { it.day == today }?.let { x -> TextButton({ store.set { it.copy(cardio = it.cardio - x) } }) { Text("Undo today's ${x.minutes} minutes") } }
    } }, confirmButton = { TextButton({ store.set { it.copy(cardio = it.cardio + Cardio(LocalDate.now(), min, hard)) }; close() }) { Text("Add") } }, dismissButton = { TextButton(close) { Text("Cancel") } })
}
@Composable fun Pick(t: String, on: Boolean, click: () -> Unit) = FilterChip(on, click, { Text(t) }, Modifier.heightIn(min = 48.dp), leadingIcon = if (on) { { Icon(Icons.check, null, Modifier.size(18.dp)) } } else null)

@Composable fun WeekScreen(store: Store, go: (String) -> Unit) = Col {
    val s = store.state; val next = store.rules.nextDay(s, today); val mon = store.rules.monday(today)
    Head("Week", "Any day, in any order")
    for (day in store.plan.days + Plan.REST) Tint(day) { Box20(bright = true, onClick = { go("day:$day") }) { Row(verticalAlignment = Alignment.CenterVertically) {
        val lift = store.plan.heavy[day]
        Clip(lift ?: "Cossack squats", Modifier.size(72.dp), tappable = false, moving = false); Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Sub(day); Text(if (lift != null) "Heavy: ${store.plan.move(lift).title}" else "20 easy minutes of mobility, optional", color = soft)
            if (day == "Biceps + abs" || day == Plan.REST) Text("Then 30 minutes of easy cardio", color = soft)
        }
        val did = s.sessions.any { it.second == day && it.first >= mon }
        if (did) Icon(Icons.check, "Done this week", tint = MaterialTheme.colorScheme.primary) else if (day == next) Text("Next", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    } } }
}

@Composable fun DayScreen(store: Store, day: String, go: (String) -> Unit, train: () -> Unit, back: () -> Unit) {
    val s = store.state; val running = s.active != null
    val items = s.active?.takeIf { it.day == day }?.items ?: store.rules.begin(s, day).active!!.items
    Page(day, back, bottom = { Main(if (running) "Continue workout" else "Start workout") { if (!running) store.set { begin(it, day) }; train() } }) {
        val tired = store.rules.tired(s, day, today)
        if (tired.isNotEmpty() && !running) Box20(warm = true) { Text("${cap(tired.joinToString(", "))} worked hard yesterday.") }
        if (running && s.active!!.day != day) Box20(warm = true) { Text("Your ${s.active.day} workout is still open. Finish it before starting this one.") }
        if (day != Plan.REST) Text("Some drills change every other time you train this day.", color = soft)
        for (p in PARTS) items.filter { it.part == p }.ifEmpty { null }?.let { x ->
            Sub(p); Box20 { x.forEachIndexed { n, i -> val m = store.plan.move(i.move); val st = m.ladder.getOrNull(s.stepOf(i, m)); Line(st?.name ?: m.title, goal(store, i), if (i.closed) "Done" else null, n == 0, st?.clip ?: m.name) { go("form:${i.move}") } } }
        }
    }
}

@Composable fun SkillsScreen(store: Store, go: (String) -> Unit) = Col {
    val s = store.state
    Head("Skills", "Hard moves, one small step at a time")
    for (k in store.plan.skills.values) SkillCard(k.name, store.plan.move(k.move), s, store.plan.dayOf(k.move)) { go("path:${k.move}") }
    Sub("Strength ladders", Modifier.padding(top = 8.dp))
    for (m in store.plan.moves.values.filter { it.ladder.isNotEmpty() && it.skill == null }) SkillCard(m.title, m, s, store.plan.dayOf(m.name)) { go("path:${m.name}") }
}
@Composable private fun SkillCard(name: String, m: Move, s: State, day: String?, open: () -> Unit) = Tint(day) { Box20(bright = true, onClick = open) { Row(verticalAlignment = Alignment.CenterVertically) {
    val at = s.stepOf(m); val c = MaterialTheme.colorScheme
    Clip(s.current(m)!!.clip ?: m.name, Modifier.size(88.dp), tappable = false, moving = false); Spacer(Modifier.width(16.dp))
    Column(Modifier.weight(1f)) {
        Sub(name); Text("Step ${at + 1} of ${m.ladder.size}: ${s.current(m)!!.name}", color = soft); Spacer(Modifier.height(8.dp))
        val miss = missing
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { m.ladder.indices.forEach { Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(if (it < at) c.primary else if (it == at) miss else c.onPrimaryContainer.copy(alpha = .2f))) } }
    }
} } }

@OptIn(ExperimentalLayoutApi::class)
@Composable fun PathScreen(store: Store, name: String, go: (String) -> Unit, train: () -> Unit, back: () -> Unit) {
    val s = store.state; val m = store.plan.move(name); val now = s.stepOf(m); val skill = m.skill?.let { store.plan.skills.getValue(it) }
    var at by rememberSaveable { mutableIntStateOf(now) }
    val step = m.ladder[at]; val c = MaterialTheme.colorScheme
    val start = { store.set { practise(it, m, at) }; train() }
    Page(m.skill ?: m.title, back, bottom = { Main("Practise step ${at + 1}") { start() } }, left = { ClipBox(step.clip ?: m.name, it) }) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { m.ladder.forEachIndexed { i, x ->
            Surface({ at = i }, Modifier.size(44.dp, 48.dp).semantics { contentDescription = "Step ${i + 1}, ${x.name}" + if (i < now) ", done" else if (i == now) ", your step" else ""; selected = i == at }, shape = CircleShape,
                color = if (i < now) c.primary else if (i == now) c.tertiaryContainer else c.surfaceContainerHigh, border = if (i == at) BorderStroke(3.dp, c.onSurface) else null) {
                Box(contentAlignment = Alignment.Center) { if (i < now) Icon(Icons.check, null, Modifier.size(20.dp)) else Text("${i + 1}") }
            }
        } }
        Column { Text("Step ${at + 1} of ${m.ladder.size}" + if (at < now) ", done" else if (at == now) ", you are here" else "", color = soft); Text(step.name, style = MaterialTheme.typography.titleLarge); Text(step.tip ?: m.why) }
        Box20(warm = true) { Sub(if (at == m.ladder.lastIndex) "Goal" else "Move on when"); Text(step.next) }
        if (store.rules.offersNext(s, m) && at == now) Box20(warm = true) { Sub("Ready for step ${now + 2}"); Text("You reached this target in two sessions."); Spacer(Modifier.height(8.dp)); Second("Move up") { store.set { setStep(it, m, now + 1) }; at = now + 1 } }
        if (at != now) Text("Practising here makes step ${at + 1} your step in the week too.", color = soft)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Second("Form") { go("form:$name") }; Second("Video") { go("video:$name:$at") } }
        if (skill != null) { Text("Have this first: ${skill.needs.replaceFirstChar { it.lowercase() }}."); Sub("Helps you get there")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { skill.helpers.forEach { h -> AssistChip({ go("form:$h") }, { Text(store.plan.move(h).title) }, Modifier.heightIn(min = 48.dp)) } } }
    }
}

/** Opens out of its own button into a field, and rolls back up. */
@Composable private fun Search(open: Boolean, text: String, full: androidx.compose.ui.unit.Dp, set: (Boolean, String) -> Unit) {
    val w by animateDpAsState(if (open) full else 48.dp, spring(.8f, 380f), label = "search"); val focus = remember { FocusRequester() }; val keys = LocalSoftwareKeyboardController.current; val s = MaterialTheme.colorScheme
    var was by rememberSaveable { mutableStateOf(open) }
    LaunchedEffect(open) { if (open && !was) focus.requestFocus(); was = open }
    BackHandler(open) { set(false, "") }
    Surface(Modifier.width(w.coerceIn(48.dp, full)).heightIn(min = 48.dp), CircleShape, if (open) s.surfaceContainerHigh else s.secondaryContainer, s.onSecondaryContainer) { Row(verticalAlignment = Alignment.CenterVertically) {
        if (open) Box(Modifier.weight(1f).padding(start = 24.dp)) {
            if (text.isEmpty()) Text("Move or muscle", color = soft, maxLines = 1)
            BasicTextField(text, { set(true, it) }, Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Search moves" }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = s.onSurface), cursorBrush = SolidColor(s.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { keys?.hide() }))
        }
        IconButton({ set(!open, "") }, Modifier.size(48.dp)) { Icon(if (open) Icons.close else Icons.search, if (open) "Close search" else "Search") }
    } }
}

@Composable fun LibraryScreen(store: Store, go: (String) -> Unit) = Box(Modifier.fillMaxSize().ambient()) {
    var group by rememberSaveable { mutableStateOf("All") }; var area by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf(false) }; var text by rememberSaveable { mutableStateOf("") }; val find = text.trim()
    val inGroup = store.plan.moves.values.filter { group == "All" || it.group == group }
    val areas = inGroup.flatMap { it.main }.distinct().sorted()
    val shown = if (find.isEmpty()) inGroup.filter { area.isEmpty() || area in it.main } else store.plan.moves.values.filter { it.matches(find) }
    val grid = rememberLazyGridState()
    LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.fillMaxSize().imePadding(), grid, PaddingValues(16.dp, topInset + 16.dp, 16.dp, dockSpace + 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) { Column(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth(), Alignment.CenterEnd) {
                val full = maxWidth
                if (!open) Head("Library", count(shown.size), Modifier.fillMaxWidth().padding(end = 56.dp))
                Search(open, text, full) { o, t -> open = o; text = t }
            }
            if (open) Text(if (find.isEmpty()) "Type a name, like \"dip\", or a muscle, like \"abs\"." else if (shown.isEmpty()) "No move found for \"$find\". Try a shorter word or a muscle." else count(shown.size), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = soft)
            else {
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) { listOf("All", "Strength", "Mobility", "Stretches").forEach { g -> Pick(g, group == g) { group = g; area = "" } } }
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) { areas.forEach { a -> Pick(cap(a), area == a) { area = if (area == a) "" else a } } }
            }
        } }
        items(shown, key = { it.name }) { m ->
            Tint(store.plan.dayOf(m.name)) { Surface({ go("form:${m.name}") }, Modifier.animateItem(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer) { Column(Modifier.padding(8.dp, 8.dp, 8.dp, 12.dp)) {
                Clip(m.name, Modifier.fillMaxWidth().height(128.dp), tappable = false); Text(m.title, Modifier.padding(horizontal = 8.dp), minLines = 2, style = MaterialTheme.typography.titleSmall) } } }
        }
    }
    Shade { grid.firstVisibleItemIndex > 0 || grid.firstVisibleItemScrollOffset > 0 }
}
private fun count(n: Int) = if (n == 1) "1 move" else "$n moves"

@Composable fun FormScreen(store: Store, name: String, go: (String) -> Unit, back: () -> Unit) {
    val m = store.plan.move(name); val s = store.state
    Page("Form", back, bottom = { Main("Watch the video") { go("video:$name:-1") } }, left = { ClipBox(m.name, it) }) {
        Head(m.title); Text(m.why)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { m.steps.forEachIndexed { i, t -> Row { Text("${i + 1}", Modifier.width(28.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium); Text(t, style = MaterialTheme.typography.bodyLarge) } } }
        Box20 { Sub("Watch for"); m.wrong.forEach { (w, fix) -> Text("$w: $fix", Modifier.padding(top = 4.dp)) } }
        Sub("Feel it in"); Tags(m.main, m.helps)
        if (m.ladder.isNotEmpty()) Second("Steps: you are on ${s.stepOf(m) + 1} of ${m.ladder.size}") { go("path:$name") }
        if (m.load != "none") Weight(store, m)
        store.rules.best(s, m)?.let { Text("Your best: " + amount(m, it), color = soft) }
    }
}
private fun amount(m: Move, e: Entry) = (if (e.kg > 0) kilos(e.kg) + " x " else "") + "${e.n}" + (if (m.secsAt(e.step)) " s" else if (e.kg > 0) "" else " reps")

/** [name] is a move, or a bare YouTube id for a coach's clip. */
@SuppressLint("SetJavaScriptEnabled")
@Composable fun VideoScreen(store: Store, name: String, step: Int, back: () -> Unit) {
    val m = store.plan.moves[name]; val c = LocalContext.current
    val at = m?.ladder?.getOrNull(step); val v = at?.video ?: m?.video ?: name
    Page("Video", back) {
        Head(at?.name ?: m?.title ?: "Your first pull-up")
        val frame = Modifier.fillMaxWidth().then(if (wide) Modifier.height((LocalConfiguration.current.screenHeightDp * .6f).dp) else Modifier.aspectRatio(16f / 9)).clip(RoundedCornerShape(24.dp)).background(Color.Black)
        var ready by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(15_000); ready = true } // a player that stays silent must not stay hidden
        val id = v.substringBefore("@"); val (from, to) = v.substringAfter("@", "0-0").split("-").map { it.toInt() }
        Box(frame) {
        if (v.startsWith("wger:")) {
            AndroidView({ ctx -> android.widget.VideoView(ctx).apply {
                val f = java.io.File(ctx.cacheDir, v.drop(5) + ".mp4"); ctx.assets.open("wger/${f.name}").use { i -> f.outputStream().use { i.copyTo(it) } }
                setVideoPath(f.path); setOnPreparedListener { it.isLooping = true; start(); ready = true } } }, Modifier.fillMaxSize(), onRelease = { it.stopPlayback() })
        } else {
            AndroidView({ ctx -> WebView(ctx).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(-1, -1) // without this the page thinks it is 0 high
                setBackgroundColor(android.graphics.Color.BLACK)
                settings.javaScriptEnabled = true; settings.domStorageEnabled = true; settings.mediaPlaybackRequiresUserGesture = false; settings.allowFileAccess = false; settings.allowContentAccess = false
                webChromeClient = object : WebChromeClient() { override fun onReceivedTitle(w: WebView, title: String?) { if (title == "on") ready = true } }
                webViewClient = object : WebViewClient() { override fun shouldOverrideUrlLoading(w: WebView, r: WebResourceRequest): Boolean { if (r.isForMainFrame && r.url.scheme == "https") openLink(ctx, r.url.toString()); return r.isForMainFrame } }
                loadDataWithBaseURL("https://${ctx.packageName}/", player(id, from, to), "text/html", "utf-8", null)
            } }, Modifier.fillMaxSize(), onRelease = { it.destroy() })
        }
            androidx.compose.animation.AnimatedVisibility(!ready, exit = fadeOut(tween(400))) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primaryContainer)) {
                if (m != null) Clip(at?.clip ?: m.name, Modifier.fillMaxSize().padding(8.dp), tappable = false); Skeleton(Modifier.fillMaxSize())
                Text("Loading the video", Modifier.align(Alignment.BottomStart).padding(16.dp), MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelLarge)
            } }
        }
        if (v.startsWith("wger:")) {
            Text("Filmed by Goulart for wger.de, shortened in size, licence CC BY-SA 4.0. It is kept in the app and works without internet.", color = soft)
            Second("Open wger.de") { openLink(c, "https://wger.de/en/exercise/${v.drop(5)}/view/") }
        } else {
            Text("By ${at?.by ?: m?.by ?: "Get Gymnast Fit"}, on YouTube. " + (if (to > 0) "It repeats the part for this move. " else "") + "Videos need internet; everything else works without it.", color = soft)
            Second("Open in YouTube") { openLink(c, "https://www.youtube.com/watch?v=$id" + if (from > 0) "&t=${from}s" else "") }
        }
        at?.tip?.let { Text(it) } ?: m?.steps?.forEachIndexed { i, t -> Text("${i + 1}. $t") }
    }
}
private fun player(id: String, from: Int, to: Int) = """<!doctype html><meta name=viewport content="width=device-width,initial-scale=1"><meta name=referrer content="strict-origin-when-cross-origin">
<style>html,body{margin:0;height:100%;background:#000;color:#ddd;font:16px sans-serif}#p{width:100%;height:100%;border:0}#e{position:absolute;inset:0;display:none;place-content:center;text-align:center;padding:16px;background:#000}</style>
<div id=p></div><div id=e></div><script>
var y;function say(t){e.textContent=t;e.style.display='grid';document.title='on'}
function onYouTubeIframeAPIReady(){y=new YT.Player('p',{videoId:'$id',playerVars:{start:$from,autoplay:1,playsinline:1,rel:0,fs:0,origin:location.origin},events:{
onReady:function(){document.title='on';y.mute();y.playVideo();if($to>0)setInterval(function(){var t=y.getCurrentTime();if(t>=$to||t<$from-2)y.seekTo($from,true)},500)},
onStateChange:function(s){if(s.data===0){y.seekTo($from,true);y.playVideo()}},onError:function(){say('This video cannot play here. Use the button below to open it in YouTube.')}}})}
</script><script src="https://www.youtube.com/iframe_api" onerror="say('No internet. The steps below still work.')"></script>"""

private class Shape(val muscle: String, val path: Path, val clip: Boolean) { val region = Region().apply { setPath(path.asAndroidPath(), Region(-20, -20, 500, 1200)) } }
@Composable fun BodyScreen(store: Store, go: (String) -> Unit, back: () -> Unit) {
    val c = LocalContext.current
    val sides = remember { JSONObject(c.assets.open("body.json").bufferedReader().use { it.readText() }).let { o -> listOf("front", "back").map { k -> o.getJSONArray(k).let { a -> List(a.length()) { i -> a.getJSONArray(i).let { Shape(it.getString(0), PathParser().parsePathString(it.getString(1)).toPath(), it.length() > 2) } } } } } }
    val n = store.rules.muscleSets(store.state.sets, today.minusDays(6))
    var picked by rememberSaveable { mutableStateOf("") }
    val s = MaterialTheme.colorScheme; val miss = missing
    fun shade(x: Double) = when { x >= 6 -> s.primary; x >= 3 -> lerp(s.surfaceContainerHigh, s.primary, .68f); x > 0 -> lerp(s.surfaceContainerHigh, s.primary, .35f); else -> miss }
    Page("Muscles", back) {
        Text("Last 7 days. Tap a muscle.", color = soft)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) { sides.forEachIndexed { side, shapes ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.width(150.dp).aspectRatio(482f / 1180).semantics { contentDescription = "Body from the ${if (side == 0) "front" else "back"}. The same numbers are in the list below." }.pointerInput(Unit) { detectTapGestures { o ->
                    val k = 482f / size.width; val x = (o.x * k - 12).toInt(); val y = (o.y * k - 20).toInt()
                    // nearest shape within a fingertip, so thin muscles can be hit too
                    picked = listOf(0, 6, 12).firstNotNullOfOrNull { d -> listOf(0 to 0, d to 0, -d to 0, 0 to d, 0 to -d).firstNotNullOfOrNull { (a, b) -> shapes.lastOrNull { it.muscle.isNotEmpty() && it.region.contains(x + a, y + b) }?.muscle } } ?: ""
                } }) {
                    val k = size.width / 482f
                    withTransform({ scale(k, k, androidx.compose.ui.geometry.Offset.Zero); translate(12f, 20f) }) {
                        fun one(p: Shape) { drawPath(p.path, if (p.muscle.isEmpty()) s.surfaceContainerHigh else shade(n[p.muscle] ?: 0.0)); if (p.muscle.isNotEmpty()) drawPath(p.path, s.surface, style = Stroke(1.5f)) }
                        shapes.forEach { p -> if (p.clip) { drawContext.canvas.save(); drawContext.canvas.clipPath(shapes[0].path); one(p); drawContext.canvas.restore() } else one(p) }
                        shapes.filter { it.muscle == picked && picked.isNotEmpty() }.forEach { drawPath(it.path, s.onSurface, style = Stroke(4f)) }
                    }
                }
                Text(if (side == 0) "Front" else "Back", color = soft)
            }
        } }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Text("Less", color = soft); listOf(1.0, 3.0, 6.0).forEach { Box(Modifier.size(22.dp, 14.dp).background(shade(it), RoundedCornerShape(4.dp))) }; Text("More", color = soft); Spacer(Modifier.weight(1f)); Box(Modifier.size(22.dp, 14.dp).background(miss, RoundedCornerShape(4.dp))); Text("Not yet", color = soft)
        }
        Box20(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, warm = true) {
            if (picked.isEmpty()) { Sub("Still to train"); Text(store.plan.muscles.filter { it !in n }.ifEmpty { null }?.let { cap(it.joinToString(", ")) + "." } ?: "Nothing. Every muscle was trained.") }
            else { Sub("${cap(picked)}: ${sets(n[picked])}"); Text(store.plan.moves.values.filter { it.group == "Strength" && picked in it.main }.joinToString(", ") { it.title }) }
        }
        Sub("All muscles")
        Box20 { store.plan.muscles.forEachIndexed { i, x -> Line(cap(x), null, sets(n[x]), i == 0) { picked = if (picked == x) "" else x } } }
    }
}
fun sets(n: Double?) = (n ?: 0.0).let { (if (it % 1 == 0.0) "${it.toInt()}" else "$it") + if (it == 1.0) " set" else " sets" }

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ProgressScreen(store: Store, go: (String) -> Unit) {
    val s = store.state; val c = LocalContext.current; val p = MaterialTheme.colorScheme
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching { c.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(s.toJson().encodeToByteArray()) } }.onFailure { store.problem = "The file could not be written. Try another folder." }
    }
    Col({ Second("Export my data", Modifier.fillMaxWidth()) { save.launch("gymnast-$today.json") } }) {
        Row(verticalAlignment = Alignment.CenterVertically) { Head("Progress", modifier = Modifier.weight(1f)); IconButton({ go("settings") }) { Icon(Icons.settings, "Settings") } }
        Box20 {
            Sub("12 weeks"); Spacer(Modifier.height(8.dp))
            val first = store.rules.monday(today).minusWeeks(11); val per = s.sets.groupingBy { it.day }.eachCount(); val cardio = s.cardio.map { it.day }.toSet(); val trained = s.sessions.toMap()
            val days = (0L..83L).count { first.plusDays(it).let { d -> d in per || d in cardio } }
            Row(Modifier.widthIn(max = 420.dp).fillMaxWidth().semantics(true) { contentDescription = "$days active ${if (days == 1) "day" else "days"} in 12 weeks" }, Arrangement.spacedBy(5.dp)) { for (w in 0L..11L) Column(Modifier.weight(1f), Arrangement.spacedBy(5.dp)) { for (d in 0L..6L) {
                val x = first.plusDays(w * 7 + d); val k = per[x] ?: 0; val hue = dayColour(trained[x])
                Box(Modifier.fillMaxWidth().aspectRatio(1f).background(if (k >= 15) hue else if (k > 0 || x in cardio) lerp(p.surfaceContainerHighest, hue, .5f) else if (x > today) p.surfaceContainer else p.surfaceContainerHighest, RoundedCornerShape(5.dp)))
            } } }
            Text("$days active ${if (days == 1) "day" else "days"}. Each column is a week, Monday at the top.", Modifier.padding(top = 8.dp), color = soft)
            FlowRow(Modifier.padding(top = 8.dp), Arrangement.spacedBy(12.dp), Arrangement.spacedBy(4.dp)) { for (day in store.plan.days) Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(12.dp).background(dayColour(day), CircleShape)); Text(day.substringBefore(" +"), Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelMedium, color = soft) } }
        }
        val n = store.rules.muscleSets(s.sets, today.minusDays(6)); val left = store.plan.muscles.count { it !in n }
        Box20(onClick = { go("body") }) { Sub("Body map"); Text(if (left == 0) "All ${store.plan.muscles.size} muscles trained in the last 7 days" else "$left of ${store.plan.muscles.size} muscles still to train", color = soft) }
        Sub("Personal bests")
        val best = store.plan.moves.values.filter { it.group == "Strength" }.mapNotNull { m -> store.rules.best(s, m)?.let { m to it } }.sortedByDescending { it.second.day }
        if (best.isEmpty()) Text("They appear after your first workout.", color = soft)
        else Box20 { best.forEachIndexed { i, (m, e) ->
            val was = store.rules.best(s.copy(sets = s.sets.filter { it.day < e.day.withDayOfMonth(1) }), m)
            Line(m.ladder.getOrNull(e.step)?.name?.let { if (it == m.title) it else "${m.title}: $it" } ?: m.title, if (was != null) "was ${amount(m, was)} in ${was.day.format(DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH))}" else e.day.format(DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)), amount(m, e), i == 0, m.name) { go("form:${m.name}") }
        } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Gym(store: Store) {
    val s = store.state
    Box20 {
        Stepper("Empty bar", kilos(s.bar), { store.set { it.copy(bar = (it.bar - 2.5).coerceAtLeast(2.5)) } }, { store.set { it.copy(bar = (it.bar + 2.5).coerceAtMost(30.0)) } })
        Text("Plates your gym has", Modifier.padding(vertical = 8.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 2.0, 1.25, 1.0).forEach { p -> Pick(kilos(p), p in s.plates) { store.set { it.copy(plates = if (p in it.plates) it.plates - p else (it.plates + p).sortedDescending()) } } }
        }
    }
}
@Composable private fun Check(t: String, on: Boolean, set: (Boolean) -> Unit) { val touch = remember { MutableInteractionSource() }; val held by touch.collectIsPressedAsState()
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, touch, LocalIndication.current, role = Role.Switch, onValueChange = set), verticalAlignment = Alignment.CenterVertically) { Text(t, Modifier.weight(1f).padding(end = 16.dp), style = MaterialTheme.typography.bodyLarge); Thumb(on, held) }
}

@Composable fun Setup(store: Store) {
    var hang by rememberSaveable { mutableIntStateOf(10) }; var pull by rememberSaveable { mutableIntStateOf(0) }; var dip by rememberSaveable { mutableIntStateOf(0) }; var push by rememberSaveable { mutableIntStateOf(0) }
    var squat by rememberSaveable { mutableStateOf(false) }; var toes by rememberSaveable { mutableStateOf(false) }
    val again = store.state.step.isNotEmpty() || store.state.sets.isNotEmpty() // the tests from Settings: no welcome, and a way back
    var at by rememberSaveable { mutableIntStateOf(if (again) 1 else 0) }
    val leave = { store.set { it.copy(ready = true) } }; val back: () -> Unit = { if (at == 1 && again) leave() else at -= 1 }
    BackHandler(at > 0) { back() }
    val scroll = remember(at) { ScrollState(0) }
    Column(Modifier.fillMaxSize().ambient().windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (at > 0) Row(Modifier.padding(8.dp, 8.dp, 24.dp, 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { IconButton(back, Modifier.size(48.dp)) { Icon(Icons.back, "Back") }; Fill(at / 2f, Modifier.weight(1f).semantics { contentDescription = "Page $at of 2" }) }
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(16.dp), Arrangement.spacedBy(16.dp)) { when (at) {
            0 -> {
                ClipBox("Handstand ladder", Modifier.fillMaxWidth().height((LocalConfiguration.current.screenHeightDp * .38f).dp))
                Text("Train like a gymnast", Modifier.semantics { heading() }, style = MaterialTheme.typography.displaySmall)
                Text("One clear workout a day, in a normal gym. Each move shows you how, and gets harder only when you are ready.")
                Text("Two short questions first. They take a minute, and everything stays on this phone.", color = soft)
            }
            1 -> {
                Head("What can you do today?", "With clean form, in one go. Zero is a fine start.")
                Box20 { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stepper("Hang from the bar, seconds", "$hang", { hang = (hang - 5).coerceAtLeast(0) }, { hang = (hang + 5).coerceAtMost(180) })
                    Stepper("Pull-ups", "$pull", { pull = (pull - 1).coerceAtLeast(0) }, { pull = (pull + 1).coerceAtMost(50) })
                    Stepper("Dips", "$dip", { dip = (dip - 1).coerceAtLeast(0) }, { dip = (dip + 1).coerceAtMost(60) })
                    Stepper("Push-ups", "$push", { push = (push - 1).coerceAtLeast(0) }, { push = (push + 1).coerceAtMost(100) })
                } }
                Box20 { Check("I can sit in a deep squat with my heels down", squat) { squat = it }; Check("I can touch my toes with straight legs", toes) { toes = it } }
            }
            else -> {
                Head("What does your gym have?", "So the app can tell you which plates to put on. You can change this later in Settings.")
                Gym(store)
                Text("Train without pain. If you have an injury or a health problem, ask a doctor before you start.", color = soft)
            }
        } }
        Column(Modifier.padding(16.dp, 8.dp, 16.dp, 16.dp), Arrangement.spacedBy(8.dp)) {
            if (at == 1) Second("Not sure? Start with the easiest steps", Modifier.fillMaxWidth()) { hang = 0; pull = 0; dip = 0; push = 0; squat = false; toes = false; at = 2 }
            Main(if (at == 0) "Get started" else if (at == 1) "Next" else "Done") { if (at < 2) at++ else store.set { start(it, hang, pull, dip, push, squat, toes) } }
        }
    }
}

@Composable fun SettingsScreen(store: Store, back: () -> Unit) {
    val c = LocalContext.current; val s = store.state
    var found by remember { mutableStateOf<State?>(null) }; var again by rememberSaveable { mutableStateOf(false) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching { State.fromJson(c.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }, store.plan) }.onSuccess { found = it }.onFailure { store.problem = "That file is not an export from this app." }
    }
    Page("Settings", back) {
        Box20 { Check("Colours from my wallpaper", s.wallpaper) { on -> store.set { it.copy(wallpaper = on) } } }
        Sub("Your gym"); Gym(store)
        Sub("Your data"); Text("Everything stays on this phone. Export it on the Progress page.", color = soft)
        Second("Bring back an export") { open.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
        Second("Do the starting tests again") { again = true }
        Sub("Credits")
        Box20 { Text("""Training method and most videos: Get Gymnast Fit, played from YouTube. This app is not made by them.
Moving body and body map: Fit Mit With atlas and muscle-map-svg, adapted from Z-Anatomy and BodyParts3D (The Database Center for Life Science), CC BY-SA 4.0. The poses and clips are changes made for this app and share that licence.
Lat machine and rope clips: Goulart, wger.de, CC BY-SA 4.0, made smaller.
Exercise steps: based on Free Exercise DB, public domain.
Skill steps: Get Gymnast Fit and the r/bodyweightfitness wiki.""") }
        Second("Licence CC BY-SA 4.0") { openLink(c, "https://creativecommons.org/licenses/by-sa/4.0/") }
    }
    found?.let { f -> AlertDialog({ found = null }, title = { Text("Replace what is on this phone?") }, text = { Text("The file has ${f.sessions.size} workouts and ${f.sets.size} sets. This phone has ${s.sessions.size} workouts and ${s.sets.size} sets, which will be replaced.") },
        confirmButton = { TextButton({ store.set { f }; found = null }) { Text("Replace") } }, dismissButton = { TextButton({ found = null }) { Text("Cancel") } }) }
    if (again) AlertDialog({ again = false }, title = { Text("Start the tests again?") }, text = { Text("This sets your steps anew. Your training history stays.") },
        confirmButton = { TextButton({ again = false; store.set { it.copy(ready = false) } }) { Text("Start") } }, dismissButton = { TextButton({ again = false }) { Text("Cancel") } })
}
