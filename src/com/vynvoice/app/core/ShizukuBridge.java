package com.vynvoice.app.core;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import org.lsposed.hiddenapibypass.HiddenApiBypass;
import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuBinderWrapper;

public final class ShizukuBridge {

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

    private ShizukuBridge() {}

    public static void ensureHiddenApiBypass() {
        if (android.os.Build.VERSION.SDK_INT < 28) return;
        try {
            HiddenApiBypass.addHiddenApiExemptions("L", "I");
        } catch (Throwable ignored) {}
    }

    public static boolean isShizukuInstalled(Context ctx) {
        return isBinderAlive()
                || hasPkg(ctx, "moe.shizuku.privileged.api")
                || hasPkg(ctx, "moe.shizuku.manager")
                || hasPkg(ctx, "roro.stellar.manager")
                || hasPkg(ctx, "af.shizuku.plus.api")
                || hasPkg(ctx, "com.hamondev.shevery");
    }

    public static boolean isBinderAlive() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isGranted() {
        try {
            return Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static int getServerUid() {
        try {
            return Shizuku.pingBinder() ? Shizuku.getUid() : -1;
        } catch (Throwable ignored) {
            return -1;
        }
    }

    public static void requestPermission(int requestCode) {
        try {
            if (Shizuku.pingBinder()) {
                Shizuku.requestPermission(requestCode);
            }
        } catch (Throwable e) {
            LogStore.err("请求 Shizuku 权限失败: " + e.getMessage());
        }
    }

    public static IBinder wrapBinder(IBinder original) {
        if (original == null) return null;
        return new ShizukuBinderWrapper(original);
    }

    public static ExecResult execShell(String shellCmd, long timeoutMs) {
        if (!isGranted()) {
            return new ExecResult(false, -1, "", "Shizuku 未连接或未授权");
        }
        IRemoteProcess proc = null;
        try {
            IBinder raw = Shizuku.getBinder();
            if (raw == null) {
                return new ExecResult(false, -1, "", "Shizuku Binder 为空");
            }
            IShizukuService svc = IShizukuService.Stub.asInterface(raw);
            proc = svc.newProcess(new String[]{"sh", "-c", shellCmd}, null, null);
            if (proc == null) {
                return new ExecResult(false, -1, "", "newProcess 返回空");
            }

            final ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
            final ByteArrayOutputStream errBuf = new ByteArrayOutputStream();
            final ParcelFileDescriptor outFd = proc.getInputStream();
            final ParcelFileDescriptor errFd = proc.getErrorStream();

            Thread tOut = new Thread(() -> drain(outFd, outBuf), "gv-sh-out");
            Thread tErr = new Thread(() -> drain(errFd, errBuf), "gv-sh-err");
            tOut.setDaemon(true);
            tErr.setDaemon(true);
            tOut.start();
            tErr.start();

            boolean finished = proc.waitForTimeout(Math.max(500L, timeoutMs), TimeUnit.MILLISECONDS.toString());
            if (!finished) {
                try { proc.destroy(); } catch (Throwable ignored) {}
                return new ExecResult(false, -2, outBuf.toString(StandardCharsets.UTF_8.name()), "执行超时");
            }
            int code = proc.exitValue();
            try { tOut.join(400); } catch (InterruptedException ignored) {}
            try { tErr.join(400); } catch (InterruptedException ignored) {}
            String stdout = new String(outBuf.toByteArray(), StandardCharsets.UTF_8);
            String stderr = new String(errBuf.toByteArray(), StandardCharsets.UTF_8);
            return new ExecResult(code == 0, code, stdout, stderr);
        } catch (Throwable e) {
            return new ExecResult(false, -1, "", e.getClass().getSimpleName() + ": " + e.getMessage());
        } finally {
            if (proc != null) {
                try { proc.destroy(); } catch (Throwable ignored) {}
            }
        }
    }

    private static void drain(ParcelFileDescriptor pfd, ByteArrayOutputStream dst) {
        if (pfd == null) return;
        try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(pfd)) {
            byte[] buf = new byte[2048];
            int n;
            int total = 0;
            while ((n = in.read(buf)) > 0) {
                if (total < 16384) {
                    dst.write(buf, 0, n);
                    total += n;
                }
            }
        } catch (Throwable ignored) {}
    }

    private static boolean hasPkg(Context ctx, String pkg) {
        if (ctx == null) return false;
        try {
            ctx.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
