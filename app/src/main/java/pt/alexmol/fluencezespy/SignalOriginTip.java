package pt.alexmol.fluencezespy;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.PopupWindow;
import android.widget.TextView;

import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.highlight.Highlight;

import java.util.Collections;
import java.util.List;

/**
 * Shows where a tapped value comes from, see SignalOrigin. The next touch closes it. It only exists in the
 * debug version.
 */
final class SignalOriginTip {

    static final boolean AVAILABLE = BuildConfig.DEBUG;

    private static final int COLOR = 0xFF1F2A36;
    //dp
    private static final int ARROW = 7;
    private static final int PADDING = 10;
    //a tap this close to a small value still counts
    private static final int TOLERANCE = 8;
    //the part of the dashboard picture with the scale
    private static final float SCALE_HEIGHT = 0.56f;

    private final Activity activity;
    private PopupWindow popup;
    private float downX;
    private float downY;
    private boolean tapPossible;

    //what was tapped
    private View target;
    private final Rect targetBounds = new Rect();

    private SignalOriginTip(Activity activity) {
        this.activity = activity;
    }

    //null if this version does not have it
    static SignalOriginTip create(Activity activity) {
        return AVAILABLE ? new SignalOriginTip(activity) : null;
    }

    void hide() {
        if (popup != null) popup.dismiss();
        popup = null;
    }

    /**
     * Call it before the views get the event. A tap on a value is cancelled for them, so that a button below
     * the value does not react as well.
     */
    void onTouch(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                hide();
                downX = event.getX();
                downY = event.getY();
                tapPossible = true;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                tapPossible = false;
                break;
            case MotionEvent.ACTION_MOVE:
                int slop = ViewConfiguration.get(activity).getScaledTouchSlop();
                if (Math.hypot(event.getX() - downX, event.getY() - downY) > slop) tapPossible = false;
                break;
            case MotionEvent.ACTION_UP:
                boolean tap = tapPossible
                        && event.getEventTime() - event.getDownTime() < ViewConfiguration.getLongPressTimeout();
                if (tap && showFor((int) event.getX(), (int) event.getY())) event.setAction(MotionEvent.ACTION_CANCEL);
                break;
            default:
        }
    }

    private boolean showFor(int x, int y) {
        View content = activity.findViewById(android.R.id.content);
        target = null;
        find(content, x, y, 0);
        if (target == null) find(content, x, y, dp(TOLERANCE));
        if (target == null) return false;

        List<SignalOrigin> origins = origins(x, y);
        if (origins.isEmpty()) return false;
        StringBuilder text = new StringBuilder();
        for (SignalOrigin origin : origins) {
            if (text.length() > 0) text.append('\n');
            text.append(origin.details());
        }
        show(text.toString(), x);
        return true;
    }

    //the smallest visible value at this place of the window
    private void find(View view, int x, int y, int tolerance) {
        if (view.getVisibility() != View.VISIBLE) return;
        if (hasOrigin(view)) {
            Rect bounds = new Rect();
            if (view.getGlobalVisibleRect(bounds)) {
                //the picture is a square, below the scale it is empty and covers the bar and its button
                if (view.getId() == R.id.dash_2) bounds.bottom = bounds.top + (int) (bounds.height() * SCALE_HEIGHT);
                Rect area = new Rect(bounds);
                area.inset(-tolerance, -tolerance);
                if (area.contains(x, y) && (target == null || size(bounds) < size(targetBounds))) {
                    target = view;
                    targetBounds.set(bounds);
                }
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) find(group.getChildAt(i), x, y, tolerance);
        }
    }

    private static boolean hasOrigin(View view) {
        if (view.getId() == R.id.chart) return true;
        if (view instanceof TextView && ((TextView) view).length() == 0) return false;
        return !SignalOrigin.ofView(view.getId()).isEmpty();
    }

    private static long size(Rect bounds) {
        return (long) bounds.width() * bounds.height();
    }

    private List<SignalOrigin> origins(int x, int y) {
        int[] location = new int[2];
        target.getLocationInWindow(location);

        //a chart, the power scale or a needle: at the finger
        if (!(target instanceof TextView)) targetBounds.set(x, y, x, y);

        if (target instanceof BarChart) {
            BarChart chart = (BarChart) target;
            Highlight bar = chart.getData() == null ? null
                    : chart.getHighlightByTouchPoint(x - location[0], y - location[1]);
            int cell = bar == null ? -1 : Math.round(bar.getX());
            if (cell < 0 || cell >= KangooSignals.CELLS) return Collections.emptyList();
            return SignalOrigin.ofCell(cell);
        }

        int line = 0;
        int lines = 1;
        Layout layout = target instanceof TextView ? ((TextView) target).getLayout() : null;
        if (layout != null) {
            String text = layout.getText().toString();
            lines = 1 + count(text, text.length());
            if (lines > 1) {
                int row = layout.getLineForVertical(y - location[1] - ((TextView) target).getTotalPaddingTop());
                line = count(text, layout.getLineStart(row));
                //next to this line, not to the whole text
                int top = location[1] + ((TextView) target).getTotalPaddingTop();
                targetBounds.top = Math.max(targetBounds.top, top + layout.getLineTop(row));
                targetBounds.bottom = Math.min(targetBounds.bottom, top + layout.getLineBottom(row));
            }
        }
        return SignalOrigin.ofLine(target.getId(), line, lines,
                MainActivity.valoresmemorizados[KangooSignals.Index.RANGE_DISPLAY] == KangooValues.RANGE_AS_ENERGY);
    }

    //line breaks before the position. A long line can take several rows on the screen.
    private static int count(String text, int end) {
        int breaks = 0;
        for (int i = 0; i < end; i++) if (text.charAt(i) == '\n') breaks++;
        return breaks;
    }

    private void show(String text, int x) {
        TextView view = new TextView(activity);
        view.setText(text);
        view.setTextColor(Color.WHITE);
        view.setTextSize(14);
        view.setTypeface(Typeface.MONOSPACE);

        View window = activity.getWindow().getDecorView();
        view.measure(View.MeasureSpec.makeMeasureSpec(window.getWidth(), View.MeasureSpec.AT_MOST),
                View.MeasureSpec.UNSPECIFIED);
        int width = Math.min(window.getWidth(), view.getMeasuredWidth() + 2 * dp(PADDING));
        int height = view.getMeasuredHeight() + 2 * dp(PADDING) + dp(ARROW);

        //below the value, or above it if there is no space
        Rect visible = new Rect();
        window.getWindowVisibleDisplayFrame(visible);
        boolean below = targetBounds.bottom + height <= Math.min(window.getHeight(), visible.bottom);
        int left = Math.max(0, Math.min(window.getWidth() - width, x - width / 2));
        int top = below ? targetBounds.bottom : Math.max(0, targetBounds.top - height);

        view.setPadding(dp(PADDING), dp(PADDING) + (below ? dp(ARROW) : 0),
                dp(PADDING), dp(PADDING) + (below ? 0 : dp(ARROW)));
        view.setBackground(new Bubble(dp(ARROW), x - left, below));

        popup = new PopupWindow(view, width, height);
        //the touch that closes it also reaches the page
        popup.setTouchable(false);
        popup.setClippingEnabled(false);
        popup.showAtLocation(window, Gravity.NO_GRAVITY, left, top);
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    //a box with an arrow to the value
    private static final class Bubble extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int arrow;
        private final int arrowX;
        private final boolean arrowOnTop;

        Bubble(int arrow, int arrowX, boolean arrowOnTop) {
            this.arrow = arrow;
            this.arrowX = arrowX;
            this.arrowOnTop = arrowOnTop;
            paint.setColor(COLOR);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            int top = arrowOnTop ? b.top + arrow : b.top;
            int bottom = arrowOnTop ? b.bottom : b.bottom - arrow;
            canvas.drawRoundRect(b.left, top, b.right, bottom, arrow, arrow, paint);
            float x = Math.max(b.left + 2f * arrow, Math.min(b.right - 2f * arrow, b.left + arrowX));
            Path path = new Path();
            path.moveTo(x - arrow, arrowOnTop ? top : bottom);
            path.lineTo(x + arrow, arrowOnTop ? top : bottom);
            path.lineTo(x, arrowOnTop ? b.top : b.bottom);
            path.close();
            canvas.drawPath(path, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
