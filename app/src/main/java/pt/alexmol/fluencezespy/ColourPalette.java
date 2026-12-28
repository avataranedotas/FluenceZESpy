package pt.alexmol.fluencezespy;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.RadioButton;

/**
 * Rows of eight coloured fields, one of them is selected.
 */
public class ColourPalette extends LinearLayout {

    interface Listener {
        void onSelected(int position);
    }

    private static final int COLUMNS = 8;
    private static final int MAX_WIDTH_DP = 480;

    private Field[] fields = new Field[0];
    private int selected = -1;

    public ColourPalette(Context context, AttributeSet attributes) {
        super(context, attributes);
        setOrientation(VERTICAL);
    }

    void setColours(int[] colours, String[] names, Listener listener) {
        removeAllViews();
        fields = new Field[colours.length];
        LinearLayout row = null;
        for (int i = 0; i < colours.length; i++) {
            if (i % COLUMNS == 0) {
                row = new LinearLayout(getContext());
                addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            }
            final int position = i;
            Field field = new Field(getContext(), colours[i]);
            field.setContentDescription(names[i]);
            field.setOnClickListener(v -> {
                select(position);
                listener.onSelected(position);
            });
            fields[i] = field;
            row.addView(field, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        }
    }

    void select(int position) {
        if (selected >= 0 && selected < fields.length) fields[selected].setSelected(false);
        selected = position;
        fields[position].setSelected(true);
    }

    //the fields are square, so they would get very high on a tablet
    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int max = Math.round(MAX_WIDTH_DP * getResources().getDisplayMetrics().density);
        if (MeasureSpec.getSize(widthSpec) > max) widthSpec = MeasureSpec.makeMeasureSpec(max, MeasureSpec.EXACTLY);
        super.onMeasure(widthSpec, heightSpec);
    }

    private static final class Field extends View {

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path check = new Path();
        private final int colour;
        private final float dp;

        Field(Context context, int colour) {
            super(context);
            this.colour = colour;
            dp = getResources().getDisplayMetrics().density;
            setFocusable(true);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            setMeasuredDimension(width, width);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), gap = 4 * dp;
            if (isSelected() || isFocused()) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(3 * dp);
                paint.setColor(isSelected() ? 0xFF2F7D6D : Color.BLACK);
                canvas.drawRoundRect(1.5f * dp, 1.5f * dp, w - 1.5f * dp, w - 1.5f * dp, 5 * dp, 5 * dp, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(colour);
            canvas.drawRoundRect(gap, gap, w - gap, w - gap, 3 * dp, 3 * dp, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp);
            paint.setColor(0xFF7D898D);
            canvas.drawRoundRect(gap, gap, w - gap, w - gap, 3 * dp, 3 * dp, paint);
            if (!isSelected()) return;

            check.rewind();
            check.moveTo(w * 0.33f, w * 0.52f);
            check.lineTo(w * 0.45f, w * 0.64f);
            check.lineTo(w * 0.67f, w * 0.38f);
            paint.setStrokeWidth(2.5f * dp);
            paint.setColor(Color.luminance(colour) > 0.3f ? Color.BLACK : Color.WHITE);
            canvas.drawPath(check, paint);
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName(RadioButton.class.getName());
            info.setCheckable(true);
            info.setChecked(isSelected());
        }
    }
}
