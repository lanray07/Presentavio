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
    val remaining = m.seconds * 1000L - data.first
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            if (paused) Tr("Paused") else "●  " + Tr("Recording"),
            color =
                if (paused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Bold,
        )
        Text(m.clock(data.first.toLong()), fontSize = 26.sp)
        Text((if (remaining < 0) "+" else "−") + m.clock(abs(remaining)))
    }
    LinearProgressIndicator(
        progress = { sqrt(data.second / 255f) },
        modifier = Modifier.fillMaxWidth(),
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
        Title(if (m.screen == "Audience") m.prompt else m.exercise)
        Text(m.selected?.body.orEmpty(), fontSize = 24.sp, lineHeight = 36.sp)
    }
}

@Composable
fun Reader(m: Model) {
    val e = m.selected
    val scroll = rememberScrollState()
    var speed by rememberSaveable { mutableFloatStateOf(m.get("speed", "34").toFloat()) }
    var font by rememberSaveable { mutableFloatStateOf(m.get("font", "34").toFloat()) }
    var mirror by rememberSaveable { mutableStateOf(false) }
    var options by rememberSaveable { mutableStateOf(false) }
    var elapsed by rememberSaveable { mutableLongStateOf(0) }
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
    val running = m.running
    LaunchedEffect(running, align) {
        if (running) {
            var last = SystemClock.elapsedRealtime()
            while (isActive) {
                withFrameNanos {}
                val now = SystemClock.elapsedRealtime()
                elapsed += now - last
                if (elapsed >= prep && e != null && align == null && !scroll.isScrollInProgress)
                    scroll.scrollBy(speed * density * (now - last).coerceAtMost(100) / 1000)
                last = now
            }
        }
    }
    val key = "pos" + e?.id
    LaunchedEffect(e?.id) { if (e != null) scroll.scrollTo(m.get(key, "0").toInt()) }
    DisposableEffect(e?.id) { onDispose { if (e != null) m.put(key, scroll.value.toString()) } }
    Column(
        Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (m.capture != null) Live(m)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (m.capture == null) Act("Back") { m.open("Speech studio") }
            if (align == null) Act(if (running) "Pause" else "Start", true) { m.running = !running }
            Text(
                m.clock((elapsed - prep).coerceAtLeast(0L)) + " / " + m.clock(m.seconds * 1000L),
                color =
                    if (elapsed - prep > m.seconds * 1000L) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
            )
            val scope = rememberCoroutineScope()
            Act("Restart") {
                align?.reposition(0)
                m.match = -1
                elapsed = 0
                m.running = false
                scope.launch { scroll.scrollTo(0) }
            }
            if (e != null) Act("Options") { options = !options }
            if (e != null && m.capture == null && m.followReady())
                Act("Follow while recording", m.get("follow") == "1") {
                    m.put("follow", if (m.get("follow") == "1") "0" else "1")
                }
            if (align != null) Label("Follow while recording")
            if (m.capture == null) Act("Record", click = RecordAction.current)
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
                    Modifier.width(134.dp),
                    valueRange = 1.1f..2.1f,
                    onValueChangeFinished = { m.put("spacing", spacing.toString()) },
                )
                Text(Tr("Reading guide"))
                Slider(
                    guide,
                    { guide = it },
                    Modifier.width(134.dp),
                    valueRange = 0.1f..0.85f,
                    onValueChangeFinished = { m.put("guide", guide.toString()) },
                )
                Text("↔")
                Slider(
                    margin,
                    { margin = it },
                    Modifier.width(134.dp),
                    valueRange = 8f..80f,
                    onValueChangeFinished = { m.put("margin", margin.toString()) },
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Tr("Speed"))
                Slider(
                    speed,
                    { speed = it },
                    Modifier.weight(1f),
                    valueRange = 5f..130f,
                    onValueChangeFinished = { m.put("speed", speed.toString()) },
                )
                Text(Tr("Text size"))
                Slider(
                    font,
                    { font = it },
                    Modifier.weight(1f),
                    valueRange = 18f..74f,
                    onValueChangeFinished = { m.put("font", font.toString()) },
                )
                Act("Mirror", mirror) { mirror = !mirror }
            }
        }
        Box(
            Modifier.weight(1f)
                .fillMaxWidth()
                .onSizeChanged { height = it.height }
                .background(navy, shape)
                .clip(shape),
            contentAlignment = Alignment.Center,
        ) {
            if (elapsed < prep) {
                Text(m.clock(prep - elapsed), fontSize = 72.sp, color = gold)
            } else if (e == null)
                Text(
                    m.clock(elapsed - prep),
                    fontSize = 72.sp,
                    color = if (elapsed - prep > m.seconds * 1000L) gold else mint,
                )
            else {
                Text(
                    e.body,
                    Modifier.fillMaxSize()
                        .graphicsLayer { scaleX = if (mirror) -1f else 1f }
                        .verticalScroll(scroll)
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
