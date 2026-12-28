package pt.alexmol.fluencezespy;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.WindowManager;

import androidx.appcompat.app.AppCompatActivity;

/**
 * The journal in the tablet view, where the three other pages fill the screen. In the phone view it is a page
 * of MainActivity.
 */
public class JournalActivity extends AppCompatActivity implements MyBus.Listener {

    private static final String EXTRA_REFUSALS = "refusals";

    private boolean registered = false;
    private CellWarningBar cellWarningBar;
    //null if this version does not have it
    private final SignalOriginTip originTip = SignalOriginTip.create(this);

    //starts with the refused starts if they are not visible anyway
    static Intent intent(Context context, boolean refusals) {
        return new Intent(context, JournalActivity.class).putExtra(EXTRA_REFUSALS, refusals);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        //the system has restarted the app with this screen, but the values are loaded by MainActivity
        if (MainActivity.journal == null) {
            finish();
            return;
        }

        MainActivity.applyAutomaticNightMode(this);
        setContentView(R.layout.activity_journal);
        EdgeToEdgeHelper.apply(this);
        cellWarningBar = new CellWarningBar(this);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        if (savedInstanceState == null && getIntent().getBooleanExtra(EXTRA_REFUSALS, false)) page().scrollToRefusals();

        MyBus.getInstance().register(this);
        registered = true;
    }

    private Page3 page() {
        return (Page3) getSupportFragmentManager().findFragmentById(R.id.journal_page);
    }

    @Override
    protected void onResume() {
        super.onResume();
        //the connection stays
        BTELMAsyncTask.setPausaMain(false);
        ElmSimulation.showLabel(this);
        if (cellWarningBar != null) cellWarningBar.onResume();
        if (MainActivity.keepscreenMain) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (cellWarningBar != null) cellWarningBar.onPause();
        if (originTip != null) originTip.hide();
        BTELMAsyncTask.setPausaMain(true);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (registered) MyBus.getInstance().unregister(this);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (originTip != null) originTip.onTouch(event);
        return super.dispatchTouchEvent(event);
    }

    @Override
    public void onBusEvent(Object event) {
        if (!(event instanceof BTELMTaskResultEvent)) return;
        MainActivity.storeValue((BTELMTaskResultEvent) event);
        int[] result = ((BTELMTaskResultEvent) event).getResult();
        //update of the pages
        if (result[0] == 3 && result[1] == 0) page().actpag3(MainActivity.journal);
    }
}
