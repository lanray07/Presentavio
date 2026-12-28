package com.presentavio

import android.os.SystemClock
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
    var paused by remember { mutableStateOf(cap.paused) }
    // Keep meter changes in the progress drawing phase. Only recompose the clocks per second.
    val seconds by remember(cap) { derivedStateOf { data.first / 1000 } }
    val remaining = (m.seconds - seconds) * 1000L
    Actions {
        Text(
            if (paused) Tr("Paused") else Tr("Recording"),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color =
                if (paused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Bold,
        )
        Text(m.clock(seconds * 1000L), fontSize = 26.sp)
        Text((if (remaining < 0) "+" else "−") + m.clock(abs(remaining)))
    }
    LinearProgressIndicator(
        progress = { sqrt(data.second / 255f) },
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = m.t("Volume") },
    )
    Actions {
        Act(if (paused) "Resume" else "Pause") {
            paused = !paused
            cap.paused = paused
        }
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
            Modifier.semantics {
                role = Role.Switch
                toggleableState = androidx.compose.ui.state.ToggleableState(on)
            },
    ) {
        Text(Tr(label))
    }
}

@Composable
private fun ReaderClock(m: Model, active: State<Long>, target: Long, countdown: Boolean) {
    val time = active.value
    val total = remember(target, m.locale) { m.clock(target) }
    Text(
        m.clock(if (countdown) abs(target - time) else time) + " / " + total,
        color =
            if (time > target) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.primary,
    )
}

@Composable
fun Reader(m: Model) {
    val e = m.selected
    val scroll = rememberScrollState()
    var speed by rememberSaveable { mutableFloatStateOf(m.get("speed", "34").toFloat()) }
    var font by rememberSaveable { mutableFloatStateOf(m.get("font", "34").toFloat()) }
    var mirror by rememberSaveable { mutableStateOf(false) }
    var options by rememberSaveable { mutableStateOf(false) }
    val clock = rememberSaveable { mutableLongStateOf(0) }
    // Preserve millisecond timing for pause and restart without invalidating the whole reader
    // on every vsync. All cues and formatted labels use integer seconds.
    val elapsed by remember { derivedStateOf { clock.longValue / 1000 * 1000 } }
    val density = LocalDensity.current.density
    var layout by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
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
    val active = remember(prep) { derivedStateOf { (elapsed - prep).coerceAtLeast(0L) } }
    val preparing by remember(prep) { derivedStateOf { elapsed < prep } }
    val started by remember { derivedStateOf { clock.longValue > 0 } }
    val warning = m.get("warning", "15").toIntOrNull() ?: 15
    val state by remember(active, target, warning) {
        derivedStateOf { timerState(active.value, target, warning) }
    }
    val view = LocalView.current
    var alerted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (state in listOf("Target reached", "Over target") && !alerted && m.capture == null) {
            alerted = true
            if (m.get("vibrate") == "1")
                view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            if (m.get("beep") == "1") view.playSoundEffect(android.view.SoundEffectConstants.CLICK)
        }
    }
    val segments = remember(e?.meta) { e?.parts().orEmpty() }
    val running = m.running
    LaunchedEffect(running, align, prep, e?.id) {
        if (running) {
            val origin = SystemClock.elapsedRealtime() - clock.longValue
            // Keep a single scroll mutation until a gesture takes priority. A drag cancels
            // only the child, so hands-free scrolling can resume when the gesture finishes.
            while (isActive) {
                if (e == null || clock.longValue < prep || align != null) {
                    delay(50)
                    clock.longValue = SystemClock.elapsedRealtime() - origin
                    continue
                }
                if (scroll.isScrollInProgress) {
                    delay(50)
                    clock.longValue = SystemClock.elapsedRealtime() - origin
                    continue
                }
                launch {
                    scroll.scroll {
                        var previous = withFrameNanos { it }
                        while (isActive) {
                            val frame = withFrameNanos { it }
                            val delta = (frame - previous).coerceIn(0L, 100_000_000L)
                            previous = frame
                            clock.longValue = SystemClock.elapsedRealtime() - origin
                            scrollBy(speed * density * delta / 1_000_000_000f)
                        }
                    }
                }.join()
            }
        }
    }
    val key = "pos" + e?.id
    // Pixel scroll alone loses the current sentence when a rotation changes line wrapping.
    var firstCharacter by rememberSaveable(e?.id) { mutableIntStateOf(-1) }
    var lineInset by rememberSaveable(e?.id) { mutableFloatStateOf(0f) }
    LaunchedEffect(e?.id, layout) {
        val lines = layout ?: return@LaunchedEffect
        if (e == null) return@LaunchedEffect
        val padding = 80 * density
        val position =
            if (firstCharacter < 0) m.get(key, "0").toIntOrNull() ?: 0
            else {
                val line = lines.getLineForOffset(firstCharacter.coerceAtMost(e.body.length))
                (padding + lines.getLineTop(line) + lineInset * density).roundToInt()
            }
        scroll.scrollTo(position.coerceAtLeast(0))
        snapshotFlow { scroll.value }.collect { y ->
            val top = y - padding
            val line = lines.getLineForVerticalPosition(top.coerceAtLeast(0f))
            firstCharacter = lines.getLineStart(line)
            lineInset = (top - lines.getLineTop(line)) / density
        }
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
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (m.capture == null) Act("Back") { m.open("Speech studio") }
            if (align == null) Act(if (running) "Pause" else "Start", true) { m.running = !running }
            ReaderClock(m, active, target, countDown)
            val scope = rememberCoroutineScope()
            Act("Restart") {
                align?.reposition(0)
                m.match = -1
                clock.longValue = 0
                extra = 0
                alerted = false
                m.running = false
                scope.launch { scroll.scrollTo(0) }
            }
            if (e != null) Act("Options") { options = !options }
            if (e != null && m.capture == null && m.followReady())
                ReaderToggle("Follow while recording", m.get("follow") == "1") {
                    m.put("follow", if (m.get("follow") == "1") "0" else "1")
                }
            if (align != null) Label("Follow while recording")
            if (m.capture == null) Act("Record", click = RecordAction.current)
            Act("Rehearsal timer", timingOptions) { timingOptions = !timingOptions }
        }
        if ((started || segments.isNotEmpty()) && align == null) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Label(if (preparing) "Preparation" else state)
                if (segments.isNotEmpty()) {
                    val activeMs = active.value
                    val current = currentSection(segments.map { it.seconds }, activeMs)
                    Text(
                        segments[current].title +
                            " · " +
                            m.clock(
                                segments.take(current + 1).sumOf { it.seconds } * 1000L -
                                    activeMs.coerceAtMost(
                                        segments.take(current + 1).sumOf { it.seconds } * 1000L
                                    )
                            )
                    )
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
                Act(Tr("Extend") + " +30 s") {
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
                Text(Tr("Line spacing"))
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
                Text(Tr("Reading guide"))
                Slider(
                    guide,
                    { guide = it },
                    Modifier.width(134.dp).semantics {
                        contentDescription = m.t("Reading guide")
                        stateDescription = m.num(guide)
                    },
                    valueRange = 0.1f..0.85f,
                    onValueChangeFinished = { m.put("guide", guide.toString()) },
                )
                Text(Tr("Side margins"))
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
                Text(Tr("Speed"))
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
                Text(Tr("Text size"))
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
                .background(navy, shape)
                .clip(shape),
            contentAlignment = Alignment.Center,
        ) {
            if (preparing) {
                Text(m.clock(prep - elapsed), fontSize = 72.sp, color = gold)
            } else if (e == null)
                Text(
                    m.clock(if (countDown) abs(target - active.value) else active.value),
                    fontSize = 72.sp,
                    color = if (active.value > target) gold else mint,
                )
            else {
                Text(
                    e.body,
                    Modifier.fillMaxSize()
                        .graphicsLayer { scaleX = if (mirror) -1f else 1f }
                        .verticalScroll(scroll)
                        .graphicsLayer()
                        .padding(horizontal = margin.dp, vertical = 80.dp),
                    fontSize = font.sp,
                    lineHeight = (font * spacing).sp,
                    onTextLayout = { layout = it },
                    color = Color.White,
                )
                Box(
                    Modifier.align(Alignment.TopCenter)
                        .offset(y = (height * guide / density).dp)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(gold.copy(alpha = .45f))
                )
            }
        }
    }
}
