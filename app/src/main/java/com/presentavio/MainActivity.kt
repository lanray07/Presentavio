package com.presentavio

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.lifecycleScope
import java.text.DateFormat
import java.util.Locale
import kotlin.math.*
import kotlinx.coroutines.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    val m: Model by viewModels()
    var engine: TextToSpeech? = null

    private var refresh: Job? = null

    private var studioStarted = false

    override fun onResume() {
        super.onResume()
        if (studioStarted) resumeStudio()
    }

    private fun resumeStudio() {
        m.allowCapture = true
        refresh?.cancel()
        refresh = lifecycleScope.launch {
            m.awaitSettings()
            // Keep store initialization out of the destination's first layout and draw.
            val decor = window.decorView
            suspendCancellableCoroutine<Unit> { continuation ->
                decor.postOnAnimation {
                    decor.post {
                        if (continuation.isActive) continuation.resumeWith(Result.success(Unit))
                    }
                }
            }
            m.store.connect()
        }
    }

    override fun onPause() {
        if (studioStarted) m.allowCapture = false
        refresh?.cancel()
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        if (BuildConfig.DEBUG)
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        if (savedInstanceState != null) {
            startStudio()
            return
        }
        // Attach the native launch view before initializing Room, the model and Compose.
        // Android dispatches this post on attachment. No fixed splash delay.
        val size = (72 * resources.displayMetrics.density).roundToInt()
        val brand = android.widget.FrameLayout(this).apply {
            setBackgroundColor(0xff152c3e.toInt())
            addView(android.widget.ImageView(context).apply { setImageResource(R.drawable.logo) },
                android.widget.FrameLayout.LayoutParams(size, size, android.view.Gravity.CENTER))
        }
        setContentView(brand)
        brand.post { if (!isDestroyed && !isFinishing) startStudio() }
    }

    private fun startStudio() {
        studioStarted = true
        val model = m
        lifecycleScope.launch {
            model.awaitSettings()
            setContent {
                StudioUI(model)
                ReportDrawnWhen { model.libraryReady }
            }
        }
        if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) resumeStudio()
    }

    fun say(text: String) {
        fun play() {
            val v =
                engine?.voices?.firstOrNull {
                    !it.isNetworkConnectionRequired &&
                        it.locale.language == Locale.forLanguageTag(m.speaking).language
                }
            if (v == null) {
                m.message = "Voice service unavailable. Use the buttons instead."
                return
            }
            engine?.voice = v
            engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "prompt")
        }
        if (engine == null) engine = TextToSpeech(this) { runOnUiThread { play() } } else play()
    }

    override fun onStop() {
        if (studioStarted && !isChangingConfigurations) {
            m.capture?.interrupt()
            m.running = false
        }
        engine?.stop()
        super.onStop()
    }

    override fun onDestroy() {
        engine?.shutdown()
        super.onDestroy()
    }
}

val navy = Color(0xff152c3e)
val mint = Color(0xffa7e3cf)
val gold = Color(0xffffc477)
val scenes =
    listOf(
        R.drawable.scene0,
        R.drawable.scene1,
        R.drawable.scene2,
        R.drawable.scene3,
        R.drawable.scene4,
        R.drawable.scene5,
        R.drawable.scene6,
        R.drawable.scene7,
        R.drawable.scene8,
        R.drawable.scene9,
    )
val LocalModel = staticCompositionLocalOf<Model> { error("model") }
val LocalRecordAction = staticCompositionLocalOf<() -> Unit> { {} }
val LocalWide = compositionLocalOf { false }
val shape = RoundedCornerShape(22.dp)

@Composable fun tr(key: String) = LocalModel.current.t(key)

@Composable
fun Art(i: Int, modifier: Modifier = Modifier) {
    Image(painterResource(scenes[i]), null, modifier.clip(shape), contentScale = ContentScale.Crop)
}

@Composable
fun Title(s: String) {
    Text(
        tr(s),
        modifier = Modifier.semantics { heading() },
        fontFamily = FontFamily.Serif,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
fun Label(s: String) {
    Text(tr(s), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
}

@Composable
fun Act(s: String, primary: Boolean = false, enabled: Boolean = true, click: () -> Unit) {
    if (primary)
        Button(click, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr(s)) }
    else
        OutlinedButton(click, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(tr(s))
        }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Actions(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, shape).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
fun Field(label: String, value: String, lines: Int = 1, change: (String) -> Unit) {
    OutlinedTextField(
        value,
        { if (it.length <= 60000) change(it) },
        label = { Text(tr(label)) },
        modifier = Modifier.fillMaxWidth().testTag("field-$label"),
        minLines = lines,
        maxLines = if (label == "Script") 16 else Int.MAX_VALUE,
        singleLine = lines == 1,
        shape = RoundedCornerShape(14.dp),
    )
}

@Composable
fun Option(key: String, label: String) {
    val m = LocalModel.current
    val on = m.get(key) == "1"
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(on, role = Role.Switch) {
            m.put(key, if (it) "1" else "0")
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(tr(label), Modifier.weight(1f))
        Switch(on, null)
    }
}

@Composable
fun Language(key: String) {
    val m = LocalModel.current
    var show by remember { mutableStateOf(false) }
    val l = Locale.forLanguageTag(m.get(key, m.defaultLang))
    Box {
        Act(
            tr(if (key == "ui") "Language" else "Speaking language") + " · " + l.getDisplayName(l)
        ) {
            show = true
        }
        DropdownMenu(show, { show = false }) {
            m.langs.forEach { tag ->
                val loc = Locale.forLanguageTag(tag)
                DropdownMenuItem(
                    { Text(loc.getDisplayName(loc)) },
                    {
                        m.put(key, tag)
                        show = false
                    },
                )
            }
        }
    }
}

fun Model.clock(ms: Long) = String.format(locale, "%02d:%02d", ms / 60000, ms / 1000 % 60)

fun Model.num(n: Number?) =
    n?.let {
        java.text.NumberFormat.getInstance(locale).apply { maximumFractionDigits = 1 }.format(it)
    } ?: "—"

fun Model.date(e: Entry) =
    DateFormat.getDateTimeInstance(2, 3, locale).format(java.util.Date(e.created))

@Composable
fun StudioUI(m: Model) {
    val dark = m.get("dark", if (isSystemInDarkTheme()) "1" else "0") == "1"
    val contrast = m.get("contrast") == "1"
    val colors =
        if (dark)
            darkColorScheme(
                primary = mint,
                background = if (contrast) Color.Black else Color(0xff0d1b26),
                surface = navy,
                onSurface = Color.White,
                onBackground = Color.White,
                onPrimary = navy,
            )
        else
            lightColorScheme(
                primary = if (contrast) Color.Black else Color(0xff14685e),
                background = Color(0xfff6f4ec),
                surface = Color.White,
                onSurface = if (contrast) Color.Black else navy,
                onBackground = navy,
            )
    val act = LocalActivity.current as MainActivity
    val permission =
        rememberLauncherForActivityResult(RequestPermission()) {
            if (it && m.screen in listOf("Speech studio", "Audience", "Teleprompter")) m.start()
            else m.message = "Microphone unavailable. Check permission and try again."
        }
    val record: () -> Unit = {
        act.engine?.stop()
        if (
            act.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
            m.start()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }
    val s = m.screen
    val list by m.entries.collectAsState()
    val scripts = remember(list) { list.filter { it.kind == "script" } }
    val takes = remember(list) { list.filter { it.kind == "take" } }
    val dedicated = s == "Teleprompter" || m.capture != null
    fun back() {
        if (m.capture != null) {
            m.capture?.stop = true
            return
        }
        m.open(
            when (s) {
                "Reports" ->
                    m.previous.takeIf {
                        it in listOf("Review", "Audience", "Practice plans", "Compare", "Insights")
                    } ?: "Insights"
                "Practice plans" -> "Insights"
                "Build a rehearsal" -> "Speech studio"
                "Edit" -> "Scripts"
                "Review",
                "Compare" -> "Insights"
                "Teleprompter",
                "Audience" -> "Speech studio"
                "Premium" -> m.previous.takeUnless { it == "Premium" } ?: "More"
                else -> "Home"
            }
        )
    }
    BackHandler(s != "Home" && s != "Welcome") { back() }
    DisposableEffect(dedicated) {
        act.window.decorView.keepScreenOn = dedicated
        onDispose { act.window.decorView.keepScreenOn = false }
    }
    MaterialTheme(colorScheme = colors) {
        Surface(color = colors.background, modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.safeDrawingPadding()) {
                val scale = LocalDensity.current.fontScale
                val wide =
                    maxWidth >= 760.dp * scale.coerceAtLeast(1f) && maxHeight >= 520.dp * scale
                CompositionLocalProvider(
                    LocalModel provides m,
                    LocalWide provides wide,
                    LocalRecordAction provides record,
                    LocalLayoutDirection provides
                        if (m.locale.language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    val nav = s in tabs
                    val icons = remember(nav) {
                        if (!nav) emptyList() else listOf(
                            Icons.Default.Home,
                            Icons.Default.PlayArrow,
                            Icons.Default.Edit,
                            Icons.Default.DateRange,
                            Icons.Default.MoreVert,
                        )
                    }
                    Column {
                        Row(Modifier.weight(1f)) {
                            if (wide && nav)
                                NavigationRail(
                                    containerColor = colors.surface,
                                    modifier =
                                        Modifier.width(124.dp).verticalScroll(rememberScrollState()),
                                ) {
                                    Image(
                                        painterResource(R.drawable.logo),
                                        null,
                                        Modifier.padding(vertical = 20.dp).size(54.dp).clip(shape),
                                    )
                                    tabs.forEachIndexed { i, k ->
                                        NavigationRailItem(
                                            s == k,
                                            { m.open(k) },
                                            { Icon(icons[i], null) },
                                            label = { Text(m.t(k)) },
                                            modifier = Modifier.padding(vertical = 5.dp),
                                        )
                                    }
                                }
                            if (s == "Teleprompter") Reader(m)
                            else
                                key(s, m.capture != null) {
                                    Column(
                                        Modifier.weight(1f)
                                            .fillMaxHeight()
                                            .verticalScroll(rememberScrollState())
                                            .padding(if (wide) 28.dp else 16.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        if (!nav && s != "Welcome" && s != "" && m.capture == null)
                                            TextButton({ back() }) { Text("‹  " + m.t("Back")) }
                                        if (m.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                                        when {
                                            m.capture != null -> Live(m)
                                            s == "" -> CircularProgressIndicator()
                                            s == "Welcome" -> Welcome(m)
                                            s == "Home" -> Home(m, scripts, takes)
                                            s == "Practise" -> Modes(m)
                                            s == "Scripts" -> Library(m, scripts)
                                            s == "Edit" -> Editor(m)
                                            s == "Insights" -> History(m, takes)
                                            s == "Review" -> Review(m)
                                            s == "Reports" -> ReportStudio(m)
                                            s == "Build a rehearsal" -> Planner(m, list)
                                            s == "Practice plans" -> Plans(m, list)
                                            s == "Audience" && m.simulation != null ->
                                                Simulation(m, m.simulation!!, list)
                                            s == "Compare" -> Compare(m, takes)
                                            s == "Speech studio" || s == "Audience" ->
                                                Practice(m, scripts)
                                            s == "More" -> Settings(m)
                                            s == "Premium" -> Shop(m)
                                            s == "Voice commands" -> Voice(m)
                                        }
                                        Spacer(Modifier.height(24.dp))
                                    }
                                }
                        }
                        if (!wide && nav)
                            NavigationBar(
                                containerColor = colors.surface,
                                windowInsets = WindowInsets(0),
                            ) {
                                tabs.forEachIndexed { i, k ->
                                    NavigationBarItem(
                                        s == k,
                                        { m.open(k) },
                                        { Icon(icons[i], null) },
                                        label = { Text(m.t(k), fontSize = 11.sp, maxLines = 2) },
                                        alwaysShowLabel = scale < 1.4f,
                                        modifier =
                                            Modifier.semantics { contentDescription = m.t(k) },
                                    )
                                }
                            }
                    }
                    if (m.message.isNotEmpty())
                        AlertDialog(
                            { m.message = "" },
                            confirmButton = { Act("Close") { m.message = "" } },
                            text = { Text(m.t(m.message)) },
                        )
                }
            }
        }
    }
}

@Composable
fun Voice(m: Model) {
    val commands =
        listOf("Start rehearsal", "Scripts", "Teleprompter", "Insights", "Audience questions")
    val action: (String) -> Unit = {
        when (it) {
            "Start rehearsal" -> m.open("Speech studio")
            "Audience questions" -> m.open("Audience")
            "Teleprompter" -> m.open(if (m.selected == null) "Scripts" else it)
            else -> m.open(it)
        }
    }
    val launcher =
        rememberLauncherForActivityResult(StartActivityForResult()) { r ->
            val spoken =
                r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            commands.firstOrNull { m.t(it).equals(spoken, true) }?.let(action)
                ?: run { m.message = "No matching command" }
        }
    Title("Voice commands")
    Text(tr("Your system speech service may send speech online. Only use it if you agree."))
    Act("Tap to speak", true) {
        runCatching {
                launcher.launch(
                    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                        )
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, m.locale.toLanguageTag())
                        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                )
            }
            .onFailure { m.message = "Voice service unavailable. Use the buttons instead." }
    }
    Actions { commands.forEach { Act(it) { action(it) } } }
}
