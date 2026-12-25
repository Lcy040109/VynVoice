package com.vynvoice.app.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.vynvoice.app.core.DeviceDetector;
import com.vynvoice.app.core.Prefs;

/**
 * Apple HIG × iOS 26 级双模式中性光学玻璃外观引擎（去 AI 味高定中性色阶 + 磨砂/液态独立记忆强度）。
 */
public final class GlassUiKit {

    public static final class ThemeState {
        public final boolean dark;
        public final DeviceDetector.Profile device;
        public final boolean liquid;
        public final int strength; // 0..100
        public final int bgBase;
        public final int textPrimary;
        public final int textSecondary;
        public final int textMuted;
        public final int accent;
        public final int accentEnd;
        public final int ctaFillStart;
        public final int ctaFillEnd;
        public final int ctaStroke;
        public final int ctaText;
        public final int secFill;
        public final int secStroke;
        public final int insetFill;
        public final int insetStroke;
        public final int divider;
        public final int switchOn;
        public final int ok;
        public final int warn;
        public final int err;
        public final float cardRadiusDp;

        public ThemeState(Context ctx) {
            int night = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            this.dark = (night == Configuration.UI_MODE_NIGHT_YES);
            this.device = DeviceDetector.detect(ctx);
            this.liquid = !Prefs.GLASS_FROSTED.equals(Prefs.getGlassMode(ctx));
            this.strength = Prefs.getActiveGlassStrength(ctx);
            this.cardRadiusDp = device.cardRadiusDp;

            if (dark) {
                this.bgBase = 0xFF07090E;
                this.textPrimary = 0xFFFFFFFF;
                this.textSecondary = 0xFFA5AEC0;
                this.textMuted = 0xFF6E7789;
                this.accent = device.accentDark;
                this.accentEnd = device.accentEndDark;
                // SIM Air 同款鲜活纯净实心主色按钮（无蓝紫渐变，高对比度高级感）
                this.ctaFillStart = device.accentDark;
                this.ctaFillEnd = device.accentDark;
                this.ctaStroke = 0x38FFFFFF;
                this.ctaText = 0xFFFFFFFF;
                this.secFill = 0xCC1E2432;
                this.secStroke = 0x33FFFFFF;
                this.insetFill = 0xB8141824;
                this.insetStroke = 0x26FFFFFF;
                this.divider = 0x22FFFFFF;
                this.switchOn = 0xFF2DD87E;
                this.ok = 0xFF2DD87E;
                this.warn = 0xFFFF9F0A;
                this.err = 0xFFFF453A;
            } else {
                this.bgBase = 0xFFEFF3FA;
                this.textPrimary = 0xFF11141C;
                this.textSecondary = 0xFF566074;
                this.textMuted = 0xFF8792A6;
                this.accent = device.accentLight;
                this.accentEnd = 0xFF4B89FF;
                // SIM Air 同款 OriginOS / Apple 鲜活纯净实心主色按钮（纯净单色，拒绝蓝紫 AI 渐变）
                this.ctaFillStart = device.accentLight;
                this.ctaFillEnd = device.accentLight;
                this.ctaStroke = 0x28FFFFFF;
                this.ctaText = 0xFFFFFFFF;
                this.secFill = 0xD8EEF2FA;
                this.secStroke = 0x2216233E;
                this.insetFill = 0xCCF2F5FC;
                this.insetStroke = 0x1E16233E;
                this.divider = 0x16111827;
                this.switchOn = 0xFF1EC46E;
                this.ok = 0xFF16A34A;
                this.warn = 0xFFFF9500;
                this.err = 0xFFFF3B30;
            }
        }
    }

    private GlassUiKit() {}

    public static int dp(Context ctx, float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    public static float dpf(Context ctx, float v) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics());
    }

    public static int withAlpha(int color, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0x00FFFFFF);
    }

    /**
     * SIM Air 蓝河通透 × Apple 水彩流体环境背景：
     * 用清爽鲜活的「晴空蓝 + 翡翠薄荷青 + 暖阳微光」替代单调纯灰与廉价紫色光斑，
     * 让液态玻璃与磨砂玻璃卡片在滚动与调参时透出肉眼可见的折射、通透与景深层次！
     */
    public static final class AmbientBackdropDrawable extends Drawable {
        private final ThemeState theme;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public AmbientBackdropDrawable(ThemeState theme) {
            this.theme = theme;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty() || b.width() < 2 || b.height() < 2) return;
            float w = b.width();
            float h = b.height();

            if (theme.dark) {
                paint.setShader(new LinearGradient(
                        0f, 0f, 0f, h,
                        new int[]{0xFF0A1020, 0xFF07090F, 0xFF060B12},
                        new float[]{0f, 0.52f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawRect(b, paint);

                // 右上：SIM Air 鲜活蓝河主光池（零紫色）
                paint.setShader(new RadialGradient(
                        w * 0.82f, h * 0.09f, w * 0.88f,
                        new int[]{withAlpha(theme.accent, 118), withAlpha(theme.accent, 34), 0x00000000},
                        new float[]{0f, 0.50f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawRect(b, paint);

                // 左中：清新翡翠青蓝水光（让液态玻璃卡片边缘清晰透光）
                paint.setShader(new RadialGradient(
                        w * 0.12f, h * 0.44f, w * 0.78f,
                        new int[]{0x580EA5E9, 0x1E06B6D4, 0x00000000},
                        new float[]{0f, 0.54f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawRect(b, paint);

                // 右下：温润祖母绿微光（映衬底部水滴玻璃导航栏）
                paint.setShader(new RadialGradient(
                        w * 0.78f, h * 0.84f, w * 0.72f,
                        new int[]{0x4810B981, 0x1814B8A6, 0x00000000},
                        new float[]{0f, 0.55f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawRect(b, paint);
            } else {
                paint.setShader(new LinearGradient(
                        0f, 0f, 0f, h,
                        new int[]{0xFFF0F5FF, 0xFFEFF4FA, 0xFFEAF4F6},
                        new float[]{0f, 0.50f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawRect(b, paint);

                // 右上：SIM Air 晴空蓝河主光池（清透鲜活，零 AI 紫）
                paint.setShader(new RadialGradient(
                        w * 0.84f, h * 0.08f, w * 0.86f,
                        new int[]{withAlpha(theme.accent, 76), withAlpha(theme.accent, 22), 0x00000000},
                        new float[]{0f, 0.50f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawRect(b, paint);

                // 左中：清新冰川青蓝水彩光晕（卡片透出明显液态玻璃层次）
                paint.setShader(new RadialGradient(
                        w * 0.10f, h * 0.42f, w * 0.76f,
                        new int[]{0x4A06B6D4, 0x1838BDF8, 0x00000000},
                        new float[]{0f, 0.52f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawRect(b, paint);

                // 右下：柔润薄荷青碧光池（让底部水滴玻璃滑块通透悬浮）
                paint.setShader(new RadialGradient(
                        w * 0.80f, h * 0.82f, w * 0.72f,
                        new int[]{0x4410B981, 0x1634D399, 0x00000000},
                        new float[]{0f, 0.55f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawRect(b, paint);

                // 左下：极淡暖杏日光点缀（中和冷调，告别冰冷单调感）
                paint.setShader(new RadialGradient(
                        w * 0.16f, h * 0.90f, w * 0.62f,
                        new int[]{0x2E3B82F6, 0x00000000},
                        new float[]{0f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawRect(b, paint);
            }
            paint.setShader(null);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    /**
     * 双模式纯净光学玻璃卡片表面：
     * - 液态玻璃：纯净无色偏透明体 + 顶部锐利镜面高光 + 极细中性折光描边（去除底部蓝紫染色）；
     * - 磨砂玻璃：均匀温润瓷白 / 曜石雾面 + 极细柔和中性描边；
     * 两种模式均实时响应 0–100% 强度滑杆调节。
     */
    public static final class GlassSurfaceDrawable extends Drawable {
        private final float radiusPx;
        private final boolean dark;
        private boolean liquid;
        private int strength;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint specularPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final RectF inner = new RectF();

        public GlassSurfaceDrawable(Context ctx, ThemeState theme, float radiusDp) {
            this.radiusPx = dpf(ctx, radiusDp);
            this.dark = theme.dark;
            this.liquid = theme.liquid;
            this.strength = theme.strength;
            this.strokePaint.setStyle(Paint.Style.STROKE);
            this.specularPaint.setStyle(Paint.Style.STROKE);
        }

        public void updateGlass(boolean liquid, int strength) {
            this.liquid = liquid;
            this.strength = Math.max(0, Math.min(100, strength));
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty() || b.width() < 6 || b.height() < 6) return;
            float k = strength / 100f;
            float inset = Math.max(1f, radiusPx * 0.028f);
            rect.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset);

            if (liquid) {
                // 液态玻璃：明显更通透的光学玻璃体，让背后的蓝河/冰川青水光清晰折射透出！
                int bodyAlpha = dark
                        ? Math.round(140 + 58 * (1f - k * 0.52f))
                        : Math.round(162 + 54 * (1f - k * 0.48f));
                int topC = dark
                        ? withAlpha(0xFFFFFFFF, Math.round(28 + 56 * k))
                        : withAlpha(0xFFFFFFFF, Math.round(196 + 52 * k));
                int midC = dark
                        ? withAlpha(0xFF141926, bodyAlpha)
                        : withAlpha(0xFFFAFDFE, bodyAlpha);
                int botC = dark
                        ? withAlpha(0xFF0E1420, Math.round(bodyAlpha * 0.88f))
                        : withAlpha(0xFFF0F6FC, Math.round(bodyAlpha * 0.90f));

                fillPaint.setShader(new LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        new int[]{topC, midC, botC},
                        new float[]{0f, 0.36f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawRoundRect(rect, radiusPx, radiusPx, fillPaint);

                // 外圈锐利折光镜面描边（顶部纯白高光 -> 底部冷透晶边）
                strokePaint.setStrokeWidth(Math.max(1.35f, 1.3f + 0.95f * k));
                strokePaint.setShader(new LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        dark
                                ? new int[]{
                                        withAlpha(0xFFFFFFFF, Math.round(64 + 110 * k)),
                                        withAlpha(0xFFFFFFFF, Math.round(22 + 30 * k)),
                                        withAlpha(0xFF7DD3FC, Math.round(38 + 56 * k))
                                }
                                : new int[]{
                                        withAlpha(0xFFFFFFFF, Math.round(225 + 30 * k)),
                                        withAlpha(0xFFFFFFFF, Math.round(110 + 70 * k)),
                                        withAlpha(0xFF0EA5E9, Math.round(32 + 48 * k))
                                },
                        new float[]{0f, 0.48f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawRoundRect(rect, radiusPx, radiusPx, strokePaint);

                // 内层液态镜面折光高光棱线
                inner.set(rect.left + 2.2f, rect.top + 2.2f, rect.right - 2.2f, rect.bottom - 2.2f);
                float shineH = Math.max(2f, Math.min(inner.height() * 0.42f, 76f));
                specularPaint.setStrokeWidth(1.3f);
                specularPaint.setShader(new LinearGradient(
                        inner.left, inner.top, inner.left, inner.top + shineH,
                        new int[]{withAlpha(0xFFFFFFFF, dark ? Math.round(32 + 72 * k) : Math.round(150 + 95 * k)), 0x00FFFFFF},
                        null,
                        Shader.TileMode.CLAMP
                ));
                canvas.drawRoundRect(inner, Math.max(4f, radiusPx - 2.2f), Math.max(4f, radiusPx - 2.2f), specularPaint);
            } else {
                // 磨砂玻璃：厚实匀净雾面漫反射，与液态玻璃形成肉眼鲜明对比
                int frostAlpha = dark
                        ? Math.round(176 + 70 * k)
                        : Math.round(196 + 56 * k);
                int cTop = dark ? withAlpha(0xFF1A202E, frostAlpha) : withAlpha(0xFFFFFFFF, frostAlpha);
                int cBot = dark ? withAlpha(0xFF141824, frostAlpha) : withAlpha(0xFFF5F8FC, frostAlpha);
                fillPaint.setShader(new LinearGradient(
                        rect.left, rect.top, rect.left, rect.bottom,
                        cTop, cBot, Shader.TileMode.CLAMP
                ));
                canvas.drawRoundRect(rect, radiusPx, radiusPx, fillPaint);

                strokePaint.setShader(null);
                strokePaint.setStrokeWidth(1.2f);
                strokePaint.setColor(dark
                        ? withAlpha(0xFFFFFFFF, Math.round(22 + 24 * k))
                        : withAlpha(0xFF1E293B, Math.round(18 + 18 * k)));
                canvas.drawRoundRect(rect, radiusPx, radiusPx, strokePaint);

                specularPaint.setShader(null);
                specularPaint.setStrokeWidth(1.0f);
                specularPaint.setColor(withAlpha(0xFFFFFFFF, dark ? Math.round(16 + 20 * k) : Math.round(135 + 85 * k)));
                canvas.drawLine(rect.left + radiusPx * 0.65f, rect.top + 1.5f,
                        rect.right - radiusPx * 0.65f, rect.top + 1.5f, specularPaint);
            }
            fillPaint.setShader(null);
            strokePaint.setShader(null);
            specularPaint.setShader(null);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /**
     * 主操作按钮背景：克制高级实心微质感（亮色曜石黑 / 暗色象牙白），零廉价蓝紫渐变。
     */
    public static GradientDrawable makePrimaryButtonBg(Context ctx, ThemeState theme, float radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{theme.ctaFillStart, theme.ctaFillEnd}
        );
        d.setCornerRadius(dpf(ctx, radiusDp));
        d.setStroke(Math.max(1, dp(ctx, 0.7f)), theme.ctaStroke);
        return d;
    }

    /**
     * 次级操作按钮背景：统一纯净中性浅灰 / 深石墨填充 + 极细中性描边。
     */
    public static GradientDrawable makeSecondaryButtonBg(Context ctx, ThemeState theme, float radiusDp) {
        return makeSoftPillBg(ctx, theme.secFill, theme.secStroke, radiusDp);
    }

    /**
     * 兼容调用入口（已升级为克制微纵向质感，不再使用夸张蓝紫对角渐变）。
     */
    public static GradientDrawable makeGradientButtonBg(Context ctx, int startColor, int endColor, float radiusDp) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{startColor, endColor});
        d.setCornerRadius(dpf(ctx, radiusDp));
        d.setStroke(Math.max(1, dp(ctx, 0.7f)), 0x24FFFFFF);
        return d;
    }

    public static GradientDrawable makeSoftPillBg(Context ctx, int fillColor, int strokeColor, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dpf(ctx, radiusDp));
        if (strokeColor != 0) {
            d.setStroke(Math.max(1, dp(ctx, 0.75f)), strokeColor);
        }
        return d;
    }

    /**
     * Apple 风格弹簧开关（已修复连续点击动画叠加泄漏）。
     */
    public static final class AppleSwitchView extends View {
        public interface OnCheckedChangeListener {
            void onChanged(boolean checked);
        }

        private boolean checked;
        private float anim = 0f;
        private ValueAnimator activeAnim = null;
        private final int onColor;
        private final int offColor;
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF trackRect = new RectF();
        private OnCheckedChangeListener listener;

        public AppleSwitchView(Context ctx, ThemeState theme, boolean initial) {
            super(ctx);
            this.checked = initial;
            this.anim = initial ? 1f : 0f;
            this.onColor = theme.switchOn;
            this.offColor = theme.dark ? 0x52767680 : 0x33787880;
            this.thumbPaint.setColor(0xFFFFFFFF);
            setClickable(true);
            setFocusable(true);
            setOnClickListener(v -> {
                setChecked(!checked, true);
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                if (listener != null) listener.onChanged(checked);
            });
        }

        public void setOnCheckedChangeListener(OnCheckedChangeListener l) {
            this.listener = l;
        }

        public boolean isChecked() {
            return checked;
        }

        public void setChecked(boolean value, boolean animate) {
            if (this.checked == value && (!animate || anim == (value ? 1f : 0f))) return;
            this.checked = value;
            if (activeAnim != null) {
                activeAnim.cancel();
                activeAnim = null;
            }
            if (!animate) {
                this.anim = value ? 1f : 0f;
                invalidate();
                return;
            }
            activeAnim = ValueAnimator.ofFloat(anim, value ? 1f : 0f);
            activeAnim.setDuration(230);
            activeAnim.setInterpolator(new OvershootInterpolator(1.05f));
            activeAnim.addUpdateListener(a -> {
                anim = (Float) a.getAnimatedValue();
                invalidate();
            });
            activeAnim.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (activeAnim != null) {
                activeAnim.cancel();
                activeAnim = null;
            }
            super.onDetachedFromWindow();
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            setMeasuredDimension(dp(getContext(), 50), dp(getContext(), 30));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 4f || h <= 4f) return;
            float r = h / 2f;
            trackRect.set(0, 0, w, h);
            trackPaint.setColor(blendColor(offColor, onColor, Math.max(0f, Math.min(1f, anim))));
            canvas.drawRoundRect(trackRect, r, r, trackPaint);

            float pad = dp(getContext(), 2.5f);
            float thumbR = (h - pad * 2f) / 2f;
            float cx = pad + thumbR + Math.max(0f, Math.min(1f, anim)) * (w - pad * 2f - thumbR * 2f);
            float cy = h / 2f;
            thumbPaint.setShadowLayer(dpf(getContext(), 2.2f), 0f, dpf(getContext(), 1.1f), 0x2E000000);
            canvas.drawCircle(cx, cy, thumbR, thumbPaint);
            thumbPaint.clearShadowLayer();
        }
    }

    /**
     * 可拖动精密胶囊滑杆（纯白光学滑钮 + 中性微影 + 克制单一蓝轨）。
     */
    public static final class CapsuleSliderView extends View {
        public interface OnValueChangeListener {
            void onChanged(int value, boolean fromUser);
        }

        private final int minVal;
        private final int maxVal;
        private int value;
        private final int accent;
        private final boolean dark;
        private boolean dragging = false;
        private final Paint trackBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint trackFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF trackRect = new RectF();
        private final RectF thumbRect = new RectF();
        private OnValueChangeListener listener;

        public CapsuleSliderView(Context ctx, ThemeState theme, int minVal, int maxVal, int initial) {
            super(ctx);
            this.minVal = minVal;
            this.maxVal = Math.max(minVal + 1, maxVal);
            this.value = clamp(initial, minVal, this.maxVal);
            this.accent = theme.accent;
            this.dark = theme.dark;
            this.thumbStrokePaint.setStyle(Paint.Style.STROKE);
        }

        public void setOnValueChangeListener(OnValueChangeListener l) {
            this.listener = l;
        }

        public int getValue() {
            return value;
        }

        public void setValue(int v) {
            int nv = clamp(v, minVal, maxVal);
            if (nv != value) {
                value = nv;
                invalidate();
            }
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            setMeasuredDimension(w, dp(getContext(), 38));
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                dragging = true;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                updateFromX(event.getX(), true);
                return true;
            } else if (action == MotionEvent.ACTION_MOVE) {
                updateFromX(event.getX(), true);
                return true;
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                dragging = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                invalidate();
                return true;
            }
            return super.onTouchEvent(event);
        }

        private void updateFromX(float x, boolean fromUser) {
            float thumbW = dpf(getContext(), 28);
            float left = thumbW / 2f + dpf(getContext(), 2);
            float right = getWidth() - thumbW / 2f - dpf(getContext(), 2);
            float frac = right > left ? Math.max(0f, Math.min(1f, (x - left) / (right - left))) : 0f;
            int nv = Math.round(minVal + frac * (maxVal - minVal));
            if (nv != value) {
                value = nv;
                invalidate();
                if (listener != null) listener.onChanged(value, fromUser);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 4f || h <= 4f) return;
            float cy = h / 2f;
            float thumbW = dpf(getContext(), dragging ? 31 : 27);
            float thumbH = dpf(getContext(), dragging ? 23 : 21);
            float trackH = dpf(getContext(), 4.2f);
            float left = thumbW / 2f + dpf(getContext(), 2);
            float right = w - thumbW / 2f - dpf(getContext(), 2);
            if (right <= left) return;
            float frac = (float) (value - minVal) / (float) (maxVal - minVal);
            float cx = left + frac * (right - left);

            trackBgPaint.setColor(dark ? 0x2AFFFFFF : 0x1D12141A);
            trackRect.set(left, cy - trackH / 2f, right, cy + trackH / 2f);
            canvas.drawRoundRect(trackRect, trackH, trackH, trackBgPaint);

            trackFillPaint.setColor(accent);
            trackRect.set(left, cy - trackH / 2f, Math.max(left + trackH, cx), cy + trackH / 2f);
            canvas.drawRoundRect(trackRect, trackH, trackH, trackFillPaint);

            thumbRect.set(cx - thumbW / 2f, cy - thumbH / 2f, cx + thumbW / 2f, cy + thumbH / 2f);
            thumbPaint.setColor(0xFFFFFFFF);
            thumbPaint.setShadowLayer(dpf(getContext(), 3.2f), 0f, dpf(getContext(), 1.4f),
                    dark ? 0x66000000 : 0x26000000);
            canvas.drawRoundRect(thumbRect, thumbH / 2f, thumbH / 2f, thumbPaint);
            thumbPaint.clearShadowLayer();

            thumbStrokePaint.setStrokeWidth(dpf(getContext(), 0.9f));
            thumbStrokePaint.setColor(dark ? 0x22FFFFFF : 0x1812141A);
            canvas.drawRoundRect(thumbRect, thumbH / 2f, thumbH / 2f, thumbStrokePaint);
        }
    }

    /**
     * 带弹性纯白胶囊滑块的分段选择器（支持可选自绘矢量图标，已修复动画叠加泄漏）。
     */
    public static final class PillSegmentView extends FrameLayout {
        public interface OnSelectListener {
            void onSelected(int index);
        }

        private final String[] labels;
        private final VectorIcons.Icon[] icons;
        private int selectedIndex;
        private float indicatorPos;
        private ValueAnimator activeAnim = null;
        private final boolean dark;
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pillStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bgRect = new RectF();
        private final RectF pillRect = new RectF();
        private final TextView[] textViews;
        private final ImageView[] iconViews;
        private OnSelectListener listener;

        public PillSegmentView(Context ctx, ThemeState theme, String[] labels, int initialIndex) {
            this(ctx, theme, labels, null, initialIndex);
        }

        public PillSegmentView(Context ctx, ThemeState theme, String[] labels, VectorIcons.Icon[] icons, int initialIndex) {
            super(ctx);
            this.labels = labels;
            this.icons = icons;
            this.selectedIndex = initialIndex < 0 ? -1 : Math.min(labels.length - 1, initialIndex);
            this.indicatorPos = Math.max(0, this.selectedIndex);
            this.dark = theme.dark;
            this.pillStrokePaint.setStyle(Paint.Style.STROKE);
            setWillNotDraw(false);

            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutParams(new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 40)));

            this.textViews = new TextView[labels.length];
            this.iconViews = new ImageView[labels.length];
            for (int i = 0; i < labels.length; i++) {
                final int idx = i;
                LinearLayout cell = new LinearLayout(ctx);
                cell.setOrientation(LinearLayout.HORIZONTAL);
                cell.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                cell.setLayoutParams(clp);

                if (icons != null && i < icons.length && icons[i] != null) {
                    ImageView iv = new ImageView(ctx);
                    LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(ctx, 15), dp(ctx, 15));
                    ilp.rightMargin = dp(ctx, 5);
                    cell.addView(iv, ilp);
                    iconViews[i] = iv;
                }

                TextView tv = new TextView(ctx);
                tv.setText(labels[i]);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, labels.length >= 4 ? 12f : 13f);
                tv.setGravity(Gravity.CENTER);
                tv.setSingleLine(true);
                tv.setTypeface(Typeface.DEFAULT_BOLD);
                cell.addView(tv);
                textViews[i] = tv;

                cell.setOnClickListener(v -> {
                    select(idx, true);
                    v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    if (listener != null) listener.onSelected(idx);
                });
                row.addView(cell);
            }
            addView(row);
            refreshTextColors();
        }

        public void setOnSelectListener(OnSelectListener l) {
            this.listener = l;
        }

        public void select(int index, boolean animate) {
            if (activeAnim != null) {
                activeAnim.cancel();
                activeAnim = null;
            }
            if (index < 0) {
                selectedIndex = -1;
                refreshTextColors();
                invalidate();
                return;
            }
            int clamped = Math.max(0, Math.min(labels.length - 1, index));
            boolean wasUnselected = (selectedIndex < 0);
            selectedIndex = clamped;
            refreshTextColors();
            if (!animate || wasUnselected) {
                indicatorPos = clamped;
                invalidate();
                return;
            }
            activeAnim = ValueAnimator.ofFloat(indicatorPos, clamped);
            activeAnim.setDuration(260);
            activeAnim.setInterpolator(new DecelerateInterpolator(1.6f));
            activeAnim.addUpdateListener(a -> {
                indicatorPos = (Float) a.getAnimatedValue();
                invalidate();
            });
            activeAnim.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (activeAnim != null) {
                activeAnim.cancel();
                activeAnim = null;
            }
            super.onDetachedFromWindow();
        }

        private void refreshTextColors() {
            for (int i = 0; i < textViews.length; i++) {
                boolean active = (i == selectedIndex);
                int col = dark
                        ? (active ? 0xFFFFFFFF : 0xFF9AA1B0)
                        : (active ? 0xFF12141A : 0xFF6B7280);
                textViews[i].setTextColor(col);
                if (iconViews[i] != null && icons != null && i < icons.length && icons[i] != null) {
                    iconViews[i].setImageDrawable(VectorIcons.of(getContext(), icons[i], col, 15f));
                }
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 4f || h <= 4f) return;
            float r = h / 2f;
            bgRect.set(0, 0, w, h);
            bgPaint.setColor(dark ? 0x5508090D : 0x1212141A);
            canvas.drawRoundRect(bgRect, r, r, bgPaint);

            float pad = dpf(getContext(), 3.0f);
            if (selectedIndex < 0) return;
            float segW = (w - pad * 2f) / labels.length;
            float left = pad + indicatorPos * segW;
            pillRect.set(left, pad, left + segW, h - pad);

            if (dark) {
                pillPaint.setColor(0xFF2B2F3C);
                pillPaint.clearShadowLayer();
            } else {
                pillPaint.setColor(0xFFFFFFFF);
                pillPaint.setShadowLayer(dpf(getContext(), 2.5f), 0f, dpf(getContext(), 1.0f), 0x1A000000);
            }
            canvas.drawRoundRect(pillRect, (h - pad * 2f) / 2f, (h - pad * 2f) / 2f, pillPaint);
            pillPaint.clearShadowLayer();

            pillStrokePaint.setStrokeWidth(dpf(getContext(), 0.85f));
            pillStrokePaint.setColor(dark ? 0x26FFFFFF : 0x1412141A);
            canvas.drawRoundRect(pillRect, (h - pad * 2f) / 2f, (h - pad * 2f) / 2f, pillStrokePaint);
        }
    }

    /**
     * 磨砂 / 液态玻璃材质专属控制面板（磨砂默认65%、液态默认72%、各自独立记忆）。
     */
    public static final class GlassAppearancePanel extends LinearLayout {
        public interface OnGlassChangeListener {
            void onGlassChanged(boolean liquid, int strength);
        }

        private final PillSegmentView modeSeg;
        private final TextView strengthLabel;
        private final TextView strengthPercent;
        private final CapsuleSliderView slider;
        private OnGlassChangeListener listener;

        public GlassAppearancePanel(Context ctx, ThemeState theme) {
            super(ctx);
            setOrientation(VERTICAL);

            boolean isLiquid = !Prefs.GLASS_FROSTED.equals(Prefs.getGlassMode(ctx));
            modeSeg = new PillSegmentView(
                    ctx, theme,
                    new String[]{"磨砂玻璃", "液态玻璃"},
                    new VectorIcons.Icon[]{VectorIcons.Icon.FROSTED, VectorIcons.Icon.LIQUID},
                    isLiquid ? 1 : 0);
            addView(modeSeg, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout tuneRow = new LinearLayout(ctx);
            tuneRow.setOrientation(HORIZONTAL);
            tuneRow.setGravity(Gravity.CENTER_VERTICAL);
            LayoutParams tuneLp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tuneLp.topMargin = dp(ctx, 10);
            addView(tuneRow, tuneLp);

            strengthLabel = new TextView(ctx);
            strengthLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            strengthLabel.setTextColor(theme.textSecondary);
            tuneRow.addView(strengthLabel);

            slider = new CapsuleSliderView(ctx, theme, 0, 100, Prefs.getActiveGlassStrength(ctx));
            LayoutParams slp = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            slp.leftMargin = dp(ctx, 10);
            slp.rightMargin = dp(ctx, 10);
            tuneRow.addView(slider, slp);

            strengthPercent = new TextView(ctx);
            strengthPercent.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            strengthPercent.setTypeface(Typeface.DEFAULT_BOLD);
            strengthPercent.setTextColor(theme.textPrimary);
            strengthPercent.setMinWidth(dp(ctx, 42));
            strengthPercent.setGravity(Gravity.END);
            tuneRow.addView(strengthPercent);

            syncLabels(ctx);

            modeSeg.setOnSelectListener(idx -> {
                String mode = (idx == 0) ? Prefs.GLASS_FROSTED : Prefs.GLASS_LIQUID;
                Prefs.setGlassMode(ctx, mode);
                int s = Prefs.getActiveGlassStrength(ctx);
                slider.setValue(s);
                syncLabels(ctx);
                notifyListener(ctx);
            });

            slider.setOnValueChangeListener((v, fromUser) -> {
                if (fromUser) {
                    Prefs.setActiveGlassStrength(ctx, v);
                    syncLabels(ctx);
                    notifyListener(ctx);
                }
            });
        }

        public void setOnGlassChangeListener(OnGlassChangeListener l) {
            this.listener = l;
        }

        public void resetToDefaults(Context ctx) {
            Prefs.resetGlassDefaults(ctx);
            modeSeg.select(1, true);
            slider.setValue(Prefs.getActiveGlassStrength(ctx));
            syncLabels(ctx);
            notifyListener(ctx);
        }

        private void syncLabels(Context ctx) {
            boolean liq = !Prefs.GLASS_FROSTED.equals(Prefs.getGlassMode(ctx));
            int s = Prefs.getActiveGlassStrength(ctx);
            strengthLabel.setText(liq ? "折射强度" : "磨砂程度");
            strengthPercent.setText(s + "%");
        }

        private void notifyListener(Context ctx) {
            if (listener != null) {
                boolean liq = !Prefs.GLASS_FROSTED.equals(Prefs.getGlassMode(ctx));
                listener.onGlassChanged(liq, Prefs.getActiveGlassStrength(ctx));
            }
        }
    }

    /**
     * 按 glass-dock 技能规范原生实现的「水滴导航 · 可拖动光学玻璃滑块」：
     * - 抛物线变色水滴 + 8 颗递减尾迹 + 速度纵向拉伸 + 落地飞溅微粒 + 底座微倾轻沉回弹 + 内嵌精致微缩点阵；
     * - 纯净中性光学玻璃底座与滑块（零廉价蓝紫染色），使用自绘矢量图标替代 Unicode 字符；
     * - 拖动中仅预览位置（上方悬浮水滴预览球 + 玻璃滑块弹性拉伸），松手吸附最近项并仅提交一次，取消手势回退原项；
     * - 遵循系统「减少动态效果 (ANIMATOR_DURATION_SCALE == 0)」直接切换。
     */
    public static final class FloatingGlassDockView extends View {
        public interface OnTabChangeListener {
            void onTabChanged(int index);
        }

        private final String[] tabs;
        private final VectorIcons.Icon[] tabIcons;
        private final int[] tabColors;
        private int selectedIndex = 0;
        private int previewIndex = 0;

        private final boolean dark;
        private boolean liquid;
        private int strength;

        private boolean animRunning = false;
        private long animStartNs = 0L;
        private float nowUnit = 100f;

        private float hopFromX = 0f;
        private float hopFromY = 0f;
        private int hopFromColor;
        private float hopGlassFromX = 0f;
        private int hopTargetIndex = 0;
        private float hopStartUnit = -200f;
        private float hopEndUnit = -180f;
        private float hopArcHeightPx = 0f;
        private boolean hopLanded = true;

        private boolean pointerActive = false;
        private boolean dragging = false;
        private float downX = 0f;
        private float dragX = 0f;

        private float dockTopPx = 0f;
        private float dockH = 0f;
        private float dockCenterY = 0f;
        private float dockLeftPx = 0f;
        private float dockRightPx = 0f;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clipCapsule = new Path();
        private final Path clipLens = new Path();
        private final Path arcPath = new Path();
        private final RectF dockRect = new RectF();
        private final RectF lensRect = new RectF();
        private final RectF ovalRect = new RectF();
        private OnTabChangeListener listener;

        private final Runnable frameTicker = new Runnable() {
            @Override
            public void run() {
                if (!animRunning) return;
                nowUnit = (android.os.SystemClock.uptimeMillis() - animStartNs) * 0.06f;
                invalidate();
                float age = nowUnit - hopEndUnit;
                if (!dragging && hopLanded && age >= 42f) {
                    animRunning = false;
                    return;
                }
                postOnAnimation(this);
            }
        };

        public FloatingGlassDockView(Context ctx, ThemeState theme, String[] tabs, VectorIcons.Icon[] tabIcons) {
            super(ctx);
            this.tabs = tabs;
            this.tabIcons = tabIcons;
            this.dark = theme.dark;
            this.liquid = theme.liquid;
            this.strength = theme.strength;
            // SIM Air 鲜活蓝河 + 翡翠青碧双色水滴（高辨识度，零荧光紫）
            this.tabColors = new int[]{
                    theme.accent,
                    theme.dark ? 0xFF2DD87E : 0xFF0EA5E9
            };
            this.hopFromColor = tabColors[0];
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setTypeface(Typeface.DEFAULT_BOLD);
            textPaint.setTextSize(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP, 13.8f, ctx.getResources().getDisplayMetrics()));
            animStartNs = android.os.SystemClock.uptimeMillis() - 5000L;
            nowUnit = 300f;
            setClickable(true);
        }

        public void setOnTabChangeListener(OnTabChangeListener l) {
            this.listener = l;
        }

        public void updateGlass(boolean liquid, int strength) {
            this.liquid = liquid;
            this.strength = Math.max(0, Math.min(100, strength));
            invalidate();
        }

        public int getSelectedIndex() {
            return selectedIndex;
        }

        public void selectTab(int index, boolean animate, boolean notify) {
            int clamped = Math.max(0, Math.min(tabs.length - 1, index));
            boolean changed = (clamped != selectedIndex);
            startHopTo(clamped, animate && !isReducedMotion(), false);
            selectedIndex = clamped;
            previewIndex = clamped;
            if (notify && changed && listener != null) {
                listener.onTabChanged(clamped);
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = MeasureSpec.getSize(widthMeasureSpec);
            int h = dp(getContext(), 106);
            setMeasuredDimension(w, h);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            float padSide = dpf(getContext(), 8f);
            dockH = dpf(getContext(), 58f);
            dockTopPx = dpf(getContext(), 40f);
            dockCenterY = dockTopPx + dockH / 2f;
            dockLeftPx = padSide;
            dockRightPx = w - padSide;
            if (hopLanded) {
                hopFromX = centerXOf(selectedIndex);
                hopFromY = dockTopPx + dpf(getContext(), 14f);
                hopGlassFromX = hopFromX;
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            animRunning = false;
            removeCallbacks(frameTicker);
            super.onDetachedFromWindow();
        }

        private float centerXOf(int idx) {
            float innerPad = dpf(getContext(), 5f);
            float innerW = Math.max(1f, (dockRightPx - dockLeftPx) - innerPad * 2f);
            float segW = innerW / tabs.length;
            return dockLeftPx + innerPad + segW * (idx + 0.5f);
        }

        private int colorOf(int idx) {
            return tabColors[idx % tabColors.length];
        }

        private boolean isReducedMotion() {
            try {
                float s = android.provider.Settings.Global.getFloat(
                        getContext().getContentResolver(),
                        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
                return s == 0f;
            } catch (Throwable ignored) {
                return false;
            }
        }

        private void wakeAnim() {
            if (!animRunning) {
                animRunning = true;
                postOnAnimation(frameTicker);
            }
        }

        private void startHopTo(int target, boolean animate, boolean fromDragRelease) {
            nowUnit = (android.os.SystemClock.uptimeMillis() - animStartNs) * 0.06f;
            float perchY = dockTopPx + dpf(getContext(), 12f);
            if (!animate || getWidth() <= 4) {
                hopTargetIndex = target;
                hopFromX = centerXOf(target);
                hopFromY = perchY;
                hopFromColor = colorOf(target);
                hopGlassFromX = hopFromX;
                hopStartUnit = nowUnit - 40f;
                hopEndUnit = nowUnit - 39f;
                hopArcHeightPx = 0f;
                hopLanded = true;
                invalidate();
                return;
            }
            if (fromDragRelease) {
                hopFromX = dragX;
                hopFromY = dockTopPx - dpf(getContext(), 8f);
                hopFromColor = colorOf(previewIndex);
                hopGlassFromX = dragX;
                hopTargetIndex = target;
                hopStartUnit = nowUnit;
                hopEndUnit = nowUnit + 12f;
                hopArcHeightPx = dpf(getContext(), 4f);
                hopLanded = false;
            } else if (nowUnit < hopEndUnit) {
                float[] cur = sampleDroplet(nowUnit);
                float curGlassX = currentSlideX(nowUnit);
                float dist = Math.abs(centerXOf(target) - cur[0]);
                hopFromX = cur[0];
                hopFromY = cur[1];
                hopFromColor = currentDropletColor(nowUnit);
                hopGlassFromX = curGlassX;
                hopTargetIndex = target;
                hopStartUnit = nowUnit;
                hopEndUnit = nowUnit + Math.max(15f, 16f + dist / Math.max(1f, dpf(getContext(), 18f)));
                hopArcHeightPx = Math.max(dpf(getContext(), 10f), dpf(getContext(), 28f));
                hopLanded = false;
            } else {
                float startX = centerXOf(selectedIndex);
                hopFromX = startX;
                hopFromY = perchY;
                hopFromColor = colorOf(selectedIndex);
                hopGlassFromX = startX;
                hopTargetIndex = target;
                hopStartUnit = nowUnit;
                hopEndUnit = nowUnit + (target == selectedIndex ? 14f : 22f);
                hopArcHeightPx = target == selectedIndex ? dpf(getContext(), 18f) : dpf(getContext(), 32f);
                hopLanded = false;
            }
            wakeAnim();
        }

        private float clamp01(float v) {
            return Math.max(0f, Math.min(1f, v));
        }

        private float easeInOutSine(float u) {
            return (float) (-(Math.cos(Math.PI * clamp01(u)) - 1.0) * 0.5);
        }

        private float easeOutCubic(float u) {
            float inv = 1f - clamp01(u);
            return 1f - inv * inv * inv;
        }

        private float currentSlideX(float t) {
            if (dragging) return dragX;
            float dur = Math.max(1f, hopEndUnit - hopStartUnit);
            float u = clamp01((t - hopStartUnit) / dur);
            float eased = easeInOutSine(clamp01(u / 0.92f));
            return hopGlassFromX + (centerXOf(hopTargetIndex) - hopGlassFromX) * eased;
        }

        private float currentSlideStretch(float t) {
            if (dragging) {
                float dist = Math.abs(dragX - centerXOf(previewIndex));
                return Math.min(0.95f, 0.35f + dist / Math.max(1f, dpf(getContext(), 48f)));
            }
            float dur = Math.max(1f, hopEndUnit - hopStartUnit);
            float u = clamp01((t - hopStartUnit) / dur);
            float travel = Math.abs(centerXOf(hopTargetIndex) - hopGlassFromX);
            return (float) (Math.sin(Math.PI * clamp01(u / 0.92f)) * Math.min(1f, travel / Math.max(1f, dpf(getContext(), 40f))));
        }

        private float[] sampleDroplet(float t) {
            float dur = Math.max(1f, hopEndUnit - hopStartUnit);
            float u = clamp01((t - hopStartUnit) / dur);
            float toX = centerXOf(hopTargetIndex);
            float toY = dockTopPx + dpf(getContext(), 12f);
            float x = hopFromX + (toX - hopFromX) * u;
            float y = hopFromY + (toY - hopFromY) * u - 4f * hopArcHeightPx * u * (1f - u);
            return new float[]{x, y};
        }

        private int currentDropletColor(float t) {
            float dur = Math.max(1f, hopEndUnit - hopStartUnit);
            float u = clamp01((t - hopStartUnit) / dur);
            return blendColor(hopFromColor, colorOf(hopTargetIndex), easeInOutSine(clamp01(2f * u)));
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            int act = ev.getActionMasked();
            float x = ev.getX();
            float y = ev.getY();

            if (act == MotionEvent.ACTION_DOWN) {
                if (y < dockTopPx - dpf(getContext(), 6f)) {
                    return false;
                }
                pointerActive = true;
                dragging = false;
                downX = x;
                dragX = clampDragX(x);
                previewIndex = nearestTab(dragX);
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }

            if (!pointerActive) return false;

            if (act == MotionEvent.ACTION_MOVE) {
                if (!dragging && Math.abs(x - downX) > dpf(getContext(), 5f)) {
                    dragging = true;
                }
                if (dragging) {
                    dragX = clampDragX(x);
                    int nearest = nearestTab(dragX);
                    if (nearest != previewIndex) {
                        previewIndex = nearest;
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    }
                    invalidate();
                }
                return true;
            }

            if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                boolean wasDragging = dragging;
                pointerActive = false;
                dragging = false;

                if (act == MotionEvent.ACTION_CANCEL) {
                    previewIndex = selectedIndex;
                    startHopTo(selectedIndex, !isReducedMotion(), wasDragging);
                    return true;
                }

                int target = nearestTab(clampDragX(x));
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                boolean changed = (target != selectedIndex);
                startHopTo(target, !isReducedMotion(), wasDragging);
                selectedIndex = target;
                previewIndex = target;
                if (changed && listener != null) {
                    listener.onTabChanged(target);
                }
                return true;
            }
            return false;
        }

        private float clampDragX(float x) {
            float minX = centerXOf(0);
            float maxX = centerXOf(tabs.length - 1);
            return Math.max(minX, Math.min(maxX, x));
        }

        private int nearestTab(float x) {
            int best = 0;
            float bestD = Float.MAX_VALUE;
            for (int i = 0; i < tabs.length; i++) {
                float d = Math.abs(x - centerXOf(i));
                if (d < bestD) {
                    bestD = d;
                    best = i;
                }
            }
            return best;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 8f || h <= 8f || dockH <= 4f) return;

            nowUnit = (android.os.SystemClock.uptimeMillis() - animStartNs) * 0.06f;
            float k = strength / 100f;
            float age = dragging ? 32f : (nowUnit - hopEndUnit);
            int activeIdx = dragging ? previewIndex : hopTargetIndex;
            if (!dragging && age >= 0f && !hopLanded) {
                hopLanded = true;
            }

            boolean reduced = isReducedMotion();
            float recoil = (!reduced && age >= 0f && age < 32f)
                    ? (float) (Math.exp(-age / 5.2) * Math.sin(0.374 * age))
                    : 0f;
            float sinkPx = dpf(getContext(), 4.2f) * recoil;
            float tiltDeg = (activeIdx == 0 ? -1f : 1f) * recoil * 1.45f;

            // === 1. 纯净中性光学玻璃底座 ===
            canvas.save();
            canvas.translate(0f, sinkPx);
            canvas.rotate(tiltDeg, w / 2f, dockCenterY);

            dockRect.set(dockLeftPx, dockTopPx, dockRightPx, dockTopPx + dockH);
            float dockRad = dockH / 2f;

            // 中性柔和投影
            paint.reset();
            paint.setAntiAlias(true);
            paint.setColor(dark ? 0xD813161E : 0xE6FFFFFF);
            paint.setShadowLayer(dpf(getContext(), 14f), 0f, dpf(getContext(), 6f), dark ? 0x8C000000 : 0x1E12141A);
            canvas.drawRoundRect(dockRect, dockRad, dockRad, paint);
            paint.clearShadowLayer();

            clipCapsule.reset();
            clipCapsule.addRoundRect(dockRect, dockRad, dockRad, Path.Direction.CW);

            canvas.save();
            canvas.clipPath(clipCapsule);

            // 液态玻璃通透底座 vs 磨砂雾面底座（增强液态通透折光与高光对比）
            if (liquid) {
                int topA = dark ? Math.round(44 + 62 * k) : Math.round(196 + 48 * k);
                int midA = dark ? Math.round(148 + 44 * (1f - k * 0.48f)) : Math.round(168 + 48 * (1f - k * 0.45f));
                paint.setShader(new LinearGradient(
                        dockRect.left, dockRect.top, dockRect.left, dockRect.bottom,
                        new int[]{
                                dark ? withAlpha(0xFFFFFFFF, topA) : withAlpha(0xFFFFFFFF, topA),
                                dark ? withAlpha(0xFF131928, midA) : withAlpha(0xFFF6FAFF, midA),
                                withAlpha(colorOf(activeIdx), dark ? Math.round(28 + 38 * k) : Math.round(16 + 24 * k))
                        },
                        new float[]{0f, 0.45f, 1f},
                        Shader.TileMode.CLAMP));
            } else {
                int frostA = dark ? Math.round(196 + 52 * k) : Math.round(212 + 40 * k);
                paint.setShader(new LinearGradient(
                        dockRect.left, dockRect.top, dockRect.left, dockRect.bottom,
                        dark ? withAlpha(0xFF1C2130, frostA) : withAlpha(0xFFFFFFFF, frostA),
                        dark ? withAlpha(0xFF141824, frostA) : withAlpha(0xFFF2F6FC, frostA),
                        Shader.TileMode.CLAMP));
            }
            canvas.drawRoundRect(dockRect, dockRad, dockRad, paint);
            paint.setShader(null);

            // === 2. 可拖动弹性光学玻璃滑块 ===
            float slideX = currentSlideX(nowUnit);
            float stretch = reduced ? 0f : currentSlideStretch(nowUnit);
            float flex = liquid ? (0.24f + 0.76f * k) : 0.20f;
            float basePillW = ((dockRightPx - dockLeftPx) - dpf(getContext(), 10f)) / tabs.length;
            float basePillH = dockH - dpf(getContext(), 10f);
            float pw = Math.min(dockRightPx - dockLeftPx - dpf(getContext(), 8f),
                    basePillW + stretch * dpf(getContext(), 14f) * flex + recoil * dpf(getContext(), 4f) + (dragging ? dpf(getContext(), 4f) : 0f));
            float ph = Math.max(dpf(getContext(), 34f),
                    basePillH - stretch * dpf(getContext(), 4.5f) * flex - recoil * dpf(getContext(), 2.5f) + (dragging ? dpf(getContext(), 2f) : 0f));
            float pillRad = ph / 2f;

            float minCx = dockLeftPx + dpf(getContext(), 5f) + pw / 2f;
            float maxCx = dockRightPx - dpf(getContext(), 5f) - pw / 2f;
            float clampedSlideX = Math.max(minCx, Math.min(maxCx, slideX));
            lensRect.set(clampedSlideX - pw / 2f, dockCenterY - ph / 2f, clampedSlideX + pw / 2f, dockCenterY + ph / 2f);

            int lensTint = dragging ? colorOf(previewIndex)
                    : (age < 0f ? currentDropletColor(nowUnit) : colorOf(activeIdx));

            clipLens.reset();
            clipLens.addRoundRect(lensRect, pillRad, pillRad, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clipLens);

            if (liquid) {
                paint.setShader(new LinearGradient(
                        lensRect.left, lensRect.top, lensRect.left, lensRect.bottom,
                        dark
                                ? new int[]{
                                        withAlpha(0xFFFFFFFF, Math.round(40 + 48 * k)),
                                        withAlpha(0xFFFFFFFF, Math.round(18 + 20 * k)),
                                        withAlpha(0xFFFFFFFF, Math.round(28 + 30 * k))
                                }
                                : new int[]{
                                        0xFAFFFFFF,
                                        withAlpha(0xFFF3F5F9, Math.round(215 + 32 * k)),
                                        withAlpha(0xFFEAEFF7, Math.round(205 + 35 * k))
                                },
                        new float[]{0f, 0.50f, 1f},
                        Shader.TileMode.CLAMP));
            } else {
                paint.setShader(new LinearGradient(
                        lensRect.left, lensRect.top, lensRect.left, lensRect.bottom,
                        dark ? withAlpha(0xFF313544, Math.round(180 + 55 * k)) : withAlpha(0xFFFFFFFF, Math.round(225 + 28 * k)),
                        dark ? withAlpha(0xFF252834, Math.round(180 + 55 * k)) : withAlpha(0xFFF1F3F8, Math.round(215 + 35 * k)),
                        Shader.TileMode.CLAMP));
            }
            canvas.drawRoundRect(lensRect, pillRad, pillRad, paint);
            paint.setShader(null);

            // 精致微缩点阵（严格裁切于可拖动小滑块内并保留通透边距）
            if (!reduced && age >= 0f && age < 38f) {
                float reveal = easeOutCubic(clamp01(age / 7f)) * (1f - clamp01((age - 22f) / 16f));
                if (reveal > 0.01f) {
                    float lcx = lensRect.centerX();
                    float lcy = lensRect.centerY();
                    int dotColor = colorOf(activeIdx);
                    float haloRx = Math.max(dpf(getContext(), 14f), pw * 0.28f);
                    paint.setShader(new RadialGradient(
                            lcx, lcy, haloRx,
                            new int[]{withAlpha(dotColor, Math.round(20 * reveal)), 0x00000000},
                            null, Shader.TileMode.CLAMP));
                    canvas.drawCircle(lcx, lcy, haloRx, paint);
                    paint.setShader(null);

                    float pulse = (float) (Math.exp(-age / 10.0) * Math.sin(age * 0.44));
                    float maxRx = Math.max(dpf(getContext(), 12f), pw * 0.32f) * reveal + dpf(getContext(), 1.1f) * pulse;
                    float maxRy = Math.max(dpf(getContext(), 7.5f), ph * 0.28f) * reveal + dpf(getContext(), 0.7f) * pulse;
                    float step = dpf(getContext(), 4.0f);
                    paint.setColor(withAlpha(dotColor, Math.round((dark ? 115 : 85) * reveal)));
                    for (int rr = -3; rr <= 3; rr++) {
                        for (int cc = -9; cc <= 9; cc++) {
                            float dx = cc * step;
                            float dy = rr * step;
                            float norm = (float) Math.hypot(dx / Math.max(1f, maxRx), dy / Math.max(1f, maxRy));
                            if (norm < 0.24f || norm >= 1.0f) continue;
                            float fk = clamp01(1.0f - norm);
                            float dr = dpf(getContext(), 0.36f + 0.62f * fk) * reveal;
                            canvas.drawCircle(lcx + dx, lcy + dy, dr, paint);
                        }
                    }
                }
            }

            // 液态模式专属：随胶囊形变移动的双侧光学高光反射弧
            if (liquid && k > 0.08f) {
                strokePaint.setShader(null);
                strokePaint.setStrokeWidth(dpf(getContext(), 1.25f));
                strokePaint.setColor(withAlpha(0xFFFFFFFF, Math.round((dark ? 155 : 230) * k)));
                float a = pw / 2f;
                float b = ph / 2f;
                float lx = lensRect.centerX();
                float ly = lensRect.centerY();
                arcPath.reset();
                arcPath.moveTo(lx - a + dpf(getContext(), 5f), ly - b * 0.42f);
                arcPath.quadTo(lx - a + dpf(getContext(), 14f), ly - b + dpf(getContext(), 2f),
                        lx - a + dpf(getContext(), 32f), ly - b + dpf(getContext(), 3f));
                arcPath.moveTo(lx + a - dpf(getContext(), 5f), ly + b * 0.36f);
                arcPath.quadTo(lx + a - dpf(getContext(), 12f), ly + b - dpf(getContext(), 2.5f),
                        lx + a - dpf(getContext(), 30f), ly + b - dpf(getContext(), 3f));
                canvas.drawPath(arcPath, strokePaint);
            }
            canvas.restore();

            // 滑块中性镜面描边
            strokePaint.setStrokeWidth(dpf(getContext(), liquid ? (1.15f + 0.55f * k) : 1.05f));
            strokePaint.setShader(new LinearGradient(
                    lensRect.left, lensRect.top, lensRect.left, lensRect.bottom,
                    dark
                            ? new int[]{withAlpha(0xFFFFFFFF, Math.round(70 + 65 * k)), withAlpha(0xFFFFFFFF, 24)}
                            : new int[]{0xEEFFFFFF, withAlpha(0xFF12141A, 22)},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(lensRect, pillRad, pillRad, strokePaint);
            strokePaint.setShader(null);

            // === 4. 自绘矢量图标 + 标签文字（光学居中 + 落地微弹） ===
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float baseTextY = dockCenterY - (fm.ascent + fm.descent) / 2f;
            float iconSz = dpf(getContext(), 16.5f);
            float iconGap = dpf(getContext(), 6.0f);
            for (int i = 0; i < tabs.length; i++) {
                boolean isTarget = (i == activeIdx);
                float pushY = (isTarget && !reduced && age >= 0f && age < 22f)
                        ? (float) (dpf(getContext(), 3.0f) * Math.exp(-age / 6.0) * Math.sin(age * 0.45))
                        : 0f;
                int fgColor = isTarget
                        ? (dark ? 0xFFFFFFFF : 0xFF12141A)
                        : (dark ? 0xFF8C93A4 : 0xFF6B7280);
                int iconColor = isTarget
                        ? (dark ? colorOf(i) : colorOf(i))
                        : fgColor;

                textPaint.setColor(fgColor);
                float textW = textPaint.measureText(tabs[i]);
                boolean hasIcon = (tabIcons != null && i < tabIcons.length && tabIcons[i] != null);
                float totalW = hasIcon ? (iconSz + iconGap + textW) : textW;
                float startX = centerXOf(i) - totalW / 2f;

                if (hasIcon) {
                    VectorIcons.drawIcon(
                            canvas, tabIcons[i],
                            startX, dockCenterY - iconSz / 2f + pushY,
                            iconSz, iconColor);
                    canvas.drawText(tabs[i], startX + iconSz + iconGap, baseTextY + pushY, textPaint);
                } else {
                    canvas.drawText(tabs[i], startX, baseTextY + pushY, textPaint);
                }
            }

            canvas.restore(); // end clipCapsule

            // 底座外轮廓高光描边绘制于 clipCapsule 之外，保证 100% 锐利不裁切！
            strokePaint.setStrokeWidth(dpf(getContext(), liquid ? (1.05f + 0.45f * k) : 1.0f));
            strokePaint.setShader(new LinearGradient(
                    dockRect.left, dockRect.top, dockRect.left, dockRect.bottom,
                    dark
                            ? new int[]{withAlpha(0xFFFFFFFF, Math.round(44 + 46 * k)), withAlpha(0xFFFFFFFF, 16)}
                            : new int[]{0xF2FFFFFF, withAlpha(0xFF12141A, 22)},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(dockRect, dockRad, dockRad, strokePaint);
            strokePaint.setShader(null);

            canvas.restore(); // end tilt/sink

            // === 5. 拖动中悬浮预览水滴 / 抛物线飞行水滴与 8 颗尾迹 / 落地飞溅 ===
            if (!reduced) {
                if (dragging) {
                    paint.setColor(colorOf(previewIndex));
                    paint.setShadowLayer(dpf(getContext(), 6f), 0f, 0f, withAlpha(colorOf(previewIndex), 150));
                    canvas.drawCircle(dragX, dockTopPx - dpf(getContext(), 10f), dpf(getContext(), 5.0f), paint);
                    paint.clearShadowLayer();
                } else if (age < 0f) {
                    float[] pos = sampleDroplet(nowUnit);
                    int col = currentDropletColor(nowUnit);
                    paint.setColor(col);
                    for (int j = 8; j > 0; j--) {
                        float[] tail = sampleDroplet(nowUnit - j * 0.45f);
                        float tr = dpf(getContext(), Math.max(0.9f, 5.2f - j * 0.54f));
                        paint.setAlpha(Math.round(205 * (1f - j / 9.5f)));
                        canvas.drawCircle(tail[0], tail[1], tr, paint);
                    }
                    float[] pNext = sampleDroplet(nowUnit + 0.1f);
                    float[] pPrev = sampleDroplet(nowUnit - 0.1f);
                    float vy = (pNext[1] - pPrev[1]) * 5f;
                    float st = Math.min(1.48f, 1f + Math.abs(vy) / Math.max(1f, dpf(getContext(), 32f)));
                    float rx = dpf(getContext(), 5.8f) / (float) Math.sqrt(st);
                    float ry = dpf(getContext(), 5.8f) * st;
                    paint.setAlpha(255);
                    paint.setShadowLayer(dpf(getContext(), 5.5f), 0f, 0f, withAlpha(col, 155));
                    ovalRect.set(pos[0] - rx, pos[1] - ry, pos[0] + rx, pos[1] + ry);
                    canvas.drawOval(ovalRect, paint);
                    paint.clearShadowLayer();
                } else if (age < 16f) {
                    int col = colorOf(activeIdx);
                    paint.setColor(col);
                    float cx = centerXOf(activeIdx);
                    float[][] sparks = {
                            {-0.65f, 4.6f, 2.1f}, {0.85f, 4.2f, 2.4f},
                            {-0.25f, 3.8f, 1.7f}, {0.22f, 3.3f, 1.9f}, {-1.0f, 3.0f, 1.3f}
                    };
                    float sa = age + 0.35f;
                    for (float[] sp : sparks) {
                        float sy = dockTopPx + dpf(getContext(), 4f) - dpf(getContext(), sp[1] * sa - 0.24f * sa * sa);
                        float fade = clamp01((dockTopPx + dpf(getContext(), 6f) - sy) / dpf(getContext(), 14f))
                                * (1f - clamp01(age / 16f));
                        if (fade > 0.02f) {
                            paint.setAlpha(Math.round(230 * fade));
                            canvas.drawCircle(cx + dpf(getContext(), sp[0] * sa), sy, dpf(getContext(), sp[2]) * fade, paint);
                        }
                    }
                    paint.setAlpha(255);
                }
            }
        }
    }

    private static int blendColor(int c1, int c2, float ratio) {
        float inv = 1f - ratio;
        int a = Math.round(Color.alpha(c1) * inv + Color.alpha(c2) * ratio);
        int r = Math.round(Color.red(c1) * inv + Color.red(c2) * ratio);
        int g = Math.round(Color.green(c1) * inv + Color.green(c2) * ratio);
        int b = Math.round(Color.blue(c1) * inv + Color.blue(c2) * ratio);
        return Color.argb(a, r, g, b);
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
