package pt.alexmol.fluencezespy;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;

/**
 * Draws a DriveTimeline as three thin lines on a dark strip.
 */
final class TimelinePainter {

    private static final int BACKGROUND = 0xFF263238;
    //a kick down of a second would be too narrow to see
    private static final float MIN_WIDTH = 3f;      //dp
    private static final float SPACE = 2f;

    private final Paint paint = new Paint();
    private final float density;
    private final float lineHeight;

    //lineHeight in dp
    TimelinePainter(Context context, float lineHeight) {
        density = context.getResources().getDisplayMetrics().density;
        this.lineHeight = lineHeight * density;
    }

    //px
    float height() {
        return DriveTimeline.LINES * lineHeight + (DriveTimeline.LINES + 1) * SPACE * density;
    }

    void draw(Canvas canvas, DriveTimeline timeline, float left, float top, float width) {
        paint.setColor(BACKGROUND);
        canvas.drawRect(left, top, left + width, top + height(), paint);
        if (timeline == null || timeline.duration <= 0) return;
        for (DriveTimeline.Section section : timeline.sections) {
            float start = left + width * section.start / timeline.duration;
            float end = left + width * section.end / timeline.duration;
            if (section.state != DriveTimeline.State.OFF) end = Math.max(end, start + MIN_WIDTH * density);
            float y = top + SPACE * density + section.line * (lineHeight + SPACE * density);
            paint.setColor(colour(section.state));
            canvas.drawRect(start, y, Math.min(end, left + width), y + lineHeight, paint);
        }
    }

    private static int colour(DriveTimeline.State state) {
        switch (state) {
            case ECO:
                return 0xFF43A047;
            case KICK_DOWN:
                return 0xFFFF3D00;
            case LOW_BEAM:
                return 0xFFFDD835;
            case HIGH_BEAM:
                return 0xFF2979FF;
            case CRUISE_CONTROL:
                return 0xFFB2FF59;
            case SPEED_LIMITER:
                return 0xFFFF9800;
            default:
                return 0xFF546066;
        }
    }

    static CharSequence legend(Context context) {
        SpannableStringBuilder text = new SpannableStringBuilder();
        add(text, context, DriveTimeline.State.ECO, R.string.replay_eco);
        add(text, context, DriveTimeline.State.KICK_DOWN, R.string.replay_kickdown);
        add(text, context, DriveTimeline.State.LOW_BEAM, R.string.replay_low_beam);
        add(text, context, DriveTimeline.State.HIGH_BEAM, R.string.replay_high_beam);
        add(text, context, DriveTimeline.State.CRUISE_CONTROL, R.string.replay_cruise_control);
        add(text, context, DriveTimeline.State.SPEED_LIMITER, R.string.replay_speed_limiter);
        return text;
    }

    private static void add(SpannableStringBuilder text, Context context, DriveTimeline.State state, int name) {
        if (text.length() > 0) text.append("   ");
        int start = text.length();
        //no line break inside an entry
        text.append("\u25A0\u00A0").append(context.getString(name).replace(' ', '\u00A0'));
        text.setSpan(new ForegroundColorSpan(colour(state)), start, start + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
}
