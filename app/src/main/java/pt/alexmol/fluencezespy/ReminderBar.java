package pt.alexmol.fluencezespy;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.List;

/**
 * The line below the pages if a service or inspection date is near. It comes once a day, until the user closes it,
 * and is never visible while the car moves.
 */
final class ReminderBar {

    private static final String LAST_DAY = "serviceReminderDay";
    //without a connection there is no speed. This is enough time to connect and to read it.
    private static final int WAIT_MILLIS = 20000;

    //the day of the reminder that is not closed yet, also after a rotation
    private static LocalDate open = null;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Activity activity;
    private final View bar;
    private final TextView text;

    //adds the bar to the screen, call after setContentView()
    ReminderBar(Activity activity) {
        this.activity = activity;
        ViewGroup content = activity.findViewById(android.R.id.content);
        View pages = content.getChildAt(0);
        content.removeView(pages);
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(pages, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        bar = activity.getLayoutInflater().inflate(R.layout.reminder_bar, column, false);
        column.addView(bar);
        content.addView(column);

        text = bar.findViewById(R.id.reminderText);
        bar.findViewById(R.id.reminderOk).setOnClickListener(view -> {
            open = null;
            bar.setVisibility(View.GONE);
        });
    }

    void onResume() {
        if (open != null) update();
        else handler.postDelayed(this::update, WAIT_MILLIS);
    }

    void onPause() {
        handler.removeCallbacksAndMessages(null);
    }

    //the speed was read
    void onNewValues() {
        handler.removeCallbacksAndMessages(null);
        update();
    }

    private void update() {
        KangooValues car = new KangooValues(MainActivity.valoresmemorizados);
        //the key is read later than the speed
        if (car.speed() > 0.0) {
            bar.setVisibility(View.GONE);
            return;
        }

        SharedPreferences settings = activity.getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);
        LocalDate today = LocalDate.now();
        if (!today.equals(open) && today.toString().equals(settings.getString(LAST_DAY, null))) {
            bar.setVisibility(View.GONE);
            return;
        }

        List<ServiceDates.Due> reminders = ServiceReminder.load(activity)
                .reminders(today, car.odometer(), MainActivity.MilesModeMain);
        bar.setVisibility(reminders.isEmpty() ? View.GONE : View.VISIBLE);
        if (reminders.isEmpty()) return;

        if (!today.equals(open)) {
            open = today;
            settings.edit().putString(LAST_DAY, today.toString()).apply();
        }
        StringBuilder lines = new StringBuilder();
        for (ServiceDates.Due due : reminders) {
            if (lines.length() > 0) lines.append('\n');
            lines.append(due.level == ServiceDates.Level.OVERDUE ? due.title()
                    : activity.getString(R.string.reminder_target, due.title(), due.target));
        }
        if (!lines.toString().contentEquals(text.getText())) text.setText(lines);
    }
}
