package pt.alexmol.fluencezespy;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import androidx.appcompat.app.AppCompatActivity;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.WindowManager;
import android.widget.TextView;

import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.components.AxisBase;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.github.mikephil.charting.interfaces.datasets.IBarDataSet;
import com.github.mikephil.charting.renderer.XAxisRenderer;
import com.github.mikephil.charting.utils.MPPointF;
import com.github.mikephil.charting.utils.Transformer;
import com.github.mikephil.charting.utils.Utils;
import com.github.mikephil.charting.utils.ViewPortHandler;

import java.text.DecimalFormat;
import java.util.ArrayList;

import pt.alexmol.fluencezespy.KangooSignals.Index;

/**
 * The voltages of the 96 cells as a bar chart
 */
public class BatteryVoltages extends AppCompatActivity implements MyBus.Listener {

    //V, the scale of the chart depends on the highest and the lowest cell
    private float maisalta;
    private float maisbaixa;
    private float inicio;
    private float fim;
    private int intervalo;

    private BarChart mBarChart;

    private static final int CELL_COUNT = KangooSignals.CELLS;

    // 25% of the space reserved for each cell is left empty
    private static final float BAR_WIDTH = 0.75f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        //the system has restarted the app with this screen, but the values are loaded by MainActivity
        if (MainActivity.valoresmemorizados == null) {
            finish();
            return;
        }

        MainActivity.applyAutomaticNightMode(this);
        if (MainActivity.noite) setContentView(R.layout.activity_battery_voltages_noite);
        else setContentView(R.layout.activity_battery_voltages);
        EdgeToEdgeHelper.apply(this);

        cellWarningBar = new CellWarningBar(this);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        mBarChart = (BarChart) findViewById(R.id.chart);
        setUpChart();

        MyBus.getInstance().register(this);
        registered = true;
    }

    private boolean registered = false;
    private CellWarningBar cellWarningBar;


    @Override
    protected void onResume() {
        super.onResume();


        //indica à task que não está em pausa
        BTELMAsyncTask.setPausaMain(false);

        ElmSimulation.showLabel(this);
        if (cellWarningBar != null) cellWarningBar.onResume();



        if (MainActivity.keepscreenMain) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }

        updateChart();
        updateValues();
    }


    //null if this version does not have it
    private final SignalOriginTip originTip = SignalOriginTip.create(this);

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (originTip != null) originTip.onTouch(event);
        return super.dispatchTouchEvent(event);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (cellWarningBar != null) cellWarningBar.onPause();
        if (originTip != null) originTip.hide();

        //indica à asynctask que vai entrar em pausa
        BTELMAsyncTask.setPausaMain(true);

    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (registered) MyBus.getInstance().unregister(this);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.menu_battery_voltages, menu);



        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        int id = item.getItemId();

        //noinspection SimplifiableIfStatement
        if (id == R.id.action_settings) {
            return true;
        }

        return super.onOptionsItemSelected(item);
    }


    @Override
    public void onBusEvent(Object event) {
        if (!(event instanceof BTELMTaskResultEvent)) return;
        MainActivity.storeValue((BTELMTaskResultEvent) event);
        int[] result = ((BTELMTaskResultEvent) event).getResult();

        //the last voltage and the last shunt
        if (result[0] == KangooSignals.EVENT_CELL_VOLTAGE + CELL_COUNT - 1
                || result[0] == KangooSignals.EVENT_CELL_SHUNT + CELL_COUNT - 1) updateChart();

        //update of the pages
        if (result[0] == 3 && result[1] == 0) updateValues();
    }


    //everything that does not depend on the values
    private void setUpChart() {

        XAxis xAxis = mBarChart.getXAxis();
        xAxis.setAxisLineWidth(3.0f);
        xAxis.setAxisLineColor(Color.BLACK);
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setGridColor(Color.GRAY);
        xAxis.setDrawGridLines(false);
        xAxis.setValueFormatter(new CellNumberFormatter());
        mBarChart.setXAxisRenderer(new CellAxisRenderer(mBarChart.getViewPortHandler(), xAxis,
                mBarChart.getTransformer(YAxis.AxisDependency.LEFT)));

        mBarChart.getAxisLeft().setValueFormatter(new MyYAxisValueFormatter());
        mBarChart.getAxisRight().setEnabled(false);
        mBarChart.getLegend().setEnabled(false);
        mBarChart.getDescription().setEnabled(false);

        // MPAndroidChart 3.x changed these defaults, keep the 2.x look
        mBarChart.setMinOffset(10f);
        mBarChart.setDrawGridBackground(true);

        if (MainActivity.noite) {
            mBarChart.setBackgroundColor(Color.BLACK);
            mBarChart.setDrawGridBackground(false);
            mBarChart.getAxisLeft().setTextColor(Color.WHITE);
            xAxis.setTextColor(Color.WHITE);
        }
    }

    //blue: normal, green: shunt active, red: low, see KangooValues.isLowCell()
    private void updateChart() {

        short[] cells = MainActivity.tensoesdascelulas;
        double mean = KangooValues.meanOfCells(cells);

        ArrayList<BarEntry> entries = new ArrayList<BarEntry>();
        int[] colors = new int[CELL_COUNT];
        StringBuilder low = new StringBuilder();

        for (int i = 0; i < CELL_COUNT; i++) {
            entries.add(new BarEntry(i, KangooValues.isCellVoltage(cells[i]) ? cells[i] / 1000.0f : 0.0f));

            colors[i] = getResources().getColor(R.color.azul);
            if (MainActivity.shuntscelulas[i]) colors[i] = getResources().getColor(R.color.verde);
            if (KangooValues.isLowCell(cells[i], mean)) {
                colors[i] = getResources().getColor(R.color.vermelho);
                low.append(low.length() == 0 ? "" : ", ").append(i + 1);
            }
        }

        BarDataSet dataSet = new BarDataSet(entries, "Volts");
        dataSet.setAxisDependency(YAxis.AxisDependency.LEFT);
        dataSet.setDrawValues(false);
        dataSet.setColors(colors);

        ArrayList<IBarDataSet> dataSets = new ArrayList<IBarDataSet>();
        dataSets.add(dataSet);
        BarData data = new BarData(dataSets);
        data.setBarWidth(BAR_WIDTH);

        obtemintervalo();
        mBarChart.getAxisLeft().setAxisMaximum(fim);
        mBarChart.getAxisLeft().setAxisMinimum(inicio);
        mBarChart.getAxisLeft().setLabelCount(intervalo, true);

        mBarChart.setData(data);
        mBarChart.invalidate(); // refresh

        String report = "";
        if (KangooValues.isKnown(mean)) {
            report = "Low cells (" + KangooValues.LOW_CELL_BELOW_MEAN + "mV below mean): "
                    + (low.length() == 0 ? "none" : low);
        }
        ((TextView) findViewById(R.id.cell_report)).setText(report);
    }

    private void updateValues() {

        KangooValues car = new KangooValues(MainActivity.valoresmemorizados);
        boolean miles = MainActivity.MilesModeMain;

        ((TextView) findViewById(R.id.battery_information)).setText(
                "SoC:" + KangooValues.text(car.soc(), 2, "%") + "    "
                + "Dash SoC:" + KangooValues.text(car.dashboardSoc(), 0, "%") + "    "
                + "SoH:" + KangooValues.text(car.stateOfHealth(), 1, "%") + "    "
                + KangooValues.text(car.capacity(), 3, "Ah") + "    "
                + "OdoBat:" + KangooValues.distanceText(car.batteryMileage(), 0, miles) + " / "
                + car.count(Index.LIFETIME_ENERGY, "kWh") + "    "
                + "OdoCar:" + KangooValues.distanceText(car.odometer(), 0, miles));

        ((TextView) findViewById(R.id.cell_information)).setText(
                KangooValues.text(car.lowestCell(), 3, "V") + "      "
                + KangooValues.text(car.meanCell(), 3, "V") + "      "
                + KangooValues.text(car.highestCell(), 3, "V") + "      "
                + KangooValues.text(car.cellDifference(), 0, "mV"));
    }


    private void obtemintervalo() {

        KangooValues car = new KangooValues(MainActivity.valoresmemorizados);
        maisalta = KangooValues.isKnown(car.highestCell()) ? (float) car.highestCell() : 4.0f;
        maisbaixa = KangooValues.isKnown(car.lowestCell()) ? (float) car.lowestCell() : 3.9f;

        //calculo do inicio e fim de escala para dar 500mV de gama excepto em casos expeciais

        intervalo = 11;
        //se diferença superior a 300mV

        if ((maisalta-maisbaixa)>=0.3) {


            //gama normal 3,1 a 4,1
            inicio = 3.1f;
            fim = 4.10001f;
            //intervalo = 11;

            //gama alta 3,2 a 4,2
            if (maisalta > 4.1f) {
                inicio = 3.2f;
                fim = 4.20001f;
            }

            //gama baixa 2,5 a 3,5
            if (maisbaixa <= 3.1f) {
                inicio = 2.5f;
                fim = 3.50001f;
            }
        }
        //se diferença inferior a 300mV
        else {
            //gama normal 3,6 a 4,1
            inicio = 3.6f;
            fim = 4.10001f;
            //intervalo = 6;

            //gama alta 3,7 a 4,2 - pior caso 3,801 a 4,101
            if (maisalta > 4.1f) {
                inicio = 3.7f;
                fim = 4.20001f;
            }

            //gama 3.4 a 3.9
            if (maisbaixa < 3.6f) {
                inicio = 3.4f;
                fim = 3.90001f;
            }

            //gama 3.2 a 3.7
            if (maisbaixa < 3.4f) {
                inicio = 3.2f;
                fim = 3.70001f;
            }

            //gama 3.0 a 3.5
            if (maisbaixa < 3.2f) {
                inicio = 3.0f;
                fim = 3.50001f;
            }

            //gama 2.8 a 3.3
            if (maisbaixa < 3.0f) {
                inicio = 2.8f;
                fim = 3.30001f;
            }

            //gama 2.6 a 3.1
            if (maisbaixa < 2.8f) {
                inicio = 2.6f;
                fim = 3.10001f;
            }

            //gama 2.4 a 2.9
            if (maisbaixa < 2.6f) {
                inicio = 2.4f;
                fim = 2.90001f;
            }


        }


    }


    public class MyYAxisValueFormatter extends ValueFormatter {

        private DecimalFormat mFormat;

        public MyYAxisValueFormatter () {
            mFormat = new DecimalFormat("0.000"); // use 3 decimals
        }

        @Override
        public String getAxisLabel(float value, AxisBase axis) {
            // write your logic here
            // access the YAxis object to get more information
            return mFormat.format(value) + "V"; // e.g. append a dollar-sign
        }
    }


    // x values are the zero based cell indexes, the labels show the cell numbers 1 to 96
    private static class CellNumberFormatter extends ValueFormatter {

        @Override
        public String getAxisLabel(float value, AxisBase axis) {
            return Integer.toString(Math.round(value) + 1);
        }
    }


    /**
     * Reproduces the x axis labels of MPAndroidChart 2.x: every n-th cell is labelled, starting
     * with the first one, where n is the smallest step that leaves enough room for the labels at
     * the current zoom level. The 3.x default only uses about 6 "round" values.
     */
    private static class CellAxisRenderer extends XAxisRenderer {

        // 2.x reserved the average label length plus 4 characters for each label
        private static final String LABEL_SPACE = "hhhhhh";

        private final Rect textBounds = new Rect();

        CellAxisRenderer(ViewPortHandler viewPortHandler, XAxis xAxis, Transformer trans) {
            super(viewPortHandler, xAxis, trans);
        }

        @Override
        protected void computeAxisValues(float min, float max) {
            mAxisLabelPaint.setTypeface(mXAxis.getTypeface());
            mAxisLabelPaint.setTextSize(mXAxis.getTextSize());

            // the content width is not known before the first layout
            int step = CELL_COUNT;
            float width = mViewPortHandler.contentWidth() * mViewPortHandler.getScaleX();
            if (width > 0) {
                int labelWidth = Math.round(Utils.calcTextSize(mAxisLabelPaint, LABEL_SPACE).width);
                step = (int) Math.ceil(CELL_COUNT * labelWidth / width);
                step = Math.max(1, Math.min(CELL_COUNT, step));
            }

            int first = Math.max(0, (int) Math.ceil(min / step)) * step;
            int last = Math.min(CELL_COUNT - 1, (int) Math.floor(max));
            int count = last < first ? 0 : (last - first) / step + 1;

            mXAxis.mEntries = new float[count];
            mXAxis.mEntryCount = count;
            for (int i = 0; i < count; i++) mXAxis.mEntries[i] = first + i * step;

            computeSize();
        }

        // 3.x places the text lower than 2.x, which would cut it off at the bottom of the chart.
        // Only valid for unrotated labels below the chart.
        @Override
        protected void drawLabel(Canvas c, String formattedLabel, float x, float y, MPPointF anchor, float angleDegrees) {
            mAxisLabelPaint.getTextBounds(formattedLabel, 0, formattedLabel.length(), textBounds);
            Paint.Align align = mAxisLabelPaint.getTextAlign();
            mAxisLabelPaint.setTextAlign(Paint.Align.LEFT);
            c.drawText(formattedLabel, x - textBounds.left - textBounds.width() * 0.5f, y - textBounds.top, mAxisLabelPaint);
            mAxisLabelPaint.setTextAlign(align);
        }
    }

}
