package pt.alexmol.fluencezespy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Passes everything through to another transport and writes it to an ElmTrafficLog.
 */
class LoggingElmTransport implements ElmTransport {

    private final ElmTransport transport;
    private final ElmTrafficLog log;
    private boolean closed = false;

    LoggingElmTransport(ElmTransport transport, ElmTrafficLog log) {
        this.transport = transport;
        this.log = log;
    }

    @Override
    public void connect() throws IOException {
        log.note("connecting");
        try {
            transport.connect();
        }
        catch (IOException e) {
            throw failed("connect", e);
        }
        log.note("connected");
    }

    @Override
    public boolean isConnected() {
        return transport.isConnected();
    }

    @Override
    public InputStream getInputStream() throws IOException {
        final InputStream in = transport.getInputStream();
        return new InputStream() {
            @Override
            public int read() throws IOException {
                try {
                    int data = in.read();
                    if (data == -1) log.note("end of the input");
                    else log.received(data);
                    return data;
                }
                catch (IOException e) {
                    throw failed("read", e);
                }
            }

            @Override
            public int available() throws IOException {
                return in.available();
            }

            @Override
            public void close() throws IOException {
                in.close();
            }
        };
    }

    @Override
    public OutputStream getOutputStream() throws IOException {
        final OutputStream out = transport.getOutputStream();
        return new OutputStream() {
            @Override
            public void write(int data) throws IOException {
                write(new byte[]{(byte) data}, 0, 1);
            }

            @Override
            public void write(byte[] data, int offset, int length) throws IOException {
                //before the answer can arrive
                log.sent(new String(data, offset, length, StandardCharsets.ISO_8859_1));
                try {
                    out.write(data, offset, length);
                }
                catch (IOException e) {
                    throw failed("write", e);
                }
            }

            @Override
            public void flush() throws IOException {
                out.flush();
            }

            @Override
            public void close() throws IOException {
                out.close();
            }
        };
    }

    //without synchronized on the transport itself, as it has to abort a connect()
    @Override
    public void close() throws IOException {
        synchronized (log) {
            if (!closed) log.note("closed");
            closed = true;
        }
        transport.close();
    }

    private IOException failed(String action, IOException e) {
        log.note(action + " failed: " + e.getMessage());
        return e;
    }
}
