package com.vynvoice.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.vynvoice.app.core.AppMeta;
import com.vynvoice.app.core.ChangelogRegistry;
import com.vynvoice.app.core.UpdateChecker;
import java.util.List;

/**
 * Apple HIG × 双模式玻璃更新弹窗组件：
 * 1) showWhatsNewDialog：版本更新后首次打开自动展示一次「新版本亮点」；
 * 2) showNewVersionDialog：检测到 GitHub 有更新版本时主动提示下载 APK 或忽略该版本。
 */
public final class UpdateDialog {

    public interface ActionCallback {
        void onDownloadApk(String url);
        void onIgnoreVersion(String version);
    }

    private UpdateDialog() {}

    public static void showWhatsNewDialog(
            final Context context,
            final GlassUiKit.ThemeState theme,
            final Runnable onOpenChangelog,
            final Runnable onClosed
    ) {
        if (context == null || theme == null) return;
        if (context instanceof Activity) {
            Activity act = (Activity) context;
            if (act.isFinishing() || act.isDestroyed()) return;
        }
        List<ChangelogRegistry.Release> all = ChangelogRegistry.all();
        ChangelogRegistry.Release cur = all.isEmpty() ? null : all.get(0);

        final Dialog dialog = new Dialog(context, android.R.style.Theme_Translucent_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        final boolean[] notified = {false};
        final Runnable notifyOnce = () -> {
            if (!notified[0]) {
                notified[0] = true;
                if (onClosed != null) onClosed.run();
            }
        };
        dialog.setOnDismissListener(d -> notifyOnce.run());

        FrameLayout root = new FrameLayout(context);
        View scrim = new View(context);
        scrim.setBackgroundColor(theme.dark ? 0xA6000000 : 0x5E000000);
        scrim.setAlpha(0f);
        root.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(new GlassUiKit.GlassSurfaceDrawable(context, theme, 26f));
        card.setPadding(GlassUiKit.dp(context, 20), GlassUiKit.dp(context, 20),
                GlassUiKit.dp(context, 20), GlassUiKit.dp(context, 18));

        TextView pill = new TextView(context);
        pill.setText("NEW · v" + AppMeta.VERSION_NAME);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        pill.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        pill.setTextColor(theme.accent);
        pill.setPadding(GlassUiKit.dp(context, 9), GlassUiKit.dp(context, 3),
                GlassUiKit.dp(context, 9), GlassUiKit.dp(context, 3));
        pill.setBackground(GlassUiKit.makeSoftPillBg(
                context,
                GlassUiKit.withAlpha(theme.accent, theme.dark ? 44 : 22),
                GlassUiKit.withAlpha(theme.accent, 80),
                999f));
        card.addView(pill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView titleTv = new TextView(context);
        titleTv.setText(AppMeta.APP_NAME + " 已更新至 v" + AppMeta.VERSION_NAME);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18.5f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(theme.textPrimary);
        LinearLayout.LayoutParams ttLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ttLp.topMargin = GlassUiKit.dp(context, 6);
        card.addView(titleTv, ttLp);

        if (cur != null && !cur.highlight.isEmpty()) {
            TextView hlTv = new TextView(context);
            hlTv.setText(cur.highlight);
            hlTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            hlTv.setTypeface(Typeface.DEFAULT_BOLD);
            hlTv.setTextColor(theme.accent);
            LinearLayout.LayoutParams hlLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hlLp.topMargin = GlassUiKit.dp(context, 3);
            card.addView(hlTv, hlLp);
        }

        ScrollView sv = new ScrollView(context) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int sh = getResources().getDisplayMetrics().heightPixels;
                int maxH = Math.max(GlassUiKit.dp(context, 130), Math.min((int) (sh * 0.42f), sh - GlassUiKit.dp(context, 260)));
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST));
            }
        };
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout listBox = new LinearLayout(context);
        listBox.setOrientation(LinearLayout.VERTICAL);
        if (cur != null) {
            for (int i = 0; i < cur.notes.size(); i++) {
                TextView row = new TextView(context);
                row.setText("• " + cur.notes.get(i));
                row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.8f);
                row.setTextColor(theme.textPrimary);
                row.setLineSpacing(GlassUiKit.dp(context, 3f), 1f);
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) rLp.topMargin = GlassUiKit.dp(context, 8);
                listBox.addView(row, rLp);
            }
        }
        sv.addView(listBox);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        svLp.topMargin = GlassUiKit.dp(context, 12);
        svLp.bottomMargin = GlassUiKit.dp(context, 16);
        card.addView(sv, svLp);

        LinearLayout btnRow = new LinearLayout(context);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnAll = makeDialogBtn(context, theme, "全部日志", false);
        btnAll.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            notified[0] = true;
            safeDismiss(dialog);
            if (onOpenChangelog != null) onOpenChangelog.run();
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, GlassUiKit.dp(context, 42), 1f);
        b1.rightMargin = GlassUiKit.dp(context, 8);
        btnRow.addView(btnAll, b1);

        TextView btnStart = makeDialogBtn(context, theme, "开始使用", true);
        btnStart.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            safeDismiss(dialog);
        });
        btnRow.addView(btnStart, new LinearLayout.LayoutParams(0, GlassUiKit.dp(context, 42), 1f));
        card.addView(btnRow);

        showGlassDialog(context, dialog, root, scrim, card);
    }

    public static void showNewVersionDialog(
            final Context context,
            final GlassUiKit.ThemeState theme,
            final UpdateChecker.CheckResult res,
            final ActionCallback callback
    ) {
        if (context == null || theme == null || res == null || !res.hasUpdate) return;
        if (context instanceof Activity) {
            Activity act = (Activity) context;
            if (act.isFinishing() || act.isDestroyed()) return;
        }

        final Dialog dialog = new Dialog(context, android.R.style.Theme_Translucent_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        FrameLayout root = new FrameLayout(context);
        View scrim = new View(context);
        scrim.setBackgroundColor(theme.dark ? 0xA6000000 : 0x5E000000);
        scrim.setAlpha(0f);
        root.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(new GlassUiKit.GlassSurfaceDrawable(context, theme, 26f));
        card.setPadding(GlassUiKit.dp(context, 20), GlassUiKit.dp(context, 20),
                GlassUiKit.dp(context, 20), GlassUiKit.dp(context, 18));

        TextView badge = new TextView(context);
        badge.setText("发现 GitHub 新版本");
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextColor(theme.ok);
        badge.setPadding(GlassUiKit.dp(context, 9), GlassUiKit.dp(context, 3),
                GlassUiKit.dp(context, 9), GlassUiKit.dp(context, 3));
        badge.setBackground(GlassUiKit.makeSoftPillBg(
                context,
                GlassUiKit.withAlpha(theme.ok, theme.dark ? 44 : 22),
                GlassUiKit.withAlpha(theme.ok, 80),
                999f));
        card.addView(badge, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView titleTv = new TextView(context);
        titleTv.setText(res.releaseTitle.isEmpty() ? (AppMeta.APP_NAME + " v" + res.latestVersion) : res.releaseTitle);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(theme.textPrimary);
        LinearLayout.LayoutParams ttLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ttLp.topMargin = GlassUiKit.dp(context, 6);
        card.addView(titleTv, ttLp);

        String sizeTxt = res.apkSizeBytes > 0 ? (" · " + UpdateChecker.formatSize(res.apkSizeBytes)) : "";
        String dateTxt = !res.publishedDate.isEmpty() ? (" · " + res.publishedDate) : "";
        TextView verTv = new TextView(context);
        verTv.setText("v" + res.currentVersion + "  →  v" + res.latestVersion + sizeTxt + dateTxt);
        verTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
        verTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        verTv.setTextColor(theme.ok);
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vLp.topMargin = GlassUiKit.dp(context, 3);
        card.addView(verTv, vLp);

        ScrollView sv = new ScrollView(context) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int sh = getResources().getDisplayMetrics().heightPixels;
                int maxH = Math.max(GlassUiKit.dp(context, 110), Math.min((int) (sh * 0.36f), sh - GlassUiKit.dp(context, 280)));
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST));
            }
        };
        sv.setVerticalScrollBarEnabled(false);
        TextView notesTv = new TextView(context);
        notesTv.setText(res.releaseNotes.isEmpty()
                ? ("GitHub 已发布 " + AppMeta.APP_NAME + " v" + res.latestVersion + "，建议升级以获得最新功能与修复。")
                : res.releaseNotes);
        notesTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.8f);
        notesTv.setLineSpacing(GlassUiKit.dp(context, 3f), 1f);
        notesTv.setTextColor(theme.textSecondary);
        sv.addView(notesTv);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        svLp.topMargin = GlassUiKit.dp(context, 12);
        svLp.bottomMargin = GlassUiKit.dp(context, 14);
        card.addView(sv, svLp);

        TextView dlBtn = makeDialogBtn(context, theme, "立即下载 v" + res.latestVersion + " APK", true);
        dlBtn.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            safeDismiss(dialog);
            if (callback != null) callback.onDownloadApk(res.preferredDownloadUrl());
        });
        LinearLayout.LayoutParams dlLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, GlassUiKit.dp(context, 44));
        dlLp.bottomMargin = GlassUiKit.dp(context, 8);
        card.addView(dlBtn, dlLp);

        LinearLayout subRow = new LinearLayout(context);
        subRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView ignoreBtn = makeDialogBtn(context, theme, "忽略此版本", false);
        ignoreBtn.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            safeDismiss(dialog);
            if (callback != null) callback.onIgnoreVersion(res.latestVersion);
        });
        LinearLayout.LayoutParams igLp = new LinearLayout.LayoutParams(0, GlassUiKit.dp(context, 40), 1f);
        igLp.rightMargin = GlassUiKit.dp(context, 8);
        subRow.addView(ignoreBtn, igLp);

        TextView laterBtn = makeDialogBtn(context, theme, "稍后提醒", false);
        laterBtn.setOnClickListener(v -> safeDismiss(dialog));
        subRow.addView(laterBtn, new LinearLayout.LayoutParams(0, GlassUiKit.dp(context, 40), 1f));
        card.addView(subRow);

        showGlassDialog(context, dialog, root, scrim, card);
    }

    private static TextView makeDialogBtn(Context ctx, GlassUiKit.ThemeState theme, String text, boolean primary) {
        TextView btn = new TextView(ctx);
        btn.setText(text);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setSingleLine(true);
        btn.setPadding(GlassUiKit.dp(ctx, 12), 0, GlassUiKit.dp(ctx, 12), 0);
        if (primary) {
            btn.setTextColor(theme.ctaText);
            btn.setBackground(GlassUiKit.makePrimaryButtonBg(ctx, theme, 14f));
        } else {
            btn.setTextColor(theme.textPrimary);
            btn.setBackground(GlassUiKit.makeSecondaryButtonBg(ctx, theme, 14f));
        }
        return btn;
    }

    private static void showGlassDialog(Context context, Dialog dialog, FrameLayout root, View scrim, LinearLayout card) {
        int maxW = Math.min(GlassUiKit.dp(context, 384),
                context.getResources().getDisplayMetrics().widthPixels - GlassUiKit.dp(context, 32));
        root.addView(card, new FrameLayout.LayoutParams(maxW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        scrim.setOnClickListener(v -> safeDismiss(dialog));

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                    w.setBackgroundBlurRadius(22);
                } catch (Throwable ignored) {}
            }
        }
        try {
            dialog.show();
        } catch (Throwable ignored) {
            return;
        }
        scrim.animate().alpha(1f).setDuration(180).start();
        card.setScaleX(0.92f);
        card.setScaleY(0.92f);
        card.setAlpha(0f);
        card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(240)
                .setInterpolator(new PathInterpolator(0.22f, 1.06f, 0.36f, 1f)).start();
    }

    private static void safeDismiss(Dialog dialog) {
        try {
            if (dialog != null && dialog.isShowing()) dialog.dismiss();
        } catch (Throwable ignored) {}
    }
}
