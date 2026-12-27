package com.presentavio.releasetest;

import android.app.Activity;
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
public final class ReleaseSmoke extends Instrumentation {
    @Override public void onCreate(Bundle args) {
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
            result=Activity.RESULT_OK;
        } catch (Throwable problem) {
            report.putString("failure",android.util.Log.getStackTraceString(problem));
        } finally {
            if (screen!=null) screen.finish();
            if (work!=null) clean(work);
            finish(result,report);
        }
    }

    private static void clean(File path) {
        File[] children=path.listFiles();
        if (children!=null) for(File child:children) clean(child);
        path.delete();
    }
}
