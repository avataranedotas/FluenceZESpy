package pt.alexmol.fluencezespy;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;

import androidx.appcompat.widget.AppCompatCheckedTextView;

/**
 * A recorded drive in the list of the files, with the lines of its DriveTimeline below the text.
 */
public class TimelineItemView extends AppCompatCheckedTextView {

    private final TimelinePainter painter;
    private DriveTimeline timeline = null;

    public TimelineItemView(Context context, AttributeSet attributes) {
        super(context, attributes);
        painter = new TimelinePainter(context, 3f);
    }

    void setTimeline(DriveTimeline timeline) {
        this.timeline = timeline;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        //in the padding at the bottom
        painter.draw(canvas, timeline, getCompoundPaddingLeft(),
                getHeight() - getPaddingBottom() + (getPaddingBottom() - painter.height()) / 3f,
                getWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight());
    }
}
