package com.presentavio

import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wall-clock benchmark, explicitly opt in on an idle test AVD. */
class FramePacingTest {

    @Test fun continuousScroll() {
        if (InstrumentationRegistry.getArguments().getString("pacing") != "yes") return
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var activity: MainActivity
            scenario.onActivity { activity = it }
            measure(activity)
        }
    }

    private fun measure(activity: MainActivity) {
        val inst = InstrumentationRegistry.getInstrumentation()
        val m = activity.m
        fun waitUntil(ready: () -> Boolean) {
            val limit = SystemClock.elapsedRealtime() + 30000
            while (!ready()) {
                check(SystemClock.elapsedRealtime() < limit)
                Thread.sleep(100)
            }
        }
        waitUntil { m.screen.isNotEmpty() && m.libraryReady }
        val script = "We will practise a clear introduction and a confident conclusion. ".repeat(500)
        val window = activity.window
        val oldSpeed = m.get("speed", "34")
        val thread = HandlerThread("Frame measurements").apply { start() }
        val durations = arrayListOf<Long>()
        var drops = 0
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, lost ->
            val ns = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            synchronized(durations) {
                drops += lost
                if (ns > 0) durations.add(ns)
            }
        }
        try {
            inst.runOnMainSync {
                m.put("ui", "en-GB")
                m.put("speed", "100")
                m.choose(2)
                m.selected = Entry(body = script)
                m.open("Teleprompter")
            }
            Thread.sleep(1500)
            val key = "pos" + m.selected!!.id
            inst.runOnMainSync { m.running = true }
            Thread.sleep(3000)
            window.addOnFrameMetricsAvailableListener(listener, Handler(thread.looper))
            val start = SystemClock.elapsedRealtime()
            repeat(3) { index ->
                Thread.sleep(12000)
                synchronized(durations) {
                    assertTrue("No frames delivered", durations.size > 40)
                    durations.sort()
                    val p50 = durations[durations.size / 2] / 1000
                    val p95 = durations[durations.size * 95 / 100] / 1000
                    val slow = durations.count { it > 16666667 }
                    Log.i("PresentavioFrames","sample=$index frames=${durations.size} over16ms=$slow p50us=$p50 p95us=$p95 lost=$drops")
                    durations.clear()
                    drops = 0
                }
            }
            val elapsed = SystemClock.elapsedRealtime() - start
            inst.runOnMainSync { m.open("Home") }
            waitUntil { m.get(key).isNotEmpty() }
            val distance = m.get(key).toInt()
            Log.i("PresentavioFrames","measuredMs=$elapsed distance=$distance")
            assertTrue("Scroll stalled", distance > 2700)
        } finally {
            window.removeOnFrameMetricsAvailableListener(listener)
            thread.quitSafely()
            inst.runOnMainSync {
                m.running = false
                m.put("speed", oldSpeed)
            }
        }
    }
}
