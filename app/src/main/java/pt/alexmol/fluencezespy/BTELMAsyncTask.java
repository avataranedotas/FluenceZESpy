package pt.alexmol.fluencezespy;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Calendar;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Created by alexandre.moleiro on 24-10-2015.
 *
 * The connection to the ELM327. It is owned by ElmService and runs doInBackground() on its own
 * thread. No longer an android.os.AsyncTask, but the callbacks keep the same names and order:
 * onPreExecute(), onProgressUpdate() and finally either onPostExecute() or onCancelled(), all on
 * the main thread.
 */
class BTELMAsyncTask implements MyBus.Listener {

    private static Context mContext;

    //called on the main thread when the thread has ended and everything is released
    private final Runnable onFinished;

    private Handler mainHandler;
    private Thread thread;
    private volatile boolean cancelled = false;
    //true while the thread may be blocked in ElmTransport.connect()
    private volatile boolean connecting = false;

    //context must be the application context, the task may outlive the service for a moment
    public BTELMAsyncTask (Context context, Runnable onFinished){
        mContext = context;
        this.onFinished = onFinished;
    }

    //main thread only, call only once
    void start() {
        mainHandler = new Handler(Looper.getMainLooper());
        thread = new Thread("ELM327") {
            @Override
            public void run() {
                //same priority as the threads of AsyncTask
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                doInBackground();
                if (trafficLog != null) trafficLog.close();
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isCancelled()) onCancelled();
                        else onPostExecute();
                        onFinished.run();
                    }
                });
            }
        };
        onPreExecute();
        thread.start();
    }

    //main thread only. The thread ends after the current step, then onCancelled() releases everything
    void cancel() {
        cancelled = true;
        thread.interrupt();
        //a Bluetooth connect() ignores the interrupt and can block for many seconds, closing it aborts it
        if (connecting) {
            try {
                mmSocket2.close();
            }
            catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    boolean isCancelled() {
        return cancelled;
    }

    //called by the thread, the values are delivered on the main thread in the same order
    void publishProgress(final int indice, final int dado) {
        if (isCancelled()) return;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                onProgressUpdate(indice, dado);
            }
        });
    }

    //Tells whether no activity of the app is in the foreground. Not a bus event, because the service
    //starts asynchronously and an event sent before the task is registered would be lost.
    static void setPausaMain(boolean pausa) {
        PAUSAMAIN = pausa;
    }

    @Override
    public void onBusEvent(Object event) {
        if (event instanceof MainTaskResultEvent) recebereventosmain((MainTaskResultEvent) event);
        else if (event instanceof Page1TaskResultEvent) recebereventospage1((Page1TaskResultEvent) event);
        else if (event instanceof Page2TaskResultEvent) recebereventospage2((Page2TaskResultEvent) event);
    }

    private int watchdog = 0;
    private int detectapausa = 0;

    private static volatile ElmTransport mmSocket2 = null;

    //simulated ELM327 instead of a Bluetooth device, only possible in debug builds
    boolean simulation = false;
    //the recorded drive that the simulation replays, null for synthetic data
    private File replayFile = null;
    //ELM327 over WLAN instead of Bluetooth
    boolean wlan = false;

    //one file for all connections of this task, null if there is none
    private volatile ElmTrafficLog trafficLog = null;

    private ToastHandler mToastHandler = null;

    private static volatile boolean BTREQ2 = false;
    private static volatile boolean BTON2 = false;
    private static boolean READYtoRW2 = false;
    private static volatile boolean BTSOCKET2 = false;
    private static int ELMREADY2 = 0;
    private volatile boolean USERLIGOUBT = false;
    private volatile boolean USERRECUSOU = false;

    private static InputStream tmpIn = null;
    private static OutputStream tmpOut = null;

    private static InputStream inputStream2;
    private static OutputStream outputStream2;

    private static BluetoothAdapter mBluetoothAdapter2;

    private static String bluetoothDeviceAddress2 = null;

    private static volatile boolean PAUSAMAIN = false;

    private static boolean backGroundMode = false;
    private static boolean debugMode = false;
    private static volatile boolean hsm = false;

    //Settings of the ELM327 as last confirmed, null if unknown. Repeating them would take most of the time
    //of a request.
    private String receiveFilter = null;
    private String requestHeader = null;
    private String flowControlHeader = null;

    //Whether one receive filter for all ECUs may be used. Needs version 2.0, so that it accepts an X.
    private boolean commonFilter = false;
    private static final String COMMON_FILTER = "7XX";
    //requests in a row without an answer, then the filter for a single ECU is tried
    private int commonFilterFailures = 0;
    private static final int MAX_COMMON_FILTER_FAILURES = 3;

    //Lines of the last complete answer to each request. Told this number, the ELM327 does not wait for more
    //of them (since version 1.3). Too small a number would cut off the answer, so it is never guessed.
    private final Map<String, Integer> answerLines = new HashMap<String, Integer>();
    private static final int MAX_ANSWER_LINES = 15;     //one hex digit
    //How often a request only worked without the number, since the number last worked. Too many of them end
    //its use. A car that does not answer at all does not count.
    private int lineCountFailures = 0;
    private static final int MAX_LINE_COUNT_FAILURES = 5;

    //when the speed was last asked for, System.nanoTime()
    private long speedReadAt = System.nanoTime();
    private boolean currentIsDue = false;

    //as told by the last frame 654
    private boolean charging = false;

    private final KangooSignals.Publisher publisher = new KangooSignals.Publisher() {
        @Override
        public void publish(int event, int value) {
            publishProgress(event, value);
        }
    };

    private static PowerManager.WakeLock wakeLock;

    //recebe ordem para arrancar
    void onPreExecute() {
        //regista-se no bus
        MyBus.getInstance().register(this);


        PowerManager powerManager = (PowerManager) mContext.getSystemService(Activity.POWER_SERVICE);
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "KangooZESpy:connection");

        mToastHandler = new ToastHandler(mContext);
        watchdog = 0;
        detectapausa = 0;
        READYtoRW2 = false;
        USERRECUSOU = false;
        USERLIGOUBT = false;
        //valores = new long[2];
        SharedPreferences settings = mContext.getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);
        backGroundMode = settings.getBoolean("backgroundmodeon",false);
        debugMode = settings.getBoolean("debugmodeon", false);
        simulation = ElmSimulation.isEnabled(mContext);
        replayFile = ElmSimulation.replayFile(mContext);
        wlan = !simulation && ElmConnection.isWlan(mContext);


        // Iniciar um listener para verificar se há mudanças no estado do bluetooth
        // Register for broadcasts on BluetoothAdapter state change
        // Must be exported: the Bluetooth stack does not run under the system UID. Both actions are
        // protected broadcasts, so other apps can not send them.
        IntentFilter filter = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        if (!simulation && !wlan) ContextCompat.registerReceiver(mContext, mReceiver3, filter, ContextCompat.RECEIVER_EXPORTED);

        //outro listener para ver se é perdida a ligação
        // register for bluetooth disconnection
        IntentFilter intentFilter = new IntentFilter(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        if (!simulation && !wlan) ContextCompat.registerReceiver(mContext, mReceiver4, intentFilter, ContextCompat.RECEIVER_EXPORTED);

        if (debugMode) tostax("Ligados listeners");

        if (debugMode) tostax("Pre-execute");

        //informa main que arrancou
        MyBus.getInstance().post(new BTELMTaskResultEvent(2,1));

    }



    Void doInBackground() {

        publishProgress(2,2);

        int passo = 1;
        String resposta;

        hsm = false;

        int passoanterior = 0;
        //boolean ultimavalida = false;

        long timebt1 = Calendar.getInstance().getTimeInMillis();          //ciclo 1s
        long timebt2 = Calendar.getInstance().getTimeInMillis() - 40000L; //ciclo 1minuto
        long timebt3 = Calendar.getInstance().getTimeInMillis() - 5000L;  //ciclo 10s
        long timebt4 = Calendar.getInstance().getTimeInMillis() - 3000L;  //ciclo 5s

        boolean ciclo1s = true;
        boolean ciclo1m = true;
        boolean ciclo10s = true;
        boolean ciclo5s = true;

        //informa main que começou ciclo
        publishProgress(2, 3);
        if (debugMode) tostax("BTELM task starting");

        //ciclo principal

        while (!isCancelled()) {

            //se o BTON ou BTREQ forem desligados volta ao passo 3
            if (passo >=11 && (!BTON2 || !BTREQ2)) {
                passo = 3;
                ELMREADY2 = 0;
                publishProgress(1, 0); //actualizar icone para vermelho
            }


            //se cair a ligação bluetooth por perda de sinal (ou outra) volta ao passo 11
            //with WLAN only the transport notices the loss
            if (passo >= 20 && wlan && BTSOCKET2 && !mmSocket2.isConnected()) {
                BTSOCKET2 = false;
                if (!PAUSAMAIN) tostax(mContext.getString(R.string.wlan_conn_lost));
            }

            if (passo >= 20 && !BTSOCKET2) {
                passo = 11;
                ELMREADY2 = 0;
                publishProgress(1, 0); //actualizar icone para vermelho
            }

            if (passo == 1) {

                publishProgress(0, 1);

                ELMREADY2 = 0;
                publishProgress(1, 0); //actualizar icone para vermelho

                passo = 2;

            }


            //the simulation needs no Bluetooth, no permission and no paired device
            if (passo == 2 && simulation) {
                publishProgress(0, 2);
                tostalongax(replayFile == null ? "SIMULATION: synthetic data, no car"
                        : "REPLAY: recorded data, not live");
                BTON2 = true;
                BTREQ2 = true;
                passo = 11;
            }

            //neither does a WLAN adapter
            if (passo == 2 && wlan) {
                publishProgress(0, 2);
                BTON2 = true;
                BTREQ2 = true;
                passo = 11;
            }

            if (passo ==2) {
                publishProgress(0, 2);

                //verificar se bluetooth existe
                mBluetoothAdapter2 = BluetoothAdapter.getDefaultAdapter();

                //se não existir bluetooth informa o utilizador e termina async task
                if (mBluetoothAdapter2 == null) {
                    // Device does not support Bluetooth
                    tostalongax(mContext.getString(R.string.no_bt_support));
                    return null;
                }
                else passo =3;
            }


            if (passo == 3) {
                publishProgress(0, 3);

                //without the permission every Bluetooth call below would throw a SecurityException
                //MainActivity asks for it and starts a new task once it is granted
                if (!PermissionHelper.hasBluetoothConnect(mContext)) return null;

                //verificar se bluetooth está ligado
                //se não estiver chamar a janela de sistema a pedir para ligar
                if (!mBluetoothAdapter2.isEnabled())  {
                    //se veio de outro passo que não o próprio 3 chama a janela
                    if (passoanterior != 3) {
                        if (debugMode) tostax("pedir ligar");
                        publishProgress(4,0);

                    }
                    //se veio deste passo está à espera que o utilizador se decida
                    else {
                        if (USERLIGOUBT) { //utilizador ligou BT
                            BTON2 = true;
                            passo = 4;
                        }
                        if (USERRECUSOU) { //utilizador recusou, termina a tarefa
                            return null;
                        }

                    }
                }
                //se já estiver ligado
                else {
                    BTON2 = true;
                    passo = 4;
                }
            }

            if (passo==4) {
                publishProgress(0,4);



                //carrega preferências
                SharedPreferences settings = mContext.getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);
                bluetoothDeviceAddress2 = settings.getString("deviceAddress", null);

                //verifica se foi escolhido dispositivo remoto
                if (bluetoothDeviceAddress2 == null) {
                    tostalongax("Please choose remote device in Settings");
                    BTREQ2 = false;
                    //passo = 4;
                    return null; //termina a async task
                }
                else {
                    BTREQ2 = true;
                    passo = 11;
                }

            }

            if (passo == 11) {
                publishProgress(0,11);
                READYtoRW2 = false;

                //if (backGroundMode) {
                    //mNotificationManager2.notify(2, mBuilder2.build());
                    //startNotificationOnStatusBar();
                //}
                if (!PAUSAMAIN && debugMode) tostax(mContext.getString(R.string.task2_start));

                //try to close any previous socket

                try {
                    mmSocket2.close();
                }
                catch (Exception e2) {
                    e2.printStackTrace();
                    if (debugMode) tostax("Tried to close socket with no success in step 11");
                }



                ElmTransport tmp2 = null;


                // Get a transport to connect with the chosen device
                try {
                    tmp2 = createTransport();

                } catch (IOException e) {
                    tostax("Could not create RFComm Connection");
                    passo=11;
                    SystemClock.sleep(5000L);
                }


                mmSocket2 = tmp2;
                if (mmSocket2 != null) {
                    //tosta("Created RFComm Connection");
                    passo=12;
                }
                else {
                    tostax("Unable to create RFComm Connection");
                    passo=11;
                }



            }


            if (passo == 12) {

                publishProgress(0, 12);
                //now make the socket connection

                // Always cancel discovery because it will slow down a connection
                //mBluetoothAdapter.cancelDiscovery();

                // Make a connection to the BluetoothSocket
                try {
                    // This is a blocking call and will only return on a
                    // successful connection or an exception
                    connecting = true;
                    if (isCancelled()) throw new IOException("Canceled");
                    mmSocket2.connect();
                    connecting = false;
                    BTSOCKET2 = true;
                    passo = 13;
                    if (debugMode) tostax("Socket Connected!");

                }
                catch (IOException e) {
                    connecting = false;
                    if(!PAUSAMAIN) tostax("Trying to connect to remote device, wait...");
                    BTSOCKET2 = false;


                    //connection to device failed so close the socket


                    try {
                        mmSocket2.close();
                    }
                    catch (Exception e2) {
                        e2.printStackTrace();
                        if (debugMode) tostax("Tried to close socket with no success in step 12");
                    }
                    for (int i=0; i<100 && !isCancelled();i++ ){
                        SystemClock.sleep(10L);
                    }

                    //em background se fizer mais que 5 tentativas desiste
                    if (!PAUSAMAIN || (backGroundMode & detectapausa <5)) passo = 11;
                    else return null;

                }

            }


            if (passo == 13) {
                publishProgress(0, 13);


                // reset streams

                // Get the input and output streams, using temp objects because
                // member streams are final
                try {
                    tmpIn  = mmSocket2.getInputStream();
                    tmpOut = mmSocket2.getOutputStream();
                    //tosta("Got Input/Output streams.");
                    passo = 14;
                }
                catch (IOException e) {
                    tostax("Unable to get Input/Output streams, retrying.");
                    BTSOCKET2 = false;
                    passo = 11;

                    //connection to device failed so close the socket

                    try {
                        mmSocket2.close();
                    } catch (Exception e2) {
                        e2.printStackTrace();
                        if (debugMode) tostax("Tried to close socket with no success in step 13");
                    }
                    for (int i=0; i<500 && !isCancelled();i++ ){
                        SystemClock.sleep(10L);
                    }
                }


            }


            if (passo == 14) {
                publishProgress(0, 14);

                try {
                    inputStream2 = tmpIn;
                    outputStream2 = tmpOut;
                    //tosta("Ready to Read/Write!");
                    READYtoRW2 = true;
                    passo = 20;
                }
                catch (Exception e) {
                    tostax("Failed to attribute Input/Output streams.");
                    BTSOCKET2 = false;
                    passo = 11;
                    //connection to device failed so close the socket
                    try {
                        mmSocket2.close();
                    }
                    catch (Exception e2) {
                        if (debugMode) tostax("Tried to close socket with no success in step 14");
                        e2.printStackTrace();
                    }
                    SystemClock.sleep(5000L);

                }

            }


            if (passo == 20) {
                int contagem = 0;
                publishProgress(0, 20);
                //passo de iniciar ELM
                //espera pelo socket ligado e ready to rw
                if (mmSocket2 != null) {
                    if (mmSocket2.isConnected() && READYtoRW2) {
                        forgetElmSettings();
                        answerLines.clear();
                        lineCountFailures = 0;
                        commonFilterFailures = 0;
                        //começa a inicialização
                        //enviar caracter 00 de forma a para eventual atma em curso
                        write0();
                        //limpar buffer durante 100ms
                        flushbytes(100);
                        //enviar pedido de reset
                        write("atws\r");
                        //tentar ler 5 linhas
                        resposta = readVersion(500);
                        if (debugMode) tostax("Resposta ao atws:" + resposta);
                        //se a resposta for nula tenta mais uma vez com atz
                        if (resposta.trim().equals("")) {
                            tostax("Trying to reset ELM...");
                            write0();
                            flushbytes(100);
                            SystemClock.sleep(2000L);
                            flushbytes(100);
                            write0();
                            flushbytes(100);
                            SystemClock.sleep(500L);
                            flushbytes(100);
                            write("atz\r");
                            SystemClock.sleep(1000L);
                            resposta = readVersion(2000);
                        }
                        //se resposta (continuar) nula avisa
                        if (resposta.trim().equals("")) {
                            tostax("No response, check ELM327");

                            return null;
                        }
                        //newer versions, for example 2.3, know all commands of 1.4
                        commonFilter = isVersion(resposta, 2, 0);
                        if (isVersion(resposta, 1, 4)) contagem++;
                        else {
                            tostax("ELM327 version 1.4 or newer needed!");

                        }

                        flushbytes(50);
                        //enviar echo off
                        write("ate0\r");
                        //esperar por OK
                        if (esperatexto(200, "ok")) contagem++;
                        else {
                            tostax("Bad response to command ate0");

                        }

                        flushbytes(50);
                        //enviar no spaces
                        write("ats0\r");
                        //esperar por OK
                        if (esperatexto(200, "ok")) contagem++;
                        else {
                            tostax("Bad response to command ats0");

                        }

                        flushbytes(50);
                        //atsp6 (CAN 500K 11 bit)
                        write("atsp6\r");
                        //esperar por OK
                        if (esperatexto(200, "ok")) contagem++;
                        else {
                            tostax("Bad response to command atsp6");

                        }

                        flushbytes(50);
                        //atat1 (auto timing)
                        write("atat1\r");
                        //esperar por OK
                        if (esperatexto(200, "ok")) contagem++;
                        else {
                            tostax("Bad response to command atat1");

                        }

                        flushbytes(50);
                        //atcaf0 (no formatting)
                        write("atcaf0\r");
                        //esperar por OK
                        if (esperatexto(200, "ok")) contagem++;
                        else {
                            tostax("Bad response to command atcaf");

                        }

                        flushbytes(50);
                        //atfcsh79b        Set flow control response ID to 79b (the LBC)
                        write("atfcsh79b\r");
                        //esperar por OK
                        if (esperatexto(200, "ok")) contagem++;
                        else {
                            tostax("Bad response to command atfcsh79b");

                        }

                        flushbytes(50);
                        //atfcsd300020     Set the flow control response data to 300000
                        write("atfcsd300000\r");
                        //esperar por OK
                        if (esperatexto(200, "ok")) contagem++;
                        else {
                            tostax("Bad response to command atfcsd300000");

                        }

                        flushbytes(50);
                        //atfcsm1          Set flow control mode 1 (ID and data suplied)
                        write("atfcsm1\r");
                        //esperar por OK
                        if (esperatexto(200, "ok")) contagem++;
                        else {
                            tostax("Bad response to command atfcsm1");

                        }

                        if (contagem == 9) {
                            flowControlHeader = "79B";
                            passo = 21;
                            tostax("Connected to ELM327");
                            ELMREADY2 = 1;
                            publishProgress(1,1); //actualizar icone para amarelo


                        } else {
                            tostalongax("Incompatible ELM327, only " + contagem + "/9 tests passed.");
                            tostalongax(mContext.getString(R.string.click_retry));


                            return null; //vai terminar a async task executando o oncomplete
                        }


                    }
                }
            }



            //step 21: broadcast frames
            if (passo == 21) {
                publishProgress(0,21);
                if (isReady()) readBroadcastFrames(dueCycles(ciclo1s, ciclo5s, ciclo10s, ciclo1m));
                passo = 22;
            }


            //step 22: diagnostic requests, only if the CAN bus is active
            if (passo == 22) {
                publishProgress(0, 22);
                if (isReady() && ELMREADY2 == 2) sendRequests(dueCycles(ciclo1s, ciclo5s, ciclo10s, ciclo1m));
                passo = 23;
            }


            if (passo == 23) { //passo de actualizar ecrans na UI

                if (ciclo1s) {
                    publishProgress(0, 23);
                    if (hsm) publishProgress(5, 1);
                    else publishProgress(5, 0);
                }


                if (ELMREADY2==2)publishProgress(3, 0);
                //volta ao passo 21
                passo = 21;








                //verificação de ciclos
                //os ciclos não são exactos para os desfasar
                //se horaactual - horainicioultimociclo > x então reinicia

                if ((Calendar.getInstance().getTimeInMillis() - timebt1) > 1000L ) {
                    ciclo1s = true;
                    timebt1 = Calendar.getInstance().getTimeInMillis();
                }
                else ciclo1s = false;

                if ((Calendar.getInstance().getTimeInMillis() - timebt2) > 60555L ) {
                    ciclo1m = true;
                    timebt2 = Calendar.getInstance().getTimeInMillis();
                }
                else ciclo1m = false;

                if ((Calendar.getInstance().getTimeInMillis() - timebt3) > 10333L ) {
                    ciclo10s = true;
                    timebt3 = Calendar.getInstance().getTimeInMillis();
                }
                else ciclo10s = false;


                if ((Calendar.getInstance().getTimeInMillis() - timebt4) > 5111L ) {
                    ciclo5s = true;
                    timebt4 = Calendar.getInstance().getTimeInMillis();
                }
                else ciclo5s = false;



            }


            //do some work
            //SystemClock.sleep(4000L);



            //verificação do watchdog
            //excepções são o passo 3 onde fica à espera do input do utilizador e
            //e os passos 21 e 22 que normalmente acabam sempre no 22
            if ((passo == passoanterior) && (passo!=3) && (passo<=20)) watchdog++;
            else watchdog = 0;

            if (watchdog > 200) {
                if (debugMode) tostax("Watchdog expired");
                return null;
            }
            //grava o passo actual
            passoanterior = passo;

            //verificação de pausa
            if (PAUSAMAIN && passo!=3) detectapausa++;
            else detectapausa = 0;
            //quando detecta pausa pode ter 2 comportamentos
            //se background mode ligado então espera mais tempo
            if (detectapausa>50 && backGroundMode) {
                //liberta recursos CPU

                try { if (wakeLock.isHeld()) wakeLock.release(); }
                catch (Exception x) { if (debugMode) tostax("exception wakelock.release:"+x); }
                //espera

                for (int i=0; i<500 && !isCancelled();i++ ){
                    SystemClock.sleep(10L);
                }

                //pede recursos CPU
                try { wakeLock.acquire(); }
                catch (Exception y) { if (debugMode) tostax("exception wakelock.aquire:"+y); }
            }
            //se background mode desligado então cancela a tarefa
            if (detectapausa>20 && !backGroundMode) return null;


        }



        if (debugMode) tostax("BTELM task finishing");
        return null;
    }


    //****************************************************************************************
    // Polling, see KangooSignals
    //****************************************************************************************

    private static boolean isReady() {
        return mmSocket2 != null && mmSocket2.isConnected() && READYtoRW2;
    }

    private static Set<KangooSignals.Cycle> dueCycles(boolean second, boolean fiveSeconds,
                                                      boolean tenSeconds, boolean minute) {
        Set<KangooSignals.Cycle> due = EnumSet.of(KangooSignals.Cycle.ALWAYS);
        if (second) due.add(KangooSignals.Cycle.SECOND);
        if (fiveSeconds) due.add(KangooSignals.Cycle.FIVE_SECONDS);
        if (tenSeconds) due.add(KangooSignals.Cycle.TEN_SECONDS);
        if (minute) due.add(KangooSignals.Cycle.MINUTE);
        return due;
    }

    private void readBroadcastFrames(Set<KangooSignals.Cycle> due) {

        //without 1F8 the bus is still active if there is 42E, e.g. while charging
        boolean active = readFrame(KangooSignals.MOTOR);
        boolean chargerRead = false;
        if (!active) {
            active = readFrame(KangooSignals.CHARGER);
            chargerRead = true;
        }

        //the icon: 1 = yellow, only the ELM327 answers, 2 = green, the car as well
        int state = active ? 2 : 1;
        if (ELMREADY2 != state) {
            ELMREADY2 = state;
            publishProgress(1, state);
        }
        if (!active) return;

        for (KangooSignals.Frame frame : KangooSignals.FRAMES) {
            if (isCancelled()) return;
            if (frame == KangooSignals.MOTOR || !due.contains(frame.cycle)) continue;
            if (frame == KangooSignals.CHARGER && chargerRead) continue;
            //the high speed mode leaves out all that is not needed for the power
            if (hsm && frame != KangooSignals.ENERGY) continue;
            refreshSpeed();
            readFrame(frame);
        }
    }

    //returns whether the frame was received
    private boolean readFrame(KangooSignals.Frame frame) {
        String line = getfreeframe(frame.id, 200, frame.periodMillis, frame.minBytes * 2);
        //the line may also be a message of the ELM327
        if (line == null || processalinha(line, 0, 0, false) == Long.MAX_VALUE) return false;
        publishFrame(frame, line);
        return true;
    }

    void publishFrame(KangooSignals.Frame frame, String line) {
        //the time to full charge has no valid value while the car is not charging
        if (frame == KangooSignals.DASHBOARD) charging = false;

        for (KangooSignals.FrameSignal signal : frame.signals) {
            long value = processalinha(line, signal.firstBit, signal.lastBit, false);
            if (value == Long.MAX_VALUE || !signal.isValid(value)) continue;
            if (signal.index == KangooSignals.Index.TIME_TO_FULL_CHARGE) {
                charging = KangooSignals.isCharging((int) value);
            }
            publishProgress(signal.index + KangooSignals.EVENT_OFFSET, (int) value);
        }
    }

    private void sendRequests(Set<KangooSignals.Cycle> due) {
        for (KangooSignals.Request request : KangooSignals.REQUESTS) {
            if (isCancelled() || !isReady()) return;
            if (!due.contains(request.cycle)) continue;
            //the high speed mode only reads the fast values, and the battery while charging
            if (hsm && request.cycle != KangooSignals.Cycle.ALWAYS
                    && !(charging && request == KangooSignals.BATTERY_MAIN)) continue;

            if (request.cycle != KangooSignals.Cycle.ALWAYS) refreshSpeed();
            send(request);
        }

        //without a log nobody would see the answers
        if (trafficLog == null || hsm) return;
        for (KangooSignals.Request request : KangooSignals.LOGGED_ONLY) {
            if (isCancelled() || !isReady()) return;
            if (!due.contains(request.cycle)) continue;
            refreshSpeed();
            send(request);
        }
    }

    private void send(KangooSignals.Request request) {
        if (request == KangooSignals.SPEED) speedReadAt = System.nanoTime();
        String frames = getisoframe(request.ecu.requestId, request.ecu.responseId, request.data,
                200, request.minFrames());
        request.decode(frames, publisher);
    }

    //Between the slower requests, so that the speed and the needle do not have to wait for all of them. The
    //kickdown is just as short-lived and comes from the same ECU as the speed. The current needs a change of
    //the ECU and back, so it takes turns with the eco mode.
    private void refreshSpeed() {
        if (isCancelled() || !isReady()) return;
        if (System.nanoTime() - speedReadAt < speedIntervalMillis() * 1000000L) return;
        send(KangooSignals.SPEED);
        send(KangooSignals.KICK_DOWN);
        currentIsDue = !currentIsDue;
        send(currentIsDue ? KangooSignals.ECO_MODE : KangooSignals.POWER_TRAIN_CURRENT);
        //otherwise the screen shows old values until the end of a long cycle, first those of the last connection
        if (ELMREADY2 == 2) publishProgress(3, 0);
    }

    //with a slow adapter less than one second would leave too little time for all other values
    long speedIntervalMillis() {
        return 1000L;
    }

    //whether an answer like "ELM327 v1.5" has at least this version
    static boolean isVersion(String answer, int minMajor, int minMinor) {
        Matcher version = Pattern.compile("v(\\d{1,3})\\.(\\d{1,3})", Pattern.CASE_INSENSITIVE).matcher(answer);
        if (!version.find()) return false;
        int major = Integer.parseInt(version.group(1));
        return major > minMajor || major == minMajor && Integer.parseInt(version.group(2)) >= minMinor;
    }


    //one transport per connection attempt, not connected yet
    ElmTransport createTransport() throws IOException {
        //its traffic is already in a file
        if (simulation && replayFile != null) return replayTransport(replayFile);
        ElmTransport transport;
        if (simulation) transport = new SimulatedElmTransport();
        else if (wlan) {
            ElmConnection connection = ElmConnection.load(mContext);
            transport = new WlanElmTransport(WlanElmTransport.findWlan(mContext), connection.host, connection.port);
        }
        else transport = new BluetoothElmTransport(mBluetoothAdapter2.getRemoteDevice(bluetoothDeviceAddress2));
        if (trafficLog == null && ElmTrafficLog.isEnabled(mContext)) startTrafficLog();
        return trafficLog == null ? transport : new LoggingElmTransport(transport, trafficLog);
    }

    private ElmTransport replayTransport(File file) throws IOException {
        try {
            return new ReplayElmTransport(ElmSimulation.load(file));
        }
        catch (IOException e) {
            tostax(mContext.getString(R.string.replay_unreadable));
            throw e;
        }
    }

    private void startTrafficLog() {
        try {
            //null if the storage is not available
            File directory = mContext.getExternalFilesDir(ElmTrafficLog.DIRECTORY);
            if (directory == null) return;
            ElmTrafficLog log = ElmTrafficLog.create(directory, simulation ? "simulation-" : "elm-");
            log.note(mContext.getString(R.string.app_name) + " " + BuildConfig.VERSION_NAME
                    + ", Android " + Build.VERSION.RELEASE + ", " + Build.MODEL
                    + (simulation ? ", SIMULATION" : wlan ? ", WLAN" : ", Bluetooth"));
            trafficLog = log;
        }
        catch (IOException e) {
            Log.w("ElmTrafficLog", "No log", e);
        }
    }


    private void onProgressUpdate(int indice, int dado) {

        //coloca valores no bus
        MyBus.getInstance().post(new BTELMTaskResultEvent(indice, dado));

    }



    private void onPostExecute() {

        MyBus.getInstance().post(new BTELMTaskResultEvent(1, 0)); //actualiza icone para vermelho

        // desactivar os listeners
        try {
            if (!simulation && !wlan) mContext.unregisterReceiver(mReceiver3);
            if (!simulation && !wlan) mContext.unregisterReceiver(mReceiver4);
            if (debugMode) tostax("Desligados listeners");
        }
        catch (Exception e) {
            if (debugMode) tostax("exception ao unregisterreceivers no postexecute");
        }

        try {
            mmSocket2.close();
        }
        catch (Exception e2) {
            if (debugMode) tostax("Tried to close socket after task complete with no success");
            e2.printStackTrace();
        }

        try { if (wakeLock.isHeld()) wakeLock.release(); }
        catch (Exception x) { if (debugMode) tostax("exception wakelock.release:" + x); }




        if (debugMode) tostax("Asynctask complete");

        //informa main que completou
        MyBus.getInstance().post(new BTELMTaskResultEvent(2,5));
        //desliga-se do bus
        MyBus.getInstance().unregister(this);



    }



    private void onCancelled() {


        MyBus.getInstance().post(new BTELMTaskResultEvent(1, 0)); //actualiza icone para vermelho



        // desactivar os listeners
        try {
            if (!simulation && !wlan) mContext.unregisterReceiver(mReceiver3);
            if (!simulation && !wlan) mContext.unregisterReceiver(mReceiver4);
            if (debugMode) tostax("Desligados listeners");
        }
        catch (Exception e) {
            if (debugMode) tostax("exception ao unregisterreceivers no oncancelled");
        }

        try {
            mmSocket2.close();
        }
        catch (Exception e2) {
            if (debugMode) tostax("Tried to close socket after task canceled with no success");
            e2.printStackTrace();
        }

        try { if (wakeLock.isHeld()) wakeLock.release(); }
        catch (Exception x) { if (debugMode) tostax("exception wakelock.release:"+x); }




        if (debugMode) tostax("Asynctask canceled");

        //informa main que foi cancelada
        MyBus.getInstance().post(new BTELMTaskResultEvent(2,4));
        //desliga-se do bus
        MyBus.getInstance().unregister(this);

    }


    void tostax(String mensagem) {

        if (trafficLog != null) trafficLog.note(mensagem);
        mToastHandler.showToast(mensagem, Toast.LENGTH_SHORT);
    }

    void tostalongax(String mensagem) {

        if (trafficLog != null) trafficLog.note(mensagem);
        mToastHandler.showToast(mensagem, Toast.LENGTH_LONG);
    }

    private void recebereventospage1 (Page1TaskResultEvent comando) {
        if (comando.getResult()==1) {
            if (debugMode) tostax("Asynctaskelm recebeu comando 1 da page 1");

        }

    }



    private void recebereventospage2 (Page2TaskResultEvent comando) {

        /*
        if (comando.getResult()==3010) {
            if (debugMode) tostax("Asynctaskelm recebeu comando hsm da page 2");

            hsm=true;
            //tostax("HSM on");

        }

        if (comando.getResult()==3011) {
            if (debugMode) tostax("Asynctaskelm recebeu comando hsm OFF da page 2");

            hsm=false;
            //tostax("HSM off");

        }
        */



    }




    private void recebereventosmain (MainTaskResultEvent comando) {
        if (comando.getResult()==3) {
            if (debugMode) tostax("Asynctaskelm recebeu bluetooth ligado do main");
            USERLIGOUBT = true;
        }

        if (comando.getResult()==4) {
            if (debugMode) tostax("Asynctaskelm recebeu bluetooth recusado do main");
            USERRECUSOU = true;
        }


        if (comando.getResult()==6) {
            if (debugMode) tostax("Asynctaskelm recebeu hsm on");
            hsm = true;
        }


        if (comando.getResult()==7) {
            if (debugMode) tostax("Asynctaskelm recebeu hsm off");
            hsm = false;
        }







    }

    //Listen for bluetooth adapter changes
    private final BroadcastReceiver mReceiver3 = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            final String action = intent.getAction();

            if (action.equals(BluetoothAdapter.ACTION_STATE_CHANGED)) {
                final int state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE,
                        BluetoothAdapter.ERROR);
                switch (state) {

                    //Se o bluetooth foi desligado
                    /*
                    case BluetoothAdapter.STATE_OFF:

                        break;
                    */
                    case BluetoothAdapter.STATE_TURNING_OFF:
                        BTREQ2 = false;
                        BTON2 = false;
                        BTSOCKET2 = false;
                        tostalongax(mContext.getString(R.string.bt_turned_off));
                        MyBus.getInstance().post(new BTELMTaskResultEvent(1, 0)); //actualiza icone para vermelho
                        break;


                    /*
                    case BluetoothAdapter.STATE_ON:

                        break;
                    case BluetoothAdapter.STATE_TURNING_ON:

                        break;
                        */
                }
            }
        }

    };

    //The BroadcastReceiver that listens for bluetooth disconnection
    private final BroadcastReceiver mReceiver4 = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();

            //another device, for example a second adapter or a headset
            BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            if (device != null && bluetoothDeviceAddress2 != null
                    && !bluetoothDeviceAddress2.equals(device.getAddress())) return;

            if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)) {
                //Device has disconnected
                BTSOCKET2 = false;
                // inform user
                MyBus.getInstance().post(new BTELMTaskResultEvent(1, 0)); //actualiza icone para vermelho
                tostalongax(mContext.getString(R.string.bt_conn_lost));
                SystemClock.sleep(2000L);
                if (!PAUSAMAIN) tostalongax(mContext.getString(R.string.click_retry));

                //finaliza a tarefa
                cancel();




                //try to close the socket


                try {
                    mmSocket2.close();
                }
                catch (Exception e2) {
                    if (debugMode) tostax("Tried to close socket after lost connection with no success");
                    e2.printStackTrace();
                }



            }
        }
    };




    //****************************************************************************************
    // funções para comunicação com o ELM
    //****************************************************************************************


    /**
     * Sends a command to the ELM327. Everything that goes to the car passes here, so this is where the
     * app is kept read-only: only AT commands and the UDS services 21 and 22 are let through.
     *
     * @throws IllegalArgumentException for anything else
     */
    void write(String message) {

        if (!isAllowed(message)) throw new IllegalArgumentException("Not a read request");

        try {
            if (mmSocket2.isConnected() && READYtoRW2) {
                byte[] msgBuffer = message.getBytes();
                outputStream2.write(msgBuffer);
            } else {
                if (debugMode) tostax("Write failed! Socket is closed or not ready. Tried to send:" + message);
            }
        } catch (IOException e) {
            //tosta("Error sending > " + e.getMessage());
        }
    }

    //A single command with its line end. A request has the ISO-TP length in front, 02 or 03, and may have
    //the number of expected lines behind it. The ELM327 does not send that digit to the car.
    static boolean isAllowed(String message) {
        if (!message.endsWith("\r")) return false;
        String command = message.substring(0, message.length() - 1);
        if (command.matches("at[0-9A-Za-z]+")) return true;
        if (command.length() % 2 != 0 && command.matches(".*[1-9A-F]")) {
            command = command.substring(0, command.length() - 1);
        }
        if (command.length() < 2 || !UdsResponse.isReadRequest(command.substring(2))) return false;
        return command.startsWith(isoLength(command.substring(2)));
    }

    //the ISO-TP length byte of a request, which always fits into a single frame
    private static String isoLength(String request) {
        return "0" + request.length() / 2;
    }

    // write a message to the output stream
    private void write0() {
        try {
            if (mmSocket2.isConnected() && READYtoRW2) {
                byte zero = 0x00;
                outputStream2.write(zero);
            } else {
                if (debugMode) tostax("Write failed! Socket is closed or not ready. Tried to send 0x00");
            }
        }
        catch (Exception e) {
            //tosta("Error sending > " + e.getMessage());
        }
    }


    private int read() {

        try {
            if (mmSocket2.isConnected() && READYtoRW2)
                return inputStream2.read();
            else
                return -1;
        }
        catch (Exception e) {
            return -1;
        }
    }

    private int available() throws IOException {

        try {
            if (mmSocket2.isConnected() && READYtoRW2)
                return inputStream2.available();
            else
                return 0;
        }
        catch (Exception e) {
            if (debugMode) tostax("IOException getting available bytes from ELM");
            return 0;
        }
    }



    //função esperatexto
    private boolean esperatexto (long timeout, String texto) {

        //WLAN delays single answers by some 100 ms
        if (wlan) timeout = Math.max(timeout, 1000L);

        boolean parar = false;
        String readBuffer = "";
        boolean encontrou = false;

        long start = Calendar.getInstance().getTimeInMillis();

        while (!parar) {
            try {
                //Se houver dados em espera para leitura
                if (available() > 0) {
                    //ler um byte e converter para int
                    int data = read();
                    if (data == -1) return false;
                    // convert it to a character
                    char ch = (char) data;
                    //if (ch == '\r') ch = '§';
                    //if (ch == '\n') ch = '£';
                    // add it to the readBuffer
                    readBuffer += ch;
                }

            }
            catch (IOException e) {
                if (debugMode) tostax("IOException reading from ELM");
            }

            if (readBuffer.toLowerCase().contains(texto.toLowerCase())) {
                parar = true;
                encontrou = true;
            }
            if (Calendar.getInstance().getTimeInMillis() - start >= timeout) {
                parar = true;
                //tosta("timeout esperando:" + texto);
            }

        }

        return encontrou;

    }

    //the answer to a reset, empty if there is none
    private String readVersion(long timeout) {
        if (wlan) {
            //the lines may come with a delay in between
            String answer = readUntilPrompt(2000L, 4000L);
            return answer == null ? "" : answer;
        }
        return esperalinha(timeout) + esperalinha(100) + esperalinha(100) + esperalinha(100) + esperalinha(100);
    }

    //função flush com retorno de numero de bytes limpos

    private int flushbytes (long timeout) {

        boolean parar = false;
        int contagem = 0;

        long start = Calendar.getInstance().getTimeInMillis();

        while (!parar) {
            try {
                //Se houver dados em espera para leitura
                if (available() > 0) {
                    //ler um byte e converter para int
                    int data = read();
                    //tosta("Flushed:"+data);
                    contagem++;
                }

            }
            catch (IOException e) {
                if (debugMode) tostax("IOException reading from ELM");
            }

            if (Calendar.getInstance().getTimeInMillis() - start >= timeout) parar = true;

        }

        return contagem;

    }


    //função esperalinha


    private String esperalinha (long timeout) {

        boolean parar = false;
        String readBuffer = "";

        long start = Calendar.getInstance().getTimeInMillis();

        while (!parar) {
            try {
                //Se houver dados em espera para leitura
                if (available() > 0) {
                    //ler um byte e converter para int
                    int data = read();
                    if (data == -1) return "";
                    // convert it to a character
                    char ch = (char) data;
                    if (ch == '\r') ch = '§';
                    //if (ch == '\n') ch = '£';
                    // add it to the readBuffer
                    readBuffer += ch;
                }

            }
            catch (IOException e) {
                if (debugMode) tostax("IOException reading from ELM");
            }

            if (readBuffer.contains("§")) {
                //if (readBuffer.contains("\r")) {
                parar = true;
            }

            if (Calendar.getInstance().getTimeInMillis() - start >= timeout) parar = true;

        }

        return readBuffer;

    }


    //função para obter um free frame

    private String getfreeframe(String pid, int timeout, int period, int minimocaracteres) {

        boolean ultimavalida;
        String resposta;

        drain();

        //escolher filtro
        receiveFilter = null;
        write("atcra"+pid+"\r");
        ultimavalida = (esperatexto(timeout, "OK\r\r>")) ;
        if (ultimavalida) receiveFilter = pid;

        //ligar monitor
        write("atma\r");
        //obter resposta, esperar de acordo com a periodicidade do ID
        resposta = esperalinha(period*2);
        //parar monitor
        write0();
        if (wlan && !resposta.endsWith("§")) {
            //the frame may still be on its way, it comes before "STOPPED"
            String rest = readUntilStopped();
            if (rest == null) return null;
            resposta += rest;
        }
        else ultimavalida = ultimavalida && (esperatexto(timeout, "STOPPED\r\r>")) ; //tosta("STOPPED OK");
        //tosta("flushed after stop:" + flushbytes(500));

        //se não válido até aqui retorna null
        if (!ultimavalida) return null;

        //retirar o fim de linha
        resposta = resposta.replace("§", "");

        //se o numero minimo de caracteres não for satisfeito retorna null
        if ((resposta.length() < minimocaracteres)) return null;

        //se tudo correu bem retorna
        return resposta;

    }


    //The rest of the first line after the end of the monitor mode. Empty if there was no complete frame,
    //null if the ELM327 did not stop.
    private String readUntilStopped() {
        StringBuilder text = new StringBuilder();
        long start = Calendar.getInstance().getTimeInMillis();
        while (text.indexOf("STOPPED\r\r>") == -1) {
            if (Calendar.getInstance().getTimeInMillis() - start >= 1000L) return null;
            try {
                if (available() > 0) {
                    int data = read();
                    if (data == -1) return null;
                    text.append((char) data);
                }
            }
            catch (IOException e) {
                if (debugMode) tostax("IOException reading from ELM");
            }
        }
        String line = text.substring(0, text.indexOf("\r"));
        return line.contains("STOPPED") ? "" : line;
    }


    //Extracts a field of a line of at most 8 bytes in hex. The bits count from the left, stopbit is
    //included. Returns Long.MAX_VALUE if the line is not valid.
    long processalinha(String input, int startbit, int stopbit, boolean signed) {

        if (!input.matches("[0-9A-Fa-f]{1,16}")) {
            if (debugMode) tostax("Not a hex line:" + input);
            return Long.MAX_VALUE;
        }
        long value = Long.parseUnsignedLong(input, 16);

        int bits = stopbit - startbit + 1;
        value = value >>> (input.length() * 4 - stopbit - 1);
        value = value & ((1L << bits) - 1);

        //extend the sign
        if (signed) value = value << (64 - bits) >> (64 - bits);

        return value;
    }


    //discards what is left of an earlier answer, without waiting
    private void drain() {
        try {
            while (available() > 0 && read() != -1);
        }
        catch (IOException e) {
            if (debugMode) tostax("IOException reading from ELM");
        }
    }


    /**
     * Sends a read request.
     *
     * @param pid       CAN id of the request
     * @param rpid      CAN id of the response
     * @param request   service and identifier
     * @param timeout   for each AT command, in ms
     * @param minFrames least number of lines of a valid answer
     * @return the lines of the answer without separators, for UdsResponse.parse(). It may also be a
     * message of the ELM327. Null if there was no complete answer.
     * @throws IllegalArgumentException if the service is not 21 or 22, nothing is sent then
     */
    String getisoframe(String pid, String rpid, String request, int timeout, int minFrames) {

        if (!UdsResponse.isReadRequest(request)) throw new IllegalArgumentException("Not a read request");

        drain();

        //receive filter, request header and header of the flow control, which only long answers need
        if (commonFilter && !COMMON_FILTER.equals(receiveFilter)) {
            if (setElm("atcra" + COMMON_FILTER, timeout)) receiveFilter = COMMON_FILTER;
            else commonFilter = false;
        }
        if (!commonFilter && !rpid.equals(receiveFilter)) {
            if (!setElm("atcra" + rpid, timeout)) return null;
            receiveFilter = rpid;
        }
        if (!pid.equals(requestHeader)) {
            if (!setElm("atsh" + pid, timeout)) return null;
            requestHeader = pid;
        }
        if (minFrames > 1 && !pid.equals(flowControlHeader)) {
            if (!setElm("atfcsh" + pid, timeout)) return null;
            flowControlHeader = pid;
        }

        String command = isoLength(request) + request;
        String key = pid + request;
        Integer lines = lineCountFailures < MAX_LINE_COUNT_FAILURES ? answerLines.get(key) : null;
        if (lines != null) command += String.format(Locale.US, "%X", lines);
        String answer = ask(command, minFrames);

        if (lines != null) {
            if (isAnswer(answer, request)) lineCountFailures = 0;
            else {
                //is it the number or the car?
                answerLines.remove(key);
                answer = ask(command.substring(0, command.length() - 1), minFrames);
                if (isAnswer(answer, request)) lineCountFailures++;
            }
        }
        int received = UdsResponse.completeLines(answer, request);
        if (received > 0 && received <= MAX_ANSWER_LINES) answerLines.put(key, received);

        //the ELM327 may have been reset, for example by a drop of the voltage
        if (answer == null || !answer.matches("[0-9A-Fa-f]+")) forgetElmSettings();

        if (commonFilter) {
            if (isAnswer(answer, request)) commonFilterFailures = 0;
            else if (++commonFilterFailures >= MAX_COMMON_FILTER_FAILURES) {
                //is it the filter or the car?
                commonFilterFailures = 0;
                commonFilter = false;
                answer = getisoframe(pid, rpid, request, timeout, minFrames);
                commonFilter = !isAnswer(answer, request);
            }
        }
        return answer;
    }

    //a complete positive or a negative response
    private static boolean isAnswer(String frames, String request) {
        return UdsResponse.completeLines(frames, request) > 0
                || frames != null && frames.matches("037F" + request.substring(0, 2) + "[0-9A-F]*");
    }

    private String ask(String command, int minFrames) {
        write(command + "\r");
        String answer = readUntilPrompt(1500L, 1500L + minFrames * 1000L);

        //flush the rest
        flushbytes(20);
        return answer;
    }

    private boolean setElm(String command, int timeout) {
        write(command + "\r");
        if (esperatexto(timeout, "OK\r\r>")) return true;
        //a late OK must not be taken for that of the next command
        flushbytes(timeout);
        forgetElmSettings();
        return false;
    }

    private void forgetElmSettings() {
        receiveFilter = null;
        requestHeader = null;
        flowControlHeader = null;
    }

    //Reads any number of lines up to the prompt and joins them. Returns null if there is nothing for
    //idleTimeout or no prompt within the total time.
    private String readUntilPrompt(long idleTimeout, long totalTimeout) {

        StringBuilder lines = new StringBuilder();
        long start = Calendar.getInstance().getTimeInMillis();
        long last = start;

        while (!isCancelled()) {
            long now = Calendar.getInstance().getTimeInMillis();
            try {
                if (available() > 0) {
                    int data = read();
                    if (data == -1) return null;
                    if (data == '>') return lines.toString();
                    if (data != '\r' && data != '\n' && data != 0) lines.append((char) data);
                    last = now;
                }
            }
            catch (IOException e) {
                if (debugMode) tostax("IOException reading from ELM");
            }
            if (now - last >= idleTimeout || now - start >= totalTimeout) return null;
        }
        return null;
    }

}
