package local.gymnast

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.floor

// Everything the app decides, with no Android in it, so the tests in CoreTest can run it.

class Step(val name: String, val next: String, val clip: String?, val tip: String?, val video: String, val by: String) {
    // "3 x 20 s each leg", "2 x 10 lifts, ...", "30 s without sagging", "5 slow walks"
    private val parts = Regex("^(?:\\d+ x )?(\\d+)( s\\b)?").find(next)!!.groupValues
    val target = parts[1].toInt()
    val secs = parts[2].isNotEmpty()
    val each = Regex("each (leg|side)").containsMatchIn(next)
}
class Move(
    val name: String, val group: String, val kind: String, val main: List<String>, val helps: List<String>, val video: String,
    val why: String, val steps: List<String>, val wrong: List<Pair<String, String>>, val load: String, val secs: Boolean,
    val each: Boolean, val lo: Int, val hi: Int, val swap: String?, val by: String, val ladder: List<Step>, val skill: String?,
) {
    val title get() = name.removeSuffix(" ladder").let { if (it == name) it else mapOf("Pull-up" to "Pull-ups", "Chin-up" to "Chin-ups", "Dip" to "Dips", "Push-up" to "Push-ups", "Pike push-up" to "Pike push-ups")[it] ?: it }
    fun secsAt(step: Int) = ladder.getOrNull(step)?.secs ?: secs
    fun eachAt(step: Int) = ladder.getOrNull(step)?.let { it.each || skill == null && each } ?: each
}
class Skill(val name: String, val why: String, val needs: String, val move: String, val helpers: List<String>, val steps: List<Step>)

private fun JSONArray.strings() = List(length()) { getString(it) }
private fun JSONObject.keysList() = keys().asSequence().toList()

class Plan(planText: String, skillText: String, formText: String) {
    private val plan = JSONObject(planText)
    val small = plan.getJSONArray("small").strings().toSet()
    // org.json does not promise to keep the order of keys, so the order of days is written here
    val days = listOf("Chest", "Triceps + abs", "Back", "Biceps + abs", "Shoulders", "Legs + long stretch")
    val heavy = plan.getJSONObject("heavy").let { h -> days.associateWith { h.getString(it) } }
    val skills: Map<String, Skill> = JSONObject(skillText).let { all ->
        listOf("L-sit", "Handstand", "Pistol squat", "Front lever").associateWith { k ->
            val s = all.getJSONObject(k)
            Skill(k, s.getString("why"), s.getString("needs"), s.getString("plan"), s.getJSONArray("helpers").strings(), steps(s.getJSONArray("steps")))
        }
    }
    val moves: Map<String, Move>

    init {
        val form = JSONObject(formText)
        moves = listOf("exercises" to "Strength", "mobility" to "Mobility", "stretches" to "Stretches").flatMap { (key, group) ->
            val all = plan.getJSONObject(key)
            all.keysList().sorted().map { n ->
                val x = all.getJSONObject(n)
                val f = form.getJSONObject(n)
                val skill = skills.values.find { it.move == n }
                Move(
                    n, group, x.optString("kind", group), (x.optJSONArray("main") ?: x.getJSONArray("areas")).strings(), x.optJSONArray("helps")?.strings().orEmpty(),
                    x.getString("v"), f.getString("why"), f.getJSONArray("steps").strings(),
                    f.getJSONArray("wrong").let { w -> List(w.length()) { w.getJSONArray(it).getString(0) to w.getJSONArray(it).getString(1) } },
                    f.getString("load"), f.getString("unit") == "secs", f.getBoolean("each"), f.getInt("lo"), f.getInt("hi"),
                    if (f.has("swap")) f.getString("swap") else null, f.getString("by"),
                    skill?.steps ?: f.optJSONArray("ladder")?.let { steps(it) }.orEmpty(), skill?.name,
                )
            }
        }.associateBy { it.name }
    }

    private fun steps(a: JSONArray) = List(a.length()) { i ->
        a.getJSONObject(i).let { Step(it.getString("name"), it.getString("next"), it.optString("clip").ifEmpty { null }, it.optString("do").ifEmpty { null }, it.getString("v"), it.getString("by")) }
    }

    fun move(name: String) = moves.getValue(name)
    val muscles = moves.values.filter { it.group == "Strength" }.flatMap { it.main }.distinct().sorted()

    /** The day a move belongs to, for its colour. Handstand is on four days, but it is a shoulder skill. Mobility and stretches go with the rest day. */
    private val second = plan.getJSONObject("second").let { all -> days.associateWith { d -> all.optJSONObject(d)?.let { o -> o.keysList().associateWith { o.getString(it) } }.orEmpty() } }
    private val home = moves.keys.associateWith { n -> days.findLast { d -> plan.getJSONObject("week").getJSONObject(d).let { w -> w.has(n) || second.getValue(d).any { it.value == n && w.has(it.key) } } } ?: REST } + ("Handstand ladder" to "Shoulders")
    fun dayOf(move: String) = home[move]

    /** The day in the coach's order: warm-up, skill, heavy lift, strength, conditioning, cool-down. Every [other] time some drills change. */
    fun workout(day: String, other: Boolean = false): List<Item> {
        if (day != REST && day !in days) return emptyList() // a practice session has no plan of its own
        val now = if (other) second[day].orEmpty() else emptyMap()
        val flex = plan.getJSONObject("flex_week").getJSONObject(if (day == REST) "Rest day (20 min, optional)" else day)
        fun flex(key: String, part: String, sets: Int) = flex.optJSONArray(key)?.strings().orEmpty().map { n -> move(now[n] ?: n).let { Item(part, it.name, sets, it.lo, it.hi) } }
        val warm = flex("warm_up", "Warm-up", 1)
        if (day == REST) return warm
        val todo = plan.getJSONObject("week").getJSONObject(day)
        val names = todo.keysList().sortedBy { ORDER.indexOf(it).let { i -> if (i < 0) 99 else i } }
        fun part(part: String, pick: (Move) -> Boolean) = names.map { move(now[it] ?: it) to todo.getInt(it) }.filter { pick(it.first) }.map { (m, sets) -> Item(part, m.name, sets, m.lo, m.hi) }
        val lift = heavy[day]
        return warm + part("Skill") { it.kind == "skill" && it.name != lift } + part("Heavy lift") { it.name == lift } +
            part("Strength") { it.kind == "strength" && it.name != lift } + part("Conditioning") { it.kind == "conditioning" && it.name != lift } +
            flex("cool_down", "Cool-down", 1) + flex("long_stretch", "Long stretch", 2)
    }

    companion object {
        const val REST = "Rest day"
        // big moves first inside each part
        private val ORDER = listOf("Handstand ladder", "Incline dumbbell press", "Decline bench press", "Machine fly", "Pike push-up ladder", "Lat pulldown", "Dumbbell row", "Romanian deadlift", "Lunge", "Nordic curl at the lat machine", "Dumbbell lateral raise")
    }
}

/** One exercise of a workout. [done] holds the reps or seconds of each finished set. */
data class Item(val part: String, val move: String, val sets: Int, val lo: Int, val hi: Int, val done: List<Int> = emptyList(), val closed: Boolean = false) {
    val effort get() = when (part) { "Heavy lift", "Conditioning" -> 7; else -> 5 }
    val rest get() = when (part) { "Heavy lift" -> 150; "Skill", "Strength" -> 90; "Conditioning" -> 60; else -> 0 }
    val flexible get() = part in listOf("Warm-up", "Cool-down", "Long stretch")
}
data class Entry(val day: LocalDate, val move: String, val step: Int, val n: Int, val kg: Double)
data class Cardio(val day: LocalDate, val minutes: Int, val hard: Boolean)
data class Active(val day: String, val items: List<Item>, val at: Int) {
    val item get() = items[at]
    val finished get() = items.all { it.closed }
}
/** Search: every word must be in the name or be a muscle the move trains. */
fun Move.matches(find: String) = find.lowercase().split(" ", "-").filter { it.isNotEmpty() }.all { w -> w in title.lowercase() || w in name.lowercase() || main.any { w in it } }
enum class Advice { UP, STAY, DOWN }

data class State(
    val sets: List<Entry> = emptyList(), val sessions: List<Pair<LocalDate, String>> = emptyList(), val cardio: List<Cardio> = emptyList(),
    val step: Map<String, Int> = emptyMap(), val kg: Map<String, Double> = emptyMap(), val hits: Map<String, Int> = emptyMap(),
    val bar: Double = 20.0, val plates: List<Double> = listOf(20.0, 15.0, 10.0, 5.0, 2.5, 1.25), val wallpaper: Boolean = false,
    val ready: Boolean = false, val bail: Boolean = false, val active: Active? = null, val restUntil: Long = 0, val restOf: Int = 0,
) {
    fun stepOf(m: Move) = (step[m.name] ?: 0).coerceIn(0, (m.ladder.size - 1).coerceAtLeast(0))
    /** The step the finished sets were done at. The step for next time may already be another one. */
    fun stepOf(i: Item, m: Move) = if (i.done.isEmpty()) stepOf(m) else sets.lastOrNull { it.move == m.name }?.step ?: stepOf(m)
    fun current(m: Move) = m.ladder.getOrNull(stepOf(m))
    /** Weighted steps of a ladder, such as weighted dips, take a weight too. */
    fun loaded(m: Move) = m.load != "none" || current(m)?.name?.startsWith("Weighted") == true
    fun kgOf(m: Move) = if (m.load == "bar") maxOf(kg[m.name] ?: bar, bar) else kg[m.name] ?: when (m.load) { "db" -> 6.0; "stack" -> 10.0; else -> 5.0 }

    fun toJson(): String = JSONObject().apply {
        put("version", 1)
        put("sets", JSONArray(sets.map { JSONArray(listOf(it.day.toString(), it.move, it.step, it.n, it.kg)) }))
        put("sessions", JSONArray(sessions.map { JSONArray(listOf(it.first.toString(), it.second)) }))
        put("cardio", JSONArray(cardio.map { JSONArray(listOf(it.day.toString(), it.minutes, it.hard)) }))
        put("step", JSONObject(step)); put("kg", JSONObject(kg)); put("hits", JSONObject(hits))
        put("bar", bar); put("plates", JSONArray(plates)); put("wallpaper", wallpaper); put("ready", ready); put("bail", bail)
        put("restUntil", restUntil); put("restOf", restOf)
        active?.let { a ->
            put("active", JSONObject().put("day", a.day).put("at", a.at).put("items", JSONArray(a.items.map {
                JSONObject().put("part", it.part).put("move", it.move).put("sets", it.sets).put("lo", it.lo).put("hi", it.hi).put("done", JSONArray(it.done)).put("closed", it.closed)
            })))
        }
    }.toString()

    companion object {
        /** Reads a saved file. Throws if it is not one, or names moves this plan does not have. */
        fun fromJson(text: String, plan: Plan): State {
            val o = JSONObject(text)
            require(o.getInt("version") == 1) { "made by a newer version" }
            fun rows(k: String) = o.getJSONArray(k).let { a -> List(a.length()) { a.getJSONArray(it) } }
            fun <T> map(k: String, read: JSONObject.(String) -> T): Map<String, T> = o.getJSONObject(k).let { m -> m.keysList().filter { it in plan.moves }.associateWith { m.read(it) } }
            val s = State(
                rows("sets").map { Entry(LocalDate.parse(it.getString(0)), it.getString(1), it.getInt(2), it.getInt(3), it.getDouble(4)) }.filter { it.move in plan.moves },
                rows("sessions").map { LocalDate.parse(it.getString(0)) to it.getString(1) },
                rows("cardio").map { Cardio(LocalDate.parse(it.getString(0)), it.getInt(1), it.getBoolean(2)) },
                map("step") { getInt(it) }, map("kg") { getDouble(it) }, map("hits") { getInt(it) },
                o.getDouble("bar"), o.getJSONArray("plates").let { a -> List(a.length()) { a.getDouble(it) } }, o.getBoolean("wallpaper"), o.getBoolean("ready"), o.getBoolean("bail"),
                restUntil = o.optLong("restUntil"), restOf = o.optInt("restOf"),
            )
            val a = o.optJSONObject("active") ?: return s
            val items = a.getJSONArray("items").let { all ->
                List(all.length()) { i ->
                    all.getJSONObject(i).let { x -> Item(x.getString("part"), x.getString("move"), x.getInt("sets"), x.getInt("lo"), x.getInt("hi"), x.getJSONArray("done").let { d -> List(d.length()) { d.getInt(it) } }, x.getBoolean("closed")) }
                }
            }
            val fits = items.isNotEmpty() && items.all { it.move in plan.moves } && a.getInt("at") in items.indices
            return if (fits) s.copy(active = Active(a.getString("day"), items, a.getInt("at"))) else s
        }
    }
}

class Rules(val plan: Plan) {
    /** Sets per muscle since [from]. A helping muscle counts half. */
    fun muscleSets(sets: List<Entry>, from: LocalDate, to: LocalDate = LocalDate.MAX): Map<String, Double> = buildMap {
        for (e in sets) if (e.day in from..to) plan.move(e.move).takeIf { it.group == "Strength" }?.let { m ->
            m.main.forEach { put(it, (get(it) ?: 0.0) + 1) }; m.helps.forEach { put(it, (get(it) ?: 0.0) + .5) }
        }
    }

    /** The day to offer: the one after the last finished day, a rest day after legs. */
    fun nextDay(s: State, today: LocalDate): String {
        val (date, last) = s.sessions.lastOrNull { it.second in plan.days } ?: return plan.days[0]
        val i = plan.days.indexOf(last)
        val rested = s.sessions.any { it.second == Plan.REST && it.first >= date } || date < today.minusDays(1)
        return if (i == plan.days.lastIndex && !rested) Plan.REST else plan.days[(i + 1) % plan.days.size]
    }

    /** Muscles this day works hard that already worked hard yesterday. */
    fun tired(s: State, day: String, today: LocalDate): List<String> {
        if (day == Plan.REST) return emptyList()
        val y = muscleSets(s.sets, today.minusDays(1), today.minusDays(1))
        val t = buildMap<String, Int> { workout(s, day).filter { !it.flexible }.forEach { i -> plan.move(i.move).main.forEach { put(it, (get(it) ?: 0) + i.sets) } } }
        return t.filter { (m, n) -> m !in plan.small && n >= 4 && (y[m] ?: 0.0) >= 6 }.keys.toList()
    }

    /** All sets done at the target and at least 2 points easier than planned goes up; 2 points harder goes down. */
    fun advice(i: Item, effort: Int) = when {
        effort >= i.effort + 2 -> Advice.DOWN
        effort <= i.effort - 2 && i.done.size >= i.sets && i.done.all { it >= if (plan.move(i.move).ladder.isEmpty()) i.lo else i.hi } -> Advice.UP
        else -> Advice.STAY
    }

    /** What following the advice changes: a weight, a step, or nothing. */
    fun apply(s: State, m: Move, a: Advice): State {
        if (a == Advice.STAY) return s
        val d = if (a == Advice.UP) 1 else -1
        // a weighted ladder step ends at 10 kg extra, and starts at almost nothing
        val leaves = m.load == "none" && if (d > 0) s.kgOf(m) >= 10 else s.kgOf(m) <= 2
        if (s.loaded(m) && !leaves) {
            val by = if (m.name == "Barbell squat") 5.0 else if (m.load == "bar" || m.load == "stack") 2.5 else 2.0
            val least = if (m.load == "bar") s.bar else if (m.load == "none") 0.0 else 1.0
            val kg = (s.kgOf(m) + d * by).coerceAtLeast(least)
            return if (kg == s.kgOf(m)) s else s.copy(kg = s.kg + (m.name to kg))
        }
        if (m.ladder.isEmpty() || m.skill != null && d > 0) return s
        return if (s.stepOf(m) + d in m.ladder.indices) setStep(s, m, s.stepOf(m) + d) else s
    }
    fun setStep(s: State, m: Move, step: Int) = refit(s.copy(step = s.step + (m.name to step.coerceIn(m.ladder.indices)), hits = s.hits - m.name))
    /** Exercises not started yet follow the steps as they are now. */
    private fun refit(s: State) = s.copy(active = s.active?.let { a -> a.copy(items = a.items.map { if (it.closed || it.done.isNotEmpty()) it else fit(it, s) }) })

    private fun fit(i: Item, s: State): Item {
        val step = s.current(plan.move(i.move)) ?: return i
        val t = step.target
        // about two thirds of the target; holds in whole 5 seconds
        return i.copy(lo = if (step.secs) ((t * 2 / 3 + 2) / 5 * 5).coerceIn(minOf(t, 5), t) else (t * 2 + 2) / 3, hi = t)
    }
    /** The same day takes turns between its two sets of drills. */
    fun workout(s: State, day: String) = plan.workout(day, s.sessions.count { it.second == day } % 2 == 1)
    /** Sets take their target from the step you are on. */
    fun begin(s: State, day: String) = s.copy(active = Active(day, workout(s, day).map { fit(it, s) }, 0), restUntil = 0)

    /** Practice from the Skills section: joins the running workout, or is a short one of its own. */
    fun practise(s: State, m: Move, step: Int): State {
        val on = if (step == s.stepOf(m)) s else setStep(s, m, step)
        val item = fit(Item("Skill", m.name, 3, m.lo, m.hi), on)
        val a = on.active ?: return on.copy(active = Active(PRACTICE, listOf(item), 0), restUntil = 0)
        val open = a.items.indexOfFirst { it.move == m.name && !it.closed }
        val items = if (open >= 0) a.items.mapIndexed { i, x -> if (i == open) fit(x, on) else x } else a.items.toMutableList().apply { add(a.at, item) }
        return on.copy(active = a.copy(items = items, at = if (open >= 0) open else a.at), restUntil = 0)
    }

    fun logSet(s: State, n: Int, today: LocalDate, now: Long): State {
        val a = s.active ?: return s
        val i = a.item
        val m = plan.move(i.move)
        val done = i.copy(done = i.done + n)
        val next = s.copy(sets = s.sets + Entry(today, m.name, s.stepOf(m), n, if (s.loaded(m)) s.kgOf(m) else 0.0), active = a.with(done), restUntil = if (i.rest > 0) now + i.rest * 1000L else 0, restOf = i.rest)
        // stretches are not asked about effort, so the clock decides if the target was reached
        return if (i.flexible && done.done.size >= i.sets) close(next, reached = m.ladder.isNotEmpty() && done.done.all { it >= i.hi }) else next
    }
    /** Minutes one part takes: 40 seconds of work a set plus its rest. */
    fun minutes(part: String, items: List<Item>, day: String): Int = when (part) {
        "Warm-up" -> if (day == Plan.REST) 20 else 10
        "Cool-down" -> 5
        "Long stretch" -> 20
        else -> (items.filter { it.part == part }.sumOf { it.sets * (40 + it.rest) } + 59) / 60
    }
    /** The whole workout, in fives. */
    fun minutes(items: List<Item>, day: String) = items.map { it.part }.distinct().sumOf { minutes(it, items, day) }.let { (it + 2) / 5 * 5 }
    /** Takes back the last set of the exercise you are on. */
    fun undo(s: State): State {
        val a = s.active ?: return s
        val last = s.sets.indexOfLast { it.move == a.item.move }
        if (a.item.done.isEmpty() || last < 0) return s
        return s.copy(sets = s.sets.filterIndexed { n, _ -> n != last }, active = a.with(a.item.copy(done = a.item.done.dropLast(1))), restUntil = 0)
    }
    private fun Active.with(i: Item) = copy(items = items.mapIndexed { n, x -> if (n == at) i else x })

    /** Ends the current exercise and goes to the next open one. */
    fun close(s: State, change: Advice = Advice.STAY, reached: Boolean = false): State {
        val a = s.active ?: return s
        val m = plan.move(a.item.move)
        val counted = if (reached) s.copy(hits = s.hits + (m.name to (s.hits[m.name] ?: 0) + 1)) else s
        val closed = a.with(a.item.copy(closed = true))
        return refit(later(apply(counted, m, change).copy(active = closed, restUntil = if (closed.finished) 0 else s.restUntil)))
    }
    fun later(s: State): State {
        val a = s.active ?: return s
        val order = (a.at + 1..a.items.lastIndex) + (0 until a.at)
        return s.copy(active = a.copy(at = order.firstOrNull { !a.items[it].closed } ?: a.at))
    }
    /** "This hurts": an easier exercise takes over the sets that are left. */
    fun swap(s: State): State {
        val a = s.active ?: return s
        val m = plan.move(a.item.move)
        val to = m.swap?.let { plan.move(it) } ?: return close(s)
        val left = (a.item.sets - a.item.done.size).coerceAtLeast(1)
        val easier = fit(Item(a.item.part, to.name, left, to.lo, to.hi), s)
        if (a.item.done.isEmpty()) return s.copy(active = a.with(easier), restUntil = 0)
        // the sets already done stay in the workout, closed, and the easier exercise comes next
        val kept = a.with(a.item.copy(sets = a.item.done.size, closed = true))
        return s.copy(active = kept.copy(items = kept.items.toMutableList().apply { add(a.at + 1, easier) }, at = a.at + 1), restUntil = 0)
    }
    /** Closes the workout. It counts as a training day only if something was done. */
    fun finish(s: State, today: LocalDate): State {
        val a = s.active ?: return s
        val counts = a.day != PRACTICE && a.items.any { it.done.isNotEmpty() && (!it.flexible || a.day == Plan.REST) }
        return s.copy(active = null, restUntil = 0, sessions = if (counts) s.sessions + (today to a.day) else s.sessions)
    }

    /** The next step of a skill or a stretch is offered once the target was hit in two sessions. */
    fun offersNext(s: State, m: Move) = (m.skill != null || m.group != "Strength") && (s.hits[m.name] ?: 0) >= 2 && s.stepOf(m) < m.ladder.lastIndex

    /** Plates for one side, biggest first, and the weight that cannot be made. */
    fun plates(total: Double, bar: Double, have: List<Double>): Pair<List<Double>, Double> {
        var left = (total - bar) / 2
        val out = have.filter { it > 0 }.sortedDescending().flatMap { p -> val n = floor(left / p + 1e-9).toInt().coerceAtLeast(0); left -= n * p; List(n) { p } }
        return out to (left * 2).coerceAtLeast(0.0).let { if (it < 1e-6) 0.0 else it }
    }

    /** Starting steps from the first tests. Handstand, Nordic curl and bridge always start at step 1. */
    fun start(s: State, hang: Int, pull: Int, dip: Int, push: Int, deepSquat: Boolean, toes: Boolean): State {
        val up = if (pull == 0) 0 else if (pull < 4) 1 else if (pull < 10) 3 else 4
        return refit(s.copy(ready = true, hits = emptyMap(), step = mapOf(
            "Pull-up ladder" to up, "Chin-up ladder" to up,
            "Dip ladder" to if (dip == 0) (if (push >= 10) 1 else 0) else if (dip < 4) 2 else if (dip < 12) 3 else 4,
            "Push-up ladder" to if (push < 5) 0 else if (push < 15) 1 else if (push < 25) 2 else 3,
            "Squat to pistol ladder" to if (deepSquat) 1 else 0,
            "Tuck front lever press" to if (hang >= 30 && pull >= 5) 1 else 0,
            "Toes to bar ladder" to if (pull >= 5) 1 else 0,
            "Pancake ladder" to if (toes) 1 else 0,
        )))
    }

    fun monday(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    /** Minutes toward 150 easy ones; a hard minute counts double. */
    fun cardioMinutes(s: State, today: LocalDate) = s.cardio.filter { it.day in monday(today)..today }.sumOf { if (it.hard) it.minutes * 2 else it.minutes }

    /** Best set of a move at its hardest step: heaviest, then most reps or seconds. */
    fun best(s: State, m: Move): Entry? = s.sets.filter { it.move == m.name }.maxWithOrNull(compareBy({ it.step }, { it.kg }, { it.n }))

    companion object { const val PRACTICE = "Practice" }
}
