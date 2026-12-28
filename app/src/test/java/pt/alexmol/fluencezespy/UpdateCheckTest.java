package pt.alexmol.fluencezespy;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class UpdateCheckTest {

    private final List<String> request = Collections.synchronizedList(new ArrayList<String>());
    private ServerSocket server;

    @Before
    public void setUp() throws IOException {
        server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
    }

    @After
    public void tearDown() throws IOException {
        server.close();
    }

    //the answer to one request
    private String read(final String status, final String body) throws IOException {
        Thread thread = new Thread() {
            @Override
            public void run() {
                try (Socket socket = server.accept()) {
                    BufferedReader in = new BufferedReader(
                            new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
                    for (String line = in.readLine(); line != null && !line.isEmpty(); line = in.readLine()) {
                        request.add(line);
                    }
                    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                    socket.getOutputStream().write(("HTTP/1.1 " + status + "\r\nContent-Length: " + bytes.length
                            + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    socket.getOutputStream().write(bytes);
                }
                catch (IOException e) {
                    //the client then gets no answer
                }
            }
        };
        thread.setDaemon(true);
        thread.start();
        URL url = new URL("http://127.0.0.1:" + server.getLocalPort() + "/releases");
        return UpdateCheck.read((HttpURLConnection) url.openConnection());
    }

    @Test
    public void readsTheReleases() throws IOException {
        String answer = read("200 OK", "[{\"tag_name\":\"v0.3.0\",\"name\":\"\u00e4\"}]");
        assertEquals("[{\"tag_name\":\"v0.3.0\",\"name\":\"\u00e4\"}]", answer);
        assertEquals("0.3.0", AppVersion.newest(answer, false).name);
    }

    //only the name of the app, not the device
    @Test
    public void saysNothingAboutTheDevice() throws IOException {
        read("200 OK", "[]");
        assertTrue(request.contains("User-Agent: KangooZESpy"));
        assertTrue(request.get(0).startsWith("GET /releases "));
        for (String line : request.subList(1, request.size())) {
            assertTrue(line, line.matches("(User-Agent|Accept|Host|Connection): .*"));
        }
    }

    @Test
    public void refusesAnError() {
        for (String status : new String[]{"403 rate limit", "404 Not Found", "500 Error"}) {
            try {
                read(status, "{}");
                fail(status);
            }
            catch (IOException e) {
                assertTrue(e.toString(), e.getMessage().contains(status.substring(0, 3))
                        || e instanceof java.io.FileNotFoundException);
            }
        }
    }

    @Test
    public void refusesAnEndlessAnswer() {
        try {
            read("200 OK", new String(new char[5 * 1024 * 1024]).replace('\0', ' '));
            fail();
        }
        catch (IOException e) {
            assertEquals("Too long", e.getMessage());
        }
    }
}
