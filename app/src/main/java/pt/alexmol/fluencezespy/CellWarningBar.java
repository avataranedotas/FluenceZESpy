package pt.alexmol.fluencezespy;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** The red line above the pages while there is a warning of the cells, see CellAlarm. */
final class CellWarningBar {

    private static final int REFRESH_MILLIS = 500;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Activity activity;
    private final View bar;
    private final TextView text;

    //adds the line to the screen, call after setContentView()
    CellWarningBar(Activity activity) {
        this.activity = activity;
        ViewGroup content = activity.findViewById(android.R.id.content);
        View pages = content.getChildAt(0);
        content.removeView(pages);
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        bar = activity.getLayoutInflater().inflate(R.layout.cell_warning_bar, column, false);
        column.addView(bar);
        column.addView(pages, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        content.addView(column);

        text = bar.findViewById(R.id.cellWarningText);
        bar.findViewById(R.id.cellWarningClose).setOnClickListener(view -> {
            CellWarning warning = CellAlarm.warning();
            if (warning != null) warning.close();
            show();
        });
    }

    void onResume() {
        handler.removeCallbacksAndMessages(null);
        refresh();
    }

    void onPause() {
        handler.removeCallbacksAndMessages(null);
    }

    private void refresh() {
        show();
        handler.postDelayed(this::refresh, REFRESH_MILLIS);
    }

    private void show() {
        CellWarning warning = CellAlarm.warning();
        StringBuilder lines = new StringBuilder();
        if (warning != null) {
            for (CellWarning.Kind kind : CellWarning.Kind.values()) {
                if (!warning.isVisible(kind, SystemClock.elapsedRealtime())) continue;
                if (lines.length() > 0) lines.append('\n');
                lines.append(activity.getString(
                        kind == CellWarning.Kind.LOW_CELL ? R.string.cell_warning_low : R.string.cell_warning_difference,
                        CellWarning.text(kind, warning.worst(kind), Locale.getDefault()),
                        CellWarning.text(kind, warning.limit(kind), Locale.getDefault())));
            }
        }
        bar.setVisibility(lines.length() == 0 ? View.GONE : View.VISIBLE);
        if (lines.length() > 0 && !lines.toString().contentEquals(text.getText())) text.setText(lines);
    }
}
