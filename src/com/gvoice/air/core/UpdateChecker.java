package com.gvoice.air.core;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * GitHub Releases 双通道自动检查更新引擎（零第三方依赖）：
 * 1) 主通道：GitHub Releases Latest API（获取版本号、更新说明、APK 直链与精确体积）；
 * 2) 降级通道：GitHub Web /releases/latest 302 重定向解析（规避匿名 API 60次/小时限流）；
 * 3) 空仓库/尚未发布 Release (HTTP 404) 优雅识别，绝不误报网络故障；
 * 4) 语义化版本号（SemVer）严格比对，支持 6 小时冷却静默检查与忽略指定版本。
 */
public final class UpdateChecker {
    public static final long AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L;

    public static final class CheckResult {
        public final boolean ok;
        public final boolean hasUpdate;
        public final boolean noReleaseYet;
        public final String currentVersion;
        public final String latestVersion;
        public final String releaseTitle;
        public final String publishedDate;
        public final String releaseNotes;
        public final String apkDownloadUrl;
        public final long apkSizeBytes;
        public final String releasePageUrl;
        public final String errorMsg;
        public final String sourceChannel;
        public final long checkedAtMs;

        public CheckResult(
                boolean ok, boolean hasUpdate, boolean noReleaseYet,
                String currentVersion, String latestVersion, String releaseTitle,
                String publishedDate, String releaseNotes, String apkDownloadUrl,
                long apkSizeBytes, String releasePageUrl, String errorMsg,
                String sourceChannel, long checkedAtMs) {
            this.ok = ok;
            this.hasUpdate = hasUpdate;
            this.noReleaseYet = noReleaseYet;
            this.currentVersion = safe(currentVersion);
            this.latestVersion = safe(latestVersion);
            this.releaseTitle = safe(releaseTitle);
            this.publishedDate = safe(publishedDate);
            this.releaseNotes = safe(releaseNotes);
            this.apkDownloadUrl = safe(apkDownloadUrl);
            this.apkSizeBytes = apkSizeBytes;
            this.releasePageUrl = safe(releasePageUrl);
            this.errorMsg = safe(errorMsg);
            this.sourceChannel = safe(sourceChannel);
            this.checkedAtMs = checkedAtMs;
        }

        public String preferredDownloadUrl() {
            if (!apkDownloadUrl.isEmpty()) return apkDownloadUrl;
            if (!releasePageUrl.isEmpty()) return releasePageUrl;
            return AppMeta.GITHUB_RELEASES_URL;
        }
    }

    private static volatile CheckResult lastResult = null;

    private UpdateChecker() {}

    public static CheckResult getLastResult() {
        return lastResult;
    }

    public static boolean shouldAutoCheckNow(Context context) {
        if (context == null) return false;
        if (!Prefs.isAutoCheckUpdateEnabled(context)) return false;
        long last = Prefs.getLastUpdateCheckTime(context);
        if (last <= 0L) return true;
        long diff = System.currentTimeMillis() - last;
        return diff < 0L || diff >= AUTO_CHECK_INTERVAL_MS;
    }

    public static CheckResult checkLatest(Context context, boolean manual) {
        long now = System.currentTimeMillis();
        String current = AppMeta.VERSION_NAME;
        LogStore.info("开始检查 GitHub 更新 (current=v" + current + ", manual=" + manual + ")");

        // 1. 主通道：GitHub Releases Latest API
        CheckResult apiRes = fetchViaGitHubApi(current, now);
        if (apiRes != null && apiRes.ok) {
            lastResult = apiRes;
            if (context != null) Prefs.setLastUpdateCheckTime(context, now);
            if (apiRes.noReleaseYet) {
                LogStore.info("GitHub 仓库已连接，暂未发布正式 Release");
            } else {
                LogStore.ok("检查更新完成(API): latest=v" + apiRes.latestVersion + " hasUpdate=" + apiRes.hasUpdate);
            }
            return apiRes;
        }

        // 2. 降级通道：GitHub Web /releases/latest 302 重定向
        CheckResult webRes = fetchViaWebRedirect(current, now);
        if (webRes != null && webRes.ok) {
            lastResult = webRes;
            if (context != null) Prefs.setLastUpdateCheckTime(context, now);
            LogStore.ok("检查更新完成(Web): latest=v" + webRes.latestVersion + " hasUpdate=" + webRes.hasUpdate);
            return webRes;
        }

        String errMsg;
        if (webRes != null && !webRes.errorMsg.isEmpty()
                && (apiRes == null || apiRes.errorMsg.isEmpty() || apiRes.errorMsg.contains("备用通道"))) {
            errMsg = webRes.errorMsg;
        } else if (apiRes != null && !apiRes.errorMsg.isEmpty()) {
            errMsg = apiRes.errorMsg;
        } else if (webRes != null && !webRes.errorMsg.isEmpty()) {
            errMsg = webRes.errorMsg;
        } else {
            errMsg = "网络连接失败，请稍后重试";
        }
        LogStore.warn("检查更新失败: " + errMsg);
        CheckResult fail = new CheckResult(
                false, false, false, current, "", "", "", "", "", 0L,
                AppMeta.GITHUB_RELEASES_URL, errMsg, "none", now
        );
        if (manual || lastResult == null) {
            lastResult = fail;
        }
        return fail;
    }

    private static CheckResult fetchViaGitHubApi(String currentVersion, long now) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(AppMeta.GITHUB_API_LATEST_RELEASE);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "GVoice-Air/" + currentVersion);

            int code = conn.getResponseCode();
            if (code == 404) {
                // 空仓库或尚未发布首个 Release，优雅视作连接正常且暂无新版
                return new CheckResult(
                        true, false, true, currentVersion, currentVersion,
                        AppMeta.APP_NAME + " v" + currentVersion, "", "", "", 0L,
                        AppMeta.GITHUB_REPO_URL, "", "GitHub API", now
                );
            }
            if (code != 200) {
                return new CheckResult(
                        false, false, false, currentVersion, "", "", "", "", "", 0L,
                        AppMeta.GITHUB_RELEASES_URL,
                        code == 403 ? "GitHub API 访问受限，正在尝试备用通道" : ("HTTP " + code),
                        "api", now
                );
            }

            String jsonText = readStreamText(conn.getInputStream());
            JSONObject obj = new JSONObject(jsonText);
            String rawTag = optNonNullString(obj, "tag_name", "");
            String cleanVer = normalizeVersion(rawTag);
            if (cleanVer.isEmpty()) return null;

            String title = optNonNullString(obj, "name", AppMeta.APP_NAME + " v" + cleanVer);
            String publishedAt = formatIsoDate(optNonNullString(obj, "published_at", ""));
            String body = formatReleaseNotes(optNonNullString(obj, "body", ""));
            String htmlUrl = optNonNullString(obj, "html_url", AppMeta.GITHUB_RELEASES_URL);

            String apkUrl = "";
            long apkSize = 0L;
            JSONArray assets = obj.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset == null) continue;
                    String aName = optNonNullString(asset, "name", "");
                    String dl = optNonNullString(asset, "browser_download_url", "");
                    if (aName.toLowerCase(Locale.ROOT).endsWith(".apk") && !dl.isEmpty()) {
                        apkUrl = dl;
                        apkSize = asset.optLong("size", 0L);
                        break;
                    }
                }
            }
            if (apkUrl.isEmpty()) {
                apkUrl = AppMeta.GITHUB_REPO_URL + "/releases/download/" + rawTag + "/GVoice-Air-" + cleanVer + ".apk";
            }

            boolean hasUpdate = compareVersions(cleanVer, currentVersion) > 0;
            return new CheckResult(
                    true, hasUpdate, false, currentVersion, cleanVer, title,
                    publishedAt, body, apkUrl, apkSize, htmlUrl, "", "GitHub API", now
            );
        } catch (Throwable t) {
            return new CheckResult(
                    false, false, false, currentVersion, "", "", "", "", "", 0L,
                    AppMeta.GITHUB_RELEASES_URL, simplifyNetError(t), "api", now
            );
        } finally {
            if (conn != null) {
                try { conn.disconnect(); } catch (Throwable ignored) {}
            }
        }
    }

    private static CheckResult fetchViaWebRedirect(String currentVersion, long now) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(AppMeta.GITHUB_WEB_LATEST_RELEASE);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent", "GVoice-Air/" + currentVersion);

            int code = conn.getResponseCode();
            String loc = conn.getHeaderField("Location");
            if ((code == 301 || code == 302 || code == 303 || code == 307 || code == 308) && loc != null) {
                String resolvedLoc = new URL(url, loc).toString();
                if (resolvedLoc.contains("/tag/")) {
                    int idx = resolvedLoc.lastIndexOf("/tag/");
                    String rawTag = resolvedLoc.substring(idx + 5).trim();
                    int q = rawTag.indexOf('?');
                    if (q >= 0) rawTag = rawTag.substring(0, q);
                    int h = rawTag.indexOf('#');
                    if (h >= 0) rawTag = rawTag.substring(0, h);
                    while (rawTag.endsWith("/")) rawTag = rawTag.substring(0, rawTag.length() - 1);
                    String cleanVer = normalizeVersion(rawTag);
                    if (!cleanVer.isEmpty()) {
                        boolean hasUpdate = compareVersions(cleanVer, currentVersion) > 0;
                        String apkUrl = AppMeta.GITHUB_REPO_URL + "/releases/download/" + rawTag + "/GVoice-Air-" + cleanVer + ".apk";
                        return new CheckResult(
                                true, hasUpdate, false, currentVersion, cleanVer,
                                AppMeta.APP_NAME + " v" + cleanVer, "",
                                "检测到 GitHub 新版本 v" + cleanVer + "，点击下方按钮下载最新安装包或查看发布说明。",
                                apkUrl, 0L, resolvedLoc, "", "GitHub Web", now
                        );
                    }
                } else if (resolvedLoc.endsWith("/releases")) {
                    return new CheckResult(
                            true, false, true, currentVersion, currentVersion,
                            AppMeta.APP_NAME + " v" + currentVersion, "", "", "", 0L,
                            AppMeta.GITHUB_REPO_URL, "", "GitHub Web", now
                    );
                }
            }
            return new CheckResult(
                    false, false, false, currentVersion, "", "", "", "", "", 0L,
                    AppMeta.GITHUB_RELEASES_URL, "备用通道返回 HTTP " + code, "web", now
            );
        } catch (Throwable t) {
            return new CheckResult(
                    false, false, false, currentVersion, "", "", "", "", "", 0L,
                    AppMeta.GITHUB_RELEASES_URL, simplifyNetError(t), "web", now
            );
        } finally {
            if (conn != null) {
                try { conn.disconnect(); } catch (Throwable ignored) {}
            }
        }
    }

    public static String normalizeVersion(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.startsWith("v") || s.startsWith("V")) {
            s = s.substring(1).trim();
        }
        return s;
    }

    public static int compareVersions(String a, String b) {
        String na = stripPreRelease(normalizeVersion(a));
        String nb = stripPreRelease(normalizeVersion(b));
        String[] pa = na.isEmpty() ? new String[0] : na.split("\\.");
        String[] pb = nb.isEmpty() ? new String[0] : nb.split("\\.");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int va = i < pa.length ? parseDigits(pa[i]) : 0;
            int vb = i < pb.length ? parseDigits(pb[i]) : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        return 0;
    }

    private static String stripPreRelease(String v) {
        int dash = v.indexOf('-');
        if (dash >= 0) v = v.substring(0, dash);
        int plus = v.indexOf('+');
        if (plus >= 0) v = v.substring(0, plus);
        return v;
    }

    private static int parseDigits(String part) {
        if (part == null || part.isEmpty()) return 0;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < part.length(); i++) {
            char c = part.charAt(i);
            if (c >= '0' && c <= '9') sb.append(c);
            else break;
        }
        if (sb.length() == 0) return 0;
        try {
            return Integer.parseInt(sb.toString());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static String formatReleaseNotes(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "";
        String[] lines = raw.replace("\r\n", "\n").split("\n");
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            String t = line.trim();
            if (t.isEmpty()) {
                if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '\n') sb.append('\n');
                continue;
            }
            if (t.startsWith("### ")) t = "【" + t.substring(4).trim() + "】";
            else if (t.startsWith("## ")) t = t.substring(3).trim();
            else if (t.startsWith("# ")) t = t.substring(2).trim();
            else if (t.startsWith("- ") || t.startsWith("* ")) t = "• " + t.substring(2).trim();
            t = t.replace("**", "").replace("`", "");
            if (sb.length() > 0) sb.append('\n');
            sb.append(t);
        }
        return sb.toString().trim();
    }

    public static String formatSize(long bytes) {
        if (bytes <= 0L) return "";
        if (bytes < 1024L * 1024L) {
            return String.format(Locale.US, "%.0f KB", bytes / 1024.0);
        }
        return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    private static String formatIsoDate(String iso) {
        if (iso == null || iso.length() < 10) return "";
        return iso.substring(0, 10);
    }

    private static String readStreamText(InputStream in) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        int total = 0;
        final int maxBytes = 512 * 1024;
        try {
            while ((n = in.read(buf)) != -1) {
                int remain = maxBytes - total;
                if (remain <= 0) break;
                int toWrite = Math.min(n, remain);
                baos.write(buf, 0, toWrite);
                total += toWrite;
            }
        } finally {
            try { in.close(); } catch (Throwable ignored) {}
        }
        return new String(baos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String simplifyNetError(Throwable t) {
        if (t == null) return "网络连接失败";
        String name = t.getClass().getSimpleName();
        if (name.contains("UnknownHost")) return "无法解析 GitHub 域名，请检查网络或代理";
        if (name.contains("Timeout")) return "连接 GitHub 超时，请稍后重试";
        if (name.contains("SSL") || name.contains("Cert")) return "HTTPS 安全连接异常";
        String m = t.getMessage();
        return (m != null && !m.isEmpty()) ? (name + ": " + m) : name;
    }

    private static String optNonNullString(JSONObject obj, String key, String fallback) {
        if (obj == null || obj.isNull(key)) return safe(fallback);
        String v = obj.optString(key, "");
        if (v == null) return safe(fallback);
        v = v.trim();
        return (v.isEmpty() || "null".equalsIgnoreCase(v)) ? safe(fallback) : v;
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }
}
