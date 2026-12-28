package pt.alexmol.fluencezespy;

/**
 * Created by alexandre.moleiro on 15-10-2015.
 */

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.Locale;

import pt.alexmol.fluencezespy.KangooSignals.Index;

/**
 * The page "General"
 */
public class Page1 extends PageFragment {

    //what the user has entered, null before onResume()
    private ServiceDates dates;

    public Page1(){

    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {

        View v = inflate(inflater, R.layout.section1, R.layout.section1_land,
                R.layout.section1_noite, R.layout.section1_land_noite);

        //shows the complete VIN
        v.findViewById(R.id.vinbutton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View va) {
                MyBus.getInstance().post(new Page1TaskResultEvent(4001));
            }
        });

        v.findViewById(R.id.cararea_1).addOnLayoutChangeListener(
                (area, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> fitCar((ViewGroup) area));

        return v;
    }

    //On a small screen the car gets smaller, otherwise the lines below it would be cut off. The other layouts give it
    //the rest of the space anyway.
    private static void fitCar(ViewGroup area) {
        View frame = area.findViewById(R.id.carframe_1);
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) frame.getLayoutParams();
        if (params.weight > 0f || area.getWidth() == 0) return;

        int width = View.MeasureSpec.makeMeasureSpec(area.getWidth(), View.MeasureSpec.EXACTLY);
        int anyHeight = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        int space = area.getHeight();
        for (int i = 0; i < area.getChildCount(); i++) {
            View child = area.getChildAt(i);
            if (child.getVisibility() == View.GONE) continue;
            ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) child.getLayoutParams();
            space -= margins.topMargin + margins.bottomMargin;
            child.measure(width, anyHeight);
            if (child != frame) space -= child.getMeasuredHeight();
        }
        int height = frame.getMeasuredHeight() > space ? Math.max(0, space) : ViewGroup.LayoutParams.WRAP_CONTENT;
        if (params.height == height) return;
        params.height = height;
        //not possible during the layout
        area.post(frame::requestLayout);
    }

    @Override
    public void onResume() {
        super.onResume();
        dates = ServiceReminder.load(getActivity());
        actpag1(MainActivity.valoresmemorizados);

        setText(R.id.swdp, "swdp:" + MainActivity.smallestwidthdp);
        setVisible(R.id.swdp, MainActivity.debugModeMain);
        setVisible(R.id.passo, MainActivity.debugModeMain);
        setVisible(R.id.type, MainActivity.debugModeMain);

        //the page "Battery" is next to this one
        view(R.id.soccolumn_1).setVisibility(isTabletMode() ? View.GONE : View.VISIBLE);

        ImageView picture = view(R.id.carroback);
        ImageView charging = view(R.id.carrocharging);
        picture.setImageDrawable(MainActivity.car.car(getActivity(), MainActivity.noite));
        charging.setImageDrawable(MainActivity.car.charging(getActivity(), MainActivity.noite));

        ImageView odometer = view(R.id.imageodo);
        odometer.setImageDrawable(getResources().getDrawable(
                MainActivity.MilesModeMain ? R.drawable.odometer_mi : R.drawable.odometer_km));
    }

    //step of the poll task, only visible in debug mode
    public void setPasso(String step) {
        if (getView() != null) setText(R.id.passo, step);
    }


    //shows the values, see KangooSignals.Index
    public void actpag1(int[] values) {

        if (getView() == null) return;
        KangooValues car = new KangooValues(values);

        //left column
        double odometer = car.odometer();
        if (MainActivity.MilesModeMain) odometer /= KangooValues.KM_PER_MILE;
        setText(R.id.odokm_1, KangooValues.text(odometer, 0, ""));

        double range = car.range();
        setText(R.id.range_1, KangooValues.isKnown(range)
                ? KangooValues.distanceText(range, 0, MainActivity.MilesModeMain) : "- - -");

        setText(R.id.vin_1, "\u2026" + car.characters(Index.VIN_16_TO_19, 4));
        setText(R.id.isolation_1, KangooValues.text(car.insulationResistance(), 2, "M\u2126"));

        showDcdc(car);
        showTemperatures(car);
        showCharging(car);
        showDates(car);

        //battery
        setText(R.id.soc_1, KangooValues.text(car.soc(), 2, "%"));
        ProgressBar bar = view(R.id.pb_soc_1);
        bar.setProgress((int) Math.min(100.0, car.soc()));

        double voltage12V = car.voltage12V();
        setText(R.id.battery12v_1, KangooValues.text(voltage12V, 2, "V"));
        setLevel(R.id.battery12v_1, voltage12V <= 11.7, voltage12V <= 10.5);

        //everything but the motor
        double auxiliaryPower = car.auxiliaryPower();
        boolean auxiliaryVisible = car.isActive() && auxiliaryPower > 0.0;
        setText(R.id.hvcons, KangooValues.text(auxiliaryPower, 1, "kW"));
        setVisible(R.id.hvcons, auxiliaryVisible);
        setVisible(R.id.aux_hv, auxiliaryVisible);

        //motor
        double tractionPower = car.tractionPower();
        setText(R.id.motoramp_1, KangooValues.text(tractionPower, 1, "kW"));
        boolean motorVisible = values[Index.KEY_STATE] != 0 && KangooValues.isKnown(tractionPower);
        setVisible(R.id.motorlabel_1, motorVisible);
        setVisible(R.id.motoramp_1, motorVisible);
    }

    private void showDcdc(KangooValues car) {

        double current = car.dcdcCurrent();
        double power = car.dcdcOutputPower();
        boolean visible = car.isActive();

        setText(R.id.Dcc, KangooValues.text(current, 1, "A"));
        setText(R.id.dcdcw, KangooValues.text(power, 0, "W"));
        setLevel(R.id.dcdcw, power >= 1000.0, power >= 1500.0);
        setVisible(R.id.DC1, visible);
        setVisible(R.id.Dcc, visible);
        setVisible(R.id.dcdcw, visible);

        setText(R.id.dcdcp, KangooValues.text(car.dcdcLoad(), 1, "%"));
        setVisible(R.id.dcdcp, visible);
    }

    private void showTemperatures(KangooValues car) {

        setText(R.id.tempoutside_1, KangooValues.text(car.externalTemperature(), 0, " \u00b0C"));
        showTemperature(R.id.battemp_1, car.batteryTemperature(), 0,
                KangooValues.BATTERY_WARM, KangooValues.BATTERY_HOT);
        setText(R.id.watertemp_1, KangooValues.text(car.heatWaterTemperature(), 0, " \u00b0C"));
        setText(R.id.heater_1, KangooValues.text(car.heaterPower(), 1, "kW"));

        showDriveTemperature(R.id.dcdctemp_1, car.dcdcTemperature(), car.isActive(), 50.0, 60.0);
        showDriveTemperature(R.id.invtemp_1, car.inverterTemperature(), car.isActive(), 50.0, 60.0);
        showDriveTemperature(R.id.motortemp_1, car.statorTemperature(), car.isActive(), 70.0, 90.0);
    }

    //the inverter only answers while the car is awake
    private void showDriveTemperature(int id, double temperature, boolean awake, double warm, double hot) {
        showTemperature(id, awake ? temperature : Double.NaN, 0, warm, hot);
        if (!awake) setText(id, "Wait");
    }

    private void showCharging(KangooValues car) {

        boolean charging = car.isCharging();
        setVisible(R.id.carrocharging, charging);
        setVisible(R.id.timetofullicon_1, charging);
        setVisible(R.id.timetofull_1, charging);
        if (charging) setText(R.id.timetofull_1, timeToFull(car));

        //the page "Battery" also has the current
        setText(R.id.evse_1, KangooValues.text(car.evseCurrent(), 0, "A"));
        boolean currentVisible = KangooValues.isKnown(car.evseCurrent()) && !isTabletMode();
        setVisible(R.id.evse_1, currentVisible);

        //the lines below move up, but the car keeps its size where it takes the rest of the space
        boolean rowKept = ((LinearLayout.LayoutParams) view(R.id.carframe_1).getLayoutParams()).weight > 0f;
        view(R.id.chargingrow_1).setVisibility(charging || currentVisible || rowKept ? View.VISIBLE : View.GONE);
    }

    //the service that the car reports, and the dates of the user
    private void showDates(KangooValues car) {

        setText(R.id.carservice_1, car.service(MainActivity.MilesModeMain));
        if (dates == null) return;
        LocalDate today = LocalDate.now();
        showDate(R.id.myservicerow_1, R.id.myservice_1, R.id.myservice_1_label, R.id.myservice_1_icon,
                dates.service(today, car.odometer(), MainActivity.MilesModeMain));
        showDate(R.id.inspectionrow_1, R.id.inspection_1, R.id.inspection_1_label, R.id.inspection_1_icon,
                dates.inspection(today));
    }

    private void showDate(int row, int value, int label, int icon, ServiceDates.Due due) {

        view(row).setVisibility(due == null ? View.GONE : View.VISIBLE);
        if (due == null) return;
        setText(value, due.text);

        boolean normal = due.level == ServiceDates.Level.NORMAL;
        int color = textColor();
        int iconColor = MainActivity.noite ? 0xFF99BBBB : 0xFF445566;
        if (due.level == ServiceDates.Level.SOON) color = iconColor = MainActivity.noite ? 0xFFFFA040 : 0xFFC25A00;
        if (due.level == ServiceDates.Level.OVERDUE) color = iconColor = MainActivity.noite ? 0xFFFF6B6B : 0xFFC62828;

        TextView valueView = view(value);
        valueView.setTextColor(color);
        valueView.setTypeface(null, normal ? Typeface.NORMAL : Typeface.BOLD);
        ((TextView) view(label)).setTextColor(color);
        ((ImageView) view(icon)).setImageTintList(ColorStateList.valueOf(iconColor));
    }

    //hours:minutes
    private static String timeToFull(KangooValues car) {
        int minutes = car.minutesToFull();
        return String.format(Locale.US, "%d:%02d", minutes / 60, minutes % 60);
    }
}
