package local.gymnast

import android.content.Context
import android.content.res.Configuration
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.provider.Settings
import android.widget.ImageView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

private val Light = lightColorScheme(
    primary = Color(0xFF2B5EA7), onPrimary = Color.White, primaryContainer = Color(0xFFD6E3FF), onPrimaryContainer = Color(0xFF001B3D), secondary = Color(0xFF555F71), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDAE2F9), onSecondaryContainer = Color(0xFF131C2B), tertiary = Color(0xFF7A5900), onTertiary = Color.White, tertiaryContainer = Color(0xFFFFDEA3), onTertiaryContainer = Color(0xFF261900),
    background = Color(0xFFF9F9FF), onBackground = Color(0xFF191C20), surface = Color(0xFFF9F9FF), onSurface = Color(0xFF191C20), surfaceVariant = Color(0xFFE4E5EC), onSurfaceVariant = Color(0xFF44474E),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF3F3FA), surfaceContainer = Color(0xFFEEEEF5), surfaceContainerHigh = Color(0xFFE4E5EC), surfaceContainerHighest = Color(0xFFDEDFE6), outline = Color(0xFF74777F), outlineVariant = Color(0xFFC4C6D0),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFA9C7FF), onPrimary = Color(0xFF003063), primaryContainer = Color(0xFF07458D), onPrimaryContainer = Color(0xFFD6E3FF), secondary = Color(0xFFBDC7DC), onSecondary = Color(0xFF273141),
    secondaryContainer = Color(0xFF3E4759), onSecondaryContainer = Color(0xFFDAE2F9), tertiary = Color(0xFFF3BE4B), onTertiary = Color(0xFF402D00), tertiaryContainer = Color(0xFF5D4200), onTertiaryContainer = Color(0xFFFFDEA3),
    background = Color(0xFF111318), onBackground = Color(0xFFE2E2E9), surface = Color(0xFF111318), onSurface = Color(0xFFE2E2E9), surfaceVariant = Color(0xFF2B2D32), onSurfaceVariant = Color(0xFFC4C6D0),
    surfaceContainerLowest = Color(0xFF0C0E13), surfaceContainerLow = Color(0xFF191C20), surfaceContainer = Color(0xFF1D2024), surfaceContainerHigh = Color(0xFF2B2D32), surfaceContainerHighest = Color(0xFF36383D), outline = Color(0xFF8E9099), outlineVariant = Color(0xFF44474E),
)

private fun type(size: Int, line: Int, w: FontWeight = FontWeight.Normal, tight: Double = 0.0) = TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = w, letterSpacing = tight.sp)
private val Type = Typography(displaySmall = type(36, 40, FontWeight.Bold, -.5), headlineMedium = type(28, 32, FontWeight.Bold, -.25), titleLarge = type(22, 28, FontWeight.SemiBold), titleMedium = type(18, 24, FontWeight.SemiBold),
    titleSmall = type(14, 20, FontWeight.SemiBold), bodyLarge = type(16, 24), bodyMedium = type(14, 20), labelLarge = type(14, 20, FontWeight.SemiBold), labelMedium = type(12, 16, FontWeight.Medium))

@Composable fun Theme(wallpaper: Boolean, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val c = LocalContext.current
    CompositionLocalProvider(LocalWallpaper provides wallpaper) { MaterialTheme(if (wallpaper) (if (dark) dynamicDarkColorScheme(c) else dynamicLightColorScheme(c)) else if (dark) Dark else Light, typography = Type, content = content) }
}
val missing @Composable get() = if (isSystemInDarkTheme()) Color(0xFF9A7318) else Color(0xFFF0BF5C)
val soft @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val wide @Composable get() = LocalConfiguration.current.let { it.orientation == Configuration.ORIENTATION_LANDSCAPE && it.screenWidthDp >= 560 }

private fun icon(d: String) = lazy { ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    .addPath(addPathNodes(d), stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build() }
object Icons {
    val skills by icon("M5 20v-5h5v-5h5V5h4"); val today by icon("M4 11 12 4l8 7v9H4z"); val week by icon("M4 6h16v14H4zM4 10h16M8 3v4M16 3v4")
    val library by icon("M5 4v16M10 4v16M15 5l4 15"); val progress by icon("M4 20V12M10 20V5M16 20v-9M21 20H3"); val back by icon("M20 12H4M11 5l-7 7 7 7"); val close by icon("M6 6l12 12M18 6L6 18")
    val more by icon("M12 5v.01M12 12v.01M12 19v.01"); val check by icon("M5 13l5 5L20 7"); val search by icon("M4 10.5a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0M15.5 15.5L20 20"); val settings by icon("M4 7h10M18 7h2M4 17h2M10 17h10M14 7a2 2 0 1 0 4 0a2 2 0 1 0 -4 0M6 17a2 2 0 1 0 4 0a2 2 0 1 0 -4 0")
}

fun slug(n: String) = n.lowercase().replace(Regex("[^a-z0-9]+"), "-")
fun cap(t: String) = t.replaceFirstChar { it.uppercase() }
/** The date the screens show. Read again whenever the app comes back, which may be the next morning. */
var today: LocalDate by mutableStateOf(LocalDate.now())
val Context.app get() = applicationContext as App
private fun still(c: Context) = Settings.Global.getFloat(c.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** Two at a time: a long list would otherwise unpack all its pictures at once, and that memory does not come back. */
private val decoding = Dispatchers.IO.limitedParallelism(2)

/** The moving body. With "remove animations" on, it shows the end position and moves only after a tap. Small ones in lists never move: dozens at once take 300 MB. */
@Composable fun Clip(name: String, modifier: Modifier = Modifier, tappable: Boolean = true, moving: Boolean = true) {
    val c = LocalContext.current
    val still = remember { !moving || still(c) }
    var play by remember(name) { mutableStateOf(!still) }
    val picture by produceState<Drawable?>(null, name, play) {
        value = withContext(decoding) {
            runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(c.assets, (if (play) "clips/" else "ends/") + slug(name) + ".webp")) { d, _, _ -> if (!moving) d.setTargetSampleSize(2) } }.getOrNull()
        }
    }
    DisposableEffect(picture) { val a = picture as? AnimatedImageDrawable; a?.start(); onDispose { a?.stop() } }
    val seen by animateFloatAsState(if (picture == null) 0f else 1f, label = "seen")
    Box(modifier.then(if (still && tappable) Modifier.clickable(onClickLabel = if (play) "Stop" else "Play") { play = !play } else Modifier).semantics { contentDescription = if (moving) "$name, moving picture" else name; role = Role.Image }) {
        if (picture == null) Skeleton(Modifier.matchParentSize())
        AndroidView({ ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER; importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO } }, Modifier.fillMaxSize().graphicsLayer { alpha = seen }) { it.setImageDrawable(picture) }
    }
}
@Composable fun ClipBox(name: String, modifier: Modifier) {
    val s = MaterialTheme.colorScheme
    Surface(modifier.tilt(), RoundedCornerShape(24.dp), s.primaryContainer) { Clip(name, Modifier.background(Brush.radialGradient(listOf(s.surface.copy(alpha = .7f), Color.Transparent))).fillMaxSize().padding(8.dp)) }
}

@Composable fun Box20(modifier: Modifier = Modifier, warm: Boolean = false, bright: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val s = MaterialTheme.colorScheme
    val color = if (warm) s.tertiaryContainer else if (bright) s.primaryContainer else s.surfaceContainer
    val inside: @Composable () -> Unit = { Column(Modifier.padding(16.dp), content = content) }
    if (onClick == null) Surface(modifier.fillMaxWidth(), RoundedCornerShape(24.dp), color, content = inside) else Surface(onClick, modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = color, content = inside)
}
@Composable fun Second(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    FilledTonalButton(onClick, modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 16.dp)) { Text(text) }
@Composable fun Head(t: String, sub: String? = null, modifier: Modifier = Modifier) = Column(modifier) {
    Text(t, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
    if (sub != null) Text(sub, color = soft)
}
@Composable fun Sub(t: String, modifier: Modifier = Modifier) = Text(t, modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
@Composable fun Tag(t: String, strong: Boolean) = Surface(shape = RoundedCornerShape(8.dp), color = if (strong) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
    border = if (strong) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) { Text(cap(t), Modifier.padding(12.dp, 8.dp), style = MaterialTheme.typography.labelLarge) }
@OptIn(ExperimentalLayoutApi::class)
@Composable fun Tags(main: List<String>, helps: List<String> = emptyList()) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { main.forEach { Tag(it, true) }; helps.forEach { Tag(it, false) } }
@Composable fun Line(title: String, sub: String?, end: String? = null, first: Boolean = false, clip: String? = null, onClick: (() -> Unit)? = null) {
    if (!first) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row((if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        if (clip != null) Clip(clip, Modifier.size(64.dp), tappable = false, moving = false)
        Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.bodyLarge); if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = soft) }
        if (end != null) Text(end, style = MaterialTheme.typography.bodyMedium, color = soft)
    }
}
/** A number to read from two metres away. Its size does not follow the font setting, because it is already huge. */
@Composable fun Huge(t: String, size: Dp = 96.dp, modifier: Modifier = Modifier) = with(LocalDensity.current) {
    Text(t, modifier, maxLines = 1, softWrap = false, style = TextStyle(fontSize = size.toSp(), lineHeight = size.toSp(), fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"))
}
@Composable fun Stepper(label: String, value: String, less: () -> Unit, more: () -> Unit, modifier: Modifier = Modifier) = Row(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    FilledTonalIconButton(less, Modifier.size(48.dp).semantics { contentDescription = "Less, $label" }) { Text("\u2212", fontSize = 22.sp) }
    Text(value, Modifier.widthIn(min = 56.dp).semantics { liveRegion = LiveRegionMode.Polite }, textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    FilledTonalIconButton(more, Modifier.size(48.dp).semantics { contentDescription = "More, $label" }) { Text("+", fontSize = 22.sp) }
}
@Composable fun Ring(part: Float, color: Color, width: Dp, modifier: Modifier) {
    val back = MaterialTheme.colorScheme.surfaceContainerHigh; val part by animateFloatAsState(part, spring(.6f, 120f), label = "ring")
    Canvas(modifier) {
        val w = width.toPx(); val o = androidx.compose.ui.geometry.Offset(w / 2, w / 2); val z = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
        drawArc(back, 0f, 360f, false, o, z, style = Stroke(w))
        if (part > 0) drawArc(color, -90f, 360f * part.coerceAtMost(1f), false, o, z, style = Stroke(w, cap = StrokeCap.Round))
    }
}
/** The bar with its plates, drawn from the middle outward: the biggest plate sits closest to the hands. */
@Composable fun Bar(plates: List<Double>, modifier: Modifier = Modifier) {
    val s = MaterialTheme.colorScheme
    Canvas(modifier.fillMaxWidth().height(72.dp).semantics { contentDescription = if (plates.isEmpty()) "Empty bar" else "Each side: " + plates.joinToString(", ") { kilos(it) } }) {
        val u = size.width / 296f; val mid = size.height / 2
        fun part(x: Float, w: Float, h: Float, c: Color) = drawRoundRect(c, androidx.compose.ui.geometry.Offset(x * u, mid - h / 2), androidx.compose.ui.geometry.Size(w * u, h), androidx.compose.ui.geometry.CornerRadius(3 * u))
        part(0f, 296f, 6.dp.toPx(), s.outline)
        part(74f, 5f, 16.dp.toPx(), s.outline); part(217f, 5f, 16.dp.toPx(), s.outline)
        val step = minOf(13f, 70f / plates.size.coerceAtLeast(1))
        plates.forEachIndexed { i, p ->
            val h = size.height * (0.4f + 0.6f * (p.toFloat() / 25f).coerceAtMost(1f))
            val c = if (p >= 15) s.primary else if (p >= 5) s.tertiary else s.secondary
            part(73 - (i + 1) * step, step - 2, h, c); part(225 + i * step, step - 2, h, c)
        }
    }
}
@Composable fun Plates(plates: List<Double>) { Spacer(Modifier.height(8.dp)); Bar(plates); Text(if (plates.isEmpty()) "Empty bar" else "Each side: " + plates.joinToString(" + ") { kilos(it).removeSuffix(" kg") }, color = soft) }
/** Title bar, scrolling middle and one pinned button. Sideways, [left] stands beside the rest. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Page(title: String, onBack: () -> Unit, close: Boolean = false, actions: @Composable RowScope.() -> Unit = {}, bottom: (@Composable ColumnScope.() -> Unit)? = null, left: (@Composable (Modifier) -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) = Scaffold(Modifier.ambient(), containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground,
    topBar = { TopAppBar({ Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium) }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent), expandedHeight = if (wide) 48.dp else 64.dp, actions = actions,
        navigationIcon = { IconButton(onBack) { Icon(if (close) Icons.close else Icons.back, if (close) "Close" else "Back") } }) },
    contentWindowInsets = WindowInsets.safeDrawing,
) { pad ->
    val scroll = rememberScrollState()
    val middle: @Composable (Modifier) -> Unit = { m ->
        Column(m.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(scroll).padding(16.dp, 0.dp, 16.dp, 16.dp), Arrangement.spacedBy(16.dp)) { if (left != null && !wide) left(Modifier.fillMaxWidth().height((LocalConfiguration.current.screenHeightDp * .27f).dp)); body() }
            if (bottom != null) Column(Modifier.padding(16.dp, 8.dp, 16.dp, 16.dp), Arrangement.spacedBy(8.dp), content = bottom)
        }
    }
    if (left != null && wide) Row(Modifier.padding(pad)) { left(Modifier.weight(.8f).fillMaxHeight().padding(16.dp, 0.dp, 0.dp, 12.dp)); middle(Modifier.weight(1f)) } else middle(Modifier.padding(pad))
}
