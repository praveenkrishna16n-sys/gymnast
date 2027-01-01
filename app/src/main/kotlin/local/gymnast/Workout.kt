package local.gymnast

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate

private val SAFETY = mapOf(
    "Flat bench press" to "Use a spotter or safety bars. Alone, press dumbbells instead.",
    "Decline bench press" to "Use a spotter or safety bars. Alone, press dumbbells instead.",
    "Barbell squat" to "Set the safety bars just below your lowest point. Use the empty bar in your first sessions.",
)
private fun clock(s: Int) = "%d:%02d".format(s / 60, s % 60)

@Composable fun WorkoutScreen(store: Store, go: (String) -> Unit, back: () -> Unit) {
    val s = store.state
    val a = s.active ?: return
    var now by remember(s.restUntil) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.restUntil) { while (true) { now = System.currentTimeMillis(); if (now >= s.restUntil) break; delay(200) } }
    val i = a.item
    when {
        a.finished -> Finished(store, back)
        i.done.size >= i.sets -> key(a.at) { Effort(store, back) }
        s.restUntil > now -> Resting(store, ((s.restUntil - now + 999) / 1000).toInt(), back)
        else -> key(a.at, i.move, i.done.size) { ASet(store, go, back) }
    }
}

@Composable private fun ASet(store: Store, go: (String) -> Unit, back: () -> Unit) {
    val s = store.state; val a = s.active!!; val i = a.item
    val m = store.plan.move(i.move); val step = s.current(m); val secs = m.secsAt(s.stepOf(m)); val each = m.eachAt(s.stepOf(m))
    var n by rememberSaveable { mutableIntStateOf(i.done.lastOrNull() ?: i.hi) }
    var started by rememberSaveable { mutableLongStateOf(0L) }
    var timed by rememberSaveable { mutableStateOf(false) }
    var hurt by rememberSaveable { mutableStateOf(false) }
    val c = LocalContext.current; val view = LocalView.current
    LaunchedEffect(started) {
        if (started == 0L) return@LaunchedEffect
        while (true) {
            val before = n
            n = ((System.currentTimeMillis() - started) / 1000).toInt()
            if (before < i.hi && n >= i.hi) c.getSystemService(android.os.VibratorManager::class.java).defaultVibrator.vibrate(android.os.VibrationEffect.createOneShot(300, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            delay(100)
        }
    }
    DisposableEffect(started) { view.keepScreenOn = started != 0L; onDispose { view.keepScreenOn = false } }
    val big = LocalDensity.current.fontScale > 1.3f
    val touch = androidx.compose.ui.platform.LocalHapticFeedback.current
    val save = { touch.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm); store.set { logSet(it, n, LocalDate.now(), System.currentTimeMillis()) } }
    Page(
        (if (big) "" else "${i.part}, ") + "${a.items.count { it.closed } + 1} of ${a.items.size}", back, close = true,
        actions = {
            TextButton({ hurt = true }, Modifier.heightIn(min = 48.dp)) { Text("This hurts") }
            ButtonMenu(listOfNotNull(
                if (i.done.isNotEmpty()) "Undo last set" to { store.set { undo(it) } } else null,
                "Do this later" to { store.set { later(it).copy(restUntil = 0) } },
                "Skip exercise" to { store.set { close(it) } },
                if (m.ladder.isNotEmpty()) "Choose a step" to { go("path:${m.name}") } else null,
                "End workout" to { store.set { it.copy(active = a.copy(items = a.items.map { x -> x.copy(closed = true) }), restUntil = 0) } },
            ))
        },
        bottom = {
            if (secs && !timed) {
                val run = { n = 0; started = System.currentTimeMillis() }
                // sideways there is little height, and the number matters more than wide buttons
                if (started == 0L && wide) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Second("Without the clock", Modifier.weight(1f).heightIn(min = 56.dp)) { save() }; Main("Start the clock", Modifier.weight(1f)) { run() } }
                else if (started == 0L) { Second("Set done without the clock", Modifier.fillMaxWidth()) { save() }; Main("Start the clock") { run() } }
                else Main(if (n < i.hi) "Stop" else "Target reached, stop", progress = n / i.hi.coerceAtLeast(1).toFloat()) { started = 0; timed = true }
            } else Main("Set done") { save() }
        },
        left = { ClipBox(step?.clip ?: m.name, it) },
    ) {
        Fill(a.items.count { it.closed } / a.items.size.toFloat())
        val head: @Composable (Modifier) -> Unit = { Head(step?.name ?: m.title, if (step != null && step.name != m.title) m.title else null, it) }
        if (big) head(Modifier)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!big) head(Modifier.weight(1f))
            Second("Form") { go("form:${m.name}") }; Second("Video") { go("video:${m.name}:${s.stepOf(m)}") }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Set ${i.done.size + 1} of ${i.sets}" + if (each) ", each side" else "", color = soft)
                Huge("$n", if (wide) 72.dp else 96.dp, modifier = Modifier.semantics { if (started == 0L) liveRegion = LiveRegionMode.Polite })
                Text((if (secs) "seconds" else "reps") + ", target " + if (i.lo == i.hi) "${i.hi}" else "${i.lo}-${i.hi}", color = soft)
            }
            if (started == 0L) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val by = if (secs) 5 else 1
                FilledTonalButton({ n += by }, Modifier.size(72.dp, 56.dp).semantics { contentDescription = "$by more" }) { Text("+", fontSize = 24.sp) }
                FilledTonalButton({ n = (n - by).coerceAtLeast(0) }, Modifier.size(72.dp, 56.dp).semantics { contentDescription = "$by less" }) { Text("\u2212", fontSize = 24.sp) }
            }
        }
        if (s.loaded(m)) Weight(store, m)
        val tips = step?.tip?.let { listOf(it) }.orEmpty() + m.wrong.map { (w, fix) -> "$w: $fix" }
        Box20 { Sub("Watch for"); Text(tips[i.done.size % tips.size]) }
        SAFETY[m.name]?.let { Box20(warm = true) { Text(it) } }
        Tags(m.main, m.helps)
    }
    if (m.skill == "Handstand" && s.stepOf(m) >= 2 && !s.bail) AlertDialog({}, title = { Text("First, learn to step out") },
        text = { Text("Near the wall, kick up low. Move one hand, turn your hips and step down sideways, one foot after the other. Practise it five times on each side, on a clear floor, until it feels calm.") },
        confirmButton = { TextButton({ store.set { it.copy(bail = true) } }) { Text("I can do it") } },
        dismissButton = { TextButton({ store.set { practise(it, m, 1) } }) { Text("Not yet, use step 2") } })
    if (hurt) AlertDialog({ hurt = false }, title = { Text("Stop if it hurts") },
        text = { Text((if (m.swap != null) "Try ${store.plan.move(m.swap).title} instead for the sets that are left. " else "Leave this one out today. ") + "The app cannot tell what is wrong. See a doctor or physio if the pain is sharp or stays.") },
        confirmButton = { TextButton({ hurt = false; store.set { swap(it) } }) { Text(if (m.swap != null) "Swap" else "Leave it out") } },
        dismissButton = { TextButton({ hurt = false }) { Text("Cancel") } })
}

@Composable fun Weight(store: Store, m: Move) {
    val s = store.state; val kg = s.kgOf(m)
    val by = if (m.load == "db") 1.0 else 2.5
    fun put(v: Double) = store.set { it.copy(kg = it.kg + (m.name to v.coerceIn(if (m.load == "bar") s.bar else 0.0, 500.0))) }
    Box20 {
        Stepper(if (m.load == "db") "Each dumbbell" else if (m.load == "bar") "Bar and plates" else if (m.load == "none") "Extra weight" else "Weight", kilos(kg), { put(kg - by) }, { put(kg + by) })
        if (m.load == "bar") {
            val (p, short) = store.rules.plates(kg, s.bar, s.plates)
            Plates(p)
            if (short > 0) Text("${kilos(short)} cannot be made with your plates.", color = MaterialTheme.colorScheme.error)
        }
    }
}

/** Asked here and not at the start, because here it is clear what it is for. */
@Composable private fun Buzz() {
    val c = LocalContext.current; val name = android.Manifest.permission.POST_NOTIFICATIONS
    var on by remember { mutableStateOf(c.checkSelfPermission(name) == android.content.pm.PackageManager.PERMISSION_GRANTED) }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { yes ->
        on = yes
        // after two refusals Android no longer asks, so the switch in its settings is the only way
        if (!yes && !(c as android.app.Activity).shouldShowRequestPermissionRationale(name)) runCatching { c.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, c.packageName)) }
    }
    if (!on) Box20 { Sub("Put your phone down"); Text("It can buzz when rest is over and show the clock on the lock screen.", color = soft); Spacer(Modifier.height(8.dp)); Second("Turn on") { ask.launch(name) } }
}

@Composable private fun Undo(store: Store) { if (store.state.active!!.item.done.isNotEmpty()) TextButton({ store.set { undo(it) } }, Modifier.heightIn(min = 48.dp)) { Text("Undo set") } }

@Composable private fun Resting(store: Store, left: Int, back: () -> Unit) {
    val s = store.state; val a = s.active!!; val i = a.item; val m = store.plan.move(i.move)
    fun add(sec: Int) = store.set { it.copy(restUntil = it.restUntil + sec * 1000L, restOf = (it.restOf + sec).coerceAtLeast(1)) }
    Page("Rest", back, close = true, actions = { Undo(store) }, bottom = { Main("Skip rest", progress = 1 - left / s.restOf.coerceAtLeast(1).toFloat()) { store.set { it.copy(restUntil = 0) } } },
        left = { mod -> Box(mod.heightIn(min = 240.dp), Alignment.Center) {
            Ring(left / s.restOf.coerceAtLeast(1).toFloat(), MaterialTheme.colorScheme.primary, 14.dp, Modifier.size(232.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Huge(clock(left), 68.dp); Text("of ${clock(s.restOf)}", color = soft) }
        } }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Second("\u221215 s", Modifier.weight(1f)) { add(-15) }; Second("+15 s", Modifier.weight(1f)) { add(15) } }
        Box20 {
            val unit = if (m.secsAt(s.stepOf(m))) " s" else " reps"
            Text(if (i.done.isEmpty()) "Next exercise" else "Next, set ${i.done.size + 1} of ${i.sets}", color = soft)
            Sub(s.current(m)?.name ?: m.title)
            Text((if (s.loaded(m)) kilos(s.kgOf(m)) + ", " else "") + (if (i.lo == i.hi) "${i.hi}" else "${i.lo}-${i.hi}") + unit)
            if (m.load == "bar") Plates(store.rules.plates(s.kgOf(m), s.bar, s.plates).first)
        }
        Buzz()
    }
}

@Composable private fun Effort(store: Store, back: () -> Unit) {
    val s = store.state; val i = s.active!!.item; val m = store.plan.move(i.move); val step = s.current(m)
    var effort by rememberSaveable { mutableIntStateOf(0) }
    var use by rememberSaveable { mutableStateOf(true) }
    var reached by rememberSaveable { mutableStateOf(false) }
    val advice = if (effort == 0) Advice.STAY else store.rules.advice(i, effort)
    val then = store.rules.apply(s, m, advice)
    Page(m.title, back, close = true, actions = { Undo(store) }, bottom = { Main("Next", enabled = effort > 0) { store.set { close(it, if (use) advice else Advice.STAY, reached) } } }) {
        Head("How hard was it?", "Aim for ${i.effort}. 10 means not one more rep.")
        for (row in listOf(1..5, 6..10)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in row) FilterChip(effort == n, { effort = n }, { Text("$n", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 18.sp) }, Modifier.weight(1f).height(56.dp).semantics { contentDescription = "Effort $n of 10" }, shape = RoundedCornerShape(16.dp))
        }
        Text("Sets: " + i.done.joinToString(", ") + if (m.secsAt(s.stepOf(m))) " s" else "", color = soft)
        if (m.skill != null && step != null) Box20(warm = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Sub("Did you reach the target?"); Text(step.next); Text("Twice, and the next step opens up.") }
                Toggle(reached, "Target reached") { reached = it }
            }
        }
        val change = when {
            then == s -> if (effort > 0 && m.skill == null) "Good. Keep this for next time." else null
            then.stepOf(m) != s.stepOf(m) -> "Next time: ${then.current(m)!!.name}"
            else -> "Next time: ${kilos(then.kgOf(m))} instead of ${kilos(s.kgOf(m))}"
        }
        if (change != null) Box20 {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Sub(change); if (then != s) Text(if (advice == Advice.UP) "It was easier than planned." else "It was harder than planned.", color = soft) }
                if (then != s) Toggle(use, "Use this next time") { use = it }
            }
        }
    }
}

@Composable private fun Finished(store: Store, back: () -> Unit) {
    val s = store.state; val a = s.active!!
    val sets = a.items.filter { !it.flexible }.sumOf { it.done.size }
    val end = { store.set { finish(it, LocalDate.now()) }; back() }
    Page(a.day, back, close = true, bottom = { Main("Save and close") { end() } }) {
        Hero(if (a.items.any { it.done.isNotEmpty() }) "Well done" else "Nothing logged yet", clip = a.items.lastOrNull { it.done.isNotEmpty() && !it.flexible }?.move, sub = if (sets > 0) sets(sets.toDouble()) else null)
        val worked = a.items.filter { it.done.isNotEmpty() && !it.flexible }.flatMap { store.plan.move(it.move).main }.distinct()
        if (worked.isNotEmpty()) Tags(worked)
        for (i in a.items) {
            val m = store.plan.move(i.move)
            if (store.rules.offersNext(s, m) && i.done.isNotEmpty()) Box20(warm = true) {
                Sub("Ready for ${m.ladder[s.stepOf(m) + 1].name}?"); Text("You reached the ${m.skill ?: m.title} target in two sessions.")
                Spacer(Modifier.height(8.dp)); Second("Move up a step") { store.set { setStep(it, m, it.stepOf(m) + 1) } }
            }
        }
        val done = a.items.filter { it.done.isNotEmpty() }
        if (done.isNotEmpty()) Box20 { done.forEachIndexed { n, i -> store.plan.move(i.move).let { m -> Line(m.title, null, i.done.joinToString(", ") + if (m.secsAt(s.stepOf(i, m))) " s" else "", n == 0) } } }
        cardioTip(a.day)?.let { Box20 { Sub("Cardio"); Text(it) } }
        if (a.items.any { it.done.size < it.sets }) Second("Go back to what is left") { store.set { it.copy(active = a.copy(items = a.items.map { x -> x.copy(closed = x.done.size >= x.sets) }, at = a.items.indexOfFirst { x -> x.done.size < x.sets })) } }
    }
}
fun cardioTip(day: String) = when (day) {
    "Biceps + abs", Plan.REST -> "30 minutes, easy enough to talk: brisk walk, jog, cycling or skipping rope."
    "Chest" -> "If you like: 8 rounds of 30 seconds fast skipping and 60 seconds easy."
    else -> null
}
