package com.presentavio

import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import kotlin.math.*
import kotlinx.coroutines.*

@Composable
fun Live(m: Model) {
    val cap = m.capture ?: return
    if (m.preparingReader) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Label("Preparing model")
        Act("Cancel") {
            cap.discard = true
            cap.stop = true
        }
        return
    }
    val data by cap.meter.collectAsState()
    val state by cap.playback.collectAsState()
    val paused = state != CaptureState.RECORDING
    val waiting = state == CaptureState.WAITING_FOR_FOCUS
    // Keep meter changes in the progress drawing phase. Only recompose the clocks per second.
    val seconds by remember(cap) { derivedStateOf { data.first / 1000 } }
    val remaining = (m.seconds - seconds) * 1000L
    Actions {
        Text(
            when {
                waiting -> tr("Paused while another app uses audio")
                paused -> tr("Paused")
                else -> tr("Recording")
            },
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color =
                if (paused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Bold,
        )
        Text(m.clock(seconds * 1000L), fontSize = 26.sp)
        Text((if (remaining < 0) "+" else "−") + m.clock(abs(remaining)))
    }
    LinearProgressIndicator(
        progress = { if (paused) 0f else sqrt(data.second / 255f) },
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = m.t("Volume") },
    )
    Actions {
        Act(if (paused) "Resume" else "Pause", enabled = !waiting) { cap.togglePause() }
        Act("Finish and save", true) { cap.stop = true }
        Act("Cancel") {
            cap.discard = true
            cap.stop = true
        }
    }
    if (m.screen != "Teleprompter") {
        Title(if (m.screen == "Audience") m.simulation?.prompt ?: m.prompt else m.exercise)
        Text(m.selected?.body.orEmpty(), fontSize = 24.sp, lineHeight = 36.sp)
    }
}

@Composable
fun ReaderToggle(label: String, on: Boolean, click: () -> Unit) {
    val color = if (on) ButtonDefaults.buttonColors() else ButtonDefaults.outlinedButtonColors()
    OutlinedButton(
        click,
        colors = color,
        modifier =
            Modifier.heightIn(min = 48.dp).semantics {
                role = Role.Switch
                toggleableState = androidx.compose.ui.state.ToggleableState(on)
            },
    ) {
        Text(tr(label))
    }
}

@Composable
private fun ReaderClock(m: Model, active: State<Long>, target: Long, countdown: Boolean) {
    // The clock shares a horizontally scrollable row with every playback control.
    // Isolate its display list and resize only when the minute field grows.
    val locale = m.locale
    val formatter = remember(locale) { ReaderTimestamp(locale) }
    val total = remember(target, formatter) { formatter.format(target) }
    val label by remember(active, target, countdown, locale) {
        derivedStateOf {
            val time = active.value
            val shown = if (countdown) abs(target - time) else time
            androidx.compose.ui.text.AnnotatedString(formatter.format(shown) + " / " + total)
        }
    }
    val digits by remember(active, target, countdown, locale) {
        derivedStateOf { label.length }
    }
    val fontSize = with(LocalDensity.current) { 16.sp.toPx() }
    val paint = remember(fontSize, locale) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textSize = fontSize
            textLocale = locale
            typeface = android.graphics.Typeface.MONOSPACE
        }
    }
    val width = remember(paint, digits) {
        // Reserve the widest localized glyph, including fonts used for Arabic digits.
        val widest = (0..9).maxOf { paint.measureText(String.format(locale, "%d", it)) }
        ceil(widest * (digits - 5) + paint.measureText(":: / ")).toInt()
    }
    val normal = MaterialTheme.colorScheme.primary.toArgb()
    val overtime = MaterialTheme.colorScheme.error.toArgb()
    Canvas(
        Modifier.size(with(LocalDensity.current) { width.toDp() },
            with(LocalDensity.current) { 24.sp.toDp() })
            .graphicsLayer()
            .semantics { text = label }
    ) {
        paint.color = if (active.value > target) overtime else normal
        val baseline = (size.height - paint.ascent() - paint.descent()) / 2
        drawContext.canvas.nativeCanvas.drawText(label.text, 0f, baseline, paint)
    }
}

// Resolve the text anchor only when a layout changes or Android saves the activity.
// Scrolling itself needs neither a snapshotFlow collector nor a line lookup per pixel.
private class ReaderPosition(val character: Int = -1, val inset: Float = 0f) {
    var lines: TextLayoutResult? = null
    var density = 1f

    fun at(y: Int): ReaderPosition {
        val text = lines ?: return this
        val top = y - 80 * density
        val line = text.getLineForVerticalPosition(top.coerceAtLeast(0f))
        return ReaderPosition(text.getLineStart(line), (top - text.getLineTop(line)) / density)
    }
}

// Pre-layout localized phase labels so warning and overtime transitions only
// redraw this label. They must not remeasure the moving script or controls.
@Composable
private fun ReaderPhase(phase: State<String>) {
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current.copy(
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
    val labels = listOf("Within target", "Approaching target", "Target reached", "Over target")
    val translations = labels.map { tr(it) }
    val layouts = remember(measurer, style, translations) {
        labels.zip(translations).associate { (key, value) ->
            key to measurer.measure(value, style = style, softWrap = false)
        }
    }
    val density = LocalDensity.current
    Canvas(
        Modifier.size(
            with(density) { layouts.values.maxOf { it.size.width }.toDp() },
            with(density) { layouts.values.maxOf { it.size.height }.toDp() },
        ).semantics {
            text = layouts.getValue(phase.value).layoutInput.text
            liveRegion = LiveRegionMode.Polite
        }
    ) {
        val label = layouts.getValue(phase.value)
        val x = if (layoutDirection == LayoutDirection.Rtl) size.width - label.size.width else 0f
        drawText(label, topLeft = androidx.compose.ui.geometry.Offset(x, 0f))
    }
}

// Only this label needs to recompose when a planned rehearsal ticks.
@Composable
private fun SectionClock(parts: List<Part>, active: State<Long>, locale: java.util.Locale) {
    val times = remember(parts) { parts.map { it.seconds } }
    val ends = remember(times) { times.runningFold(0L) { end, seconds -> end + seconds * 1000L } }
    val formatter = remember(locale) { ReaderTimestamp(locale) }
    val elapsed = active.value
    val index = currentSection(times, elapsed)
    val remaining = (ends[index + 1] - elapsed).coerceAtLeast(0L)
    Text(parts[index].title + " · " + formatter.format(remaining))
}

@Composable
fun Reader(m: Model) {
    val e = m.selected
    val scroll = rememberScrollState()
    val fractionalOffset = remember(scroll) { mutableFloatStateOf(0f) }
    var speed by rememberSaveable { mutableFloatStateOf(m.get("speed", "34").toFloat()) }
    var font by rememberSaveable { mutableFloatStateOf(m.get("font", "34").toFloat()) }
    var mirror by rememberSaveable { mutableStateOf(false) }
    var options by rememberSaveable { mutableStateOf(false) }
    val clock = rememberSaveable(saver = ReaderTime.saver) { ReaderTime() }
    val density = LocalDensity.current.density
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var spacing by rememberSaveable { mutableFloatStateOf(m.get("spacing", "1.48").toFloat()) }
    var guide by rememberSaveable { mutableFloatStateOf(m.get("guide", "0.45").toFloat()) }
    var margin by rememberSaveable { mutableFloatStateOf(m.get("margin", "28").toFloat()) }
    var height by remember { mutableIntStateOf(0) }
    val align = m.alignment
    val dragging by scroll.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(align, dragging, layout) {
        val lines = layout
        if (align != null && lines != null && !dragging) {
            val line =
                lines.getLineForVerticalPosition(
                    (scroll.value + height * guide - 80 * density).coerceAtLeast(0f)
                )
            align.reposition(if (scroll.value == 0) 0 else lines.getLineStart(line))
        }
    }
    LaunchedEffect(m.match) {
        val lines = layout
        if (
            align != null &&
                lines != null &&
                !dragging &&
                m.match >= 0 &&
                m.match < lines.layoutInput.text.length
        ) {
            val offset =
                lines.getLineTop(lines.getLineForOffset(m.match)) + 80 * density - height * guide
            if (offset > scroll.value) {
                if (m.get("reduce") == "1") scroll.scrollTo(offset.toInt())
                else scroll.animateScrollTo(offset.toInt())
            }
        }
    }

    val prep = if (m.mode == 7) (m.get("prep").toLongOrNull() ?: 30L) * 1000L else 0L
    var extra by rememberSaveable { mutableIntStateOf(0) }
    var timingOptions by rememberSaveable { mutableStateOf(false) }
    val countDown = m.get("countdown") == "1"
    val target = (m.seconds + extra) * 1000L
    val active = remember(prep) { derivedStateOf { (clock.displayMillis - prep).coerceAtLeast(0L) } }
    val preparing by remember(prep) { derivedStateOf { clock.displayMillis < prep } }
    val started = clock.started
    val warning = m.get("warning", "15").toIntOrNull() ?: 15
    val phase = remember(active, target, warning) {
        derivedStateOf { timerState(active.value, target, warning) }
    }
    val view = LocalView.current
    var alerted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(phase) {
        snapshotFlow { phase.value }.collect { state ->
            if ((state == "Target reached" || state == "Over target") && !alerted && m.capture == null) {
                alerted = true
                if (m.get("vibrate") == "1")
                    view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                if (m.get("beep") == "1") view.playSoundEffect(android.view.SoundEffectConstants.CLICK)
            }
        }
    }
    val segments = remember(e?.meta) { e?.parts().orEmpty() }
    val capturePaused = m.capture?.playback?.collectAsState()?.value?.let {
        it != CaptureState.RECORDING
    } ?: false
    val running = m.running && !capturePaused
    val window = LocalActivity.current?.window
    val fire = android.os.Build.MANUFACTURER.equals("Amazon", ignoreCase = true)
    val reducedMotion = m.get("reduce") == "1"
    val pacing = remember(window, running, align, e?.id, reducedMotion) {
        if (running && e != null && align == null && window != null && (fire || !reducedMotion))
            ReaderBufferPacing(view.display?.refreshRate ?: 60f) else null
    }
    // verticalScroll already places its content in a layer. Attach a second
    // layer only when we actually have subpixel travel to display.
    var useFractionalLayer by remember(pacing) { mutableStateOf(false) }
    DisposableEffect(window, pacing) {
        if (window == null || pacing == null) return@DisposableEffect onDispose {}
        // Both the listener and automatic scroll run on the main thread.
        // Keep the measurements local and outside Compose snapshot state.
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            val wasInterpolating = pacing.interpolate
            val duration = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            // Only Fire's queue recovery uses the command and swap timings.
            if (fire) {
                pacing.observe(
                    metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP),
                    duration,
                    metrics.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION),
                    metrics.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION),
                )
            } else pacing.observeDuration(duration)
            if (!reducedMotion && wasInterpolating != pacing.interpolate) {
                useFractionalLayer = pacing.interpolate
            }
        }
        window.addOnFrameMetricsAvailableListener(listener, android.os.Handler(android.os.Looper.getMainLooper()))
        onDispose { window.removeOnFrameMetricsAvailableListener(listener) }
    }
    LaunchedEffect(running, align, prep, e?.id, pacing) {
        if (running) {
            val origin = SystemClock.elapsedRealtime() - clock.millis
            // Show and lay out the status row before continuous playback begins.
            // Keep the timer anchored to Start, including this initial layout.
            if (fire && pacing != null && clock.millis == 0L && prep == 0L) {
                clock.millis = 1L
                withFrameNanos { }
                delay(34)
            }
            // Keep a single scroll mutation until a gesture takes priority. A drag cancels
            // only the child, so hands-free scrolling can resume when the gesture finishes.
            while (isActive) {
                if (e == null || clock.millis < prep || align != null) {
                    delay(50)
                    clock.millis = SystemClock.elapsedRealtime() - origin
                    continue
                }
                if (scroll.isScrollInProgress || !scroll.canScrollForward) {
                    delay(50)
                    clock.millis = SystemClock.elapsedRealtime() - origin
                    continue
                }
                launch {
                    scroll.scroll {
                        var previous = withFrameNanos { it }
                        var nextTick = previous
                        val motion = ReaderMotion()
                        try {
                            while (isActive && scroll.canScrollForward) {
                                val frame = withFrameNanos { it }
                                val delta = motion.step(frame - previous)
                                previous = frame
                                // Avoid invalidating timer observers on every display refresh.
                                if (frame >= nextTick) {
                                    clock.millis = SystemClock.elapsedRealtime() - origin
                                    nextTick = frame + 50_000_000L
                                }
                                val rate = speed * density
                                val travel = pacing?.travelNanos(frame, delta, rate) ?: delta
                                val pixels = motion.advance(rate, travel)
                                if (pixels > 0) scrollBy(pixels.toFloat())
                                if (useFractionalLayer) fractionalOffset.floatValue = motion.fractionalPixels
                                // Simply skipping scrollBy still schedules a frame through
                                // Compose. Give the renderer two refreshes to drain.
                                // ReaderMotion spreads deferred travel over eight frames.
                                if (fire && pacing?.yieldRefresh(frame) == true) {
                                    delay(34)
                                } else if (pacing != null && travel > 0L) {
                                    val idle = pacing.idleMillis(rate, System.nanoTime())
                                    if (idle > 0L) delay(idle)
                                }
                            }
                        } finally {
                            // A drag, pause or restart returns control to the integer scroll state.
                            fractionalOffset.floatValue = 0f
                        }
                    }
                }.join()
            }
        }
    }
    val key = "pos" + e?.id
    // Pixel scroll alone loses the current sentence when a rotation changes line wrapping.
    val positionSaver = remember(scroll) {
        listSaver<ReaderPosition, Any>(
            save = { it.at(scroll.value).let { anchor -> listOf(anchor.character, anchor.inset) } },
            restore = { ReaderPosition(it[0] as Int, it[1] as Float) },
        )
    }
    val position = rememberSaveable(e?.id, saver = positionSaver) { ReaderPosition() }
    LaunchedEffect(e?.id, layout, density) {
        val lines = layout ?: return@LaunchedEffect
        if (e == null) return@LaunchedEffect
        val anchor = position.at(scroll.value)
        val y =
            if (anchor.character < 0) m.get(key, "0").toIntOrNull() ?: 0
            else {
                val line = lines.getLineForOffset(anchor.character.coerceAtMost(e.body.length))
                (80 * density + lines.getLineTop(line) + anchor.inset * density).roundToInt()
            }
        position.lines = lines
        position.density = density
        scroll.scrollTo(y.coerceAtLeast(0))
    }
    DisposableEffect(e?.id) { onDispose { if (e != null) m.put(key, scroll.value.toString()) } }
    Column(
        Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (m.capture != null)
            Column(Modifier.weight(0.75f, fill = false).verticalScroll(rememberScrollState())) {
                Live(m)
            }
        // The toolbar and phase change much less often than the moving script. Keep
        // the layer outside horizontalScroll so it covers only the viewport.
        val controls = if (running && e != null && align == null)
            Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        else Modifier
        Column(controls, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (m.capture == null) Act("Back") { m.open("Speech studio") }
                if (align == null) Act(if (running) "Pause" else "Start", true, !capturePaused) { m.running = !running }
                ReaderClock(m, active, target, countDown)
                val scope = rememberCoroutineScope()
                Act("Restart") {
                    align?.reposition(0)
                    m.match = -1
                    clock.millis = 0
                    extra = 0
                    alerted = false
                    m.running = false
                    scope.launch { scroll.scrollTo(0) }
                }
                if (e != null) ReaderToggle("Options", options) { options = !options }
                if (e != null && m.capture == null && m.followReady())
                    ReaderToggle("Follow while recording", m.get("follow") == "1") {
                        m.put("follow", if (m.get("follow") == "1") "0" else "1")
                    }
                if (align != null) Label("Follow while recording")
                if (m.capture == null) Act("Record", click = LocalRecordAction.current)
                ReaderToggle("Rehearsal timer", timingOptions) { timingOptions = !timingOptions }
            }
            if ((started || segments.isNotEmpty()) && align == null) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (preparing) Label("Preparation")
                    else if (segments.isEmpty()) ReaderPhase(phase)
                    else Box(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) { Label(phase.value) }
                    if (segments.isNotEmpty()) SectionClock(segments, active, m.locale)
                }
            }
        }
        if (timingOptions) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Act(if (countDown) "Count up" else "Countdown") {
                    m.put("countdown", if (countDown) "0" else "1")
                }
                Act("Add 30 seconds") {
                    extra += 30
                    alerted = false
                }
                Box(Modifier.width(190.dp)) {
                    Field("Warning in seconds", m.get("warning", "15")) {
                        if (it.isBlank() || it.toIntOrNull() in 0..600) m.put("warning", it)
                    }
                }
                listOf("beep" to "Sound alert", "vibrate" to "Vibration").forEach { (key, label) ->
                    ReaderToggle(label, m.get(key) == "1") {
                        m.put(key, if (m.get(key) == "1") "0" else "1")
                    }
                }
            }
        }
        if (options) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(tr("Line spacing"), Modifier.clearAndSetSemantics {})
                Slider(
                    spacing,
                    { spacing = it },
                    Modifier.width(134.dp).semantics {
                        contentDescription = m.t("Line spacing")
                        stateDescription = m.num(spacing)
                    },
                    valueRange = 1.1f..2.1f,
                    onValueChangeFinished = { m.put("spacing", spacing.toString()) },
                )
                Text(tr("Reading guide"), Modifier.clearAndSetSemantics {})
                Slider(
                    guide,
                    { guide = it },
                    Modifier.width(134.dp).semantics {
                        contentDescription = m.t("Reading guide")
                        stateDescription = java.text.NumberFormat.getPercentInstance(m.locale).format(guide)
                    },
                    valueRange = 0.1f..0.85f,
                    onValueChangeFinished = { m.put("guide", guide.toString()) },
                )
                Text(tr("Side margins"), Modifier.clearAndSetSemantics {})
                Slider(
                    margin,
                    { margin = it },
                    Modifier.width(134.dp).semantics {
                        contentDescription = m.t("Side margins")
                        stateDescription = m.num(margin)
                    },
                    valueRange = 8f..80f,
                    onValueChangeFinished = { m.put("margin", margin.toString()) },
                )
            }

            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(tr("Speed"), Modifier.clearAndSetSemantics {})
                Slider(
                    speed,
                    { speed = it },
                    Modifier.width(134.dp).semantics {
                        contentDescription = m.t("Speed")
                        stateDescription = m.num(speed)
                    },
                    valueRange = 5f..130f,
                    onValueChangeFinished = { m.put("speed", speed.toString()) },
                )
                Text(tr("Text size"), Modifier.clearAndSetSemantics {})
                Slider(
                    font,
                    { font = it },
                    Modifier.width(134.dp).semantics {
                        contentDescription = m.t("Text size")
                        stateDescription = m.num(font)
                    },
                    valueRange = 18f..74f,
                    onValueChangeFinished = { m.put("font", font.toString()) },
                )
                ReaderToggle("Mirror", mirror) { mirror = !mirror }
            }
        }
        Box(
            Modifier.weight(1f)
                .fillMaxWidth()
                .testTag("reader-page")
                .onSizeChanged { height = it.height }
                // The scroll container already clips the moving text. Use a solid
                // rectangle so the GPU need not mask the whole viewport each frame.
                .then(
                    if (e == null) Modifier.background(navy, shape).clip(shape)
                    else Modifier.background(navy)
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (preparing) {
                Text(m.clock(prep - clock.displayMillis), fontSize = 72.sp, color = gold)
            } else if (e == null)
                Text(
                    m.clock(if (countDown) abs(target - active.value) else active.value),
                    fontSize = 72.sp,
                    color = if (active.value > target) gold else mint,
                )
            else {
                val playbackActions = if (align == null && m.capture == null) {
                    listOf(CustomAccessibilityAction(tr(if (running) "Pause" else "Start")) {
                        m.running = !running
                        true
                    })
                } else emptyList()
                Text(
                    e.body,
                    Modifier.fillMaxSize()
                        .then(if (mirror) Modifier.graphicsLayer(scaleX = -1f) else Modifier)
                        .semantics { customActions = playbackActions }
                        .verticalScroll(scroll)
                        .then(
                            if (useFractionalLayer)
                                Modifier.graphicsLayer { translationY = -fractionalOffset.floatValue }
                            else Modifier
                        )
                        .padding(horizontal = margin.dp, vertical = 80.dp),
                    fontSize = font.sp,
                    lineHeight = (font * spacing).sp,
                    onTextLayout = { layout = it },
                    color = Color.White,
                )
                Box(
                    Modifier.align(Alignment.TopCenter)
                        .offset { IntOffset(0, (height * guide).roundToInt()) }
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(gold.copy(alpha = .45f))
                )
            }
        }
    }
}
