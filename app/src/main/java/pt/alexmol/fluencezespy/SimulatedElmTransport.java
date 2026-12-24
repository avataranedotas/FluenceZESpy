package pt.alexmol.fluencezespy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Locale;

/**
 * SIMULATION: an ELM327 v1.5 in a car, without Bluetooth and without a car. It answers the AT
 * commands, the broadcast frames and the diagnostic requests of docs/signals-kangoo.md with synthetic
 * data of a Kangoo ZE with the 22 kWh battery. The car refuses other requests with a negative
 * response. The ELM327 answers "?" to an unknown command and "NO DATA" if there is no such ECU.
 *
 * The car drives for two minutes, then it charges for one minute, and so on.
 *
 * Uses no Android classes, so that it also runs in the unit tests.
 */
class SimulatedElmTransport implements ElmTransport {

    private static final int FRAME_PERIOD = 100;

    private final int connectMillis;
    private final int latencyMillis;
    private final long startMillis = System.currentTimeMillis();

    //all below guarded by this
    private boolean connected = false;
    private boolean closed = false;
    private final StringBuilder command = new StringBuilder();
    private final ArrayDeque<Integer> output = new ArrayDeque<Integer>();
    private long outputReadyAt = 0;
    private boolean echo = true;
    private String filter = "";         //receive filter, atcra
    private String header = "";         //request id, atsh
    private boolean monitoring = false; //atma
    private long nextFrameAt = 0;

    SimulatedElmTransport() {
        this(500, 10);
    }

    SimulatedElmTransport(int connectMillis, int latencyMillis) {
        this.connectMillis = connectMillis;
        this.latencyMillis = latencyMillis;
    }


    //****************************************************************************************
    // ElmTransport
    //****************************************************************************************

    @Override
    public synchronized void connect() throws IOException {
        long end = System.currentTimeMillis() + connectMillis;
        long left;
        try {
            while (!closed && (left = end - System.currentTimeMillis()) > 0) wait(left);
        }
        catch (InterruptedException e) {
            throw new IOException("Interrupted");
        }
        if (closed) throw new IOException("Closed");
        connected = true;
    }

    @Override
    public synchronized boolean isConnected() {
        return connected;
    }

    @Override
    public synchronized void close() {
        closed = true;
        connected = false;
        notifyAll();
    }

    @Override
    public InputStream getInputStream() {
        return new InputStream() {
            @Override
            public int available() throws IOException {
                return bytesAvailable();
            }

            //the app only reads what is available, so this never has to block
            @Override
            public int read() throws IOException {
                return readByte();
            }
        };
    }

    @Override
    public OutputStream getOutputStream() {
        return new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                receive((char) (b & 0xFF));
            }
        };
    }

    private synchronized int bytesAvailable() throws IOException {
        checkConnected();
        long now = System.currentTimeMillis();

        if (monitoring && now >= nextFrameAt) {
            nextFrameAt = now + FRAME_PERIOD;
            String frame = broadcastFrame(filter);
            if (frame != null) send(frame + "\r");
        }
        return now >= outputReadyAt ? output.size() : 0;
    }

    private synchronized int readByte() throws IOException {
        checkConnected();
        Integer next = output.poll();
        return next == null ? -1 : next;
    }

    private void checkConnected() throws IOException {
        if (!connected) throw new IOException("Not connected");
    }

    private void send(String text) {
        for (byte b : text.getBytes(StandardCharsets.US_ASCII)) output.add(b & 0xFF);
    }


    //****************************************************************************************
    // ELM327
    //****************************************************************************************

    private synchronized void receive(char c) throws IOException {
        checkConnected();

        if (output.isEmpty()) outputReadyAt = System.currentTimeMillis() + latencyMillis;

        //any character ends the monitor mode and is discarded
        if (monitoring) {
            monitoring = false;
            send("STOPPED\r\r>");
            return;
        }

        //0x00 is ignored
        if (c == 0) return;

        if (c != '\r') {
            command.append(c);
            return;
        }

        String text = command.toString();
        command.setLength(0);
        if (echo) send(text + "\r");
        send(answer(text));
    }

    //the complete answer to a command, including the prompt
    //package private, so that the tests can simulate a different ELM327
    String answer(String text) {

        String cmd = text.toUpperCase(Locale.US);

        if (!cmd.startsWith("AT")) return diagnosticAnswer(cmd);
        cmd = cmd.substring(2);

        if (cmd.equals("WS") || cmd.equals("Z")) {
            echo = true;
            return "\r\rELM327 v1.5\r\r>";
        }
        if (cmd.equals("MA")) {
            monitoring = true;
            nextFrameAt = System.currentTimeMillis() + latencyMillis;
            return "";
        }

        if (cmd.equals("E0")) echo = false;
        else if (cmd.startsWith("CRA")) filter = cmd.substring(3);
        else if (cmd.startsWith("SH")) header = cmd.substring(2);
        else if (!cmd.equals("S0") && !cmd.equals("SP6") && !cmd.equals("AT1") && !cmd.equals("CAF0")
                && !cmd.startsWith("FCSH") && !cmd.startsWith("FCSD") && !cmd.equals("FCSM1")) {
            return "?\r\r>";
        }
        return "OK\r\r>";
    }

    private String diagnosticAnswer(String text) {

        //the number of expected lines: the ELM327 does not wait for more and leaves out the rest
        int lines = Integer.MAX_VALUE;
        if (text.length() % 2 != 0 && text.matches(".*[1-9A-F]")) {
            lines = Character.digit(text.charAt(text.length() - 1), 16);
            text = text.substring(0, text.length() - 1);
        }
        if (!text.matches("0[1-7]([0-9A-F]{2}){1,7}")) return "?\r\r>";
        String request = text.substring(2);

        String frames = responseFrames(header, request);
        if (frames == null) return "NO DATA\r\r>";
        int end = 0;
        for (int i = 0; i < lines && end < frames.length(); i++) end = frames.indexOf('\r', end) + 1;
        return frames.substring(0, end) + "\r>";
    }

    //the CAN frames, each with a \r at its end. Null if there is no such ECU.
    //package private, so that a recorded car can answer instead
    String responseFrames(String header, String request) {
        byte[] response;
        if (header.equals("79B") && passes("7BB")) response = batteryResponse(request);
        else if (header.equals("7E4") && passes("7EC")) response = vehicleResponse(request);
        else if (header.equals("75A") && passes("77E")) response = inverterResponse(request);
        else return null;
        return response == null ? refusalFrames(request) : isoFrames(response);
    }

    static String refusalFrames(String request) {
        return isoFrames(refusal(request));
    }

    //an X in the filter stands for any digit
    private boolean passes(String id) {
        return id.matches(filter.replace('X', '.'));
    }

    //only the services 21 and 22 are supported
    private static byte[] refusal(String request) {
        int service = Integer.parseInt(request.substring(0, 2), 16);
        int reason = service == 0x21 || service == 0x22 ? 0x31 : 0x11;
        return new byte[]{0x7F, (byte) service, (byte) reason};
    }

    //ISO-TP: a single frame, or a first frame and consecutive ones. The last frame is filled up with AA.
    private static String isoFrames(byte[] response) {

        StringBuilder text = new StringBuilder();
        int position;
        if (response.length <= 7) {
            text.append(String.format(Locale.US, "%02X", response.length));
            position = appendBytes(text, response, 0, 7);
        }
        else {
            text.append(String.format(Locale.US, "1%03X", response.length));
            position = appendBytes(text, response, 0, 6);
        }
        text.append('\r');

        for (int i = 1; position < response.length; i++) {
            text.append(String.format(Locale.US, "2%X", i % 16));
            position = appendBytes(text, response, position, 7);
            text.append('\r');
        }
        return text.toString();
    }

    private static int appendBytes(StringBuilder text, byte[] response, int position, int count) {
        for (int i = position; i < position + count; i++) {
            text.append(String.format(Locale.US, "%02X", i < response.length ? response[i] : (byte) 0xAA));
        }
        return position + count;
    }


    //****************************************************************************************
    // State of the car
    //****************************************************************************************

    //time since the start of the simulation, package private for the tests
    long elapsedMillis() {
        return System.currentTimeMillis() - startMillis;
    }

    private double seconds() {
        return elapsedMillis() / 1000.0;
    }

    //within the cycle of driving and charging
    private double cycleSeconds() {
        return seconds() % 180.0;
    }

    private boolean charging() {
        return cycleSeconds() >= 120.0;
    }

    private boolean ecoMode() {
        return !charging() && cycleSeconds() >= 60.0;
    }

    //accelerates and brakes between 0 and 100 km/h within 40 seconds
    private double speed() {
        return charging() ? 0.0 : 50.0 - 50.0 * Math.cos(cycleSeconds() * Math.PI / 20.0);
    }

    //km since the start, the integral of speed()
    private double distance() {
        double driven = Math.min(cycleSeconds(), 120.0);
        double complete = Math.floor(seconds() / 180.0) * 120.0;
        return (50.0 * (complete + driven) - 1000.0 / Math.PI * Math.sin(driven * Math.PI / 20.0)) / 3600.0;
    }

    //kW, positive when the battery is discharged. On average 16 kWh/100 km
    private double power() {
        if (charging()) return -3.5;
        return Math.max(-25.0, 35.0 * Math.sin(cycleSeconds() * Math.PI / 20.0) + speed() * 0.16);
    }

    private double packVoltage() {
        return 380.0 - power() * 0.2;
    }

    private double current() {
        return power() * 1000.0 / packVoltage();
    }

    //kWh used by driving since the start
    private double energyUsed() {
        return distance() * 0.16;
    }

    private double energyCharged() {
        double charged = Math.floor(seconds() / 180.0) * 60.0 + Math.max(0.0, cycleSeconds() - 120.0);
        return charged * 3.5 / 3600.0;
    }

    //percent. The battery has 60 Ah, which is about 21.6 kWh
    private double soc() {
        return Math.max(20.0, 72.0 - (energyUsed() - energyCharged()) / 0.216);
    }

    private double availableEnergy() {
        return soc() * 0.216;
    }

    //index 0 to 95, mV. A small spread around the mean and one weak cell.
    private int cellVoltage(int cell) {
        int voltage = (int) (packVoltage() * 1000.0 / 96.0) + (cell * 7) % 11 - 5;
        return cell == 22 ? voltage - 40 : voltage;
    }

    private int highestCell() {
        int highest = 0;
        for (int i = 0; i < 96; i++) highest = Math.max(highest, cellVoltage(i));
        return highest;
    }

    private int lowestCell() {
        int lowest = Integer.MAX_VALUE;
        for (int i = 0; i < 96; i++) lowest = Math.min(lowest, cellVoltage(i));
        return lowest;
    }


    //****************************************************************************************
    // Broadcast frames
    //****************************************************************************************

    //null if there is no frame with this id
    String broadcastFrame(String id) {

        switch (id) {
            case "1F8":
                return new Frame().set(40, 50, motorSpeed()).toHex();
            case "42E":
                return new Frame()
                        .set(18, 19, 1)                             //battery ok
                        .set(38, 43, charging() ? 16 : 0)           //EVSE current
                        .toHex();
            case "427":
                return new Frame().set(48, 57, (long) (availableEnergy() * 10.0)).toHex();
            case "654":
                return new Frame()
                        .set(25, 31, (long) soc())
                        .set(32, 41, charging() ? minutesToFull() : 1023)
                        .set(42, 51, (long) (availableEnergy() / 0.16))
                        .set(52, 61, 160)                           //average kWh/100km x10
                        .toHex();
            case "1FD":
                return new Frame().set(0, 7, 60).toHex();           //load of the DC/DC converter
            default:
                return null;
        }
    }

    //10 rpm, 75 rpm for each km/h
    private long motorSpeed() {
        return Math.round(speed() * 7.5);
    }

    private long minutesToFull() {
        return Math.max(1, Math.round((100.0 - soc()) * 0.216 / 3.5 * 60.0));
    }

    //8 bytes. The bits are numbered as in processalinha(), bit 0 is the leftmost one
    private static class Frame {
        private long bits = 0;

        Frame set(int startbit, int stopbit, long value) {
            long mask = (1L << (stopbit - startbit + 1)) - 1;
            bits |= (value & mask) << (63 - stopbit);
            return this;
        }

        String toHex() {
            return String.format(Locale.US, "%016X", bits);
        }
    }


    //****************************************************************************************
    // Diagnostic responses, null if the request is not known
    //****************************************************************************************

    //battery controller (LBC), 79B/7BB
    private byte[] batteryResponse(String request) {

        switch (request) {
            case "2101":
                return new Response(request, 53)
                        .put(9, 4, Math.round(current() * -1000.0))     //mA, negative when discharged
                        .put(25, 2, 2200)                               //possible input power, 10 W
                        .put(27, 2, 6500)                               //possible output power, 10 W
                        .put(29, 2, Math.round(packVoltage() * 100.0))
                        .put(31, 2, 14250)                              //12 V battery, mV
                        .put(35, 2, 90)                                 //internal resistance, mOhm
                        .put(39, 4, Math.round(soc() * 10000.0))
                        .put(43, 4, 600000)                             //60 Ah
                        .put(49, 2, 36)                                 //maximum charging power, 0.1 kW
                        .bytes();
            case "2103":
                return new Response(request, 35)
                        .put(7, 2, 214)                                 //temperature x10
                        .put(13, 2, highestCell())
                        .put(15, 2, lowestCell())
                        .bytes();
            case "2104":
                return new Response(request, 16)
                        .put(5, 1, 21)                                  //four sensors
                        .put(8, 1, 22)
                        .put(11, 1, 23)
                        .put(14, 1, 20)
                        .put(15, 1, 20)                                 //minimum
                        .bytes();
            case "2107":
                //low half of each byte: shunts of four cells
                Response shunts = new Response(request, 26);
                for (int i = 0; i < 24; i += 3) shunts.put(3 + i, 1, 0x05);
                return shunts.bytes();
            case "2141":
                return cells(request, 126, 0, 62);
            case "2142":
                return cells(request, 74, 62, 34);
            case "2161":
                return new Response(request, 24)
                        .put(3, 2, 1250)                                //degradation x100: resistance, capacity
                        .put(5, 2, 1500)
                        .put(11, 1, 170)                                //health x2
                        .put(12, 4, 45650)                              //mileage of the battery
                        .put(16, 4, 8200)                               //kWh
                        .put(20, 2, 8500)
                        .put(22, 2, 8480)
                        .put(24, 1, 0xC0)                               //both initial values set
                        .bytes();
            case "2166":
                return new Response(request, 10)
                        .put(3, 2, 12)                                  //quick charges
                        .put(5, 2, 345)                                 //normal
                        .put(7, 2, 120)                                 //full
                        .put(9, 2, 225)                                 //partial
                        .bytes();
            case "2180":
                return new Response(request, 26)
                        .text(3, "SIM00")                               //part number
                        .put(8, 1, 1)                                   //diagnostic version
                        .text(9, "SIM")                                 //supplier
                        .text(12, "00001")                              //hardware
                        .put(17, 2, 1)                                  //software, edition, calibration
                        .put(19, 2, 2)
                        .put(21, 2, 3)
                        .bytes();
            default:
                return null;
        }
    }

    private byte[] cells(String request, int length, int first, int count) {
        Response response = new Response(request, length);
        for (int i = 0; i < count; i++) response.put(3 + 2 * i, 2, cellVoltage(first + i));
        return response.bytes();
    }

    //vehicle controller (EVC), 7E4/7EC
    private byte[] vehicleResponse(String request) {

        switch (request) {
            case "2181":        //VIN
                return new Response(request, 21).text(3, "SIMULATED00000001").bytes();
            case "22200E":      //key
                return value(request, 1, charging() ? 0 : 1);
            case "222006":      //total distance, km
                return value(request, 3, 45678 + (long) distance());
            case "22202E":      //accelerator pedal, 0.125 %
                return value(request, 2, charging() ? 0 : Math.round(Math.max(0.0, power()) * 18.0));
            case "222C2C":      //kick down, while the power is highest
                return value(request, 1, power() > 40.0 ? 1 : 0);
            case "223452":      //eco mode, in the second minute
                return value(request, 1, ecoMode() ? 1 : 0);
            case "223446":      //the same, but off during a kick down
                return value(request, 1, ecoMode() && power() <= 40.0 ? 1 : 0);
            case "22204C":      //speed limiter, then cruise control, each active and then waiting
                return value(request, 1, charging() || cycleSeconds() < 20.0 ? 0 : cycleSeconds() < 50.0 ? 1
                        : cycleSeconds() < 60.0 ? 2 : cycleSeconds() < 100.0 ? 4 : 5);
            case "222035":      //their speed, km/h
                return value(request, 1, cycleSeconds() < 60.0 ? 50 : 90);
            case "22332C":      //start refused: plug
                return value(request, 1, charging() ? 1 : 0);
            case "223375":      //the last five refusals, newest last: none, none, lever not in P, none, plug
                return value(request, 5, 0x0000040001L);
            case "222050":      //speed, 0.01 km/h
                return value(request, 2, Math.round(speed() * 100.0));
            case "223307":      //heat water temperature
                return value(request, 1, 35 + 40);
            case "22330C":      //insulation failure level
                return value(request, 1, 0);
            case "223347":      //heater power, 25 W
                return value(request, 1, 48);
            case "22336C":      //battery swaps
                return value(request, 2, 0);
            case "2233B1":      //external temperature
                return value(request, 1, 18 + 40);
            case "2233DC":      //consumed energy, Wh: total and since the last reset
                return value(request, 3, 7765000 + Math.round(energyUsed() * 1000.0));
            case "2233DD":
                return value(request, 3, 16000 + Math.round(energyUsed() * 1000.0));
            case "2233DE":      //distance since the last reset, 0.0001 km
                return value(request, 4, Math.round((100.0 + distance()) * 10000.0));
            case "2233EE":      //insulation resistance, 100 Ohm
                return value(request, 2, 5000);
            default:
                return null;
        }
    }

    //inverter and DC/DC converter (PEB), 75A/77E
    private byte[] inverterResponse(String request) {

        switch (request) {
            case "223008":      //odometer, km
                return value(request, 4, 45678 + (long) distance());
            case "22300E":      //voltage x32
                return value(request, 2, Math.round(packVoltage() * 32.0));
            case "223013":      //current of the DC/DC converter x64
                return value(request, 2, 25 * 64);
            case "223018":      //temperatures x64: DC/DC converter, inverter, stator
                return value(request, 2, 41 * 64);
            case "22302B":
                return value(request, 2, 45 * 64);
            case "22302C":
                return value(request, 2, 48 * 64);
            case "22301C":      //inverter on
                return value(request, 1, charging() ? 0 : 1);
            case "22301D":      //current x16
                return value(request, 2, charging() ? 0 : Math.round(current() * 16.0));
            default:
                return null;
        }
    }

    private static byte[] value(String request, int count, long value) {
        return new Response(request, 3 + count).put(4, count, value).bytes();
    }

    //The bytes are counted from 1, as in docs/signals-kangoo.md
    private static class Response {

        private final byte[] bytes;

        //starts with the positive response to the request, the rest is 0
        Response(String request, int length) {
            bytes = new byte[length];
            put(1, request.length() / 2, Long.parseLong(request, 16));
            bytes[0] += 0x40;
        }

        Response put(int first, int count, long value) {
            for (int i = 0; i < count; i++) bytes[first - 1 + i] = (byte) (value >> (8 * (count - 1 - i)));
            return this;
        }

        Response text(int first, String text) {
            for (int i = 0; i < text.length(); i++) put(first + i, 1, text.charAt(i));
            return this;
        }

        byte[] bytes() {
            return bytes;
        }
    }
}
