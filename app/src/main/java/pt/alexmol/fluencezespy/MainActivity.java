package pt.alexmol.fluencezespy;

import android.Manifest;
import android.app.Activity;
//import androidx.fragment.app.Fragment;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.*;
import androidx.fragment.app.FragmentTransaction;
import androidx.core.app.ActivityCompat;
import androidx.viewpager.widget.ViewPager;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import android.text.Html;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.WindowManager;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Objects;

import pt.alexmol.fluencezespy.KangooSignals.Index;


public class MainActivity extends AppCompatActivity implements ActionBar.TabListener, MyBus.Listener {

    private static MainActivity instance = null;

    //Whether the layout of this activity has all three pages. The static settings may already be
    //those of the next activity while this one still receives events.
    private boolean allPagesShown;
    private final static int SETTINGS_ACTIVITY = 7;
    private final static int REQUEST_ENABLE_BT = 3;
    private final static int REQUEST_PERMISSIONS = 4;
    //each permission is asked for only once per app start, unless the user asks to connect
    private static boolean bluetoothPermissionAsked = false;
    private static boolean notificationPermissionAsked = false;
    static boolean debugModeMain = false;
    static boolean backgroundMain = false;
    static boolean keepscreenMain= false;
    static boolean reverseModeMain = false;

    //the car on the page "General", the positions in R.array.car_array
    static CarPicture car = new CarPicture();

    static boolean SimplePointerModeMain = false;
    public static int ELMREADY = 0;
    private boolean sair = false;
    public static int[] valoresmemorizados;
    public static short[] tensoesdascelulas;
    public static boolean[] shuntscelulas;
    //see Journal
    static int[] journal;
    //where the values come from, see ElmSimulation.source(). Only those of the car (null) are stored.
    private static String valuesSource;
    private static final int SAVE_INTERVAL = 60000;     //ms
    private static long savedAt = 0;
    private ReplayBar replayBar = null;
    private ReminderBar reminderBar;
    private CellWarningBar cellWarningBar;
    public static int smallestwidthdp;
    public static float densidade;
    public static boolean TABLET = false;
    public static boolean landscape;
    public static boolean MilesModeMain;

    public Intent starterIntent;

    public static boolean noite = false;
    public static boolean autonightmode = false;
    public static boolean redesenhar = false;

    private boolean hsm = false;
    private boolean hsm_anterior = false;



    //position of the page in the phone mode, 0 = left
    public static int ecran;
    //the page stays after a restart by recriar(), otherwise the app starts with the left one
    private static boolean keepPage = false;

    //order in MyPagerAdapter
    static final int PAGE_BATTERY = 0;
    static final int PAGE_GENERAL = 1;
    static final int PAGE_DRIVING = 2;
    static final int PAGE_JOURNAL = 3;

    public static int tipounidades = 0;

    /**
     * The androidx.viewpager.widget.PagerAdapter that will provide fragments for
     * each of the sections. We use a
     * androidx.fragment.app.FragmentPagerAdapter derivative, which will keep
     * every loaded fragment in memory. If this becomes too memory intensive, it
     * may be best to switch to a
     * androidx.fragment.app.FragmentStatePagerAdapter.
     */
    private MyPagerAdapter mSectionsPagerAdapter;

    /**
     * The ViewPager that will host the section contents.
     */
    private ViewPager mViewPager;


    //função para mostrar notificações no ecran
    private static void toast(final String message)
    {
        //as notificações correm numa thread à parte
        instance.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(instance, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    //função para mostrar notificações no ecran
    private static void toastlong(final String message)
    {
        //as notificações correm numa thread à parte
        instance.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(instance, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    //**********************************************************************
    // Events of the poll task: number, value
    //  2, 1 started
    //  2, 2 idling
    //  2, 3 running
    //  2, 4 canceled
    //  2, 5 complete
    //
    //  1, 0 ELM327 red: not connected
    //  1, 1 ELM327 yellow: no car
    //  1, 2 ELM327 green
    //
    //  0, step of the poll task
    //
    //  3, 0 update the pages
    //
    //  4, 0 ask the user to turn on Bluetooth
    //
    //  5, 0 high speed mode off
    //  5, 1 high speed mode on
    //
    //  100 to 299: raw value of the index (event - 100), see KangooSignals.Index
    //  501 to 596: voltage of the cells 1 to 96, mV
    //  601 to 696: shunt of the cells 1 to 96, 1 = active
    //  701 to 815: raw values of the Journal


    @Override
    public void onBusEvent(Object event) {
        if (event instanceof BTELMTaskResultEvent) recebereventos((BTELMTaskResultEvent) event);
        else if (event instanceof Page1TaskResultEvent) recebereventospage1((Page1TaskResultEvent) event);
        else if (event instanceof Page2TaskResultEvent) recebereventospage2((Page2TaskResultEvent) event);
    }

    private void recebereventos (BTELMTaskResultEvent event) {
        //Toast.makeText(this,"Resultado:"+ event.getResult()[0] +"/"+event.getResult()[1], Toast.LENGTH_SHORT).show();

        //evento de actualização de passo
        if (event.getResult()[0]==0 ) {
        actualizapasso(  String.valueOf(event.getResult()[1] ));

        }

        //evento de btelmtask cancelada
        if (event.getResult()[0]==2 && event.getResult()[1]==4 ) {
            if (sair) {
                finish();
                return;
            }
        }

        //evento de btelmtask completa
        if (event.getResult()[0]==2 && event.getResult()[1]==5 ) {
            if (sair) {
                finish();
                return;
            }
        }

        //evento de estado do ELM
        if (event.getResult()[0]==1 && event.getResult()[1]==0 ) {
            vermelho();
        }

        //evento de estado do ELM
        if (event.getResult()[0]==1 && event.getResult()[1] ==1 ) {
            amarelo();
        }

        //evento de estado do ELM
        if (event.getResult()[0]==1 && event.getResult()[1]==2 ) {
            verde();
        }

        //evento actualização de páginas
        if (event.getResult()[0] == 3 && event.getResult()[1]==0 ) {
            actualizarpaginas(valoresmemorizados);
            reminderBar.onNewValues();
        }


        //evento chamar janela de ligar bluetooth
        if (event.getResult()[0]==4 && event.getResult()[1]==0 ) {
            Intent enableBtIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE);
            //BTELMAsyncTask only sends this event with the permission
            //noinspection MissingPermission
            startActivityForResult(enableBtIntent, REQUEST_ENABLE_BT);
        }

        //evento hsm desligado
        if (event.getResult()[0]==5 && event.getResult()[1]==0 ) {
            hsm = false;

            if (hsm_anterior) {
                refresca();
                toast("High Speed Mode Disabled");
                hsm_anterior = false;
            }
        }

        //evento hsm ligado
        if (event.getResult()[0]==5 && event.getResult()[1]==1 ) {
            hsm = true;

            if (!hsm_anterior) {
                refresca();
                toast("High Speed Mode Enabled");
                hsm_anterior = true;
            }
        }


        storeValue(event);
    }


    //also called by BatteryVoltages, as the system may destroy this activity while that one is open
    static void storeValue(BTELMTaskResultEvent event) {

        int number = event.getResult()[0];
        int value = event.getResult()[1];

        if (number >= KangooSignals.EVENT_OFFSET && number < KangooSignals.EVENT_OFFSET + valoresmemorizados.length) {
            valoresmemorizados[number - KangooSignals.EVENT_OFFSET] = value;
            DriveStatistics.update(valoresmemorizados, number - KangooSignals.EVENT_OFFSET,
                    ElmSimulation.timeMillis(instance));
        }

        int cell = number - KangooSignals.EVENT_CELL_VOLTAGE;
        if (cell >= 0 && cell < KangooSignals.CELLS) tensoesdascelulas[cell] = (short) value;

        cell = number - KangooSignals.EVENT_CELL_SHUNT;
        if (cell >= 0 && cell < KangooSignals.CELLS) shuntscelulas[cell] = value == 1;

        int entry = number - KangooSignals.EVENT_JOURNAL;
        if (entry >= 0 && entry < Journal.SIZE) {
            journal[entry] = value;
            //only saved when it is complete
            return;
        }

        //the system may end the app at any time
        if (SystemClock.elapsedRealtime() - savedAt >= SAVE_INTERVAL) saveValues(instance);
    }


    //receber eventos da page2
    private void recebereventospage2 (Page2TaskResultEvent event) {
        //Toast.makeText(this,"Resultado:"+ event.getResult()[0] +"/"+event.getResult()[1], Toast.LENGTH_SHORT).show();

        //the button at the range changes between distance and energy
        if (event.getResult() == 3003) {

            if (valoresmemorizados[Index.RANGE_DISPLAY] == KangooValues.RANGE_AS_ENERGY) {
                valoresmemorizados[Index.RANGE_DISPLAY] = KangooValues.RANGE_AS_DISTANCE;
                toast("Range from the car");
            } else {
                valoresmemorizados[Index.RANGE_DISPLAY] = KangooValues.RANGE_AS_ENERGY;
                toast("Available energy");
            }

            actualizarpaginas(valoresmemorizados);
        }

        //the state of the car leads to the refused starts
        if (event.getResult() == 3004) {
            if (allPagesShown) startActivity(JournalActivity.intent(this, true));
            else {
                Page3 page = (Page3) mSectionsPagerAdapter.getRegisteredFragment(PAGE_JOURNAL);
                mViewPager.setCurrentItem(mSectionsPagerAdapter.positionOf(PAGE_JOURNAL));
                //it may just have been created
                if (page == null) page = (Page3) mSectionsPagerAdapter.getRegisteredFragment(PAGE_JOURNAL);
                if (page != null) page.scrollToRefusals();
            }
        }
    }



    //receber eventos da page1
    private void recebereventospage1 (Page1TaskResultEvent event) {

        //evento mostrar VIN
        if (event.getResult() == 4001) {


            KangooValues car = new KangooValues(valoresmemorizados);
            String vin = KangooValues.NO_VALUE;
            if (valoresmemorizados[Index.VIN_3] != KangooValues.UNKNOWN) {
                vin = car.characters(Index.VIN_3, 1) + car.characters(Index.VIN_4_TO_7, 4)
                        + car.characters(Index.VIN_8_TO_11, 4) + car.characters(Index.VIN_12_TO_15, 4)
                        + car.characters(Index.VIN_16_TO_19, 4);
            }

            AlertDialog.Builder alertDialogBuilder = new AlertDialog.Builder(this);

            // set title
            alertDialogBuilder.setTitle("VIN");

            // set dialog message
            alertDialogBuilder
                    .setMessage(vin)
                    .setCancelable(true);


            // create alert dialog
            AlertDialog alertDialog = alertDialogBuilder.create();

            // show it
            alertDialog.show();



        }

    }



    @Override
    public void onCreate(Bundle savedInstanceState) {

        /*
        if (getIntent().hasExtra("bundle") && savedInstanceState==null){
            savedInstanceState = getIntent().getExtras().getBundle("bundle");
        }
        */
        starterIntent = getIntent();


        super.onCreate(savedInstanceState);

        valoresmemorizados = new int[200];
        tensoesdascelulas = new short[96];
        shuntscelulas = new boolean[96];
        journal = Journal.empty();





        //carrega preferências
        SharedPreferences settings = getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);

        debugModeMain = settings.getBoolean("debugmodeon", false);
        backgroundMain = settings.getBoolean("backgroundmodeon", false);
        keepscreenMain = settings.getBoolean("keepscreenon",false);
        reverseModeMain = settings.getBoolean("reversemodeon", false);
        SimplePointerModeMain = settings.getBoolean("simplepointeron", false);
        MilesModeMain = settings.getBoolean("milesmodeon",false);
        autonightmode = settings.getBoolean("autonightmode", false);
        noite = settings.getBoolean("night", false);
        applyAutomaticNightMode(this);
        tipounidades = settings.getInt("tipounidades",0);
        car = CarPicture.load(settings);


        // Check whether we're recreating a previously destroyed instance
        if (savedInstanceState != null) {
            // Restore value of members from saved state
            valoresmemorizados = savedInstanceState.getIntArray("matriz");
            tensoesdascelulas = savedInstanceState.getShortArray("celulas");
            shuntscelulas = savedInstanceState.getBooleanArray("shunts");
            journal = savedInstanceState.getIntArray("journal");
            //saved by an older version
            if (journal == null) journal = Journal.empty();
            ecran = savedInstanceState.getInt("ecranactual");
            valuesSource = savedInstanceState.getString("source");

        } else {
            if (!keepPage) ecran = 0;
            valuesSource = ElmSimulation.source(this);
            loadValues();
        }
        DriveStatistics.removeOldOdometer(valoresmemorizados);

        keepPage = false;

        //tamanho do ecran utilizável, dimensão mínima em dp
        smallestwidthdp = this.getResources().getConfiguration().smallestScreenWidthDp;

        //DisplayMetrics displayMetrics = this.getResources().getDisplayMetrics();
        Configuration config = this.getResources().getConfiguration();
        //densidade = config.densityDpi;
        //densidade = displayMetrics.densityDpi;

        //densidade = this.getResources().getConfiguration().densityDpi;
        densidade = this.getResources().getDisplayMetrics().densityDpi;




        //landscape = this.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        landscape = this.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;


        // se o swdp for superior a 580 estamos num tablet
        TABLET = smallestwidthdp >= 580;
        //teste
        //TABLET = true;

        instance = this;
        allPagesShown = TABLET ^ reverseModeMain;






        if (!landscape) {
            if (allPagesShown) setContentView(R.layout.main_act_tablet);
            else setContentView(R.layout.main_act);
        }
        else {
            if (allPagesShown) setContentView(R.layout.main_act_tablet_land);
            else setContentView(R.layout.main_act_land);
        }
        EdgeToEdgeHelper.apply(this);
        reminderBar = new ReminderBar(this);
        cellWarningBar = new CellWarningBar(this);
        if (ElmSimulation.AVAILABLE) replayBar = new ReplayBar(this);


        MyBus.getInstance().register(this);




        if (!allPagesShown) {


            // Set up the action bar.
            final ActionBar actionBar = getSupportActionBar();
            actionBar.setNavigationMode(ActionBar.NAVIGATION_MODE_TABS);
            actionBar.setIcon(R.mipmap.ic_launcher);


            //getSupportActionBar().setIcon(R.mipmap.ic_launcher);
            //getSupportActionBar().setDisplayShowTitleEnabled(true);
            //getSupportActionBar().setTitle("xpto");
            //getSupportActionBar().setDisplayHomeAsUpEnabled(false);






            // Create the adapter that will return a fragment for each of the four
            // primary sections
            // of the app.
            mSectionsPagerAdapter = new MyPagerAdapter(this, this,
                    getSupportFragmentManager());

            // Set up the ViewPager with the sections adapter.
            mViewPager = (ViewPager) findViewById(R.id.pager);
            mViewPager.setAdapter(mSectionsPagerAdapter);


            // When swiping between different sections, select the corresponding
            // tab. We can also use ActionBar.Tab#select() to do this if we have
            // a reference to the Tab.
            mViewPager.setOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
                @Override
                public void onPageSelected(int position) {
                    actionBar.setSelectedNavigationItem(position);
                    ecran = position;
                    //toast("Pagina:"+position);
                }
            });

            // For each of the sections in the app, add a tab to the action bar.
            for (int i = 0; i < mSectionsPagerAdapter.getCount(); i++) {
                // Create a tab with text corresponding to the page title defined by
                // the adapter. Also specify this Activity object, which implements
                // the TabListener interface, as the callback (listener) for when
                // this tab is selected.


                actionBar.addTab(
                        actionBar.newTab()
                                .setText(mSectionsPagerAdapter.getPageTitle(i))
                                .setTabListener(this));


            }

            //Escolher por defeito a 2ªpágina (indice 1)
            actionBar.setSelectedNavigationItem(ecran);
        }

    }

    @Override
    public void onResume() {
        super.onResume();

        //toast ("inicio do onresume");



        if (keepscreenMain) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }


        final SharedPreferences settings = getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);

        updateValuesSource();
        if (replayBar != null) replayBar.onResume();
        reminderBar.onResume();
        cellWarningBar.onResume();

        //informa a tarefa que não está em pausa
        BTELMAsyncTask.setPausaMain(false);

        ElmSimulation.showLabel(this);

        //the connection is only started once the disclaimer was accepted
        if(!settings.getBoolean("disclaimer", false)) {

            AlertDialog.Builder alertDialogBuilder = new AlertDialog.Builder(this);

            // set title
            alertDialogBuilder.setTitle("Disclaimer");

            // set dialog message
            alertDialogBuilder
                    .setMessage(Html.fromHtml("<html>" + getString(R.string.app_name) + " (“the software”) is provided as is. <b>Use the software at your own risk.</b> " +
                            "The authors make no warranties as to performance or fitness for a particular purpose, " +
                            "or any other warranties whether expressed or implied. No oral or written communication " +
                            "from or information provided by the authors shall create a warranty. Under no circumstances " +
                            "shall the authors be liable for direct, indirect, special, incidental, or consequential " +
                            "damages resulting from the use, misuse, or inability to use the software, even if the author " +
                            "has been advised of the possibility of such damages. These exclusions and limitations may not " +
                            "apply in all jurisdictions. You may have additional rights and some of these limitations may not " +
                            "apply to you. This software is only intended for scientific usage." +
                            "<br>" +
                            "<br>" +
                            "<b>By using this software you are interfering with your car and doing that with hardware and " +
                            "software beyond your control, created by a loose team of interested amateurs in this field. Any " +
                            "car is a possibly lethal piece of machinery and you might hurt or kill yourself or others using " +
                            "it, or even paying attention to the displays instead of watching the road.</b></html>"))
                    .setCancelable(true)
                    .setPositiveButton("I accept", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface dialog, int id) {
                            // if this button is clicked, close
                            SharedPreferences.Editor editor = settings.edit();
                            editor.putBoolean("disclaimer", true);
                            editor.apply();

                            startElm();


                            // current activity
                            dialog.cancel();

                            requestMissingPermissions(false);
                        }
                    })
                    .setNegativeButton("I don't understand",
                            new DialogInterface.OnClickListener() {
                                public void onClick(DialogInterface dialog, int id) {
                                    // if this button is clicked, just close
                                    // the dialog box and do nothing
                                    dialog.cancel();
                                    //MainActivity.this.finishAffinity(); requires API16
                                    finish();
                                    //android.os.Process.killProcess(android.os.Process.myPid());
                                    //System.exit(0);
                                }
                            });

            // create alert dialog
            AlertDialog alertDialog = alertDialogBuilder.create();

            // show it
            alertDialog.show();

        }
        else {
            startElm();
            sair = false;

            //the choice may have been changed in the settings
            invalidateOptionsMenu();
            UpdateCheck.setListener(MainActivity::refresca);
            UpdateCheck.checkAtStart(this);
        }


        //if (landscape) toast("Landscape");
        //else toast ("Portrait");

        if (redesenhar) {
            redesenhar = false;
            recriar();
        }
        else if (settings.getBoolean("disclaimer", false)) requestMissingPermissions(false);

    }


    //starts the service with the connection to the ELM327, does nothing if it is already running
    private void startElm() {
        try {
            if (debugModeMain) toast(ElmService.isRunning() ? "tarefa estava em run" : "tarefa arrancada");
            ElmService.start(this);
        }
        //the system refuses the start if it does not see the app in the foreground
        catch (IllegalStateException e){  if (debugModeMain) toast ("Exception ao iniciar a thread:"+e); }
    }


    //asks for the runtime permissions that are still missing
    //when they are granted onResume() runs again and starts the task
    private void requestMissingPermissions(boolean userWantsToConnect) {

        ArrayList<String> missing = new ArrayList<String>();

        if (!ElmSimulation.isEnabled(this) && !ElmConnection.isWlan(this)
                && !PermissionHelper.hasBluetoothConnect(this) && BluetoothAdapter.getDefaultAdapter() != null
                && (userWantsToConnect || !bluetoothPermissionAsked)) {
            bluetoothPermissionAsked = true;
            missing.add(Manifest.permission.BLUETOOTH_CONNECT);
        }

        //the only notification is the one of the background mode
        if (backgroundMain && !PermissionHelper.hasPostNotifications(this) && !notificationPermissionAsked) {
            notificationPermissionAsked = true;
            missing.add(Manifest.permission.POST_NOTIFICATIONS);
        }

        if (!missing.isEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toArray(new String[0]), REQUEST_PERMISSIONS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode != REQUEST_PERMISSIONS) return;

        //the app works without the notification, so only a missing Bluetooth permission needs a message
        for (int i = 0; i < grantResults.length; i++) {
            if (Manifest.permission.BLUETOOTH_CONNECT.equals(permissions[i])
                    && grantResults[i] != PackageManager.PERMISSION_GRANTED) {
                PermissionHelper.showBluetoothDenied(this);
            }
            //the service may already be running, its notification was hidden so far
            if (Manifest.permission.POST_NOTIFICATIONS.equals(permissions[i])
                    && grantResults[i] == PackageManager.PERMISSION_GRANTED) {
                ElmService.refreshNotification();
            }
        }
    }



    //the simulation may have been switched on or off in the settings
    private void updateValuesSource() {
        String source = ElmSimulation.source(this);
        if (Objects.equals(source, valuesSource)) return;
        saveValues(this);
        valuesSource = source;
        loadValues();
    }

    //the last values of the car, or none for the simulation
    private void loadValues() {
        Arrays.fill(valoresmemorizados, KangooValues.UNKNOWN);
        Arrays.fill(tensoesdascelulas, Short.MAX_VALUE);
        Arrays.fill(shuntscelulas, false);
        Arrays.fill(journal, KangooValues.UNKNOWN);
        if (valuesSource == null) {
            SharedPreferences settings = getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);
            for (int i = 0; i < valoresmemorizados.length; i++) {
                valoresmemorizados[i] = settings.getInt("valoresmemorizados" + i, KangooValues.UNKNOWN);
            }
            for (int i = 0; i < tensoesdascelulas.length; i++) {
                tensoesdascelulas[i] = (short) settings.getInt("tensoesdascelulas" + i, Short.MAX_VALUE);
                shuntscelulas[i] = settings.getBoolean("shunts" + i, false);
            }
            for (int i = 0; i < journal.length; i++) journal[i] = settings.getInt("journal" + i, KangooValues.UNKNOWN);
        }
        //by default the range of the car
        if (valoresmemorizados[Index.RANGE_DISPLAY] == KangooValues.UNKNOWN) {
            valoresmemorizados[Index.RANGE_DISPLAY] = KangooValues.RANGE_AS_DISTANCE;
        }
    }

    //only those of the car, not of a simulation
    private static void saveValues(Context context) {
        if (valuesSource != null) return;
        savedAt = SystemClock.elapsedRealtime();
        SharedPreferences.Editor editor = context.getSharedPreferences("pt.alexmol.fluencezespy.settings", 0).edit();
        for (int i = 0; i < valoresmemorizados.length; i++) {
            editor.putInt("valoresmemorizados" + i, valoresmemorizados[i]);
        }
        for (int i = 0; i < tensoesdascelulas.length; i++) {
            editor.putInt("tensoesdascelulas" + i, tensoesdascelulas[i]);
            editor.putBoolean("shunts" + i, shuntscelulas[i]);
        }
        for (int i = 0; i < journal.length; i++) editor.putInt("journal" + i, journal[i]);
        editor.apply();
    }

    //the app is no longer visible and may be ended without onDestroy()
    @Override
    protected void onStop() {
        super.onStop();
        saveValues(this);
        //the distance to the service may have changed
        ServiceReminder.schedule(this);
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
        if (originTip != null) originTip.hide();
        if (replayBar != null) replayBar.onPause();
        reminderBar.onPause();
        cellWarningBar.onPause();


        //desligar HSM
        MyBus.getInstance().post(new MainTaskResultEvent(7));

        //indica à asynctask que vai entrar em pausa
        BTELMAsyncTask.setPausaMain(true);

    }

    @Override
    public void onSaveInstanceState(Bundle savedInstanceState) {
        // gravar os valores guardados
        savedInstanceState.putIntArray("matriz", valoresmemorizados);
        savedInstanceState.putShortArray("celulas", tensoesdascelulas);
        savedInstanceState.putBooleanArray("shunts", shuntscelulas);
        savedInstanceState.putIntArray("journal", journal);

        savedInstanceState.putInt("ecranactual", ecran);
        savedInstanceState.putString("source", valuesSource);

        // Always call the superclass so it can save the view hierarchy state
        super.onSaveInstanceState(savedInstanceState);
    }


    @Override
    public void onDestroy() {
        MyBus.getInstance().unregister(this);
        super.onDestroy();
        if (debugModeMain) toast("Destroy Main");






        //se estiver isFinishing significa que está a acabar de vez ou que foi chamada pela notificação
        if (isFinishing()) {
            if (debugModeMain) toast("Main finishing");

            saveValues(this);


        }

    }




    //criação da barra de menu

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.menu_main, menu);

        //mostrar os botões de ligado e desligado
        MenuItem ligado = menu.findItem(R.id.connected_yes);
        //the phone view has a page for it
        menu.findItem(R.id.action_journal).setVisible(allPagesShown);
        MenuItem desligado = menu.findItem(R.id.connected_no);
        MenuItem aviso = menu.findItem(R.id.connected_elm);
        MenuItem hsm_branco = menu.findItem(R.id.hsm_icon_white);
        MenuItem hsm_azul = menu.findItem(R.id.hsm_icon_blue);

        if (UpdateCheck.isToBeShown(this)) {
            menu.findItem(R.id.action_settings).setIcon(R.drawable.ic_settings_update)
                    .setTitle(R.string.action_settings_update);
        }

        //ELMREADY é também actualizado pela task via métodos verde,amarelo e vermelho

        if (ELMREADY == 2 ) {
            ligado.setVisible(true);
            aviso.setVisible(false);
            desligado.setVisible(false);
        }
        if (ELMREADY == 1 ) {
            ligado.setVisible(false);
            aviso.setVisible(true);
            desligado.setVisible(false);
        }
        if (ELMREADY == 0) {
            ligado.setVisible(false);
            aviso.setVisible(false);
            desligado.setVisible(true);
        }

        //in the simulation the icons of the adapter status are blue, the shape still shows the state
        if (ElmSimulation.isEnabled(this)) {
            ligado.setIcon(R.drawable.status_sim_ok);
            aviso.setIcon(R.drawable.status_sim_warning);
            desligado.setIcon(R.drawable.status_sim_warning);
        } else {
            ligado.setIcon(R.mipmap.ic_car_ok);
            aviso.setIcon(R.mipmap.ic_just_elm);
            desligado.setIcon(R.mipmap.ic_not_connected);
        }


        if (!hsm) {
            hsm_branco.setVisible(true);
            hsm_azul.setVisible(false);
        } else {
            hsm_branco.setVisible(false);
            hsm_azul.setVisible(true);
        }





        return true;
    }


    //função que é chamada quando se carrega num botão da barra de opções
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        int id = item.getItemId();

        BluetoothAdapter mBluetoothAdapter = BluetoothAdapter.getDefaultAdapter();

        //also without Bluetooth, as WLAN is chosen there
        if (id == R.id.action_settings) {

            //pára asynctaskelm
            ElmService.cancel();

            Toast.makeText(MainActivity.this,getString(R.string.pse_wait_disc), Toast.LENGTH_SHORT).show();

            Intent intent = new Intent(MainActivity.this,Settings.class);
            startActivityForResult(intent, SETTINGS_ACTIVITY);
            return true;
        }


        if (id == R.id.action_journal) {
            startActivity(JournalActivity.intent(this, false));
            return true;
        }

        if ((id == R.id.action_exit) ){


            //pára asynctaskelm, se está a correr
            if (ElmService.cancel()) {
                Toast.makeText(MainActivity.this, getString(R.string.pse_wait_disc), Toast.LENGTH_SHORT).show();
                //liga flag sair
                sair = true;

            }
            //se está já finalizada
            else {
                if (debugModeMain) toast ("tarefa estava finalizada, saindo");
                finish();
                return true;
            }

            return true;
        }



        if ((id == R.id.connected_no) ){

            //without the permission the task would end at once
            if (!ElmSimulation.isEnabled(this) && !ElmConnection.isWlan(this)
                    && !PermissionHelper.hasBluetoothConnect(this) && mBluetoothAdapter != null) {
                requestMissingPermissions(true);
                return true;
            }

            //inicia asynctaskelm caso não esteja a correr
            startElm();

            return true;
        }


        if ((id == R.id.hsm_icon_white) ){


            //ligar HSM

            MyBus.getInstance().post(new MainTaskResultEvent(6));

        }


        if ((id == R.id.hsm_icon_blue) ){


            //desligar HSM

            MyBus.getInstance().post(new MainTaskResultEvent(7));

        }



        return super.onOptionsItemSelected(item);
    }




    //função para actualizar os botões da barra de acção
    private static void refresca() {
        instance.invalidateOptionsMenu(); // creates call to onPrepareOptionsMenu()
    }



    //navegação por tabs

    @Override
    public void onTabSelected(ActionBar.Tab tab, FragmentTransaction fragmentTransaction) {
        // When the given tab is selected, switch to the corresponding page in
        // the ViewPager.
        mViewPager.setCurrentItem(tab.getPosition());

    }

    @Override
    public void onTabUnselected(ActionBar.Tab tab, FragmentTransaction fragmentTransaction) {
    }

    @Override
    public void onTabReselected(ActionBar.Tab tab, FragmentTransaction fragmentTransaction) {
    }


    //@Override
    private void actualizapasso(String link) {


        if (!allPagesShown) {

            Page1 fragmento = (Page1) mSectionsPagerAdapter.getRegisteredFragment(PAGE_GENERAL);

            if (fragmento != null) {

                fragmento.setPasso(link);
            }
            //if (fragmento == null & debugModeMain) toast("Null");
        }
        else {


            //se for usada uma página main sem fragmentos remover o seguinte

            Page1 fragmento = (Page1) getSupportFragmentManager().findFragmentById(R.id.page1);

            fragmento.setPasso(link);



        }




    }


    //Ligar icone amarelo
    private void vermelho() {
        ELMREADY = 0;
        refresca();

    }

    //Ligar icone amarelo
    private void amarelo() {
        ELMREADY = 1;
        refresca();

    }
    //Ligar icone amarelo
    private void verde() {
        ELMREADY = 2;
        refresca();

    }



    //actualizar páginas
    private void actualizarpaginas(int[] arrayd) {

        //se modo swipe views
        if (!allPagesShown) {
            try {

                Page1 fragmentoy1 = (Page1) mSectionsPagerAdapter.getRegisteredFragment(PAGE_GENERAL);

                if (fragmentoy1 != null) {
                    fragmentoy1.actpag1(arrayd);
                }

                Page2 fragmentoy2 = (Page2) mSectionsPagerAdapter.getRegisteredFragment(PAGE_DRIVING);

                if (fragmentoy2 != null) {
                    fragmentoy2.actpag2(arrayd);
                }

                Page0 fragmentoy0 = (Page0) mSectionsPagerAdapter.getRegisteredFragment(PAGE_BATTERY);

                if (fragmentoy0 != null) {
                    fragmentoy0.actpag0(arrayd);
                }

                Page3 fragmentoy3 = (Page3) mSectionsPagerAdapter.getRegisteredFragment(PAGE_JOURNAL);

                if (fragmentoy3 != null) {
                    fragmentoy3.actpag3(journal);
                }

            } catch (Exception e) {
                if (debugModeMain) toast("excepcao:" + e);
            }
        }
        //se modo ecran inteiro por fragmentos
        else {



            Page1 fragmento1 = (Page1) getSupportFragmentManager().findFragmentById(R.id.page1);
            fragmento1.actpag1(arrayd);

            Page0 fragmento0 = (Page0) getSupportFragmentManager().findFragmentById(R.id.page0);
            fragmento0.actpag0(arrayd);

            Page2 fragmento2 = (Page2) getSupportFragmentManager().findFragmentById(R.id.page2);
            fragmento2.actpag2(arrayd);


        }


    }

    //função que verifica o resultado do pedido de ligação de bluetooth ao utilizador
    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        //Verificar se o bluetooth foi ligado com sucesso
        if (requestCode == REQUEST_ENABLE_BT) {

            if (resultCode== Activity.RESULT_OK) {
                //envia informação à tarefa que bluetooth foi ligado
                MyBus.getInstance().post(new MainTaskResultEvent(3));


            }

            if (resultCode==Activity.RESULT_CANCELED) {
                toastlong(getString(R.string.pse_turnon_bt));
                MyBus.getInstance().post(new MainTaskResultEvent(4));



            }
        }



    }


    //the automatic mode follows the dark mode of the system
    static void applyAutomaticNightMode(Context context) {
        if (!autonightmode) return;
        int mode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        noite = mode == Configuration.UI_MODE_NIGHT_YES;
    }


    public void recriar() {



        SharedPreferences settings = getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);

        SharedPreferences.Editor editor = settings.edit();
        keepPage = true;
        editor.putBoolean("night", noite);
        editor.commit();


        finish();
        startActivity(starterIntent);



    }



}
