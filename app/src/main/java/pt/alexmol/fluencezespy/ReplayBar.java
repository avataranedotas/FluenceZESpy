package pt.alexmol.fluencezespy;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.Locale;

/**
 * The controls of the replay below the pages. Only used if ElmSimulation.AVAILABLE.
 */
class ReplayBar {

    private static final int REFRESH_MILLIS = 250;
    private static final int[] SPEEDS = {1, 2, 5, 10};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Activity activity;
    private final View bar;
    private final TimelineSeekBar seekBar;
    private final TextView time;
    private final ImageButton play;
    private final TextView speed;
    private RecordedDrive drive = null;
    private boolean dragging = false;

    //adds the bar to the screen, call after setContentView()
    ReplayBar(Activity activity) {
        this.activity = activity;
        ViewGroup content = activity.findViewById(android.R.id.content);
        View pages = content.getChildAt(0);
        content.removeView(pages);
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(pages, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        bar = activity.getLayoutInflater().inflate(R.layout.replay_bar, column, false);
        column.addView(bar);
        content.addView(column);

        seekBar = bar.findViewById(R.id.replayPosition);
        time = bar.findViewById(R.id.replayTime);
        play = bar.findViewById(R.id.replayPlay);
        speed = bar.findViewById(R.id.replaySpeed);

        play.setOnClickListener(view -> {
            if (drive != null) drive.setPlaying(!drive.isPlaying());
            show();
        });
        speed.setOnClickListener(view -> {
            if (drive == null) return;
            int next = 0;
            while (next < SPEEDS.length && SPEEDS[next] <= drive.speed()) next++;
            drive.setSpeed(SPEEDS[next % SPEEDS.length]);
            show();
        });
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar view, int progress, boolean fromUser) {
                if (fromUser) showTime(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar view) {
                dragging = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar view) {
                dragging = false;
                if (drive != null) drive.moveTo(view.getProgress());
                show();
            }
        });
    }

    void onResume() {
        handler.removeCallbacksAndMessages(null);
        boolean replay = ElmSimulation.replayFile(activity) != null;
        bar.setVisibility(replay ? View.VISIBLE : View.GONE);
        if (replay) refresh();
    }

    void onPause() {
        handler.removeCallbacksAndMessages(null);
    }

    private void refresh() {
        show();
        handler.postDelayed(this::refresh, REFRESH_MILLIS);
    }

    private void show() {
        RecordedDrive current = ElmSimulation.drive(activity);
        if (current != drive) {
            drive = current;
            seekBar.setMax(drive == null ? 1 : (int) drive.durationMillis());
            seekBar.setTimeline(drive == null ? null : drive.timeline());
        }
        seekBar.setEnabled(drive != null);
        if (drive == null) {
            time.setText(R.string.replay_loading);
            return;
        }
        play.setImageResource(drive.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        play.setContentDescription(activity.getString(drive.isPlaying() ? R.string.replay_pause : R.string.replay_play));
        speed.setText(String.format(Locale.US, "%d\u00D7", drive.speed()));
        if (dragging) return;
        seekBar.setProgress((int) drive.positionMillis());
        showTime(drive.positionMillis());
    }

    private void showTime(long position) {
        if (drive != null) time.setText(minutes(position) + " / " + minutes(drive.durationMillis()));
    }

    //like "3:33"
    static String minutes(long millis) {
        long seconds = millis / 1000;
        return String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60);
    }
}
