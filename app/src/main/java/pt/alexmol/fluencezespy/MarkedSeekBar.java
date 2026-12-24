package pt.alexmol.fluencezespy;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;

import androidx.appcompat.widget.AppCompatSeekBar;

import java.util.List;

/**
 * A SeekBar with red marks at some positions.
 */
public class MarkedSeekBar extends AppCompatSeekBar {

    private static final float WIDTH = 3f;      //dp
    private static final float HEIGHT = 14f;

    private final Paint paint = new Paint();
    private List<Long> marks = null;

    public MarkedSeekBar(Context context, AttributeSet attributes) {
        super(context, attributes);
        paint.setColor(0xFFC62828);
    }

    //null = none
    void setMarks(List<Long> marks) {
        this.marks = marks;
        invalidate();
    }

    @Override
    protected synchronized void onDraw(Canvas canvas) {
        if (marks != null) {
            float density = getResources().getDisplayMetrics().density;
            float width = getWidth() - getPaddingLeft() - getPaddingRight();
            float middle = getPaddingTop() + (getHeight() - getPaddingTop() - getPaddingBottom()) / 2f;
            for (long mark : marks) {
                float x = getPaddingLeft() + width * mark / getMax();
                canvas.drawRect(x - WIDTH * density / 2f, middle - HEIGHT * density / 2f,
                        x + WIDTH * density / 2f, middle + HEIGHT * density / 2f, paint);
            }
        }
        super.onDraw(canvas);
    }
}
