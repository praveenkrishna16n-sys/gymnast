package local.gymnast

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate

class CoreTest {
    private fun asset(n: String) = File("src/main/assets/$n")
    private val plan = Plan(asset("plan.json").readText(), asset("skills.json").readText(), asset("form.json").readText())
    private val r = Rules(plan)
    private val d = LocalDate.of(2027, 1, 5) // a Tuesday
    private fun slug(n: String) = n.lowercase().replace(Regex("[^a-z0-9]+"), "-")
    private fun entry(m: String, on: LocalDate = d, n: Int = 5, kg: Double = 0.0, step: Int = 0) = Entry(on, m, step, n, kg)

    @Test fun everyMoveHasItsClipAndCredit() {
        assertEquals(99, plan.moves.size); assertEquals(26, plan.muscles.size)
        for (m in plan.moves.values) { assertTrue(m.name, asset("clips/${slug(m.name)}.webp").exists() && asset("ends/${slug(m.name)}.webp").exists()); assertTrue(m.by.isNotBlank()) }
        val steps = plan.moves.values.flatMap { it.ladder }; assertEquals(79, steps.size)
        for (s in steps) { assertTrue(s.name, Regex("[\\w-]{11}(@\\d+-\\d+)?").matches(s.video) && s.by.isNotBlank()); if ("@" in s.video) s.video.substringAfter("@").split("-").let { (a, b) -> assertTrue(s.name, a.toInt() < b.toInt()) } }
        for (s in plan.skills.values.flatMap { it.steps }) assertTrue(s.name, asset("clips/${slug(s.clip!!)}.webp").exists() && asset("ends/${slug(s.clip!!)}.webp").exists())
        for (m in plan.moves.values) if (m.video.startsWith("wger:")) assertTrue(asset("wger/${m.video.drop(5)}.mp4").exists())
    }
    @Test fun daysFollowTheCoachsOrder() {
        for (day in plan.days) for (other in listOf(false, true)) {
            val w = plan.workout(day, other)
            assertEquals(w.map { it.part }.distinct(), listOf("Warm-up", "Skill", "Heavy lift", "Strength", "Conditioning", "Cool-down", "Long stretch").filter { p -> w.any { it.part == p } })
            assertEquals(1, w.count { it.part == "Heavy lift" }); assertEquals(5, w.count { it.part == "Warm-up" })
        }
        assertEquals(25, plan.workout("Legs + long stretch").filter { !it.flexible }.sumOf { it.sets })
        assertEquals("Long stretch", plan.workout("Legs + long stretch").last().part)
        assertEquals(10, plan.workout(Plan.REST).size)
    }
    @Test fun aFullWeekTrainsEveryMuscle() {
        for (other in listOf(false, true)) {
            val all = plan.days.flatMapIndexed { i, day -> plan.workout(day, other).flatMap { x -> List(x.sets) { entry(x.move, d.plusDays(i.toLong())) } } }
            val n = r.muscleSets(all, d)
            for (m in plan.muscles) assertTrue("$m ${n[m]}", (n[m] ?: 0.0) >= if (m in plan.small) 4 else 6)
        }
    }
    @Test fun drillsTakeTurnsButNothingGetsLonger() {
        for (day in plan.days) {
            val a = plan.workout(day); val b = plan.workout(day, true)
            assertNotEquals(a, b); assertEquals(a.size, b.size); assertEquals(a.sumOf { it.sets }, b.sumOf { it.sets })
            assertEquals(b.size, b.map { it.move }.distinct().size)
            for (x in listOf("Heavy lift", "Skill")) assertEquals(a.filter { it.part == x }, b.filter { it.part == x })
            val once = State(sessions = listOf(d to day))
            assertEquals(a, r.workout(State(), day)); assertEquals(b, r.workout(once, day)); assertEquals(a, r.workout(once.copy(sessions = once.sessions + once.sessions), day))
            assertEquals(b.map { it.move }, r.begin(once, day).active!!.items.map { it.move })
        }
        val used = (plan.days + Plan.REST).flatMap { plan.workout(it) + plan.workout(it, true) }.map { it.move }.toSet()
        assertEquals("every move is trained", plan.moves.keys, used)
    }
    @Test fun nextDayRollsOnAndRestsAfterLegs() {
        assertEquals("Chest", r.nextDay(State(), d))
        assertEquals("Triceps + abs", r.nextDay(State(sessions = listOf(d to "Chest")), d))
        val legs = State(sessions = listOf(d to "Legs + long stretch"))
        assertEquals(Plan.REST, r.nextDay(legs, d)); assertEquals(Plan.REST, r.nextDay(legs, d.plusDays(1)))
        assertEquals("Chest", r.nextDay(legs, d.plusDays(2)))
        assertEquals("Chest", r.nextDay(legs.copy(sessions = legs.sessions + (d.plusDays(1) to Plan.REST)), d.plusDays(1)))
    }
    @Test fun warnsOnlyWhenTheSameMusclesWorkedHardYesterday() {
        val chest = State(sets = plan.workout("Chest").flatMap { x -> List(x.sets) { entry(x.move, d.minusDays(1)) } })
        assertTrue("chest" in r.tired(chest, "Triceps + abs", d) || "chest" in r.tired(chest, "Chest", d))
        assertEquals(emptyList<String>(), r.tired(chest, "Chest", d.plusDays(1)))
        assertEquals(emptyList<String>(), r.tired(chest, Plan.REST, d))
    }
    @Test fun effortDecidesTheNextWeight() {
        val lift = Item("Heavy lift", "Barbell squat", 4, 4, 6, listOf(5, 5, 5, 5))
        assertEquals(Advice.UP, r.advice(lift, 5)); assertEquals(Advice.STAY, r.advice(lift, 6)); assertEquals(Advice.DOWN, r.advice(lift, 9))
        assertEquals(Advice.STAY, r.advice(lift.copy(done = listOf(5, 5, 3, 5)), 4)); assertEquals(Advice.STAY, r.advice(lift.copy(done = listOf(5)), 4))
        assertEquals(Advice.UP, r.advice(lift.copy(part = "Strength"), 3))
        val squat = plan.move("Barbell squat")
        assertEquals(25.0, r.apply(State(), squat, Advice.UP).kgOf(squat), 0.0)
        assertEquals("never below the empty bar", 20.0, r.apply(State(), squat, Advice.DOWN).kgOf(squat), 0.0)
    }
    @Test fun laddersMoveOneStepAndStopAtTheEnds() {
        val pull = plan.move("Pull-up ladder")
        assertEquals(1, r.apply(State(), pull, Advice.UP).stepOf(pull)); assertEquals(0, r.apply(State(), pull, Advice.DOWN).stepOf(pull))
        val weighted = State(step = mapOf(pull.name to 4))
        assertTrue(weighted.loaded(pull)); assertEquals(7.0, r.apply(weighted, pull, Advice.UP).kgOf(pull), 0.0)
        assertEquals(5, r.apply(weighted.copy(kg = mapOf(pull.name to 11.0)), pull, Advice.UP).stepOf(pull))
        assertEquals(3, r.apply(weighted.copy(kg = mapOf(pull.name to 1.0)), pull, Advice.DOWN).stepOf(pull))
    }
    @Test fun skillsNeedTheTargetTwice() {
        val sit = plan.move("L-sit ladder")
        assertEquals("an easy day alone does not move a skill up", 0, r.apply(State(), sit, Advice.UP).stepOf(sit))
        assertFalse(r.offersNext(State(hits = mapOf(sit.name to 1)), sit)); assertTrue(r.offersNext(State(hits = mapOf(sit.name to 2)), sit))
        val up = r.setStep(State(hits = mapOf(sit.name to 2)), sit, 1)
        assertEquals(1, up.stepOf(sit)); assertFalse(r.offersNext(up, sit))
        assertFalse(r.offersNext(State(step = mapOf(sit.name to 5), hits = mapOf(sit.name to 2)), sit))
    }
    @Test fun platesPerSide() {
        val have = listOf(20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
        assertEquals(listOf(15.0) to 0.0, r.plates(50.0, 20.0, have)); assertEquals(emptyList<Double>() to 0.0, r.plates(20.0, 20.0, have))
        assertEquals(listOf(20.0, 20.0, 1.25) to 0.0, r.plates(102.5, 20.0, have)); assertEquals(listOf(1.25) to 1.0, r.plates(23.5, 20.0, have))
        assertEquals(emptyList<Double>() to 0.0, r.plates(10.0, 20.0, have)); assertEquals(emptyList<Double>() to 30.0, r.plates(50.0, 20.0, emptyList()))
    }
    @Test fun startingSteps() {
        val weak = r.start(State(), 5, 0, 0, 3, false, false); val strong = r.start(State(), 60, 12, 15, 30, true, true)
        fun at(s: State, n: String) = s.current(plan.move(n))!!.name
        assertEquals("Leg-assisted pull-up", at(weak, "Pull-up ladder")); assertEquals("Weighted pull-up", at(strong, "Pull-up ladder"))
        assertEquals("Support hold", at(weak, "Dip ladder")); assertEquals("Weighted dip", at(strong, "Dip ladder"))
        assertEquals("Slow lowering", at(r.start(State(), 20, 3, 3, 10, false, false), "Dip ladder"))
        assertTrue("old target hits do not count after new tests", r.start(State(hits = mapOf("L-sit ladder" to 2)), 5, 0, 0, 3, false, false).hits.isEmpty())
        for (n in listOf("Handstand ladder", "Bridge ladder", "Nordic curl at the lat machine")) assertEquals(0, strong.stepOf(plan.move(n)))
    }
    @Test fun cardioCountsThisWeekAndHardMinutesTwice() {
        val s = State(cardio = listOf(Cardio(d, 30, false), Cardio(d.minusDays(1), 12, true), Cardio(d.minusDays(2), 90, false)))
        assertEquals(54, r.cardioMinutes(s, d))
    }
    @Test fun savedFileComesBackTheSame() {
        val s = State(
            listOf(entry("Barbell squat", kg = 42.5)), listOf(d to "Chest"), listOf(Cardio(d, 30, true)), mapOf("Dip ladder" to 2), mapOf("Barbell squat" to 42.5), mapOf("L-sit ladder" to 1),
            15.0, listOf(10.0, 2.5), true, true, true, active = Active("Back", plan.workout("Back").mapIndexed { i, x -> if (i == 0) x.copy(done = listOf(20), closed = true) else x }, 1), restUntil = 1_800_000_000_000, restOf = 90,
        )
        assertEquals(s, State.fromJson(s.toJson(), plan)); assertEquals(State(), State.fromJson(State().toJson(), plan))
        for (bad in listOf("", "{}", "[]", s.toJson().replace("\"version\":1", "\"version\":2"))) assertThrows(Exception::class.java) { State.fromJson(bad, plan) }
    }
    @Test fun aMoveThatNoLongerExistsDoesNotBreakTheFile() {
        val s = State(sets = listOf(entry("Dip ladder")), active = Active("Back", plan.workout("Back"), 0))
        val old = State.fromJson(s.toJson().replace("Pull-up ladder", "Gone"), plan)
        assertNull(old.active); assertEquals(1, old.sets.size)
    }

    @Test fun setsFollowTheStepYouAreOn() {
        fun item(step: Int, n: String = "Dip ladder", day: String = "Triceps + abs") = State(step = mapOf(n to step)).let { s -> r.begin(s, day).active!!.items.first { it.move == n } to plan.move(n).secsAt(step) }
        assertEquals(30 to true, item(0).let { it.first.hi to it.second }); assertEquals(Triple(4, 6, false), item(3).let { Triple(it.first.lo, it.first.hi, it.second) })
        for (m in plan.moves.values) for (st in m.ladder) assertTrue(m.name + st.name, st.target in 1..60)
        assertEquals(20 to 30, item(0).first.let { it.lo to it.hi })
        val pistol = plan.move("Squat to pistol ladder")
        assertFalse(pistol.eachAt(0)); assertTrue(pistol.eachAt(6)); assertTrue(plan.move("Front split ladder").eachAt(0))
        val dips = item(3).first
        assertEquals("a ladder needs its full target", Advice.STAY, r.advice(dips.copy(done = listOf(5, 5, 5, 5)), 4)); assertEquals(Advice.UP, r.advice(dips.copy(done = listOf(6, 6, 6, 6)), 5))
    }
    @Test fun aWholeWorkoutFromStartToFinish() {
        for (day in plan.days + Plan.REST) {
            var s = r.begin(State(), day); var guard = 0
            val planned = s.active!!.items.sumOf { it.sets }
            while (!s.active!!.finished) {
                assertTrue(guard++ < 200)
                s = if (s.active!!.item.done.size < s.active!!.item.sets) r.logSet(s, s.active!!.item.hi, d, 1000) else r.close(s, Advice.STAY)
                assertEquals(s, State.fromJson(s.toJson(), plan))
            }
            assertEquals(planned, s.sets.size); assertEquals(0L, s.restUntil)
            s = r.finish(s, d)
            assertNull(s.active); assertEquals(listOf(d to day), s.sessions)
        }
    }
    @Test fun swapLaterSkipAndEmptyFinish() {
        val s = r.begin(State(), "Legs + long stretch")
        val squat = s.copy(active = s.active!!.copy(at = s.active!!.items.indexOfFirst { it.move == "Barbell squat" }))
        val one = r.logSet(squat, 5, d, 0)
        assertEquals(150_000L, one.restUntil); assertEquals(20.0, one.sets.single().kg, 0.0)
        val hurt = r.swap(one).active!!.item
        assertEquals("Lunge", hurt.move); assertEquals(3, hurt.sets); assertEquals("Heavy lift", hurt.part)
        assertEquals(squat.active!!.at + 1, r.later(squat).active!!.at)
        assertEquals("nothing done, no training day", emptyList<Any>(), r.finish(s, d).sessions)
        val last = s.copy(active = s.active!!.copy(items = s.active!!.items.map { it.copy(closed = true) }.toMutableList().also { it[0] = it[0].copy(closed = false) }, at = 5))
        assertEquals("comes back to what was left", 0, r.later(last).active!!.at)
    }
    @Test fun movingUpInAWorkoutChangesTheTargetToo() {
        val sit = plan.move("L-sit ladder")
        val s = r.setStep(r.practise(State(hits = mapOf(sit.name to 2)), sit, 0), sit, 1)
        assertEquals(15 to 20, s.active!!.item.let { it.lo to it.hi })
        val tests = r.start(r.begin(State(), "Triceps + abs"), 30, 5, 5, 20, true, true)
        assertEquals("new tests change the open workout", 6, tests.active!!.items.first { it.move == "Dip ladder" }.hi)
    }
    @Test fun swappingKeepsTheSetsAlreadyDone() {
        val s = r.begin(State(), "Legs + long stretch").let { s -> s.copy(active = s.active!!.copy(at = s.active!!.items.indexOfFirst { it.move == "Barbell squat" })) }
        val hurt = r.swap(r.logSet(r.logSet(s, 5, d, 0), 5, d, 0))
        val (squat, lunge) = hurt.active!!.items.subList(s.active!!.at, s.active!!.at + 2)
        assertEquals(listOf(5, 5), squat.done); assertTrue(squat.closed); assertEquals(2, squat.sets); assertEquals("Lunge" to 2, lunge.move to lunge.sets); assertEquals(lunge, hurt.active!!.item)
        assertEquals("still a training day", listOf(d to "Legs + long stretch"), r.finish(hurt, d).sessions)
        assertEquals("nothing done yet: replaced", s.active!!.items.size, r.swap(s).active!!.items.size)
    }
    @Test fun stretchLaddersOfferTheNextStep() {
        fun legs(s: State, short: Int = 0): State { var x = r.begin(s, "Legs + long stretch"); while (!x.active!!.finished) x = x.active!!.item.let { if (it.flexible) r.logSet(x, it.hi - short, d, 0) else r.close(x) }; return r.finish(x, d) }
        val once = legs(State()); val twice = legs(once)
        for (n in listOf("Pancake ladder", "Front split ladder", "Side split ladder", "Bridge ladder")) {
            val m = plan.move(n); assertFalse(n, r.offersNext(once, m)); assertTrue(n, r.offersNext(twice, m)); assertFalse(n, r.offersNext(legs(legs(State(), 5), 5), m))
            assertEquals(1, r.setStep(twice, m, 1).stepOf(m))
        }
        assertFalse(r.offersNext(State(hits = mapOf("Dip ladder" to 2)), plan.move("Dip ladder")))
    }
    @Test fun aBarLiftIsNeverLighterThanTheBar() {
        val squat = plan.move("Barbell squat"); val s = State(kg = mapOf(squat.name to 20.0))
        assertEquals(25.0, s.copy(bar = 25.0).kgOf(squat), 0.0); assertEquals(20.0, s.copy(bar = 15.0).kgOf(squat), 0.0); assertEquals(15.0, State(bar = 15.0).kgOf(squat), 0.0)
    }
    @Test fun searchFindsNamesAndMuscles() {
        fun find(t: String) = plan.moves.values.filter { it.matches(t) }.map { it.name }
        assertTrue("Barbell squat" in find("SQUAT bar")); assertTrue("Dip ladder" in find("dip")); assertTrue("Pull-up ladder" in find("pull up")); assertTrue(find("abs").all { n -> "abs" in plan.move(n).main || "abs" in n.lowercase() })
        assertTrue(find("zzz").isEmpty())
    }
    @Test fun workoutLengthAddsUpItsParts() {
        for (day in plan.days + Plan.REST) { val i = plan.workout(day, false); val n = r.minutes(i, day); assertTrue("$day $n", n in 20..110 && n % 5 == 0) }
        assertEquals(13, r.minutes("Heavy lift", listOf(Item("Heavy lift", "Barbell squat", 4, 4, 6)), "x"))
    }
    @Test fun undoTakesBackOnlyTheLastSet() {
        val s = r.begin(State(), "Legs + long stretch").let { s -> s.copy(active = s.active!!.copy(at = s.active!!.items.indexOfFirst { it.move == "Barbell squat" })) }
        val one = r.logSet(s, 5, d, 0); val back = r.undo(r.logSet(one, 9, d, 0))
        assertEquals(one.sets, back.sets); assertEquals(one.active, back.active); assertEquals(0L, back.restUntil)
        assertEquals(s, r.undo(s))
    }
    @Test fun aHardSetAtTheLowestStepChangesNothing() {
        for (n in listOf("Handstand ladder", "Dip ladder", "Barbell squat")) { val s = State(hits = mapOf(n to 1)); assertEquals(n, s, r.apply(s, plan.move(n), Advice.DOWN)) }
    }
    @Test fun anOpenPracticeSessionDoesNotCrashTheFirstScreen() {
        val s = r.practise(State(), plan.move("L-sit ladder"), 0)
        assertEquals(emptyList<String>(), r.tired(s, s.active!!.day, d)); assertEquals(emptyList<Item>(), plan.workout(Rules.PRACTICE))
    }
    @Test fun finishedSetsKeepTheirStepWhenTheNextOneChanges() {
        val dip = plan.move("Dip ladder")
        var s = State(active = Active("Triceps + abs", listOf(Item("Heavy lift", dip.name, 1, 20, 30)), 0))
        s = r.close(r.logSet(s, 30, d, 0), Advice.UP)
        assertEquals(1, s.stepOf(dip)); assertEquals(0, s.stepOf(s.active!!.items[0], dip))
    }
    @Test fun textIsReadableInEveryDaysColour() {
        fun check(what: String, a: Color, b: Color) { val (x, y) = listOf(a.luminance(), b.luminance()).sorted(); assertTrue("$what ${(y + .05) / (x + .05)}", (y + .05) / (x + .05) >= 4.5) }
        for (day in plan.days + Plan.REST) {
            for (dark in listOf(false, true)) tones(day, dark).let { t -> check("$day button", t.onMain, t.main); check("$day card", t.onCard, t.card); check("$day link", t.main, t.quiet); check("$day note", if (dark) Color(0xFFC4C6D0) else Color(0xFF44474E), t.card); check("$day chip", t.onCard, t.raised) }
            heroColours(day).forEach { check("$day top card", Color.White, it) }
        }
        for (m in plan.moves.keys) assertTrue(plan.dayOf(m)!! in plan.days + Plan.REST)
    }
    @Test fun practiceJoinsTheWorkoutAndCountsTowardTheNextStep() {
        val sit = plan.move("L-sit ladder")
        var s = r.practise(State(), sit, 0)
        assertEquals(Rules.PRACTICE, s.active!!.day)
        repeat(3) { s = r.logSet(s, 10, d, 0) }
        s = r.finish(r.close(s, reached = true), d)
        assertEquals(1, s.hits[sit.name]); assertTrue(s.sessions.isEmpty()); assertEquals(3, s.sets.size)
        val biceps = r.begin(s, "Biceps + abs")
        val joined = r.practise(biceps, sit, 3)
        assertEquals(biceps.active!!.items.size, joined.active!!.items.size); assertEquals(sit.name, joined.active!!.item.move); assertEquals(15, joined.active!!.item.hi)
        val half = r.logSet(joined, 15, d, 0)
        r.practise(half, sit, 1).active!!.let { assertEquals("changes the open exercise, adds none", half.active!!.items.size, it.items.size); assertEquals(20, it.item.hi); assertEquals(1, it.item.done.size) }
        assertEquals(r.begin(s, "Chest").active!!.items.size + 1, r.practise(r.begin(s, "Chest"), sit, 0).active!!.items.size)
    }
}
