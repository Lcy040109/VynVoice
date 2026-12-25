package com.vynvoice.app.core;

import android.app.Application;
import android.content.Intent;
import android.os.Build;
import android.util.Log;
import com.vynvoice.app.CrashActivity;
import java.io.PrintWriter;
import java.io.StringWriter;

public class VynVoiceApp extends Application {
    private static final String TAG = "VynVoice";

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            LogStore.init(this);
        } catch (Throwable ignored) {}

        try {
            String proc = android.os.Build.VERSION.SDK_INT >= 28 ? getProcessName() : "";
            if (proc != null && proc.endsWith(":crash")) {
                return;
            }
        } catch (Throwable ignored) {}

        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                String trace = formatTrace(thread, throwable);
                Log.e(TAG, "Uncaught crash:\n" + trace);
                getSharedPreferences("vynvoice_crash", MODE_PRIVATE)
                        .edit()
                        .putString("last_crash", trace)
                        .commit();
                Intent it = new Intent(this, CrashActivity.class);
                it.putExtra(CrashActivity.EXTRA_TRACE, trace);
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(it);
                try { Thread.sleep(300); } catch (InterruptedException ignored) {}
                android.os.Process.killProcess(android.os.Process.myPid());
                System.exit(10);
            } catch (Throwable ignored) {
                if (prev != null) {
                    prev.uncaughtException(thread, throwable);
                }
            }
        });
    }

    public static String formatTrace(Thread thread, Throwable t) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        pw.println("VynVoice（灵语） Crash Report");
        pw.println("Device: " + Build.MANUFACTURER + " " + Build.MODEL + " | Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        pw.println("Thread: " + (thread != null ? thread.getName() : "unknown"));
        pw.println("----------------------------------------");
        if (t != null) {
            t.printStackTrace(pw);
        }
        pw.flush();
        return sw.toString();
    }
}
