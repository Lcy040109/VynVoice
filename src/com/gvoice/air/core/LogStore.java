package com.gvoice.air.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

public final class LogStore {
    private static final String TAG = "GVoiceAir";
    private static final String PREF = "gvoice_air_logs";
    private static final String KEY_LINES = "lines";
    private static final int MAX_LINES = 60;

    public interface Listener {
        void onLogUpdated();
    }

    private static final Object LOCK = new Object();
    private static final List<String> LINES = new ArrayList<>();
    private static final CopyOnWriteArrayList<Listener> LISTENERS = new CopyOnWriteArrayList<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile Context appCtx;
    private static volatile boolean loaded = false;

    private LogStore() {}

    public static void init(Context ctx) {
        if (ctx == null) return;
        appCtx = ctx.getApplicationContext();
        synchronized (LOCK) {
            if (loaded) return;
            loaded = true;
            try {
                SharedPreferences sp = appCtx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
                String raw = sp.getString(KEY_LINES, "");
                if (raw != null && !raw.isEmpty()) {
                    String[] parts = raw.split("\n");
                    for (String p : parts) {
                        if (!p.trim().isEmpty()) LINES.add(p);
                    }
                    trimLocked();
                }
            } catch (Throwable ignored) {}
        }
    }

    public static void info(String msg) {
        append("I", msg);
        Log.i(TAG, msg);
    }

    public static void ok(String msg) {
        append("OK", msg);
        Log.i(TAG, "[OK] " + msg);
    }

    public static void warn(String msg) {
        append("W", msg);
        Log.w(TAG, msg);
    }

    public static void err(String msg) {
        append("E", msg);
        Log.e(TAG, msg);
    }

    private static void append(String level, String msg) {
        String ts = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        String line = ts + " [" + level + "] " + (msg == null ? "" : msg.replace('\n', ' '));
        synchronized (LOCK) {
            LINES.add(0, line);
            trimLocked();
            persistLocked();
        }
        MAIN.post(() -> {
            for (Listener l : LISTENERS) {
                try { l.onLogUpdated(); } catch (Throwable ignored) {}
            }
        });
    }

    private static void trimLocked() {
        while (LINES.size() > MAX_LINES) {
            LINES.remove(LINES.size() - 1);
        }
    }

    private static void persistLocked() {
        if (appCtx == null) return;
        try {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < LINES.size(); i++) {
                if (i > 0) sb.append('\n');
                sb.append(LINES.get(i));
            }
            appCtx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                    .edit().putString(KEY_LINES, sb.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static List<String> snapshot() {
        synchronized (LOCK) {
            return new ArrayList<>(LINES);
        }
    }

    public static String asText() {
        List<String> list = snapshot();
        if (list.isEmpty()) return "暂无运行日志，点击上方按钮即可实测 Google 语音或圈选搜索。";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(list.get(i));
        }
        return sb.toString();
    }

    public static void clear() {
        synchronized (LOCK) {
            LINES.clear();
            persistLocked();
        }
        MAIN.post(() -> {
            for (Listener l : LISTENERS) {
                try { l.onLogUpdated(); } catch (Throwable ignored) {}
            }
        });
    }

    public static void addListener(Listener l) {
        if (l != null) LISTENERS.addIfAbsent(l);
    }

    public static void removeListener(Listener l) {
        if (l != null) LISTENERS.remove(l);
    }
}
