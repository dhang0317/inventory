package com.dhang0317.aiapphub;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Locale;

/**
 * Generates unified OLED duotone linear icon bitmaps matching the web App Hub design.
 * Supports 4 low-saturation accent palettes:
 *  - finance (pistachio green / olive): 記帳, 總務, timeful
 *  - lang (muted burgundy): 英文單字, 法文單字, 法文文章
 *  - tool (warm amber / bronze): 問問題, antigravity
 *  - doc (muted slate blue): DOCs, 模聯
 */
public final class DuotoneIconRenderer {

    private static final int SIZE = 160;
    private static final float STROKE_W = 1.65f;

    private static final class Palette {
        final int accent;
        final int accentSoft;
        final int bgTop;
        final int bgBottom;
        final int border;

        Palette(int accent, int accentSoft, int bgTop, int bgBottom, int border) {
            this.accent = accent;
            this.accentSoft = accentSoft;
            this.bgTop = bgTop;
            this.bgBottom = bgBottom;
            this.border = border;
        }
    }

    // 財務／時間工具：開心果綠 #B5C99A / 抹茶橄欖 #7D9462
    private static final Palette FINANCE = new Palette(
            0xFFB5C99A, 0xFF7D9462,
            0x247D9462, 0x0F7D9462,
            0x38B5C99A
    );

    // 語言學習：低飽和酒紅 #C97A8A / #913D48
    private static final Palette LANG = new Palette(
            0xFFC97A8A, 0xFF913D48,
            0x269E5362, 0x0F913D48,
            0x479E5362
    );

    // 問答／工具：暖琥珀／古銅奶茶
    private static final Palette TOOL = new Palette(
            0xFFD6A77A, 0xFF9C714A,
            0x24BA8658, 0x0D9C714A,
            0x38D6A77A
    );

    // 文件／專案：低飽和灰藍／霧藍
    private static final Palette DOC = new Palette(
            0xFF8AB0C9, 0xFF5A7F99,
            0x247298B2, 0x0D5A7F99,
            0x3D8AB0C9
    );

    private DuotoneIconRenderer() {
    }

    public static Bitmap render(AppItem item) {
        String name = item != null && item.name != null ? item.name.trim().toLowerCase(Locale.ROOT) : "";
        String cat = item != null && item.category != null ? item.category.trim().toLowerCase(Locale.ROOT) : "";

        Palette palette;
        String icon;

        if (name.contains("記帳")) {
            palette = FINANCE;
            icon = "wallet";
        } else if (name.contains("總務")) {
            palette = FINANCE;
            icon = "coin";
        } else if (name.contains("timeful") || name.contains("時鐘") || name.contains("時間")) {
            palette = FINANCE;
            icon = "clock";
        } else if (name.contains("英文單字")) {
            palette = LANG;
            icon = "cards";
        } else if (name.contains("法文單字")) {
            palette = LANG;
            icon = "book";
        } else if (name.contains("法文文章")) {
            palette = LANG;
            icon = "article";
        } else if (name.contains("問問題")) {
            palette = TOOL;
            icon = "chat";
        } else if (name.contains("antigravity")) {
            palette = TOOL;
            icon = "arch";
        } else if (name.contains("docs") || name.equals("doc")) {
            palette = DOC;
            icon = "doc";
        } else if (name.contains("模聯")) {
            palette = DOC;
            icon = "globe";
        } else if (cat.contains("財") || cat.contains("帳") || cat.contains("時間")) {
            palette = FINANCE;
            icon = "coin";
        } else if (cat.contains("學") || cat.contains("語") || cat.contains("單字")) {
            palette = LANG;
            icon = "book";
        } else if (cat.contains("文") || cat.contains("專") || cat.contains("doc")) {
            palette = DOC;
            icon = "doc";
        } else {
            palette = TOOL;
            icon = "default";
        }

        return drawIconBitmap(palette, icon);
    }

    private static Bitmap drawIconBitmap(Palette p, String icon) {
        Bitmap bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        // Rounded square container with subtle dark glow & thin colored border
        float pad = 4f;
        float radius = 44f;
        RectF bgRect = new RectF(pad, pad, SIZE - pad, SIZE - pad);

        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setShader(new LinearGradient(0, 0, 0, SIZE, p.bgTop, p.bgBottom, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(bgRect, radius, radius, bgPaint);

        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(2.6f);
        borderPaint.setColor(p.border);
        canvas.drawRoundRect(bgRect, radius, radius, borderPaint);

        // Map 24x24 icon coordinate space centered inside the tile
        float iconSize = SIZE * 0.48f;
        float offset = (SIZE - iconSize) / 2f;
        float scale = iconSize / 24f;

        canvas.save();
        canvas.translate(offset, offset);
        canvas.scale(scale, scale);

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(STROKE_W);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        stroke.setColor(p.accent);

        Paint softStroke = new Paint(stroke);
        softStroke.setColor(p.accentSoft);
        softStroke.setStrokeWidth(1.45f);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(withAlpha(p.accent, 0.16f));

        switch (icon) {
            case "wallet": {
                RectF r = new RectF(3.5f, 7f, 20.5f, 19f);
                canvas.drawRoundRect(r, 2.5f, 2.5f, fill);
                canvas.drawRoundRect(r, 2.5f, 2.5f, stroke);
                Path flap = new Path();
                flap.moveTo(4f, 7.5f);
                flap.lineTo(6.5f, 5f);
                flap.lineTo(16.5f, 5f);
                flap.lineTo(19f, 7f);
                canvas.drawPath(flap, softStroke);
                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setColor(p.accent);
                canvas.drawCircle(16f, 13f, 1.05f, dot);
                break;
            }
            case "cards": {
                canvas.save();
                canvas.rotate(-10f, 8.5f, 12.5f);
                RectF left = new RectF(4f, 6.5f, 13f, 18.5f);
                canvas.drawRoundRect(left, 2f, 2f, fill);
                canvas.drawRoundRect(left, 2f, 2f, softStroke);
                canvas.restore();

                canvas.save();
                canvas.rotate(8f, 15.25f, 12.25f);
                RectF right = new RectF(10.5f, 6f, 20f, 18.5f);
                canvas.drawRoundRect(right, 2f, 2f, fill);
                canvas.drawRoundRect(right, 2f, 2f, stroke);
                canvas.restore();
                break;
            }
            case "coin": {
                canvas.drawCircle(12f, 12f, 8.2f, fill);
                canvas.drawCircle(12f, 12f, 8.2f, stroke);
                canvas.drawLine(12f, 7.2f, 12f, 16.8f, stroke);
                Path s = new Path();
                s.moveTo(14.5f, 9.6f);
                s.cubicTo(14.5f, 8.2f, 9.5f, 8.2f, 9.5f, 9.9f);
                s.cubicTo(9.5f, 12f, 14.7f, 11.4f, 14.7f, 13.8f);
                s.cubicTo(14.7f, 15.5f, 9.5f, 15.6f, 9.5f, 14.1f);
                canvas.drawPath(s, stroke);
                break;
            }
            case "chat": {
                Path bubble = new Path();
                bubble.addCircle(12f, 11.8f, 7.6f, Path.Direction.CW);
                canvas.drawPath(bubble, fill);
                canvas.drawCircle(12f, 11.8f, 7.6f, stroke);
                canvas.drawLine(12f, 8.2f, 12f, 12.4f, stroke);
                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setColor(p.accent);
                canvas.drawCircle(12f, 15.2f, 1.0f, dot);
                break;
            }
            case "book": {
                RectF r = new RectF(6f, 4f, 18f, 20f);
                canvas.drawRoundRect(r, 2.2f, 2.2f, fill);
                canvas.drawRoundRect(r, 2.2f, 2.2f, stroke);
                canvas.drawLine(6f, 16.2f, 18f, 16.2f, stroke);
                canvas.drawLine(9.5f, 8.5f, 14.5f, 8.5f, softStroke);
                canvas.drawLine(9.5f, 11.8f, 12.8f, 11.8f, softStroke);
                break;
            }
            case "article":
            case "doc": {
                Path page = new Path();
                page.moveTo(6.5f, 4.2f);
                page.lineTo(14.1f, 4.2f);
                page.lineTo(18f, 8.1f);
                page.lineTo(18f, 19.8f);
                page.lineTo(6.5f, 19.8f);
                page.close();
                canvas.drawPath(page, fill);
                canvas.drawPath(page, stroke);
                Path fold = new Path();
                fold.moveTo(14f, 4.2f);
                fold.lineTo(14f, 8.2f);
                fold.lineTo(18f, 8.2f);
                canvas.drawPath(fold, softStroke);
                canvas.drawLine(8.6f, 11.8f, 15.4f, 11.8f, stroke);
                canvas.drawLine(8.6f, 14.9f, 15.4f, 14.9f, stroke);
                if ("article".equals(icon)) {
                    canvas.drawLine(8.6f, 17.6f, 12.8f, 17.6f, softStroke);
                }
                break;
            }
            case "clock": {
                canvas.drawCircle(12f, 12f, 8.2f, fill);
                canvas.drawCircle(12f, 12f, 8.2f, stroke);
                canvas.drawLine(12f, 7.5f, 12f, 12.3f, stroke);
                canvas.drawLine(12f, 12.3f, 15.2f, 14.2f, stroke);
                break;
            }
            case "arch": {
                Path arch = new Path();
                arch.moveTo(6.8f, 18.2f);
                arch.quadTo(10.2f, 6.2f, 12f, 6.2f);
                arch.quadTo(13.8f, 6.2f, 17.2f, 18.2f);
                stroke.setStrokeWidth(2.0f);
                canvas.drawPath(arch, stroke);
                Path bar = new Path();
                bar.moveTo(9.6f, 13.8f);
                bar.quadTo(12f, 12.9f, 14.4f, 13.8f);
                canvas.drawPath(bar, softStroke);
                break;
            }
            case "globe": {
                canvas.drawCircle(12f, 12f, 8.2f, fill);
                canvas.drawCircle(12f, 12f, 8.2f, stroke);
                RectF meridian = new RectF(8.3f, 3.8f, 15.7f, 20.2f);
                canvas.drawOval(meridian, stroke);
                canvas.drawLine(4.2f, 12f, 19.8f, 12f, softStroke);
                canvas.drawLine(5.8f, 7.9f, 18.2f, 7.9f, softStroke);
                canvas.drawLine(5.8f, 16.1f, 18.2f, 16.1f, softStroke);
                break;
            }
            default: {
                RectF r = new RectF(5f, 5f, 19f, 19f);
                canvas.drawRoundRect(r, 3.5f, 3.5f, fill);
                canvas.drawRoundRect(r, 3.5f, 3.5f, stroke);
                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setColor(p.accent);
                canvas.drawCircle(12f, 12f, 2.2f, dot);
                break;
            }
        }

        canvas.restore();
        return bmp;
    }

    private static int withAlpha(int color, float alpha) {
        int a = Math.round(alpha * 255f);
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }
}
