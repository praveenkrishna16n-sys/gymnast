package local.gymnast

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/** Every training day has its own colour, used wherever the day or one of its moves appears. */
private val HUES = mapOf("Chest" to 22, "Triceps + abs" to 52, "Back" to 258, "Biceps + abs" to 305, "Shoulders" to 200, "Legs + long stretch" to 148, Plan.REST to 350)

/** OkLCh: the same lightness looks equally light in every hue, so text stays readable on all of them. CoreTest checks it. */
fun tone(light: Float, strength: Float, hue: Int): Color = Math.toRadians(hue.toDouble()).let { Color(light, strength * cos(it).toFloat(), strength * sin(it).toFloat(), 1f, ColorSpaces.Oklab).convert(ColorSpaces.Srgb) }

class Tones(val main: Color, val onMain: Color, val card: Color, val onCard: Color, val quiet: Color, val raised: Color)
fun tones(day: String, dark: Boolean) = HUES.getValue(day).let { h ->
    if (dark) Tones(tone(.82f, .10f, h), tone(.28f, .08f, h), tone(.34f, .07f, h), tone(.93f, .045f, h), tone(.26f, .025f, h), tone(.32f, .035f, h))
    else Tones(tone(.50f, .15f, h), Color.White, tone(.92f, .05f, h), tone(.28f, .09f, h), tone(.955f, .022f, h), tone(.90f, .035f, h))
}
/** Both ends carry white text. */
fun heroColours(day: String) = HUES.getValue(day).let { listOf(tone(.50f, .15f, it), tone(.47f, .15f, it + 35)) }

private val LocalDay = staticCompositionLocalOf<String?> { null }
val LocalWallpaper = staticCompositionLocalOf { false }

/** Gives everything inside the colour of [day]. Wallpaper colours, when chosen, win. */
@Composable fun Tint(day: String?, content: @Composable () -> Unit) {
    val t = if (day !in HUES || LocalWallpaper.current) null else tones(day!!, isSystemInDarkTheme()); val s = MaterialTheme.colorScheme
    // always the same wrapping, so what is inside keeps its state and animations when the day changes
    CompositionLocalProvider(LocalDay provides if (t == null) LocalDay.current else day) {
        MaterialTheme(if (t == null) s else s.copy(
            primary = t.main, onPrimary = t.onMain, primaryContainer = t.card, onPrimaryContainer = t.onCard, secondaryContainer = t.raised, onSecondaryContainer = t.onCard,
            surfaceContainer = t.quiet, surfaceContainerHigh = t.raised, surfaceContainerHighest = t.raised,
        ), content = content)
    }
}
/** The colour of a day outside its own [Tint]: the week strip, the calendar. */
@Composable fun dayColour(day: String?): Color = if (day !in HUES || LocalWallpaper.current) MaterialTheme.colorScheme.primary else tones(day!!, isSystemInDarkTheme()).main

/** Today's opening picture: it reaches all edges, lit from behind the body. [top] is the height of the status bar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun BigHero(title: String, over: String, facts: List<String>, clip: String, top: androidx.compose.ui.unit.Dp, modifier: Modifier, onClick: () -> Unit) {
    val day = LocalDay.current; val s = MaterialTheme.colorScheme; val ink = if (day != null) Color.White else s.onPrimary
    val ends = day?.let { heroColours(it) } ?: listOf(s.primary, s.primary)
    val words: @Composable () -> Unit = {
        Text(over, color = ink, style = MaterialTheme.typography.labelLarge)
        Text(title, Modifier.semantics { heading() }, ink, style = MaterialTheme.typography.displaySmall)
        FlowRow(Modifier.padding(top = 16.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) { facts.forEach {
            // dark glass under white text, light glass under dark text: the words only gain contrast
            val glass = if (ink.luminance() > .5f) Color.Black else Color.White
            Text(it, Modifier.background(glass.copy(alpha = .16f), CircleShape).border(1.dp, ink.copy(alpha = .28f), CircleShape).padding(12.dp, 6.dp), ink, style = MaterialTheme.typography.labelLarge)
        } }
    }
    val body: @Composable (Modifier) -> Unit = { m -> Clip(clip, m.tilt().drawBehind { drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = .62f), Color.White.copy(alpha = .22f), Color.Transparent), radius = size.minDimension * .72f), Offset(-size.width, -size.height), Size(size.width * 3, size.height * 3)) }, tappable = false) }
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)).background(Brush.linearGradient(ends)).clickable(onClickLabel = "See the whole day", onClick = onClick).padding(24.dp, top + 8.dp, 24.dp, 24.dp)) {
        if (wide) Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { words() }; body(Modifier.size(160.dp)) }
        else Column(Modifier.fillMaxWidth()) { body(Modifier.align(Alignment.CenterHorizontally).size(208.dp)); Spacer(Modifier.height(8.dp)); words() }
    }
}

/** The big coloured card at the top of a page. */
@Composable fun Hero(title: String, sub: String?, over: String? = null, clip: String? = null, onClick: (() -> Unit)? = null) {
    val day = LocalDay.current; val s = MaterialTheme.colorScheme
    val back = day?.let { Brush.linearGradient(heroColours(it)) } ?: SolidColor(s.primary)
    CompositionLocalProvider(LocalContentColor provides if (day != null) Color.White else s.onPrimary) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(back).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (over != null) Text(over, style = MaterialTheme.typography.labelLarge)
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
                if (sub != null) Text(sub, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge)
            }
            if (clip != null) Surface(shape = RoundedCornerShape(24.dp), color = s.primaryContainer) { Clip(clip, Modifier.size(116.dp).padding(4.dp), tappable = false) }
        }
    }
}
