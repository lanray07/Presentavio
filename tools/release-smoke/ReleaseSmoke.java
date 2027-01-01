package com.presentavio.releasetest;

import android.app.Activity;
import android.app.UiAutomation;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.view.FrameMetrics;
import android.view.Window;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.Collections;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.system.Os;
import android.system.OsConstants;
import android.view.WindowManager;
import java.io.*;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Separate test APK. No release dependency on test code, test speech or a debug flag. */
public class ReleaseSmoke extends Instrumentation {
    private boolean measureReader;
    private boolean sustained;
    private boolean exportFrames;

    @Override public void onCreate(Bundle args) {
        measureReader = args != null && "yes".equals(args.getString("reader"));
        sustained = measureReader && "yes".equals(args.getString("sustained"));
        exportFrames = measureReader && !sustained && "yes".equals(args.getString("exportFrames"));
        super.onCreate(args);
        start();
    }

    @Override public void onStart() {
        Bundle report = new Bundle();
        Context target = getTargetContext();
        File work = null;
        Activity screen = null;
        int result = Activity.RESULT_CANCELED;
        try {
            report.putLong("pageBytes", Os.sysconf(OsConstants._SC_PAGESIZE));
            Intent launch = target.getPackageManager().getLaunchIntentForPackage(target.getPackageName());
            screen = startActivitySync(launch);
            waitForIdleSync();
            if ((screen.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE) == 0)
                throw new AssertionError("Expected release screenshot protection");
            if (sustained) {
                // This run measures only scrolling. Avoid unpacking a recognition
                // model and keeping a decoder resident on the low-storage tablet.
                SystemClock.sleep(2500);
                runReader(screen, report);
                result=Activity.RESULT_OK;
                return;
            }
            work = Files.createTempDirectory(target.getCacheDir().toPath(), "release-check").toFile();
            byte[] bytes = new byte[8192];
            File modelDir = null;
            try (ZipInputStream zip = new ZipInputStream(target.getAssets().open("en.zip"))) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    File file = new File(work,entry.getName());
                    if (!file.getCanonicalPath().startsWith(work.getCanonicalPath()+File.separator))
                        throw new IOException("Unexpected ZIP member");
                    if (entry.isDirectory()) continue;
                    file.getParentFile().mkdirs();
                    if (entry.getName().endsWith("am/final.mdl")) modelDir=file.getParentFile().getParentFile();
                    try (OutputStream out = new FileOutputStream(file)) {
                        int n;
                        while ((n=zip.read(bytes))!=-1) out.write(bytes,0,n);
                    }
                }
            }
            if (modelDir==null) throw new IOException("Missing model");
            ClassLoader loader=target.getClassLoader();
            // Resolve the SDK API on device without initializing billing or contacting a client.
            Class<?> service=Class.forName("com.amazon.device.iap.PurchasingService",false,loader);
            service.getMethod("purchase",String.class);
            service.getMethod("getPurchaseUpdates",boolean.class);
            service.getMethod("getUserData");
            service.getMethod("getProductData",java.util.Set.class);
            Class.forName("com.amazon.device.iap.ResponseReceiver",false,loader).getDeclaredMethods();
            report.putString("amazonApi","PASS");
            Class<?> model=loader.loadClass("org.vosk.Model");
            Class<?> recognizer=loader.loadClass("org.vosk.Recognizer");
            StringBuilder decoded=new StringBuilder();
            try (AutoCloseable engine=(AutoCloseable)model.getConstructor(String.class).newInstance(modelDir.getAbsolutePath());
                 AutoCloseable voice=(AutoCloseable)recognizer.getConstructor(model,float.class).newInstance(engine,16000f);
                 DataInputStream in=new DataInputStream(getContext().getAssets().open("sample.wav"))) {
                in.readFully(new byte[44]);
                Method accept=recognizer.getMethod("acceptWaveForm",byte[].class,int.class);
                int n;
                while ((n=in.read(bytes))!=-1) {
                    if ((Boolean)accept.invoke(voice,bytes,n))
                        decoded.append(recognizer.getMethod("getResult").invoke(voice));
                }
                decoded.append(recognizer.getMethod("getFinalResult").invoke(voice));
            }
            if (!decoded.toString().contains("garden")) throw new AssertionError("Speech marker missing");
            if (screen.isFinishing() || screen.isDestroyed()) throw new AssertionError("Activity closed");
            report.putString("speech","PASS");
            if (measureReader) runReader(screen,report);
            result=Activity.RESULT_OK;
        } catch (Throwable problem) {
            report.putString("failure",android.util.Log.getStackTraceString(problem));
        } finally {
            if (screen!=null) screen.finish();
            if (work!=null) clean(work);
            finish(result,report);
        }
    }

    private AccessibilityNodeInfo find(AccessibilityNodeInfo node, String label, int[] field) {
        if (node==null || !"com.presentavio.studio".contentEquals(String.valueOf(node.getPackageName()))) return null;
        if (field!=null && node.isEditable() && --field[0]==0) return node;
        if (field==null && label.equals(String.valueOf(node.getText()))) return node;
        for(int i=0;i<node.getChildCount();i++) {
            AccessibilityNodeInfo found=find(node.getChild(i),label,field);
            if (found!=null) return found;
        }
        return null;
    }

    private boolean scrollForm(AccessibilityNodeInfo node) {
        if (node==null || !"com.presentavio.studio".equals(String.valueOf(node.getPackageName()))) return false;
        if (node.isScrollable() && !node.isEditable() &&
                node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) return true;
        for (int i=0; i<node.getChildCount(); i++)
            if (scrollForm(node.getChild(i))) return true;
        return false;
    }

    protected AccessibilityNodeInfo waitFor(UiAutomation ui, String label) {
        long end=SystemClock.elapsedRealtime()+15000;
        while(SystemClock.elapsedRealtime()<end) {
            AccessibilityNodeInfo node=find(ui.getRootInActiveWindow(),label,label==null ? new int[]{2}:null);
            if(node!=null) return node;
            // Continue is in the first panel. Scrolling while the accessibility
            // tree loads can move it out of view before the first successful read.
            if ("Teleprompter".equals(label) || "Save".equals(label)) {
                scrollForm(ui.getRootInActiveWindow());
                SystemClock.sleep(500);
            }
            SystemClock.sleep(250);
        }
        throw new AssertionError("Missing Presentavio control: "+label);
    }

    protected void click(UiAutomation ui,String label) {
        // Updating the editor asynchronously enables its dependent actions.
        for(int attempt=0;attempt<12;attempt++) {
            AccessibilityNodeInfo target=waitFor(ui,label);
            while(target!=null && "com.presentavio.studio".equals(String.valueOf(target.getPackageName()))) {
                if (target.isEnabled() && target.isClickable() &&
                        target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return;
                target=target.getParent();
            }
            SystemClock.sleep(200);
        }
        throw new AssertionError("Cannot click "+label);
    }

    private void runReader(Activity screen, Bundle report) {
        UiAutomation ui=getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
        click(ui,"Continue");
        click(ui,"New script");
        StringBuilder script=new StringBuilder();
        int sentences = sustained ? 180 : 45;
        for(int i=0;i<sentences;i++) script.append("We will practise a clear introduction and a confident conclusion. ");
        Bundle text=new Bundle();
        text.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,script.toString());
        if (!waitFor(ui,null).performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,text))
            throw new AssertionError("Could not set synthetic script");
        SystemClock.sleep(1000);
        click(ui,"Teleprompter");
        click(ui,"Start");
        waitFor(ui,"Pause");
        SystemClock.sleep(3000);
        Window window=screen.getWindow();
        HandlerThread thread=new HandlerThread("Reader frame timing");
        thread.start();
        ArrayList<Long> times=new ArrayList<>();
        int[] dropped={0};
        ArrayList<Long> samples = new ArrayList<>();
        // Sum per-phase time on slow frames only. Keep instrumentation off the UI thread.
        int[] phases={FrameMetrics.UNKNOWN_DELAY_DURATION, FrameMetrics.INPUT_HANDLING_DURATION,
            FrameMetrics.ANIMATION_DURATION, FrameMetrics.LAYOUT_MEASURE_DURATION,
            FrameMetrics.DRAW_DURATION, FrameMetrics.SYNC_DURATION,
            FrameMetrics.COMMAND_ISSUE_DURATION, FrameMetrics.SWAP_BUFFERS_DURATION};
        long[] slowNs=new long[phases.length];
        long[] previous={0};
        int[] gaps={0};
        Window.OnFrameMetricsAvailableListener listener=(w,metrics,lost)->{
            synchronized(times) {
                long ns=metrics.getMetric(FrameMetrics.TOTAL_DURATION);
                if(ns>0) times.add(ns);
                if(ns>16666667L) {
                    for(int j=0;j<phases.length;j++)
                        slowNs[j]+=Math.max(0,metrics.getMetric(phases[j]));
                }
                if (sustained) {
                    long intended=metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP);
                    if (previous[0]>0 && intended-previous[0]>25000000L) gaps[0]++;
                    previous[0]=intended;
                }
                dropped[0]+=lost;
            }
        };
        try {
            window.addOnFrameMetricsAvailableListener(listener,new Handler(thread.getLooper()));
            for(int i=0;i<3;i++){
                SystemClock.sleep(sustained ? 60000 : 12000);
                synchronized(times){
                    Collections.sort(times);
                    int count=times.size();
                    if (count<50) throw new AssertionError("Only "+count+" frames");
                    if (sustained && (count<3000 || previous[0]<=0))
                        throw new AssertionError("Incomplete sustained measurement");
                    int slow=0;
                    for(long ns:times) if(ns>16666667L) slow++;
                    report.putString("window"+i,"frames="+count+" over16ms="+slow+" p50us="+
                        times.get(count/2)/1000+" p95us="+times.get(count*95/100)/1000+" lost="+dropped[0]+
                        (sustained ? " gaps25ms="+gaps[0] : ""));
                    StringBuilder averages=new StringBuilder();
                    for(int j=0;j<phases.length;j++) {
                        if(j>0) averages.append(",");
                        averages.append(slowNs[j]/Math.max(1,slow)/1000);
                        slowNs[j]=0;
                    }
                    report.putString("slowPhaseUs"+i, averages.toString());
                    if (exportFrames) samples.addAll(times);
                    times.clear();
                    dropped[0]=0;
                    gaps[0]=0;
                }
            }
        } finally {
            window.removeOnFrameMetricsAvailableListener(listener);
            thread.quitSafely();
        }
        click(ui,"Pause");
        waitFor(ui,"Start");
        // Serialize only after playback. Keep timing data out of the app's files.
        if (exportFrames) {
            StringBuilder ns = new StringBuilder();
            for (long sample : samples) {
                if (ns.length() > 0) ns.append(',');
                ns.append(sample);
            }
            report.putString("frameNs", ns.toString());
        }
        report.putString("reader","PASS");
    }

    private static void clean(File path) {
        File[] children=path.listFiles();
        if (children!=null) for(File child:children) clean(child);
        path.delete();
    }
}
