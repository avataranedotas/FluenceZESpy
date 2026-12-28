package pt.alexmol.fluencezespy;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.function.Consumer;

/** The lines of the settings for the service and inspection dates, see ServiceDates. */
final class ServiceSettings {

    private static final String STATE_SERVICE = "serviceDate";
    private static final String STATE_ODOMETER = "serviceOdometer";
    private static final String STATE_INSPECTION = "inspectionMonth";
    private static final String STATE_LEAD = "serviceLead";
    private static final String STATE_NOTIFY = "serviceNotify";

    private final Activity activity;
    private final int permissionRequest;
    private final ServiceDates dates;
    private final CheckBox notify;
    private boolean miles;

    ServiceSettings(Activity activity, Bundle state, int permissionRequest, boolean miles) {
        this.activity = activity;
        this.permissionRequest = permissionRequest;
        this.miles = miles;
        dates = ServiceReminder.load(activity);
        boolean notifying = ServiceReminder.isNotifying(activity);
        if (state != null) {
            dates.service = ServiceDates.parseDate(state.getString(STATE_SERVICE));
            dates.serviceOdometer = state.getInt(STATE_ODOMETER);
            dates.inspection = ServiceDates.parseMonth(state.getString(STATE_INSPECTION));
            dates.lead = state.getInt(STATE_LEAD);
            notifying = state.getBoolean(STATE_NOTIFY);
        }

        onClick(R.id.serviceDateRow, () -> pickDate(dates.service, date -> dates.service = date));
        onClick(R.id.serviceDateClear, () -> dates.service = null);
        onClick(R.id.serviceOdometerRow, this::askForOdometer);
        onClick(R.id.serviceOdometerClear, () -> dates.serviceOdometer = 0);
        //only the month counts
        onClick(R.id.inspectionMonthRow, () -> pickDate(dates.inspection == null ? null : dates.inspection.atDay(1),
                date -> dates.inspection = YearMonth.from(date)));
        onClick(R.id.inspectionMonthClear, () -> dates.inspection = null);

        notify = activity.findViewById(R.id.checkBoxServiceNotify);
        //the view must not restore its state after the listener was set
        notify.setSaveEnabled(false);
        notify.setChecked(notifying);
        notify.setOnCheckedChangeListener((view, on) -> {
            if (on && !isAllowed()) askForPermission();
        });

        Spinner lead = activity.findViewById(R.id.serviceLead);
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(activity, R.array.service_lead_array,
                android.R.layout.simple_list_item_1);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        lead.setAdapter(adapter);
        lead.setSelection(dates.lead);
        lead.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                dates.lead = position;
                notify.setEnabled(position != ServiceDates.NEVER);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        show();
    }

    private void onClick(int id, Runnable action) {
        activity.findViewById(id).setOnClickListener(view -> {
            action.run();
            show();
        });
    }

    void setMiles(boolean miles) {
        this.miles = miles;
        show();
    }

    void saveState(Bundle state) {
        state.putString(STATE_SERVICE, ServiceDates.store(dates.service));
        state.putInt(STATE_ODOMETER, dates.serviceOdometer);
        state.putString(STATE_INSPECTION, ServiceDates.store(dates.inspection));
        state.putInt(STATE_LEAD, dates.lead);
        state.putBoolean(STATE_NOTIFY, notify.isChecked());
    }

    void save(SharedPreferences.Editor editor) {
        ServiceReminder.save(editor, dates);
        editor.putBoolean(ServiceReminder.SETTING_NOTIFY, notify.isChecked());
    }

    private void show() {
        showEntry(R.id.serviceDate, R.id.serviceDateClear,
                dates.service == null ? null : ServiceDates.text(dates.service));
        showEntry(R.id.serviceOdometer, R.id.serviceOdometerClear,
                dates.serviceOdometer == 0 ? null : ServiceDates.distance(dates.serviceOdometer, miles));
        showEntry(R.id.inspectionMonth, R.id.inspectionMonthClear,
                dates.inspection == null ? null : ServiceDates.text(dates.inspection));
    }

    private void showEntry(int value, int clear, String text) {
        TextView view = activity.findViewById(value);
        if (text == null) view.setText(R.string.service_not_set);
        else view.setText(text);
        activity.findViewById(clear).setVisibility(text == null ? View.INVISIBLE : View.VISIBLE);
    }

    private void pickDate(LocalDate current, Consumer<LocalDate> result) {
        LocalDate start = current == null ? LocalDate.now() : current;
        new DatePickerDialog(activity, (picker, year, month, day) -> {
            result.accept(LocalDate.of(year, month + 1, day));
            show();
        }, start.getYear(), start.getMonthValue() - 1, start.getDayOfMonth()).show();
    }

    private void askForOdometer() {
        EditText input = new EditText(activity);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
        if (dates.serviceOdometer != 0) {
            input.setText(ServiceDates.distance(dates.serviceOdometer, miles).split(" ")[0]);
            input.selectAll();
        }
        //the dialog has no space around its own views
        int space = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        FrameLayout frame = new FrameLayout(activity);
        frame.setPadding(space, 0, space, 0);
        frame.addView(input);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(miles ? R.string.service_odometer_miles : R.string.service_odometer_km)
                .setView(frame)
                .setPositiveButton(android.R.string.ok, (view, which) -> {
                    dates.serviceOdometer = ServiceDates.parseOdometer(input.getText().toString(), miles);
                    show();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dialog.show();
        input.requestFocus();
    }

    private boolean isAllowed() {
        return ((NotificationManager) activity.getSystemService(Context.NOTIFICATION_SERVICE)).areNotificationsEnabled();
    }

    //before Android 13, or after repeated denials, the system shows no dialog
    private void askForPermission() {
        if (PermissionHelper.hasPostNotifications(activity)) onPermissionResult();
        else ActivityCompat.requestPermissions(activity, new String[]{Manifest.permission.POST_NOTIFICATIONS},
                permissionRequest);
    }

    void onPermissionResult() {
        if (isAllowed()) return;
        notify.setChecked(false);
        Toast.makeText(activity, R.string.service_notify_denied, Toast.LENGTH_LONG).show();
    }
}
