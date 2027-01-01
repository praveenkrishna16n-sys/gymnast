package local.gymnast

import android.app.*
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.*
import android.content.res.ColorStateList
import android.os.*
import android.util.AtomicFile
import android.widget.RemoteViews
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.io.File
import java.time.LocalDate
import java.util.concurrent.Executors

class App : Application() {
    lateinit var plan: Plan; private set
    lateinit var store: Store; private set
    override fun onCreate() {
        super.onCreate()
        fun read(n: String) = assets.open(n).bufferedReader().use { it.readText() }
        plan = Plan(read("plan.json"), read("skills.json"), read("form.json"))
        store = Store(this, plan)
        getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(
            NotificationChannel(REST, "Rest timer", NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null); enableVibration(false); lockscreenVisibility = Notification.VISIBILITY_PUBLIC },
            NotificationChannel(OVER, "Rest is over", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null); vibrationPattern = BUZZ; lockscreenVisibility = Notification.VISIBILITY_PUBLIC },
        ))
    }
    companion object { const val REST = "rest"; const val OVER = "over"; val BUZZ = longArrayOf(0, 300, 150, 300) }
}

/** The one saved file. Every change is written at once, so closing the app never loses a set. */
class Store(private val app: App, val plan: Plan) {
    val rules = Rules(plan)
    private val file = File(app.filesDir, "data.json")
    private val writer = Executors.newSingleThreadExecutor()
    var problem by mutableStateOf<String?>(null)
    var state by mutableStateOf(load()); private set

    private fun load(): State {
        if (!file.exists()) return State()
        return try { State.fromJson(AtomicFile(file).readFully().decodeToString(), plan) } catch (e: Exception) {
            file.copyTo(File(app.filesDir, "data-unreadable-${System.currentTimeMillis()}.json"))
            problem = "Your saved training could not be read, so the app started fresh. The old file is kept on the phone."
            State()
        }
    }
    fun set(change: Rules.(State) -> State) {
        val old = state
        state = rules.change(old)
        val now = state
        writer.execute {
            val f = AtomicFile(file)
            var out: java.io.FileOutputStream? = null
            try { out = f.startWrite(); out.write(now.toJson().encodeToByteArray()); f.finishWrite(out) } catch (e: Exception) {
                out?.let { f.failWrite(it) }
                Handler(Looper.getMainLooper()).post { problem = "The last change could not be saved. Is the phone's storage full?" }
            }
        }
        if (old.restUntil != now.restUntil) Rest.show(app, now, plan)
        if (old.sessions != now.sessions || old.active?.day != now.active?.day) TodayWidget.refresh(app)
    }
}

/** The rest clock outside the app: a counting notification, and an alarm that buzzes when it reaches zero. */
object Rest {
    private fun over(c: Context) = PendingIntent.getBroadcast(c, 1, Intent(c, RestOver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    fun open(c: Context): PendingIntent = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
    fun next(s: State, plan: Plan): String = s.active?.item?.let { i ->
        val m = plan.move(i.move)
        "Next: " + (if (s.loaded(m)) kilos(s.kgOf(m)) + " x " else "") + "${i.hi}${if (m.secsAt(s.stepOf(m))) " s" else ""}, ${m.title}"
    } ?: ""

    fun show(c: Context, s: State, plan: Plan) {
        val alarms = c.getSystemService(AlarmManager::class.java)
        val notes = c.getSystemService(NotificationManager::class.java)
        alarms.cancel(over(c)); notes.cancel(1); notes.cancel(2)
        if (s.restUntil <= System.currentTimeMillis()) return
        if (alarms.canScheduleExactAlarms()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.restUntil, over(c)) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.restUntil, over(c))
        notes.notify(1, Notification.Builder(c, App.REST).setSmallIcon(R.drawable.note).setContentTitle("Rest").setContentText(next(s, plan))
            .setWhen(s.restUntil).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true).setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_STOPWATCH)
            .setTimeoutAfter(s.restUntil - System.currentTimeMillis()).setContentIntent(open(c)).setVisibility(Notification.VISIBILITY_PUBLIC)
            .addExtras(Bundle().apply { putBoolean("android.requestPromotedOngoing", true) }).build()) // Android 16's live notification
    }
}

class RestOver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val app = c.applicationContext as App
        val notes = c.getSystemService(NotificationManager::class.java)
        notes.cancel(1)
        if (app.store.state.active == null) return
        if (MainActivity.visible) c.getSystemService(VibratorManager::class.java).defaultVibrator.vibrate(VibrationEffect.createWaveform(App.BUZZ, -1), VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        else notes.notify(2, Notification.Builder(c, App.OVER).setSmallIcon(R.drawable.note).setContentTitle("Rest is over").setContentText(Rest.next(app.store.state, app.plan))
            .setCategory(Notification.CATEGORY_ALARM).setAutoCancel(true).setTimeoutAfter(120_000).setContentIntent(Rest.open(c)).setVisibility(Notification.VISIBILITY_PUBLIC).build())
    }
}

class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = m.updateAppWidget(ids, view(c))
    companion object {
        fun refresh(c: Context) = AppWidgetManager.getInstance(c).updateAppWidget(ComponentName(c, TodayWidget::class.java), view(c))
        private fun view(c: Context): RemoteViews {
            val app = c.applicationContext as App
            val s = app.store.state
            val day = s.active?.day ?: app.store.rules.nextDay(s, LocalDate.now())
            val items = s.active?.items ?: app.store.rules.workout(s, day)
            val shown = items.filter { !it.flexible }.ifEmpty { items }.sortedByDescending { it.part == "Heavy lift" }.map { app.plan.move(it.move).title }.distinct().take(3)
            return RemoteViews(c.packageName, R.layout.widget).apply {
                setTextViewText(R.id.day, day); setTextViewText(R.id.what, shown.joinToString(", "))
                setTextViewText(R.id.go, if (s.active != null) "Continue" else "Open")
                val hue = if (day == Rules.PRACTICE) app.plan.dayOf(items[0].move)!! else day
                fun paint(id: Int, method: String, pick: (Tones) -> Color) = setColorInt(id, method, pick(tones(hue, false)).toArgb(), pick(tones(hue, true)).toArgb())
                fun fill(id: Int, pick: (Tones) -> Color) = setColorStateList(id, "setBackgroundTintList", ColorStateList.valueOf(pick(tones(hue, false)).toArgb()), ColorStateList.valueOf(pick(tones(hue, true)).toArgb()))
                fill(android.R.id.background) { it.card }; fill(R.id.go) { it.main }; paint(R.id.go, "setTextColor") { it.onMain }; paint(R.id.day, "setTextColor") { it.onCard }
                setOnClickPendingIntent(android.R.id.background, Rest.open(c)); setOnClickPendingIntent(R.id.go, Rest.open(c))
            }
        }
    }
}

fun kilos(kg: Double) = (if (kg % 1.0 == 0.0) kg.toInt().toString() else kg.toString()) + " kg"
