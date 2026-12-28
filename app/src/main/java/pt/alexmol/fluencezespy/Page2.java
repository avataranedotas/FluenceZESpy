package pt.alexmol.fluencezespy;

/**
 * Created by alexandre.moleiro on 15-10-2015.
 */

import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import pt.alexmol.fluencezespy.KangooSignals.Index;

/**
 * The page "Driving"
 */
public class Page2 extends PageFragment {

    //px, the size of the dashboard in the layouts. It is scaled to the available space.
    private static final float DASHBOARD_SIZE = 200f;
    //px in the layouts, the lower end of the cruise control with a small space
    private static final float CRUISE_END = 160f;
    //ms
    private static final int FRAME_TIME = 30;

    private static boolean pageVisible;

    private final Handler handler = new Handler();
    private int size = 0;
    private boolean scaled = false;
    //px, the space that the dashboard was measured for
    private int measuredWidth = 0;
    private int measuredHeight = 0;
    private boolean consumptionLimited = false;

    //kW, 0 if unknown
    private double power = 0.0;
    //position of the needle, -250 to 250
    private int needle = 0;
    private int testStep = 1;

    //0.1 km/h or mph: the shown speed follows the real one
    private boolean speedKnown = false;
    private int speed = 0;
    private int shownSpeed = 0;

    public Page2(){

    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {

        View v = inflate(inflater, R.layout.section2, R.layout.section2_land,
                R.layout.section2_noite, R.layout.section2_land_noite);

        //changes between range and available energy
        v.findViewById(R.id.botao_range_2).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View va) {
                MyBus.getInstance().post(new Page2TaskResultEvent(3003));
            }
        });

        //the whole line with the state of the car
        ((View) v.findViewById(R.id.state_2).getParent()).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View va) {
                MyBus.getInstance().post(new Page2TaskResultEvent(3004));
            }
        });

        consumptionLimited = false;

        //for example the replay bar takes a part of the height
        v.findViewById(R.id.contemprog2).addOnLayoutChangeListener(
                (dashboard, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                    if (right - left != measuredWidth || bottom - top != measuredHeight) scaled = false;
                });

        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        actpag2(MainActivity.valoresmemorizados);

        if (isTabletMode()) pageVisible = true;

        int dash;
        if (MainActivity.noite) dash = MainActivity.MilesModeMain ? R.drawable.dash_noite_mi : R.drawable.dash_noite;
        else dash = MainActivity.MilesModeMain ? R.drawable.dash_mi : R.drawable.dash;
        ImageView image = view(R.id.dash_2);
        image.setImageDrawable(getResources().getDrawable(dash));

        //the dashboard is shown when its size is known
        scaled = false;
        view(R.id.contemprog2).setVisibility(View.INVISIBLE);

        handler.post(timedTask);
    }

    @Override
    public void onPause() {
        super.onPause();
        handler.removeCallbacks(timedTask);
    }

    @Override
    public void setUserVisibleHint(boolean isVisibleToUser) {
        super.setUserVisibleHint(isVisibleToUser);
        pageVisible = isVisibleToUser;
    }


    //****************************************************************************************
    // Values
    //****************************************************************************************

    //shows the values, see KangooSignals.Index
    public void actpag2(int[] values) {

        if (getView() == null) return;
        KangooValues car = new KangooValues(values);

        //the needle and the speed are drawn by timedTask
        double currentSpeed = car.speed();
        speedKnown = KangooValues.isKnown(currentSpeed);
        speed = (int) (inUnit(currentSpeed) * 10.0);
        boolean powerKnown = car.isActive() && KangooValues.isKnown(car.currentPower());
        power = powerKnown ? car.currentPower() : 0.0;

        rotate(R.id.peak_power_2, gaugePosition(car.maxTractionPower()));
        rotate(R.id.peak_regen_2, gaugePosition(-car.maxRegeneration()));
        setVisible(R.id.peak_power_2, car.maxTractionPower() > 0.0);
        setVisible(R.id.peak_regen_2, car.maxRegeneration() > 0.0);

        setText(R.id.soc_2, KangooValues.text(car.soc(), 2, "%"));
        ProgressBar bar = view(R.id.yourId3);
        bar.setProgress((int) Math.min(100.0, car.soc()));

        showTemperature(R.id.tempbat_2, car.batteryTemperature(), 0,
                KangooValues.BATTERY_WARM, KangooValues.BATTERY_HOT);
        setText(R.id.tempext_2, KangooValues.text(car.externalTemperature(), 0, " \u00b0C"));

        setText(R.id.inst_2, powerKnown ? KangooValues.text(power, 1, " kW") : KangooValues.NO_VALUE);
        setText(R.id.rpm_2, "rpm: " + KangooValues.text(car.motorSpeed(), 0, ""));

        String consumption = KangooValues.consumptionText(car.averageConsumption(), MainActivity.tipounidades, 1);
        String unit = getResources().getStringArray(R.array.units_array)[MainActivity.tipounidades];
        setText(R.id.avg_2, consumption + " " + unit);

        showRange(car, values[Index.RANGE_DISPLAY] == KangooValues.RANGE_AS_ENERGY);
        showCurrents(car);
        showTrip(car);
        showState(car);
    }

    private static double inUnit(double km) {
        return MainActivity.MilesModeMain ? km / KangooValues.KM_PER_MILE : km;
    }

    //blue if it is the available energy
    private void showRange(KangooValues car, boolean energy) {
        setText(R.id.range_2, energy ? KangooValues.text(car.availableEnergy(), 0, "kWh")
                : KangooValues.distanceText(car.range(), 0, MainActivity.MilesModeMain));
        TextView range = view(R.id.range_2);
        range.setTextColor(energy ? (MainActivity.noite ? Color.CYAN : Color.BLUE) : textColor());
    }

    //the high voltage battery and the 12 V network, which the DC/DC converter supplies
    private void showCurrents(KangooValues car) {
        boolean active = car.isActive();
        showCurrent(active, Math.abs(car.batteryCurrent()), Math.abs(car.batteryPower()), 1, 5.0, 10.0,
                car.batteryPower() < 0.0, R.id.batcurrent_2, R.id.batpower_2, R.id.batarrow_2, R.id.batdot_2, R.id.baticon_2);
        showCurrent(active, car.dcdcCurrent(), car.dcdcOutputPower() / 1000.0, 3, 0.2, 0.5,
                true, R.id.dccurrent_2, R.id.dcpower_2, R.id.dcarrow_2, R.id.dcdot_2, R.id.dcicon_2);
    }

    //The arrow points to the battery while it is charged. It is longer above the two limits in kW. Without a
    //current there is a dot instead.
    private void showCurrent(boolean active, double current, double kilowatts, int decimals, double medium, double high,
                             boolean charged, int currentId, int powerId, int arrowId, int dotId, int batteryId) {
        boolean flowing = active && kilowatts > 0.0;
        setText(currentId, KangooValues.text(current, 2, "A"));
        setText(powerId, KangooValues.text(kilowatts, decimals, "kW"));
        setVisible(currentId, flowing);
        setVisible(powerId, flowing);
        setVisible(arrowId, flowing);
        setVisible(batteryId, flowing);
        setVisible(dotId, !flowing);
        float length = kilowatts >= high ? 0.9f : kilowatts >= medium ? 0.7f : 0.5f;
        View arrow = view(arrowId);
        //so that the right end stays at the battery, also when it is mirrored
        arrow.setPivotX(charged ? arrow.getWidth() : arrow.getWidth() / (1f + length));
        arrow.setScaleX(charged ? length : -length);
    }

    private void showTrip(KangooValues car) {
        String distanceUnit = MainActivity.MilesModeMain ? "mi" : "km";

        double average = car.averageSpeed();
        setText(R.id.avgspeed_2, average > 0.0
                ? "\u2248" + KangooValues.text(inUnit(average), 1, " " + distanceUnit + "/h") : "- - -");

        setText(R.id.trip_2, KangooValues.text(car.tripEnergy(), 2, " kWh") + "  /  "
                + KangooValues.text(inUnit(car.tripDistance()), 3, " " + distanceUnit));
        String date = "??/??/????";
        if (car.tripStart() > 0L) {
            date = new SimpleDateFormat("dd/MM/yyyy", Locale.US).format(new Date(car.tripStart()));
        }
        setText(R.id.tripstart_2, "(" + date + ")");
    }

    //yellow if only the key is on, green if the car is ready to drive
    private void showState(KangooValues car) {
        String state = "";
        if (car.isKeyOn()) state = "Key on";
        if (car.isInverterOn()) state = "Ready to drive";
        if (car.isCharging()) state = "Charging";
        String refusal = car.startRefusal();
        if (!refusal.isEmpty()) state += " - start refused: " + refusal;
        setText(R.id.state_2, state);
        setVisible(R.id.keyon_2, car.isKeyOn() && !car.isInverterOn());
        setVisible(R.id.ready_2, car.isInverterOn());
        setVisible(R.id.eco_2, car.isEcoMode());
        setVisible(R.id.kickdown_2, car.isKickDown());
        showCruise(car);
        PedalBar pedals = view(R.id.pedals_2);
        pedals.setPedals(car.brake(), car.isCoasting(), car.accelerator());
    }

    //green while it is active, grey while it waits, red after a failure
    private void showCruise(KangooValues car) {
        setText(R.id.cruise_2, car.cruiseText(MainActivity.MilesModeMain));
        TextView cruise = view(R.id.cruise_2);
        switch (car.cruiseState()) {
            case ACTIVE:
                cruise.setTextColor(MainActivity.noite ? 0xFF66BB6A : 0xFF2E7D32);
                break;
            case FAILURE:
                cruise.setTextColor(Color.RED);
                break;
            default:
                cruise.setTextColor(Color.GRAY);
        }
    }


    //****************************************************************************************
    // Dashboard
    //****************************************************************************************

    //The needle for a power in kW, between -250 (-40 kW) and 250 (60 kW). It is linear for driving. For
    //regeneration it is linear up to 5 kW and logarithmic above.
    private static int gaugePosition(double kilowatts) {
        if (kilowatts >= 0.0) return (int) (Math.min(60.0, kilowatts) / 60.0 * 250.0);
        double value = Math.min(40.0, -kilowatts);
        double units = value <= 5.0 ? value / 5.0 : Math.log(value / 5.0) / Math.log(2.0) + 1.0;
        return (int) (units * -62.5);
    }

    private void rotate(int id, int position) {
        View pointer = view(id);
        pointer.setPivotX(pointer.getWidth() / 2f);
        pointer.setPivotY(pointer.getHeight());
        pointer.setRotation(position / 250f * 89.5f);
    }

    private void place(int id, float scale, float x, float y) {
        View part = view(id);
        part.setScaleX(scale);
        part.setScaleY(scale);
        part.setTranslationX(x);
        part.setTranslationY(y);
    }

    //Large fonts can need more height than the consumption, the power and the speed of the motor have
    private void limitConsumption() {
        ViewGroup column = (ViewGroup) view(R.id.avg_2).getParent();
        int height = 0;
        for (int i = 0; i < column.getChildCount(); i++) {
            TextView line = (TextView) column.getChildAt(i);
            Paint.FontMetricsInt font = line.getPaint().getFontMetricsInt();
            height += font.bottom - font.top + ((ViewGroup.MarginLayoutParams) line.getLayoutParams()).topMargin;
        }
        if (consumptionLimited || height <= column.getHeight()) return;
        consumptionLimited = true;
        for (int i = 0; i < column.getChildCount(); i++) limitTextSize((TextView) column.getChildAt(i));
    }

    private void measureDashboard() {
        View dashboard = view(R.id.contemprog2);
        measuredWidth = dashboard.getWidth();
        measuredHeight = dashboard.getHeight();
        size = Math.min(measuredWidth, measuredHeight);
        //in portrait the symbol of the high voltage battery and the consumption are below the cruise control
        boolean above = measuredWidth == getView().getWidth();
        if (above) size = Math.min(size, (int) (batterySymbolTop() / CRUISE_END * DASHBOARD_SIZE));
    }

    //the views have a fixed size in px at the top centre
    private void scaleDashboard() {
        float scale = size / DASHBOARD_SIZE;
        float growth = size - DASHBOARD_SIZE;

        int[] dials = {R.id.semicirculo_2, R.id.dash_2, R.id.anel_power, R.id.anel_regen,
                R.id.peak_power_2, R.id.peak_regen_2, R.id.ponteiro_2};
        for (int id : dials) place(id, scale, 0f, growth / 2f);
        view(R.id.semicirculo_2).getBackground().setLevel(5000);
        setVisible(R.id.anel_power, !MainActivity.SimplePointerModeMain);
        setVisible(R.id.anel_regen, !MainActivity.SimplePointerModeMain);

        //the pictures are twice as large in the layout
        float pictures = (size - 2f * DASHBOARD_SIZE) / 11.25f;
        place(R.id.imgbatt_2, scale / 2f, scale * 80f, pictures);
        place(R.id.imgout_2, scale / 2f, scale * -79f, pictures);
        place(R.id.tempbat_2, scale, scale * 78f, scale * 5f + growth / 20f);
        place(R.id.tempext_2, scale, scale * -78f, scale * 5f + growth / 20f);
        place(R.id.vel_2, scale, 0f, scale * 45f + growth / 10f);

        //12 px high, to the left and the right of the unit of the speed
        place(R.id.eco_2, scale, scale * -34f, scale * 92f - 6f);
        place(R.id.kickdown_2, scale, scale * 36f, scale * 92f - 6f);

        //the bar takes the left part, the range the right one
        float barY = scale * 106f + growth / 20f;
        place(R.id.yourId3, scale, scale * -34f, barY);
        view(R.id.yourId3).setScaleX(scale * 0.63f);
        place(R.id.botao_range_2, scale, 0f, barY);
        float textY = scale * 103f + growth / 18.2f;
        place(R.id.soc_2, scale, scale * -50f, textY);
        place(R.id.range_2, scale, scale * 56f, textY);
        //9 px high
        place(R.id.pedals_2, scale, 0f, scale * 138.5f - 4.5f);
        //12 px high
        place(R.id.cruise_2, scale, 0f, cruiseCentre(scale) - 6f);

        actpag2(MainActivity.valoresmemorizados);
        view(R.id.contemprog2).setVisibility(View.VISIBLE);
        scaled = true;
    }

    //y in the dashboard: halfway between the state of charge and the symbol of the high voltage battery, but below
    //the pedals. In landscape the symbol is not below them, there it is the small space above the average speed.
    private float cruiseCentre(float scale) {
        float barEnd = scale * 125f;
        return Math.max(scale * 149.5f, (barEnd + batterySymbolTop()) / 2f);
    }

    //y in the dashboard
    private float batterySymbolTop() {
        int[] dashboard = new int[2];
        int[] battery = new int[2];
        view(R.id.contemprog2).getLocationInWindow(dashboard);
        view(R.id.baticon_2).getLocationInWindow(battery);
        //the picture does not fill the height of its view
        return battery[1] - dashboard[1] + 0.15f * view(R.id.baticon_2).getHeight();
    }

    private void moveNeedle() {
        if (MainActivity.debugModeMain) {
            //test: over the whole scale and back
            needle += testStep;
            if (needle >= 250) testStep = -1;
            if (needle <= -250) testStep = 1;
            return;
        }
        int target = gaugePosition(power);
        int difference = Math.abs(target - needle);
        int step = difference > 150 ? 15 : difference > 50 ? 5 : 1;
        if (target > needle) needle += step;
        if (target < needle) needle -= step;
    }

    private void drawNeedle() {
        ProgressBar powerRing = view(R.id.anel_power);
        powerRing.setProgress(Math.max(0, needle));
        ProgressBar regenerationRing = view(R.id.anel_regen);
        regenerationRing.setRotation(Math.min(0, needle) * 0.36f);
        regenerationRing.setProgress(Math.max(0, -needle));

        rotate(R.id.ponteiro_2, needle);
        GradientDrawable pointer = (GradientDrawable) view(R.id.ponteiro_2).getBackground();
        pointer.setColor(getResources().getColor(needle < 0 ? R.color.verdep : R.color.laranjap));
        if (MainActivity.SimplePointerModeMain) view(R.id.ponteiro_2).setScaleX(size / 150f);
    }

    private void drawSpeed() {
        //in steps of 0.5, larger ones if it is far away
        int step = Math.max(5, Math.abs(speed - shownSpeed) / 8);
        if (speed >= shownSpeed + 5) shownSpeed += step;
        else if (speed <= shownSpeed - 5) shownSpeed -= step;
        String text = speedKnown ? "" + shownSpeed / 10 : KangooValues.NO_VALUE;
        TextView speedView = view(R.id.vel_2);
        if (!text.contentEquals(speedView.getText())) speedView.setText(text);
    }

    private final Runnable timedTask = new Runnable() {
        @Override
        public void run() {
            drawSpeed();
            moveNeedle();
            if (!scaled) {
                measureDashboard();
                if (size > 0) {
                    limitConsumption();
                    scaleDashboard();
                }
            }
            if (pageVisible && scaled) drawNeedle();
            handler.postDelayed(timedTask, FRAME_TIME);
        }
    };
}
