package pt.alexmol.fluencezespy;

import java.io.IOException;

/**
 * REPLAY: a simulated ELM327 in a car, which gives the answers of a recorded drive.
 *
 * It does not repeat the traffic, because the app may ask in a different order than during the
 * recording. A request that was never answered is refused.
 */
class ReplayElmTransport extends SimulatedElmTransport {

    private final RecordedDrive drive;

    ReplayElmTransport(RecordedDrive drive) {
        this.drive = drive;
    }

    ReplayElmTransport(RecordedDrive drive, int connectMillis, int latencyMillis) {
        super(connectMillis, latencyMillis);
        this.drive = drive;
    }

    @Override
    public void connect() throws IOException {
        super.connect();
        drive.setConnected(true);
    }

    @Override
    public void close() {
        drive.setConnected(false);
        super.close();
    }

    @Override
    String broadcastFrame(String id) {
        return drive.broadcastFrame(id);
    }

    @Override
    String responseFrames(String header, String request) {
        String frames = drive.responseFrames(header, request);
        return frames == null ? refusalFrames(request) : frames;
    }
}
