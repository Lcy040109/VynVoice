package com.vynvoice.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import com.vynvoice.app.core.Prefs;

/**
 * 极简 Apple SF Symbols 风格自绘矢量图标引擎（24×24 坐标网格，抗锯齿圆角描边）：
 * 全面替代僵硬的 Unicode 字符（✦、◎、⚙、↺、♥、▾、›、‹），保持像素级光学对齐与统一笔触。
 */
public final class VectorIcons {

    public enum Icon {
        SPARKLE,        // Google / Gemini 精致双星芒
        WAVEFORM,       // 语音优先 AI（豆包 / ChatGPT 语音 / Grok / Copilot 等）圆润声波
        CHAT_AI,        // 对话类 AI（Claude / DeepSeek / Kimi / ChatGPT 文字等）极简气泡
        CIRCLE_SEARCH,  // 圈选搜索（Google Circle to Search 断环取景框 + 中心星点）
        DOCK_FEATURES,  // 底部栏「功能」2×2 圆角功能格
        DOCK_SETTINGS,  // 底部栏「设置」双轨精密滑杆
        PHONE_CHIP,     // 顶部设备识别极简手机图标
        RESET,          // 逆时针圆形重置箭头
        CHEVRON_DOWN,   // 向下展开箭头
        CHEVRON_UP,     // 向上收起箭头
        CHEVRON_RIGHT,  // 向右二级菜单箭头
        CHEVRON_LEFT,   // 向左返回箭头
        HEART,          // 圆润红心
        CHECK_CIRCLE,   // 圆润勾选盾/圆环
        ROOT_SHIELD,    // Root 系统层盾牌终端图标
        FROSTED,        // 磨砂玻璃极简冰晶
        LIQUID          // 液态玻璃极简水滴
    }

    private VectorIcons() {}

    /**
     * 按当前首选 AI ID 自动匹配最贴切的矢量图标：
     * - Google 语音 / Gemini -> 精致双星芒 (SPARKLE)
     * - 圈选搜索 -> 断环取景框 (CIRCLE_SEARCH)
     * - 豆包 / ChatGPT 语音 / Grok / Perplexity / Copilot -> 声波 (WAVEFORM)
     * - Claude / DeepSeek / Kimi / ChatGPT 文字 / 通义 / 元宝 / Operit -> 极简对话 (CHAT_AI)
     */
    public static Icon iconForAiTarget(String targetId) {
        if (Prefs.TARGET_CTS.equals(targetId)) {
            return Icon.CIRCLE_SEARCH;
        }
        if (Prefs.TARGET_GOOGLE_VOICE.equals(targetId) || Prefs.TARGET_GEMINI_APP.equals(targetId)) {
            return Icon.SPARKLE;
        }
        if (Prefs.TARGET_DOUBAO.equals(targetId)
                || Prefs.TARGET_CHATGPT_VOICE.equals(targetId)
                || Prefs.TARGET_MUSE_VOICE.equals(targetId)
                || Prefs.TARGET_GROK_VOICE.equals(targetId)
                || Prefs.TARGET_GROK.equals(targetId)
                || Prefs.TARGET_PERPLEXITY.equals(targetId)
                || Prefs.TARGET_COPILOT.equals(targetId)) {
            return Icon.WAVEFORM;
        }
        return Icon.CHAT_AI;
    }

    public static Drawable of(Context ctx, Icon icon, int color, float sizeDp) {
        int px = GlassUiKit.dp(ctx, sizeDp);
        return new VectorDrawable(icon, color, px);
    }

    /**
     * 直接在任意 Canvas 的指定正方形区域内绘制矢量图标（供底部导航栏等自绘控件复用）。
     */
    public static void drawIcon(Canvas canvas, Icon icon, float left, float top, float size, int color) {
        if (icon == null || size <= 1f) return;
        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        stroke.setColor(color);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);

        canvas.save();
        canvas.translate(left, top);
        float s = size / 24f;
        canvas.scale(s, s);
        drawPath(canvas, icon, stroke, fill);
        canvas.restore();
    }

    private static void drawPath(Canvas c, Icon icon, Paint stroke, Paint fill) {
        switch (icon) {
            case SPARKLE: {
                // 主四芒星（光学略向左下偏移，给右上副星留出呼吸感）
                drawFourPointStar(c, 10.2f, 12.6f, 7.6f, 0.21f, fill);
                // 右上精致小副星
                drawFourPointStar(c, 18.6f, 6.2f, 3.1f, 0.22f, fill);
                break;
            }
            case WAVEFORM: {
                stroke.setStrokeWidth(2.15f);
                c.drawLine(5.4f, 9.2f, 5.4f, 14.8f, stroke);
                c.drawLine(9.8f, 4.8f, 9.8f, 19.2f, stroke);
                c.drawLine(14.2f, 7.2f, 14.2f, 16.8f, stroke);
                c.drawLine(18.6f, 9.6f, 18.6f, 14.4f, stroke);
                break;
            }
            case CHAT_AI: {
                stroke.setStrokeWidth(1.9f);
                Path p = new Path();
                p.moveTo(6.8f, 4.4f);
                p.lineTo(17.2f, 4.4f);
                p.quadTo(20.6f, 4.4f, 20.6f, 7.8f);
                p.lineTo(20.6f, 14.0f);
                p.quadTo(20.6f, 17.4f, 17.2f, 17.4f);
                p.lineTo(10.0f, 17.4f);
                p.lineTo(5.8f, 20.2f);
                p.lineTo(6.4f, 17.4f);
                p.quadTo(3.4f, 17.2f, 3.4f, 14.0f);
                p.lineTo(3.4f, 7.8f);
                p.quadTo(3.4f, 4.4f, 6.8f, 4.4f);
                p.close();
                c.drawPath(p, stroke);
                c.drawCircle(9.3f, 10.9f, 1.15f, fill);
                c.drawCircle(14.7f, 10.9f, 1.15f, fill);
                break;
            }
            case CIRCLE_SEARCH: {
                // 精致断环取景器（4 段均匀圆弧，视觉呼应 Google Circle to Search）
                stroke.setStrokeWidth(1.95f);
                RectF arcBox = new RectF(3.6f, 3.6f, 20.4f, 20.4f);
                c.drawArc(arcBox, -162f, 64f, false, stroke);
                c.drawArc(arcBox, -72f, 64f, false, stroke);
                c.drawArc(arcBox, 18f, 64f, false, stroke);
                c.drawArc(arcBox, 108f, 64f, false, stroke);
                // 中心柔焦小星芒
                drawFourPointStar(c, 12.0f, 12.0f, 3.55f, 0.24f, fill);
                break;
            }
            case DOCK_FEATURES: {
                // 2×2 现代极简功能格（三枚圆角方格 + 右下圆点，平衡轻盈）
                stroke.setStrokeWidth(1.85f);
                RectF r1 = new RectF(4.0f, 4.0f, 10.3f, 10.3f);
                RectF r2 = new RectF(13.7f, 4.0f, 20.0f, 10.3f);
                RectF r3 = new RectF(4.0f, 13.7f, 10.3f, 20.0f);
                c.drawRoundRect(r1, 2.2f, 2.2f, stroke);
                c.drawRoundRect(r2, 2.2f, 2.2f, stroke);
                c.drawRoundRect(r3, 2.2f, 2.2f, stroke);
                c.drawCircle(16.85f, 16.85f, 3.05f, stroke);
                break;
            }
            case DOCK_SETTINGS: {
                // Apple / Linear 精密双轨滑杆设置图标（比小齿轮清晰 10 倍）
                stroke.setStrokeWidth(1.85f);
                // 上轨：滑钮在左 (8.8, 8.2)
                c.drawLine(3.8f, 8.2f, 6.2f, 8.2f, stroke);
                c.drawLine(11.4f, 8.2f, 20.2f, 8.2f, stroke);
                c.drawCircle(8.8f, 8.2f, 2.55f, stroke);
                // 下轨：滑钮在右 (15.2, 15.8)
                c.drawLine(3.8f, 15.8f, 12.6f, 15.8f, stroke);
                c.drawLine(17.8f, 15.8f, 20.2f, 15.8f, stroke);
                c.drawCircle(15.2f, 15.8f, 2.55f, stroke);
                break;
            }
            case PHONE_CHIP: {
                stroke.setStrokeWidth(1.85f);
                c.drawRoundRect(new RectF(6.8f, 3.0f, 17.2f, 21.0f), 2.8f, 2.8f, stroke);
                stroke.setStrokeWidth(1.65f);
                c.drawLine(10.5f, 5.8f, 13.5f, 5.8f, stroke);
                c.drawLine(10.2f, 18.2f, 13.8f, 18.2f, stroke);
                break;
            }
            case RESET: {
                stroke.setStrokeWidth(2.0f);
                RectF box = new RectF(4.6f, 4.6f, 19.4f, 19.4f);
                c.drawArc(box, -42f, 278f, false, stroke);
                Path head = new Path();
                head.moveTo(5.1f, 5.1f);
                head.lineTo(5.6f, 9.6f);
                head.lineTo(10.0f, 8.8f);
                c.drawPath(head, stroke);
                break;
            }
            case CHEVRON_DOWN: {
                stroke.setStrokeWidth(2.15f);
                Path p = new Path();
                p.moveTo(6.4f, 9.4f);
                p.lineTo(12.0f, 15.0f);
                p.lineTo(17.6f, 9.4f);
                c.drawPath(p, stroke);
                break;
            }
            case CHEVRON_UP: {
                stroke.setStrokeWidth(2.15f);
                Path p = new Path();
                p.moveTo(6.4f, 14.6f);
                p.lineTo(12.0f, 9.0f);
                p.lineTo(17.6f, 14.6f);
                c.drawPath(p, stroke);
                break;
            }
            case CHEVRON_RIGHT: {
                stroke.setStrokeWidth(2.15f);
                Path p = new Path();
                p.moveTo(9.4f, 6.2f);
                p.lineTo(15.2f, 12.0f);
                p.lineTo(9.4f, 17.8f);
                c.drawPath(p, stroke);
                break;
            }
            case CHEVRON_LEFT: {
                stroke.setStrokeWidth(2.15f);
                Path p = new Path();
                p.moveTo(14.6f, 6.2f);
                p.lineTo(8.8f, 12.0f);
                p.lineTo(14.6f, 17.8f);
                c.drawPath(p, stroke);
                break;
            }
            case HEART: {
                Path p = new Path();
                p.moveTo(12.0f, 19.6f);
                p.cubicTo(4.6f, 14.6f, 3.6f, 8.0f, 7.6f, 5.8f);
                p.cubicTo(9.6f, 4.7f, 11.2f, 5.7f, 12.0f, 7.3f);
                p.cubicTo(12.8f, 5.7f, 14.4f, 4.7f, 16.4f, 5.8f);
                p.cubicTo(20.4f, 8.0f, 19.4f, 14.6f, 12.0f, 19.6f);
                p.close();
                c.drawPath(p, fill);
                break;
            }
            case CHECK_CIRCLE: {
                stroke.setStrokeWidth(1.9f);
                c.drawCircle(12.0f, 12.0f, 8.5f, stroke);
                Path p = new Path();
                p.moveTo(8.4f, 12.2f);
                p.lineTo(10.9f, 14.7f);
                p.lineTo(15.8f, 9.6f);
                c.drawPath(p, stroke);
                break;
            }
            case ROOT_SHIELD: {
                // 精致盾牌 + 终端提示符 >_
                stroke.setStrokeWidth(1.85f);
                Path shield = new Path();
                shield.moveTo(12.0f, 3.2f);
                shield.lineTo(19.2f, 5.8f);
                shield.lineTo(19.2f, 11.8f);
                shield.cubicTo(19.2f, 16.4f, 15.8f, 19.5f, 12.0f, 21.0f);
                shield.cubicTo(8.2f, 19.5f, 4.8f, 16.4f, 4.8f, 11.8f);
                shield.lineTo(4.8f, 5.8f);
                shield.close();
                c.drawPath(shield, stroke);
                stroke.setStrokeWidth(1.75f);
                Path prompt = new Path();
                prompt.moveTo(8.6f, 9.6f);
                prompt.lineTo(11.3f, 12.0f);
                prompt.lineTo(8.6f, 14.4f);
                c.drawPath(prompt, stroke);
                c.drawLine(12.6f, 14.4f, 15.6f, 14.4f, stroke);
                break;
            }
            case FROSTED: {
                // 极简对称磨砂六角星晶
                stroke.setStrokeWidth(1.8f);
                c.drawLine(12f, 4.2f, 12f, 19.8f, stroke);
                c.drawLine(5.2f, 8.1f, 18.8f, 15.9f, stroke);
                c.drawLine(18.8f, 8.1f, 5.2f, 15.9f, stroke);
                c.drawCircle(12f, 12f, 2.3f, fill);
                break;
            }
            case LIQUID: {
                // 光学平滑液滴轮廓 + 内部柔光弯弧
                stroke.setStrokeWidth(1.9f);
                Path drop = new Path();
                drop.moveTo(12.0f, 3.6f);
                drop.cubicTo(12.0f, 3.6f, 18.4f, 10.6f, 18.4f, 14.6f);
                drop.cubicTo(18.4f, 18.2f, 15.5f, 20.6f, 12.0f, 20.6f);
                drop.cubicTo(8.5f, 20.6f, 5.6f, 18.2f, 5.6f, 14.6f);
                drop.cubicTo(5.6f, 10.6f, 12.0f, 3.6f, 12.0f, 3.6f);
                drop.close();
                c.drawPath(drop, stroke);
                stroke.setStrokeWidth(1.5f);
                RectF inner = new RectF(8.6f, 11.4f, 15.4f, 17.8f);
                c.drawArc(inner, 112f, 54f, false, stroke);
                break;
            }
        }
    }

    private static void drawFourPointStar(Canvas c, float cx, float cy, float r, float waist, Paint paint) {
        Path p = new Path();
        float w = r * waist;
        p.moveTo(cx, cy - r);
        p.cubicTo(cx + w, cy - w, cx + w, cy - w, cx + r, cy);
        p.cubicTo(cx + w, cy + w, cx + w, cy + w, cx, cy + r);
        p.cubicTo(cx - w, cy + w, cx - w, cy + w, cx - r, cy);
        p.cubicTo(cx - w, cy - w, cx - w, cy - w, cx, cy - r);
        p.close();
        c.drawPath(p, paint);
    }

    private static final class VectorDrawable extends Drawable {
        private final Icon icon;
        private int color;
        private final int intrinsicPx;

        VectorDrawable(Icon icon, int color, int intrinsicPx) {
            this.icon = icon;
            this.color = color;
            this.intrinsicPx = Math.max(1, intrinsicPx);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            float sz = Math.min(b.width(), b.height());
            float left = b.left + (b.width() - sz) / 2f;
            float top = b.top + (b.height() - sz) / 2f;
            drawIcon(canvas, icon, left, top, sz, color);
        }

        @Override
        public int getIntrinsicWidth() {
            return intrinsicPx;
        }

        @Override
        public int getIntrinsicHeight() {
            return intrinsicPx;
        }

        @Override
        public void setAlpha(int alpha) {
            color = (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0x00FFFFFF);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {}

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
