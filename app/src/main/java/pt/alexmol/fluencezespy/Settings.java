package pt.alexmol.fluencezespy;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Set;

public class Settings extends AppCompatActivity {



    private static final int REQUEST_BLUETOOTH_CONNECT = 1;
    private static final int REQUEST_SAVE_FILES = 2;
    private static final int REQUEST_REPLAY_FILE = 3;
    private static final int REQUEST_LOCAL_NETWORK = 4;
    private static final int REQUEST_NOTIFICATIONS = 5;
    private static final int REQUEST_BLE = 6;
    private static final String STATE_ALL_FILES = "allFiles";
    private static final String STATE_SIMULATION = "simulation";
    private static final String STATE_CAR = "car";

    private DiagnosticExport export;
    //null if there is no simulation in this build
    private ReplaySelection replay = null;
    private ConnectionSettings connection;
    private CarSettings car;
    private UpdateSettings update;
    private ServiceSettings service;
    private CellSettings cells;
    private boolean deviceListFilled = false;

    private boolean keepscreenon;
    private boolean debugmodeon;
    private boolean backgroundmodeon;
    private boolean reversemodeon;
    private boolean simplepointeron;
    private boolean milesmodeon;
    private boolean simulationon;
    private boolean trafficlogon;

    protected static boolean nightmodeautomatic;
    protected static boolean forcenightmode;

    protected static int tipounidades;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        EdgeToEdgeHelper.apply(this);

        getSupportActionBar().setDisplayHomeAsUpEnabled(false);


        //não é necessário parar a btelmtask pois foi parada pelo botão de acesso aos settings




        CheckBox reverse = (CheckBox) findViewById(R.id.checkboxreversemode);

        //load settings
        SharedPreferences settings = getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);
        keepscreenon=settings.getBoolean("keepscreenon",false);
        backgroundmodeon=settings.getBoolean("backgroundmodeon",false);
        debugmodeon=settings.getBoolean("debugmodeon",false);
        debugmodeon=false;
        reversemodeon=settings.getBoolean("reversemodeon",false);
        simplepointeron=settings.getBoolean("simplepointeron",false);
        milesmodeon=settings.getBoolean("milesmodeon", false);
        tipounidades=settings.getInt("tipounidades", 0);

        CheckBox keep = (CheckBox) findViewById(R.id.checkBoxScreen);
        keep.setChecked(keepscreenon);

        CheckBox back = (CheckBox) findViewById(R.id.checkBoxBackground);
        back.setChecked(backgroundmodeon);

        CheckBox simple = (CheckBox) findViewById(R.id.checkBoxSimple);
        simple.setChecked(simplepointeron);

        CheckBox miles = (CheckBox) findViewById(R.id.checkboxmiles);
        miles.setChecked(milesmodeon);

        CheckBox debug = (CheckBox) findViewById(R.id.checkBoxDebug);
        debug.setChecked(debugmodeon);

        //only offered in debug builds
        simulationon = savedInstanceState != null ? savedInstanceState.getBoolean(STATE_SIMULATION)
                : ElmSimulation.isEnabled(this);
        CheckBox simulation = (CheckBox) findViewById(R.id.checkBoxSimulation);
        simulation.setChecked(simulationon);
        if (ElmSimulation.AVAILABLE) {
            simulation.setVisibility(View.VISIBLE);
            replay = new ReplaySelection(this, REQUEST_REPLAY_FILE, savedInstanceState);
            replay.setVisible(simulationon);
        }

        trafficlogon = ElmTrafficLog.isEnabled(this);
        CheckBox trafficLog = (CheckBox) findViewById(R.id.checkBoxTrafficLog);
        trafficLog.setChecked(trafficlogon);
        export = new DiagnosticExport(this, REQUEST_SAVE_FILES,
                savedInstanceState != null && savedInstanceState.getBoolean(STATE_ALL_FILES), savedInstanceState == null);


        reverse.setChecked(reversemodeon);
        //check current mode
        //se estamos num tablet
        if ( MainActivity.TABLET) reverse.setText("Switch to phone mode");
        else reverse.setText("Switch to tablet mode");



        connection = new ConnectionSettings(this, savedInstanceState, REQUEST_LOCAL_NETWORK, REQUEST_BLE,
                this::askForBluetooth, export::onNewFile);

        //the list needs the Bluetooth permission, the other settings also work without it
        if (PermissionHelper.hasBluetoothConnect(this)) fillDeviceList();
        else {
            ((TextView) findViewById(R.id.textViewBluetoothDevice)).setText(R.string.bt_permission_no_list);
            if (savedInstanceState == null && !simulationon && !connection.isWlan() && !connection.isBle()) askForBluetooth();
        }


        Spinner spinnernight = (Spinner) findViewById(R.id.nightmodespinner);
        // Create an ArrayAdapter using the string array and a default spinner layout
        ArrayAdapter<CharSequence> adapternight = ArrayAdapter.createFromResource(this, R.array.nightmode_array, android.R.layout.simple_list_item_1);
        // Specify the layout to use when the list of choices appears
        adapternight.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        // Apply the adapter to the spinner
        spinnernight.setAdapter(adapternight);






        int modonoite = 0;

        if (!MainActivity.autonightmode) {
            if (MainActivity.noite) modonoite = 2;
            else modonoite = 1;
        }

        spinnernight.setSelection(modonoite);
        //spinnernight.setSelected(true);


        spinnernight.setOnItemSelectedListener(new NightModeOnItemSelectedListener());



        //spinner unidades

        Spinner spinnerunits = (Spinner) findViewById(R.id.unitsspinner);
        // Create an ArrayAdapter using the string array and a default spinner layout
        ArrayAdapter<CharSequence> adapterunits = ArrayAdapter.createFromResource(this, R.array.units_array, android.R.layout.simple_list_item_1);
        // Specify the layout to use when the list of choices appears
        adapterunits.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        // Apply the adapter to the spinner
        spinnerunits.setAdapter(adapterunits);


        spinnerunits.setSelection(tipounidades);

        spinnerunits.setOnItemSelectedListener(new UnitsOnItemSelectedListener());



        //the car that is shown on the page "General"
        int[] carState = savedInstanceState == null ? null : savedInstanceState.getIntArray(STATE_CAR);
        car = new CarSettings(this, carState == null ? CarPicture.load(settings) : CarPicture.fromState(carState));

        service = new ServiceSettings(this, savedInstanceState, REQUEST_NOTIFICATIONS, milesmodeon);
        cells = new CellSettings(this, savedInstanceState);
        update = new UpdateSettings(this, savedInstanceState);
        findViewById(R.id.projectPage).setOnClickListener(row -> openProjectPage());




    }

    @Override
    protected void onResume() {
        super.onResume();

        //the permission may have been granted meanwhile
        if (!deviceListFilled && PermissionHelper.hasBluetoothConnect(this)) fillDeviceList();
        connection.onResume();
        export.onResume();
        update.onResume();
    }

    //the download page if there is a newer version, in the browser
    private void openProjectPage() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(update.page())));
        }
        catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.project_page_no_app, Toast.LENGTH_LONG).show();
        }
    }

    private void askForBluetooth() {
        if (PermissionHelper.hasBluetoothConnect(this)) return;
        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.BLUETOOTH_CONNECT}, REQUEST_BLUETOOTH_CONNECT);
    }

    @Override
    protected void onStop() {
        super.onStop();
        connection.onStop();
        cells.onStop();
    }

    @Override
    protected void onPause() {
        super.onPause();
        export.onPause();
        update.onPause();
    }

    //the system may destroy this activity while the user chooses the place for the files
    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(STATE_ALL_FILES, export.isAll());
        state.putBoolean(STATE_SIMULATION, simulationon);
        state.putIntArray(STATE_CAR, car.state());
        connection.saveState(state);
        update.saveState(state);
        service.saveState(state);
        cells.saveState(state);
        if (replay != null) replay.saveState(state);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        if (requestCode == REQUEST_SAVE_FILES) export.save(data.getData());
        else if (requestCode == REQUEST_REPLAY_FILE && replay != null) replay.useOtherFile(data.getData());
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQUEST_BLUETOOTH_CONNECT && grantResults.length > 0
                && grantResults[0] != PackageManager.PERMISSION_GRANTED) {
            PermissionHelper.showBluetoothDenied(this);
        }
        if (requestCode == REQUEST_BLE) connection.onBlePermissionResult(grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS) service.onPermissionResult();
    }

    //Criar lista de dispositivos bluetooth emparelhados
    //only call with the Bluetooth permission granted
    private void fillDeviceList() {

        deviceListFilled = true;
        ((TextView) findViewById(R.id.textViewBluetoothDevice)).setText(R.string.select_elm);

        BluetoothAdapter mBluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
        if (mBluetoothAdapter == null) return;

        //noinspection MissingPermission
        Set<BluetoothDevice> pairedDevices = mBluetoothAdapter.getBondedDevices();
        if (pairedDevices == null) return;

        ArrayAdapter mArrayAdapter = new ArrayAdapter(this,android.R.layout.simple_list_item_1);

        SharedPreferences settings = getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);
        String deviceAddress=settings.getString("deviceAddress", null);

        // Loop through paired devices
        int i = 0;
        int index=-1;
        for (BluetoothDevice device : pairedDevices) {

            mArrayAdapter.add(getDeviceAlias(device) + "\n" + device.getAddress());
            // get the index of the selected item
            if(device.getAddress().equals(deviceAddress))
                index=i;
            i++;
        }

        // display the list
        Spinner deviceList = (Spinner) findViewById(R.id.bluetoothDeviceList);
        deviceList.setAdapter(mArrayAdapter);
        // select the actual device
        deviceList.setSelection(index);
        deviceList.setSelected(true);
    }

    //only call with the Bluetooth permission granted
    private static String getDeviceAlias(BluetoothDevice device) {

        //public API since Android 11
        //noinspection MissingPermission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return device.getAlias();

        //noinspection MissingPermission
        String deviceAlias = device.getName();
        try {
            Method method = device.getClass().getMethod("getAliasName");
            deviceAlias = (String)method.invoke(device);
        } catch (NoSuchMethodException e) {
            // e.printStackTrace();
        } catch (InvocationTargetException e) {
            // e.printStackTrace();
        } catch (IllegalAccessException e) {
            // e.printStackTrace();
        }
        return deviceAlias;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.menu_settings, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        int id = item.getItemId();


        //se carregar no botão aceitar
        if (id == R.id.action_ok) {


            // save settings
            SharedPreferences settings = getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);
            SharedPreferences.Editor editor = settings.edit();
            if (!connection.save(editor)) return true;
            Spinner deviceList = (Spinner) findViewById(R.id.bluetoothDeviceList);

            if (deviceList.getSelectedItem() != null) {
                //    MainActivity.debug("Settings.deviceAddress = " + deviceList.getSelectedItem().toString().split("\n")[1].trim());
                //    MainActivity.debug("Settings.deviceName = " + deviceList.getSelectedItem().toString().split("\n")[0].trim());
                editor.putString("deviceAddress", deviceList.getSelectedItem().toString().split("\n")[1].trim());
                editor.putString("deviceName", deviceList.getSelectedItem().toString().split("\n")[0].trim());


            }




            editor.putBoolean("autonightmode",nightmodeautomatic);
            MainActivity.autonightmode = nightmodeautomatic;

            editor.putBoolean("night",forcenightmode);
            MainActivity.noite = forcenightmode;

            editor.putBoolean("keepscreenon",keepscreenon);
            MainActivity.keepscreenMain = keepscreenon;
            editor.putBoolean("backgroundmodeon",backgroundmodeon);
            MainActivity.backgroundMain = backgroundmodeon;
            editor.putBoolean("debugmodeon",debugmodeon);
            MainActivity.debugModeMain = debugmodeon;
            editor.putBoolean("reversemodeon",reversemodeon);
            if (ElmSimulation.AVAILABLE) {
                editor.putBoolean(ElmSimulation.SETTING, simulationon);
                replay.store(editor);
            }
            editor.putBoolean(ElmTrafficLog.SETTING, trafficlogon);

            MainActivity.SimplePointerModeMain = simplepointeron;
            editor.putBoolean("simplepointeron",simplepointeron);

            MainActivity.MilesModeMain = milesmodeon;
            editor.putBoolean("milesmodeon", milesmodeon);

            MainActivity.tipounidades = tipounidades;
            editor.putInt("tipounidades", tipounidades);

            car.save(editor);
            update.save(editor);
            service.save(editor);
            cells.save(editor);

            //MainActivity.reverseModeMain = reversemodeon;


            editor.commit();
            ServiceReminder.schedule(this);
            // finish
            connection.stopTest();
            finish();
            return true;

        }

        if (id == R.id.action_cancel) {
            // finish without saving the settings
            connection.stopTest();

            finish();
            return true;
        }


        return super.onOptionsItemSelected(item);
    }



    public void onCheckboxClicked(View view) {
        // Is the view now checked?
        boolean checked = ((CheckBox) view).isChecked();

        // Check which checkbox was clicked
        int id = view.getId();
        if (id == R.id.checkBoxBackground) {
            backgroundmodeon = checked;
        } else if (id == R.id.checkBoxDebug) {
            debugmodeon = checked;
        } else if (id == R.id.checkBoxSimulation) {
            simulationon = checked;
            replay.setVisible(checked);
        } else if (id == R.id.checkBoxTrafficLog) {
            trafficlogon = checked;
        } else if (id == R.id.checkBoxSimple) {
            simplepointeron = checked;
        } else if (id == R.id.checkboxmiles) {
            milesmodeon = checked;
            service.setMiles(checked);
        } else if (id == R.id.checkBoxScreen) {
            keepscreenon = checked;
        } else if (id == R.id.checkboxreversemode) {
            reversemodeon = checked;
            MainActivity.redesenhar = true;
        }
    }








}
