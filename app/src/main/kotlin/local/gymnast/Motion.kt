package local.gymnast

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.launch

// Everything here moves with Compose's animations, which stop when the phone's "remove animations" setting is on.

/** A soft light from above in the colour of the day, over the plain background. */
@Composable fun Modifier.ambient(): Modifier {
    val s = MaterialTheme.colorScheme; val glow = s.primary.copy(alpha = if (isSystemInDarkTheme()) .20f else .13f)
    return background(s.background).drawBehind { drawRect(Brush.radialGradient(listOf(glow, glow.copy(alpha = 0f)), Offset(size.width * .8f, 0f), size.width.coerceAtMost(size.height) * 1.1f)) }
}

/** Keeps a picture of what is drawn here, so glass above it can show it blurred. */
fun Modifier.underGlass(l: GraphicsLayer, on: () -> Boolean) = drawWithContent { if (on()) { l.record { this@drawWithContent.drawContent() }; drawLayer(l) } else drawContent() }
/** Frosted glass: blurred content, a tint that keeps text readable, and a bright edge. */
@Composable fun Modifier.glass(under: GraphicsLayer, shape: Shape): Modifier {
    val blur = rememberGraphicsLayer(); var at by remember { mutableStateOf(Offset.Zero) }
    val tint = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = .78f); val edge = if (isSystemInDarkTheme()) .22f else .9f
    return onGloballyPositioned { at = it.positionInRoot() }.shadow(8.dp, shape).clip(shape).background(MaterialTheme.colorScheme.background).drawBehind {
        val r = 20.dp.toPx()
        blur.renderEffect = BlurEffect(r, r, TileMode.Clamp)
        blur.record { translate(-at.x, -at.y) { drawLayer(under) } }
        drawLayer(blur); drawRect(tint)
    }.border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = edge), Color.White.copy(alpha = edge * .2f))), shape)
}

/** The five tabs on floating glass. The marker glides: its front edge runs ahead and its back edge catches up. */
@Composable fun Dock(tabs: List<Triple<String, String, androidx.compose.ui.graphics.vector.ImageVector>>, at: Int, under: GraphicsLayer, modifier: Modifier, to: (String) -> Unit) {
    val fast by animateFloatAsState(at.toFloat(), spring(.8f, 700f), label = "front"); val slow by animateFloatAsState(at.toFloat(), spring(.85f, 260f), label = "back")
    val s = MaterialTheme.colorScheme; val d = LocalDensity.current
    Box(modifier.fillMaxWidth().background(Brush.verticalGradient(0f to s.background.copy(alpha = 0f), .6f to s.background.copy(alpha = .9f))), Alignment.TopCenter) { Box(Modifier.navigationBarsPadding().padding(16.dp, 8.dp).widthIn(max = 480.dp).fillMaxWidth().height(64.dp).glass(under, CircleShape).drawBehind {
        val w = size.width / tabs.size; val gap = 6.dp.toPx(); val a = minOf(fast, slow) * w + gap; val b = (maxOf(fast, slow) + 1) * w - gap
        drawRoundRect(s.secondaryContainer, Offset(a, gap), Size(b - a, size.height - 2 * gap), CornerRadius(size.height))
    }) {
        Row(Modifier.fillMaxSize().selectableGroup()) { tabs.forEachIndexed { i, (key, name, icon) ->
            val c = if (i == at) s.onSecondaryContainer else s.onSurfaceVariant
            Column(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).selectable(i == at, role = Role.Tab) { to(key) }, Arrangement.Center, Alignment.CenterHorizontally) {
                Icon(icon, null, tint = c)
                // five names side by side fit up to 1.2 times the normal text size
                CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(1.2f))) { Text(name, maxLines = 1, softWrap = false, color = c, style = MaterialTheme.typography.labelMedium) }
            }
        } }
    } }
}

/** The main button. With [progress] it is its own progress bar: the colour fills it from the left. */
@Composable fun Main(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, progress: Float? = null, onClick: () -> Unit) {
    val s = MaterialTheme.colorScheme; val touch = remember { MutableInteractionSource() }; val down by touch.collectIsPressedAsState()
    val fill by animateFloatAsState(progress?.coerceIn(0f, 1f) ?: 1f, spring(.9f, 200f), label = "fill")
    val squash by animateFloatAsState(if (down) .97f else 1f, spring(.5f, 800f), label = "squash")
    val style = MaterialTheme.typography.titleMedium
    Surface(onClick, modifier.fillMaxWidth().heightIn(min = 56.dp).graphicsLayer { scaleX = squash; scaleY = squash }, enabled, CircleShape, if (enabled) s.primaryContainer else s.surfaceContainerHigh, interactionSource = touch) {
        Box(Modifier.heightIn(min = 56.dp), Alignment.Center, propagateMinConstraints = true) {
            Box(contentAlignment = Alignment.Center) { Text(text, Modifier.padding(24.dp, 8.dp), if (enabled) s.onPrimaryContainer else s.onSurface.copy(alpha = .6f), style = style) }
            if (enabled) Box(Modifier.matchParentSize().clearAndSetSemantics {}.drawWithContent { clipRect(right = size.width * fill) { this@drawWithContent.drawContent() } }.background(s.primary), Alignment.Center) { Text(text, Modifier.padding(24.dp, 8.dp), s.onPrimary, style = style) }
        }
    }
}

/** A bar that overshoots a little and settles. */
@Composable fun Fill(part: Float, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(part, spring(.45f, 180f), label = "bar"); val s = MaterialTheme.colorScheme
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val r = CornerRadius(size.height); drawRoundRect(s.surfaceContainerHigh, cornerRadius = r)
        if (p > 0) drawRoundRect(s.primary, size = Size((size.width * p).coerceIn(size.height, size.width), size.height), cornerRadius = r)
    }
}

/** A switch whose thumb squashes while it travels or is held. */
@Composable fun Thumb(on: Boolean, held: Boolean, modifier: Modifier = Modifier) {
    val x by animateFloatAsState(if (on) 1f else 0f, spring(.65f, 380f), label = "thumb"); val hold by animateFloatAsState(if (held) 1f else 0f, spring(.6f, 600f), label = "hold"); val s = MaterialTheme.colorScheme
    Canvas(modifier.size(56.dp, 32.dp)) {
        val t = x.coerceIn(0f, 1f); val squash = maxOf(hold, 4 * t * (1 - t)); val r = CornerRadius(size.height)
        drawRoundRect(lerp(s.surfaceContainerHighest, s.primary, t), cornerRadius = r)
        if (t < 1) { val w = 2.dp.toPx(); drawRoundRect(s.outline.copy(alpha = 1 - t), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), r, style = androidx.compose.ui.graphics.drawscope.Stroke(w)) }
        val w = 22.dp.toPx() + 10.dp.toPx() * squash; val h = 22.dp.toPx() - 4.dp.toPx() * squash; val gap = 5.dp.toPx()
        drawRoundRect(lerp(s.outline, s.onPrimary, t), Offset(lerp(gap, size.width - gap - w, x), (size.height - h) / 2), Size(w, h), CornerRadius(h))
    }
}
@Composable fun Toggle(on: Boolean, label: String, set: (Boolean) -> Unit) {
    val touch = remember { MutableInteractionSource() }; val held by touch.collectIsPressedAsState()
    Box(Modifier.padding(start = 8.dp).size(56.dp, 48.dp).toggleable(on, touch, null, role = Role.Switch, onValueChange = set).semantics { contentDescription = label }, Alignment.Center) { Thumb(on, held) }
}

/** The menu grows out of its own button and shrinks back into it. */
@Composable fun ButtonMenu(items: List<Pair<String, () -> Unit>>) {
    val open = remember { MutableTransitionState(false) }; val s = MaterialTheme.colorScheme
    Box {
        IconButton({ open.targetState = true }, Modifier.size(48.dp)) { Icon(Icons.more, "More") }
        if (open.currentState || open.targetState) Popup(Alignment.TopEnd, onDismissRequest = { open.targetState = false }, properties = PopupProperties(focusable = true)) {
            val grow by rememberTransition(open, "menu").animateFloat({ spring(.78f, 420f) }, "grow") { if (it) 1f else 0f }
            Column(Modifier.graphicsLayer {
                val p = grow.coerceIn(0f, 1f); val b = 48.dp.toPx(); val r = 24.dp.toPx()
                clip = true; shadowElevation = 8.dp.toPx() * p
                shape = object : Shape { override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Rounded(RoundRect(size.width - lerp(b, size.width, p), 0f, size.width, lerp(b, size.height, p), CornerRadius(r))) }
            }.background(s.surfaceContainerHigh).width(IntrinsicSize.Max).padding(vertical = 8.dp).graphicsLayer { alpha = ((grow - .3f) / .7f).coerceIn(0f, 1f) }) {
                items.forEach { (name, act) -> DropdownMenuItem({ Text(name, style = MaterialTheme.typography.bodyLarge) }, { open.targetState = false; act() }, contentPadding = PaddingValues(24.dp, 0.dp)) }
            }
        }
    }
}

/** Drag sideways to turn the picture a little; it springs back when let go. Dragging up and down still scrolls. */
fun Modifier.tilt() = composed {
    val scope = rememberCoroutineScope(); val t = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val home: () -> Unit = { scope.launch { t.animateTo(Offset.Zero, spring(.4f, 180f)) } }
    pointerInput(Unit) { detectHorizontalDragGestures(onDragEnd = home, onDragCancel = home) { c, _ -> c.consume(); val p = c.position; scope.launch { t.snapTo(Offset((p.x / size.width * 2 - 1).coerceIn(-1f, 1f), (p.y / size.height * 2 - 1).coerceIn(-1f, 1f))) } } }
        .graphicsLayer { rotationY = t.value.x * 14; rotationX = -t.value.y * 10; cameraDistance = 12 * density; (1 - .03f * t.value.getDistance().coerceAtMost(1f)).let { scaleX = it; scaleY = it } }
}

/** Stands in for a picture that is still loading, in its place and size, then hands over to it. */
@Composable fun Skeleton(modifier: Modifier) {
    val a by rememberInfiniteTransition("wait").animateFloat(.06f, .16f, infiniteRepeatable(tween(700), RepeatMode.Reverse), "pulse"); val c = MaterialTheme.colorScheme.onSurface
    Canvas(modifier) { drawRoundRect(c.copy(alpha = a), cornerRadius = CornerRadius(16.dp.toPx())) }
}
