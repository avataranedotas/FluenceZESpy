package pt.alexmol.fluencezespy;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;

import androidx.appcompat.widget.AppCompatSeekBar;

/**
 * A SeekBar with the lines of a DriveTimeline in place of its own bar.
 */
public class TimelineSeekBar extends AppCompatSeekBar {

    private final TimelinePainter painter;
    private DriveTimeline timeline = null;

    public TimelineSeekBar(Context context, AttributeSet attributes) {
        super(context, attributes);
        painter = new TimelinePainter(context, 5f);
    }

    //null = none
    void setTimeline(DriveTimeline timeline) {
        this.timeline = timeline;
        invalidate();
    }

    @Override
    protected synchronized void onDraw(Canvas canvas) {
        painter.draw(canvas, timeline, getPaddingLeft(), (getHeight() - painter.height()) / 2f,
                getWidth() - getPaddingLeft() - getPaddingRight());
        super.onDraw(canvas);
    }
}
