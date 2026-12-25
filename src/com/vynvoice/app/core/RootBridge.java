package com.vynvoice.app.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * 轻量免依赖 Root (UID 0) 执行桥：
 * 自动兼容 Magisk / KernelSU / APatch / 常规 su，全异步超时可控，绝不阻塞主线程。
 */
public final class RootBridge {

    public static final class ExecResult {
        public final boolean ok;
        public final int exitCode;
        public final String stdout;
        public final String stderr;

        public ExecResult(boolean ok, int exitCode, String stdout, String stderr) {
            this.ok = ok;
            this.exitCode = exitCode;
            this.stdout = stdout == null ? "" : stdout.trim();
            this.stderr = stderr == null ? "" : stderr.trim();
        }

        public String summary() {
            if (!stdout.isEmpty()) return stdout;
            if (!stderr.isEmpty()) return stderr;
            return "exit=" + exitCode;
        }
    }

    private static final String[] SU_PATHS = {
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/debug_ramdisk/su",
            "/vendor/bin/su",
            "/su/bin/su",
            "/data/adb/ksu/bin/su",
            "/data/adb/ap/bin/su",
            "/data/adb/magisk/magisk"
    };

    private static volatile Boolean cachedGranted = null;
    private static volatile String cachedManagerLabel = "";
    private static volatile String cachedSuBin = "su";

    private RootBridge() {}

    /**
     * 快速无交互检测系统是否存在 su 二进制或常见 Root 管理器路径（可用于 UI 预展示）。
     */
    public static boolean hasSuBinary() {
        for (String p : SU_PATHS) {
            try {
                File f = new File(p);
                if (f.exists()) {
                    if (p.endsWith("/su")) cachedSuBin = p;
                    return true;
                }
            } catch (Throwable ignored) {}
        }
        String pathEnv = System.getenv("PATH");
        if (pathEnv != null) {
            for (String dir : pathEnv.split(":")) {
                if (dir == null || dir.isEmpty()) continue;
                try {
                    File f = new File(dir, "su");
                    if (f.exists()) {
                        cachedSuBin = f.getAbsolutePath();
                        return true;
                    }
                } catch (Throwable ignored) {}
            }
        }
        return false;
    }

    public static boolean isGrantedCached() {
        return Boolean.TRUE.equals(cachedGranted);
    }

    public static String getManagerLabel() {
        return cachedManagerLabel;
    }

    public static String getResolvedSuBin() {
        if (cachedSuBin != null && !cachedSuBin.equals("su") && new File(cachedSuBin).exists()) {
            return cachedSuBin;
        }
        hasSuBinary();
        return (cachedSuBin != null && new File(cachedSuBin).exists()) ? cachedSuBin : "su";
    }

    public static void clearCache() {
        cachedGranted = null;
        cachedManagerLabel = "";
    }

    /**
     * 主动申请并校验 UID 0 Root 权限（务必在后台线程调用）。
     */
    public static synchronized boolean checkAndRequestRoot() {
        ExecResult r = execRoot("id; "
                + "if [ -d /data/adb/ksu ] || command -v ksud >/dev/null 2>&1; then echo MGR=KernelSU; "
                + "elif [ -d /data/adb/ap ] || command -v apd >/dev/null 2>&1; then echo MGR=APatch; "
                + "elif [ -d /data/adb/magisk ] || command -v magisk >/dev/null 2>&1; then echo MGR=Magisk; "
                + "else echo MGR=su; fi", 6000);
        boolean ok = r.ok && r.stdout.contains("uid=0");
        cachedGranted = ok;
        if (ok) {
            String mgr = "su (UID 0)";
            for (String line : r.stdout.split("\n")) {
                if (line.startsWith("MGR=")) {
                    mgr = line.substring(4).trim() + " (UID 0)";
                    break;
                }
            }
            cachedManagerLabel = mgr;
        } else {
            cachedManagerLabel = "";
        }
        return ok;
    }

    /**
     * 通过 su 执行单条或多条 shell 命令（严格超时保护，防止授权弹窗或命令挂死）。
     */
    public static ExecResult execRoot(String shellCmd, long timeoutMs) {
        if (shellCmd == null || shellCmd.trim().isEmpty()) {
            return new ExecResult(false, -1, "", "空命令");
        }
        Process proc = null;
        try {
            String bin = (cachedSuBin != null && new File(cachedSuBin).exists()) ? cachedSuBin : "su";
            ProcessBuilder pb = new ProcessBuilder(bin);
            proc = pb.start();

            final ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
            final ByteArrayOutputStream errBuf = new ByteArrayOutputStream();
            final InputStream in = proc.getInputStream();
            final InputStream err = proc.getErrorStream();

            Thread tOut = new Thread(() -> drain(in, outBuf), "gv-su-out");
            Thread tErr = new Thread(() -> drain(err, errBuf), "gv-su-err");
            tOut.setDaemon(true);
            tErr.setDaemon(true);
            tOut.start();
            tErr.start();

            OutputStream os = proc.getOutputStream();
            os.write((shellCmd + "\nexit $?\n").getBytes(StandardCharsets.UTF_8));
            os.flush();
            try { os.close(); } catch (Throwable ignored) {}

            boolean finished = proc.waitFor(Math.max(800L, timeoutMs), TimeUnit.MILLISECONDS);
            if (!finished) {
                try { proc.destroyForcibly(); } catch (Throwable ignored) {}
                return new ExecResult(false, -2, outBuf.toString(StandardCharsets.UTF_8.name()), "Root 执行超时或授权未响应");
            }
            int code = proc.exitValue();
            try { tOut.join(400); } catch (InterruptedException ignored) {}
            try { tErr.join(400); } catch (InterruptedException ignored) {}
            String stdout = new String(outBuf.toByteArray(), StandardCharsets.UTF_8);
            String stderr = new String(errBuf.toByteArray(), StandardCharsets.UTF_8);
            if (code == 0 && stdout.contains("uid=0")) {
                cachedGranted = true;
            }
            return new ExecResult(code == 0, code, stdout, stderr);
        } catch (Throwable e) {
            if (e instanceof java.io.IOException) {
                cachedGranted = false;
            }
            return new ExecResult(false, -1, "", e.getClass().getSimpleName() + ": " + e.getMessage());
        } finally {
            if (proc != null) {
                try { proc.destroy(); } catch (Throwable ignored) {}
            }
        }
    }

    private static void drain(InputStream in, ByteArrayOutputStream dst) {
        if (in == null) return;
        try {
            byte[] buf = new byte[2048];
            int n;
            int total = 0;
            while ((n = in.read(buf)) > 0) {
                if (total < 131072) {
                    dst.write(buf, 0, n);
                    total += n;
                }
            }
        } catch (Throwable ignored) {} finally {
            try { in.close(); } catch (Throwable ignored) {}
        }
    }
}
