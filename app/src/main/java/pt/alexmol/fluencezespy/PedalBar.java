package pt.alexmol.fluencezespy;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * The pedals in one bar with three zones: the brake, which is only on or off, coasting, and the accelerator, which
 * grows to the right. Page2 scales it with the dashboard, so the sizes are parts of its height.
 */
public class PedalBar extends View {

    //where the zones end, as parts of the width
    private static final float BRAKE_END = 0.2f;
    private static final float COASTING_END = 0.3f;

    //the text is drawn small and scaled, so its letters must not be placed on whole pixels
    private final Paint paint =
            new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
    private final RectF frame = new RectF();
    private final Path outline = new Path();
    //%, NaN if unknown
    private double accelerator = Double.NaN;
    private KangooValues.Brake brake = KangooValues.Brake.UNKNOWN;
    private boolean coasting = false;

    public PedalBar(Context context, AttributeSet attributes) {
        super(context, attributes);
    }

    void setPedals(KangooValues.Brake brake, boolean coasting, double accelerator) {
        if (brake == this.brake && coasting == this.coasting
                && Double.compare(accelerator, this.accelerator) == 0) return;
        this.brake = brake;
        this.coasting = coasting;
        this.accelerator = accelerator;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        boolean night = MainActivity.noite;
        float height = getHeight();
        float width = getWidth();
        float brakeEnd = width * BRAKE_END;
        float coastingEnd = width * COASTING_END;
        boolean braking = brake == KangooValues.Brake.PRESSED;
        float line = height * 0.06f;
        float corner = height * 0.2f;

        frame.set(line, line, width - line, height - line);
        outline.rewind();
        outline.addRoundRect(frame, corner, corner, Path.Direction.CW);

        paint.setStyle(Paint.Style.FILL);
        canvas.save();
        canvas.clipPath(outline);
        canvas.drawColor(night ? 0xFF3A3F42 : 0xFFC9CDCF);
        if (braking) {
            paint.setColor(0xFFD9503A);
            canvas.drawRect(0f, 0f, brakeEnd, height, paint);
        }
        if (coasting) {
            paint.setColor(0xFF4AA3DF);
            canvas.drawRect(brakeEnd, 0f, coastingEnd, height, paint);
        }
        if (KangooValues.isKnown(accelerator)) {
            paint.setColor(0xFF58B947);
            canvas.drawRect(coastingEnd, 0f,
                    coastingEnd + (width - coastingEnd) * (float) (accelerator / 100.0), height, paint);
        }
        paint.setColor(night ? 0xFFEEEEEE : 0xFF222222);
        canvas.drawRect(brakeEnd - line / 2f, 0f, brakeEnd + line / 2f, height, paint);
        canvas.drawRect(coastingEnd - line / 2f, 0f, coastingEnd + line / 2f, height, paint);
        canvas.restore();

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(line);
        paint.setColor(0xFF777777);
        canvas.drawPath(outline, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        String brakeText = getResources().getString(R.string.pedal_brake);
        if (brake == KangooValues.Brake.UNKNOWN) brakeText += " " + KangooValues.NO_VALUE;
        drawLabel(canvas, brakeText, brakeEnd / 2f, 0.6f, braking ? Color.WHITE : PageFragment.textColor());
        //smaller, as its zone is narrow
        drawLabel(canvas, getResources().getString(R.string.pedal_coasting), (brakeEnd + coastingEnd) / 2f, 0.5f,
                PageFragment.textColor());
        paint.setTextAlign(Paint.Align.RIGHT);
        drawLabel(canvas, getResources().getString(R.string.pedal_accelerator) + " "
                + KangooValues.text(accelerator, 0, " %"), width - height * 0.35f, 0.6f, PageFragment.textColor());
    }

    private void drawLabel(Canvas canvas, String text, float x, float size, int color) {
        paint.setTextSize(getHeight() * size);
        paint.setColor(color);
        canvas.drawText(text, x, (getHeight() - paint.ascent() - paint.descent()) / 2f, paint);
    }
}
