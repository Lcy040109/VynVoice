package com.vynvoice.app.ui;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.vynvoice.app.R;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/**
 * Apple HIG × 双模式玻璃捐赠支持弹窗：
 * 严格要求勾选同意「捐赠前免责声明」后才展示合并后的微信 / 支付宝付款码，取消勾选立即隐藏。
 */
public final class DonateSheet {

    public static final int REQ_WRITE_STORAGE = 2003;
    public static final int HEART_ROSE = 0xFFFF375F;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private DonateSheet() {}

    /** 自绘圆润红心角标（零外部位图依赖） */
    private static final class HeartBadgeView extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint heartPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path heartPath = new Path();

        HeartBadgeView(Context ctx) {
            super(ctx);
            bgPaint.setColor(HEART_ROSE);
            heartPaint.setColor(0xFFFFFFFF);
            heartPaint.setStyle(Paint.Style.FILL);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 2f || h <= 2f) return;
            float r = w * 0.28f;
            canvas.drawRoundRect(0f, 0f, w, h, r, r, bgPaint);

            float cx = w / 2f;
            float cy = h / 2f + h * 0.03f;
            float s = Math.min(w, h) * 0.27f;
            heartPath.reset();
            heartPath.moveTo(cx, cy + s * 0.92f);
            heartPath.cubicTo(cx - s * 1.45f, cy + s * 0.10f,
                    cx - s * 1.35f, cy - s * 1.10f,
                    cx, cy - s * 0.36f);
            heartPath.cubicTo(cx + s * 1.35f, cy - s * 1.10f,
                    cx + s * 1.45f, cy + s * 0.10f,
                    cx, cy + s * 0.92f);
            heartPath.close();
            canvas.drawPath(heartPath, heartPaint);
        }
    }

    /** 动态自适应限高 ScrollView：展开自动滚动、取消勾选立刻回缩、适配横竖屏与不同分辨率 */
    private static final class DynamicMaxScrollView extends ScrollView {
        DynamicMaxScrollView(Context context) {
            super(context);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int screenH = getResources().getDisplayMetrics().heightPixels;
            int reserved = GlassUiKit.dp(getContext(), 210);
            int maxH = Math.max(GlassUiKit.dp(getContext(), 150),
                    Math.min((int) (screenH * 0.62f), screenH - reserved));
            int cappedSpec = MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST);
            super.onMeasure(widthMeasureSpec, cappedSpec);
        }
    }

    public static void show(final Context context, final GlassUiKit.ThemeState theme) {
        if (context == null || theme == null) return;
        if (context instanceof Activity) {
            Activity act = (Activity) context;
            if (act.isFinishing() || act.isDestroyed()) return;
        }

        final Dialog dialog = new Dialog(context, android.R.style.Theme_Translucent_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        FrameLayout root = new FrameLayout(context);
        final View scrim = new View(context);
        scrim.setBackgroundColor(theme.dark ? 0xA6000000 : 0x62000000);
        scrim.setAlpha(0f);
        root.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(new GlassUiKit.GlassSurfaceDrawable(context, theme, 26f));
        card.setPadding(GlassUiKit.dp(context, 20), GlassUiKit.dp(context, 20),
                GlassUiKit.dp(context, 20), GlassUiKit.dp(context, 18));

        // 顶部标题栏
        LinearLayout headerRow = new LinearLayout(context);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        HeartBadgeView heartBadge = new HeartBadgeView(context);
        LinearLayout.LayoutParams hbLp = new LinearLayout.LayoutParams(
                GlassUiKit.dp(context, 36), GlassUiKit.dp(context, 36));
        hbLp.rightMargin = GlassUiKit.dp(context, 12);
        headerRow.addView(heartBadge, hbLp);

        LinearLayout titleCol = new LinearLayout(context);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView titleTv = new TextView(context);
        titleTv.setText("捐赠支持 VynVoice（灵语）");
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(theme.textPrimary);
        titleCol.addView(titleTv);

        TextView subTv = new TextView(context);
        subTv.setText("完全免费开源 · 自愿赞赏助力持续维护");
        subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
        subTv.setTextColor(theme.textSecondary);
        titleCol.addView(subTv);

        headerRow.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(headerRow);

        // 动态限高可滚动内容区
        final ScrollView sv = new DynamicMaxScrollView(context);
        sv.setVerticalScrollBarEnabled(false);
        final LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        sv.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 1. 捐赠前免责声明卡片
        LinearLayout disclaimerBox = new LinearLayout(context);
        disclaimerBox.setOrientation(LinearLayout.VERTICAL);
        disclaimerBox.setPadding(GlassUiKit.dp(context, 14), GlassUiKit.dp(context, 12),
                GlassUiKit.dp(context, 14), GlassUiKit.dp(context, 12));
        disclaimerBox.setBackground(GlassUiKit.makeSoftPillBg(
                context, theme.insetFill, theme.insetStroke, 16f));
        LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dbLp.topMargin = GlassUiKit.dp(context, 14);
        content.addView(disclaimerBox, dbLp);

        TextView discTitle = new TextView(context);
        discTitle.setText("捐赠前免责声明");
        discTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        discTitle.setTypeface(Typeface.DEFAULT_BOLD);
        discTitle.setTextColor(theme.textPrimary);
        disclaimerBox.addView(discTitle);

        TextView discBody = new TextView(context);
        discBody.setText(
                "1. VynVoice（灵语） 为完全免费开源软件，所有功能（含 Root / 免 Root / 多 AI 唤起）均无任何限制，捐赠不会解锁任何隐藏功能或特权。\n"
                + "2. 捐赠完全出于您个人自愿，仅用于鼓励与支持开发者业余维护，不构成商品买卖、付费授权、定制开发或任何形式的售后义务。\n"
                + "3. 捐赠款项一经支付视为无偿赠与，不支持退还；请未成年人及无独立经济来源者切勿捐赠，请理性量力而行。"
        );
        discBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
        discBody.setLineSpacing(GlassUiKit.dp(context, 3f), 1f);
        discBody.setTextColor(theme.textSecondary);
        LinearLayout.LayoutParams dbyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dbyLp.topMargin = GlassUiKit.dp(context, 6);
        disclaimerBox.addView(discBody, dbyLp);

        // 2. 必须勾选同意行（通过免责声明后才显示付款码）
        final boolean[] agreed = {false};

        final LinearLayout agreeRow = new LinearLayout(context);
        agreeRow.setOrientation(LinearLayout.HORIZONTAL);
        agreeRow.setGravity(Gravity.CENTER_VERTICAL);
        agreeRow.setPadding(GlassUiKit.dp(context, 12), GlassUiKit.dp(context, 11),
                GlassUiKit.dp(context, 12), GlassUiKit.dp(context, 11));
        agreeRow.setBackground(GlassUiKit.makeSoftPillBg(
                context, theme.insetFill, theme.insetStroke, 14f));
        LinearLayout.LayoutParams arLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arLp.topMargin = GlassUiKit.dp(context, 10);
        content.addView(agreeRow, arLp);

        final TextView checkBox = new TextView(context);
        int cbSz = GlassUiKit.dp(context, 22);
        checkBox.setGravity(Gravity.CENTER);
        checkBox.setText("");
        checkBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        checkBox.setTypeface(Typeface.DEFAULT_BOLD);
        checkBox.setTextColor(0xFFFFFFFF);
        checkBox.setBackground(GlassUiKit.makeSoftPillBg(
                context, Color.TRANSPARENT, theme.textSecondary, 7f));
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(cbSz, cbSz);
        cbLp.rightMargin = GlassUiKit.dp(context, 10);
        agreeRow.addView(checkBox, cbLp);

        TextView agreeTv = new TextView(context);
        agreeTv.setText("我已仔细阅读并同意上述免责声明，系本人自愿无偿捐赠");
        agreeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.6f);
        agreeTv.setLineSpacing(GlassUiKit.dp(context, 2f), 1f);
        agreeTv.setTypeface(Typeface.DEFAULT_BOLD);
        agreeTv.setTextColor(theme.textPrimary);
        agreeRow.addView(agreeTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // 3. 未勾选时的锁定提示条
        final TextView lockedHint = new TextView(context);
        lockedHint.setText("勾选上方免责声明后将显示微信 / 支付宝付款码");
        lockedHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
        lockedHint.setGravity(Gravity.CENTER);
        lockedHint.setTextColor(theme.textSecondary);
        lockedHint.setPadding(GlassUiKit.dp(context, 12), GlassUiKit.dp(context, 16),
                GlassUiKit.dp(context, 12), GlassUiKit.dp(context, 16));
        lockedHint.setBackground(GlassUiKit.makeSoftPillBg(
                context, theme.insetFill, theme.insetStroke, 16f));
        LinearLayout.LayoutParams lhLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lhLp.topMargin = GlassUiKit.dp(context, 12);
        content.addView(lockedHint, lhLp);

        // 4. 通过免责声明后才显示的合并双收款码区域（默认严格隐藏 GONE）
        final LinearLayout qrSection = new LinearLayout(context);
        qrSection.setOrientation(LinearLayout.VERTICAL);
        qrSection.setVisibility(View.GONE);
        LinearLayout.LayoutParams qsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qsLp.topMargin = GlassUiKit.dp(context, 12);
        content.addView(qrSection, qsLp);

        final ImageView qrImg = new ImageView(context);
        qrImg.setImageResource(R.drawable.donate_qr_combined);
        qrImg.setAdjustViewBounds(true);
        qrImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        final float qrRadiusPx = GlassUiKit.dp(context, 16);
        qrImg.setClipToOutline(true);
        qrImg.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), qrRadiusPx);
            }
        });
        qrSection.addView(qrImg, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView scanTip = new TextView(context);
        scanTip.setText("左：微信支付  ·  右：支付宝\n可使用另一台设备扫码，或保存到相册后在微信 / 支付宝扫一扫中选取");
        scanTip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.6f);
        scanTip.setGravity(Gravity.CENTER);
        scanTip.setLineSpacing(GlassUiKit.dp(context, 2.5f), 1f);
        scanTip.setTextColor(theme.textSecondary);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = GlassUiKit.dp(context, 10);
        qrSection.addView(scanTip, stLp);

        final boolean[] saving = {false};
        final TextView saveBtn = new TextView(context);
        saveBtn.setText("保存收款码到相册");
        saveBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        saveBtn.setGravity(Gravity.CENTER);
        saveBtn.setTypeface(Typeface.DEFAULT_BOLD);
        saveBtn.setTextColor(theme.accent);
        saveBtn.setPadding(GlassUiKit.dp(context, 14), GlassUiKit.dp(context, 11),
                GlassUiKit.dp(context, 14), GlassUiKit.dp(context, 11));
        saveBtn.setBackground(GlassUiKit.makeSoftPillBg(
                context,
                GlassUiKit.withAlpha(theme.accent, theme.dark ? 44 : 24),
                GlassUiKit.withAlpha(theme.accent, 86),
                14f));
        saveBtn.setOnClickListener(v -> {
            if (saving[0]) return;
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            if (Build.VERSION.SDK_INT < 29
                    && context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                if (context instanceof Activity) {
                    ((Activity) context).requestPermissions(
                            new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                            REQ_WRITE_STORAGE);
                    Toast.makeText(context, "请授予存储权限后自动保存收款码", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(context, "请直接截屏后使用微信或支付宝扫一扫", Toast.LENGTH_LONG).show();
                }
                return;
            }
            saving[0] = true;
            saveBtn.setEnabled(false);
            saveBtn.setAlpha(0.6f);
            saveBtn.setText("正在保存…");
            saveDonateQrAsync(context.getApplicationContext(), ok -> {
                saving[0] = false;
                if (dialog.isShowing()) {
                    saveBtn.setEnabled(true);
                    saveBtn.setAlpha(1f);
                    saveBtn.setText("保存收款码到相册");
                }
                Toast.makeText(
                        context.getApplicationContext(),
                        ok ? "已保存至系统相册（Pictures/VynVoice），可前往微信或支付宝扫一扫选取"
                           : "保存失败，请直接截屏后使用微信或支付宝扫一扫",
                        Toast.LENGTH_LONG
                ).show();
            });
        });
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sbLp.topMargin = GlassUiKit.dp(context, 10);
        qrSection.addView(saveBtn, sbLp);

        // 勾选切换逻辑（展开自动滚至底部，取消勾选立刻隐藏并回滚顶部）
        agreeRow.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            agreed[0] = !agreed[0];
            if (agreed[0]) {
                checkBox.setText("✓");
                checkBox.setBackground(GlassUiKit.makeSoftPillBg(context, theme.accent, theme.accent, 7f));
                agreeRow.setBackground(GlassUiKit.makeSoftPillBg(
                        context,
                        GlassUiKit.withAlpha(theme.accent, theme.dark ? 44 : 22),
                        GlassUiKit.withAlpha(theme.accent, 95),
                        14f));
                lockedHint.setVisibility(View.GONE);
                qrSection.animate().cancel();
                qrSection.setVisibility(View.VISIBLE);
                qrSection.setAlpha(0f);
                qrSection.setScaleX(0.96f);
                qrSection.setScaleY(0.96f);
                qrSection.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(240)
                        .setInterpolator(new PathInterpolator(0.22f, 1.05f, 0.36f, 1f)).start();
                sv.post(() -> sv.fullScroll(View.FOCUS_DOWN));
            } else {
                checkBox.setText("");
                checkBox.setBackground(GlassUiKit.makeSoftPillBg(context, Color.TRANSPARENT, theme.textSecondary, 7f));
                agreeRow.setBackground(GlassUiKit.makeSoftPillBg(
                        context, theme.insetFill, theme.insetStroke, 14f));
                qrSection.animate().cancel();
                qrSection.setVisibility(View.GONE);
                lockedHint.setVisibility(View.VISIBLE);
                sv.scrollTo(0, 0);
            }
        });

        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        svLp.bottomMargin = GlassUiKit.dp(context, 14);
        card.addView(sv, svLp);

        // 底部关闭按钮
        LinearLayout btnRow = new LinearLayout(context);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);

        TextView closeBtn = new TextView(context);
        closeBtn.setText("关闭");
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        closeBtn.setTypeface(Typeface.DEFAULT_BOLD);
        closeBtn.setTextColor(theme.ctaText);
        closeBtn.setPadding(GlassUiKit.dp(context, 24), GlassUiKit.dp(context, 10),
                GlassUiKit.dp(context, 24), GlassUiKit.dp(context, 10));
        closeBtn.setBackground(GlassUiKit.makePrimaryButtonBg(context, theme, 999f));
        closeBtn.setOnClickListener(v -> safeDismiss(dialog));
        btnRow.addView(closeBtn);
        card.addView(btnRow);

        int maxW = Math.min(GlassUiKit.dp(context, 396),
                context.getResources().getDisplayMetrics().widthPixels - GlassUiKit.dp(context, 28));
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

    public interface SaveCallback {
        void onDone(boolean ok);
    }

    public static void saveDonateQrAsync(final Context appContext, final SaveCallback cb) {
        Thread t = new Thread(() -> {
            final boolean ok = saveDonateQrToGallery(appContext);
            if (cb != null) {
                MAIN.post(() -> cb.onDone(ok));
            }
        }, "VynVoice-SaveDonateQR");
        t.setDaemon(true);
        t.start();
    }

    private static boolean saveDonateQrToGallery(Context context) {
        if (context == null) return false;
        Bitmap bmp = null;
        Uri insertedUri = null;
        File legacyOut = null;
        try {
            bmp = BitmapFactory.decodeResource(context.getResources(), R.drawable.donate_qr_combined);
            if (bmp == null) return false;
            String fileName = "VynVoice_Donate_" + System.currentTimeMillis() + ".png";
            if (Build.VERSION.SDK_INT >= 29) {
                ContentResolver resolver = context.getContentResolver();
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/VynVoice（灵语）");
                cv.put(MediaStore.Images.Media.IS_PENDING, 1);
                insertedUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                if (insertedUri == null) return false;
                boolean compressed;
                try (OutputStream os = resolver.openOutputStream(insertedUri)) {
                    if (os == null) {
                        safeDeleteUri(resolver, insertedUri);
                        return false;
                    }
                    compressed = bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
                }
                if (!compressed) {
                    safeDeleteUri(resolver, insertedUri);
                    return false;
                }
                cv.clear();
                cv.put(MediaStore.Images.Media.IS_PENDING, 0);
                resolver.update(insertedUri, cv, null, null);
                insertedUri = null;
                return true;
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "VynVoice（灵语）");
                if (!dir.exists() && !dir.mkdirs()) return false;
                legacyOut = new File(dir, fileName);
                boolean compressed;
                try (FileOutputStream fos = new FileOutputStream(legacyOut)) {
                    compressed = bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                    fos.flush();
                }
                if (!compressed) {
                    try { legacyOut.delete(); } catch (Throwable ignored) {}
                    return false;
                }
                MediaScannerConnection.scanFile(
                        context.getApplicationContext(),
                        new String[]{legacyOut.getAbsolutePath()},
                        new String[]{"image/png"},
                        null);
                legacyOut = null;
                return true;
            }
        } catch (Throwable ignored) {
            if (insertedUri != null) {
                safeDeleteUri(context.getContentResolver(), insertedUri);
            }
            if (legacyOut != null && legacyOut.exists()) {
                try { legacyOut.delete(); } catch (Throwable ignored2) {}
            }
            return false;
        } finally {
            if (bmp != null && !bmp.isRecycled()) {
                bmp.recycle();
            }
        }
    }

    private static void safeDeleteUri(ContentResolver resolver, Uri uri) {
        try {
            resolver.delete(uri, null, null);
        } catch (Throwable ignored) {}
    }

    private static void safeDismiss(Dialog dialog) {
        try {
            if (dialog != null && dialog.isShowing()) {
                dialog.dismiss();
            }
        } catch (Throwable ignored) {}
    }
}
