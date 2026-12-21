package app.litetunes;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Vector-style icons drawn on a canvas: no image assets, identical on every Android version. */
final class IconView extends View {
    static final int PLAY = 0, PAUSE = 1, NEXT = 2, PREV = 3, HEART = 4, SETTINGS = 5, SEARCH = 6, BACK = 7,
            SHUFFLE = 8, REPEAT = 9, TIMER = 10, NOTE = 11, DOWN = 12;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    private int type;
    private int color = 0xFFFFFFFF;
    private boolean filled;
    private String badge;

    IconView(Context c, int type) {
        super(c);
        this.type = type;
        fill.setStyle(Paint.Style.FILL);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
    }

    void setType(int t) {
        if (type != t) {
            type = t;
            invalidate();
        }
    }

    void setColor(int c) {
        color = c;
        invalidate();
    }

    void setFilled(boolean f) {
        filled = f;
        invalidate();
    }

    void setBadge(String b) {
        badge = b;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float availW = getWidth() - getPaddingLeft() - getPaddingRight();
        float availH = getHeight() - getPaddingTop() - getPaddingBottom();
        float s = Math.min(availW, availH) / 24f;
        if (s <= 0) return;

        fill.setColor(color);
        stroke.setColor(color);
        stroke.setStrokeWidth(2f);
        textPaint.setColor(color);

        canvas.save();
        canvas.translate(getPaddingLeft() + (availW - 24 * s) / 2f, getPaddingTop() + (availH - 24 * s) / 2f);
        canvas.scale(s, s);

        switch (type) {
            case PLAY:
                path.reset();
                path.moveTo(8, 5);
                path.lineTo(19, 12);
                path.lineTo(8, 19);
                path.close();
                canvas.drawPath(path, fill);
                break;
            case PAUSE:
                canvas.drawRoundRect(6, 5, 10, 19, 1f, 1f, fill);
                canvas.drawRoundRect(14, 5, 18, 19, 1f, 1f, fill);
                break;
            case NEXT:
                path.reset();
                path.moveTo(6, 6);
                path.lineTo(15, 12);
                path.lineTo(6, 18);
                path.close();
                canvas.drawPath(path, fill);
                canvas.drawRoundRect(16, 6, 18.5f, 18, 1f, 1f, fill);
                break;
            case PREV:
                path.reset();
                path.moveTo(18, 6);
                path.lineTo(9, 12);
                path.lineTo(18, 18);
                path.close();
                canvas.drawPath(path, fill);
                canvas.drawRoundRect(5.5f, 6, 8, 18, 1f, 1f, fill);
                break;
            case HEART:
                path.reset();
                path.moveTo(12, 20.5f);
                path.cubicTo(5, 15, 3, 11.5f, 3, 8.5f);
                path.cubicTo(3, 6, 5, 4, 7.5f, 4);
                path.cubicTo(9.5f, 4, 11, 5, 12, 6.8f);
                path.cubicTo(13, 5, 14.5f, 4, 16.5f, 4);
                path.cubicTo(19, 4, 21, 6, 21, 8.5f);
                path.cubicTo(21, 11.5f, 19, 15, 12, 20.5f);
                path.close();
                canvas.drawPath(path, filled ? fill : stroke);
                break;
            case SETTINGS:
                stroke.setStrokeWidth(2f);
                canvas.drawCircle(12, 12, 5.2f, stroke);
                stroke.setStrokeWidth(2.8f);
                for (int i = 0; i < 8; i++) {
                    canvas.save();
                    canvas.rotate(i * 45f, 12, 12);
                    canvas.drawLine(12, 2.6f, 12, 5.2f, stroke);
                    canvas.restore();
                }
                break;
            case SEARCH:
                canvas.drawCircle(10.5f, 10.5f, 6f, stroke);
                canvas.drawLine(15f, 15f, 20f, 20f, stroke);
                break;
            case BACK:
                path.reset();
                path.moveTo(15, 5);
                path.lineTo(8, 12);
                path.lineTo(15, 19);
                canvas.drawPath(path, stroke);
                break;
            case DOWN:
                path.reset();
                path.moveTo(5, 9);
                path.lineTo(12, 16);
                path.lineTo(19, 9);
                canvas.drawPath(path, stroke);
                break;
            case SHUFFLE:
                path.reset();
                path.moveTo(3.5f, 7);
                path.lineTo(8.5f, 7);
                path.lineTo(15, 17);
                path.lineTo(19, 17);
                path.moveTo(3.5f, 17);
                path.lineTo(8.5f, 17);
                path.lineTo(15, 7);
                path.lineTo(19, 7);
                canvas.drawPath(path, stroke);
                drawArrowHead(canvas, 20.5f, 7f);
                drawArrowHead(canvas, 20.5f, 17f);
                break;
            case REPEAT:
                rect.set(4, 7, 20, 17);
                canvas.drawRoundRect(rect, 3f, 3f, stroke);
                path.reset();
                path.moveTo(14.5f, 3.5f);
                path.lineTo(19f, 7f);
                path.lineTo(14.5f, 10.5f);
                path.close();
                canvas.drawPath(path, fill);
                path.reset();
                path.moveTo(9.5f, 13.5f);
                path.lineTo(5f, 17f);
                path.lineTo(9.5f, 20.5f);
                path.close();
                canvas.drawPath(path, fill);
                if (badge != null) {
                    textPaint.setTextSize(8f);
                    canvas.drawText(badge, 12f, 15f, textPaint);
                }
                break;
            case TIMER:
                canvas.drawCircle(12, 13.5f, 7.5f, stroke);
                canvas.drawLine(12, 13.5f, 12, 9.5f, stroke);
                canvas.drawLine(12, 13.5f, 14.8f, 15f, stroke);
                canvas.drawLine(9.5f, 3f, 14.5f, 3f, stroke);
                break;
            case NOTE:
                canvas.drawCircle(8.5f, 17.5f, 3.2f, fill);
                canvas.drawRect(10.9f, 4.5f, 12.9f, 17.5f, fill);
                path.reset();
                path.moveTo(12.9f, 4.5f);
                path.cubicTo(15, 5.5f, 18.5f, 6f, 18.5f, 10f);
                path.cubicTo(17f, 8.2f, 15f, 8.2f, 12.9f, 8.2f);
                path.close();
                canvas.drawPath(path, fill);
                break;
            default:
                break;
        }
        canvas.restore();
    }

    private void drawArrowHead(Canvas canvas, float x, float y) {
        path.reset();
        path.moveTo(x - 3.2f, y - 3f);
        path.lineTo(x + 0.6f, y);
        path.lineTo(x - 3.2f, y + 3f);
        path.close();
        canvas.drawPath(path, fill);
    }
}
