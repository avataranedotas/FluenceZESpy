package pt.alexmol.fluencezespy;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Arrays;
import java.util.List;

/**
 * The page "Journal": the last charges, the consumption between them and the refused starts. In the tablet
 * view JournalActivity shows it.
 *
 * The tables have no layout files, as all of their rows are the same.
 */
public class Page3 extends PageFragment {

    //dp, with this width the three tables are next to each other
    private static final int WIDE = 900;
    private static final float[] TABLE_WIDTHS = {1.12f, 1.1f, 0.62f};
    //a table has space for this many times the text size
    private static final float TEXT_SIZES = 27f;
    //dp
    private static final float MAX_TEXT_SIZE = 19f;

    private static final float[] CHARGE_COLUMNS = {1.25f, 1f, 0.9f, 0.9f, 0.95f, 1.6f};
    private static final float[] DRIVE_COLUMNS = {1.4f, 0.8f, 1.15f, 1.1f, 0.9f, 0.9f, 1.35f};

    private int[] shown;
    private int shownOffset;
    private LinearLayout charges;
    private LinearLayout drives;
    private LinearLayout refusals;
    //null if the tables are next to each other
    private ScrollView scroll;
    private float textSize;
    private boolean scrollToRefusals = false;

    public Page3() {
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        Context context = inflater.getContext();
        int width = getResources().getConfiguration().screenWidthDp;
        boolean wide = width >= WIDE && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        float tableWidth = wide ? width * TABLE_WIDTHS[1] / (TABLE_WIDTHS[0] + TABLE_WIDTHS[1] + TABLE_WIDTHS[2]) : width;
        textSize = Math.min(MAX_TEXT_SIZE, tableWidth / TEXT_SIZES);

        charges = column(context);
        drives = column(context);
        refusals = column(context);
        shown = null;
        scroll = null;

        //The fragment gives its id to this view. It must be of the same class in both orientations, as the
        //state of the view is restored after a rotation.
        FrameLayout root = new FrameLayout(context);

        if (wide) {
            LinearLayout page = new LinearLayout(context);
            page.setBackgroundColor(backgroundColor());
            LinearLayout[] tables = {charges, drives, refusals};
            for (int i = 0; i < tables.length; i++) {
                if (i > 0) page.addView(line(context), new LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT));
                page.addView(scrolling(context, tables[i]),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, TABLE_WIDTHS[i]));
            }
            root.addView(page);
            return root;
        }

        LinearLayout page = column(context);
        page.addView(charges);
        page.addView(drives);
        page.addView(refusals);
        scroll = scrolling(context, page);
        root.addView(scroll);
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        actpag3(MainActivity.journal);
    }

    //the values of the Journal
    public void actpag3(int[] values) {
        if (getView() == null) return;
        //the page is updated every second, but the journal hardly ever changes
        int offset = new KangooValues(MainActivity.valoresmemorizados).odometerOffset();
        if (!Arrays.equals(shown, values) || offset != shownOffset) {
            shown = values.clone();
            shownOffset = offset;
            Journal journal = new Journal(values, offset);
            showCharges(journal);
            showDrives(journal);
            showRefusals(journal);
        }
        if (scrollToRefusals) {
            scrollToRefusals = false;
            showRefusalsAtTop();
        }
    }

    //after a tap on the state of the car. The page may not exist yet.
    void scrollToRefusals() {
        scrollToRefusals = true;
        if (getView() != null && isResumed()) actpag3(MainActivity.journal);
    }

    private void showRefusalsAtTop() {
        final ScrollView page = scroll;
        if (page == null) return;
        page.post(new Runnable() {
            @Override
            public void run() {
                page.smoothScrollTo(0, refusals.getTop());
            }
        });
    }


    //****************************************************************************************
    // Tables
    //****************************************************************************************

    private void showCharges(Journal journal) {
        charges.removeAllViews();
        title(charges, R.string.journal_charges);
        String distanceUnit = MainActivity.MilesModeMain ? "mi" : "km";
        header(charges, CHARGE_COLUMNS, distanceUnit, "Type", "h:min", "SoC", "Bat.", "End");

        int count = 0;
        for (int row = 0; row < Journal.CHARGES; row++) {
            if (!journal.hasCharge(row)) continue;
            LinearLayout line = row(charges, count++);
            cell(line, CHARGE_COLUMNS, R.id.journal_odometer, distance(journal.dashboardOdometer(row)));
            cell(line, CHARGE_COLUMNS, R.id.journal_type, journal.type(row));
            cell(line, CHARGE_COLUMNS, R.id.journal_duration, journal.duration(row));
            cell(line, CHARGE_COLUMNS, R.id.journal_soc, KangooValues.text(journal.soc(row), 0, "%"));
            cell(line, CHARGE_COLUMNS, R.id.journal_temperature, KangooValues.text(journal.temperature(row), 0, "\u00b0C"));
            TextView end = cell(line, CHARGE_COLUMNS, R.id.journal_end, journal.end(row));
            if (journal.isInterrupted(row)) end.setTextColor(MainActivity.noite ? 0xFFFF8A80 : 0xFFB3261E);
        }
        if (count == 0) note(charges, R.string.journal_empty);
    }

    private void showDrives(Journal journal) {
        drives.removeAllViews();
        title(drives, R.string.journal_drives);
        String distanceUnit = MainActivity.MilesModeMain ? "mi" : "km";
        String unit = getResources().getStringArray(R.array.units_array)[MainActivity.tipounidades];
        //the title has the kWh
        if (unit.startsWith("kWh/")) unit = unit.substring("kWh".length());
        header(drives, DRIVE_COLUMNS, "up to " + distanceUnit, distanceUnit, "Battery", "Motor", "Heat", "12 V", unit);

        int count = 0;
        for (int row = 0; row < Journal.CHARGES; row++) {
            if (!journal.hasDrive(row)) continue;
            LinearLayout line = row(drives, count++);
            cell(line, DRIVE_COLUMNS, R.id.journal_odometer, distance(journal.dashboardOdometer(row)));
            cell(line, DRIVE_COLUMNS, R.id.journal_distance, distance(journal.distance(row)));
            cell(line, DRIVE_COLUMNS, R.id.journal_battery, energy(journal, Journal.BATTERY_ENERGY, row));
            cell(line, DRIVE_COLUMNS, R.id.journal_motor, energy(journal, Journal.MOTOR_ENERGY, row));
            cell(line, DRIVE_COLUMNS, R.id.journal_heating, energy(journal, Journal.HEATING_ENERGY, row));
            cell(line, DRIVE_COLUMNS, R.id.journal_dcdc, energy(journal, Journal.DCDC_ENERGY, row));
            cell(line, DRIVE_COLUMNS, R.id.journal_consumption,
                    KangooValues.consumptionText(journal.consumption(row), MainActivity.tipounidades, 1));
        }
        if (count == 0) note(drives, R.string.journal_empty);
    }

    private void showRefusals(Journal journal) {
        refusals.removeAllViews();
        title(refusals, R.string.journal_refusals);
        note(refusals, R.string.journal_refusals_note);
        List<String> reasons = journal.refusals();
        for (int i = 0; i < reasons.size(); i++) {
            TextView reason = text(row(refusals, i), reasons.get(i), textSize, textColor());
            reason.setId(R.id.journal_refusal);
            reason.setPadding(dp(12), dp(3), dp(12), dp(3));
        }
        if (reasons.isEmpty()) note(refusals, R.string.journal_empty);
    }

    //without the unit, which is in the header
    private static String distance(double km) {
        return KangooValues.text(MainActivity.MilesModeMain ? km / KangooValues.KM_PER_MILE : km, 0, "");
    }

    private static String energy(Journal journal, int list, int row) {
        return KangooValues.text(journal.energy(list, row), 1, "");
    }


    //****************************************************************************************
    // Views
    //****************************************************************************************

    private static int backgroundColor() {
        return MainActivity.noite ? 0xFF000000 : 0xFFFAFAFA;
    }

    private static int dimColor() {
        return MainActivity.noite ? 0xFFAAB3B7 : 0xFF5B6468;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static LinearLayout column(Context context) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private static View line(Context context) {
        View line = new View(context);
        line.setBackgroundColor(MainActivity.noite ? 0xFF5D6468 : 0xFF8A9093);
        return line;
    }

    private ScrollView scrolling(Context context, View content) {
        ScrollView view = new ScrollView(context);
        view.setBackgroundColor(backgroundColor());
        view.setPadding(0, 0, 0, dp(12));
        view.setClipToPadding(false);
        view.addView(content);
        return view;
    }

    private void title(LinearLayout table, int text) {
        TextView title = text(table, getString(text), textSize * 1.1f, MainActivity.noite ? 0xFF6CC4B0 : 0xFF2C7565);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(12), dp(12), dp(12), dp(4));
    }

    private void note(LinearLayout table, int text) {
        text(table, getString(text), textSize * 0.92f, dimColor()).setPadding(dp(12), 0, dp(12), dp(6));
    }

    private void header(LinearLayout table, float[] columns, String... names) {
        LinearLayout row = new LinearLayout(table.getContext());
        for (String name : names) {
            TextView cell = cell(row, columns, View.NO_ID, name);
            cell.setTextColor(dimColor());
            cell.setTextSize(TypedValue.COMPLEX_UNIT_DIP, textSize * 0.88f);
        }
        table.addView(row);
        table.addView(line(table.getContext()), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
    }

    private static LinearLayout row(LinearLayout table, int number) {
        LinearLayout row = new LinearLayout(table.getContext());
        if (number % 2 == 1) row.setBackgroundColor(MainActivity.noite ? 0xFF15191B : 0xFFEEF1F2);
        table.addView(row);
        return row;
    }

    //the next cell of the row. Texts are on the left, numbers on the right.
    private TextView cell(LinearLayout row, float[] columns, int id, String text) {
        int column = row.getChildCount();
        boolean left = column == 0 || columns == CHARGE_COLUMNS && (column == 1 || column == 5);
        TextView cell = text(row, text, textSize, textColor());
        cell.setId(id);
        cell.setSingleLine();
        cell.setGravity(left ? Gravity.START : Gravity.END);
        cell.setPadding(dp(column == 0 ? 12 : 4), dp(3), dp(column == columns.length - 1 ? 12 : 4), dp(3));
        cell.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, columns[column]));
        return cell;
    }

    private static TextView text(LinearLayout parent, String text, float size, int color) {
        TextView view = new TextView(parent.getContext());
        view.setText(text);
        //dp, as the columns do not grow with the font size of the system
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTextColor(color);
        parent.addView(view);
        return view;
    }
}
