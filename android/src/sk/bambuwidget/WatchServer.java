package sk.bambuwidget;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Minimal HTTP server on 127.0.0.1 only. The Garmin watch face asks for the statuses through Garmin Connect,
 * which runs on the same phone and may use plain HTTP only towards this address.
 */
final class WatchServer {
    static final int PORT = 47170;
    static final String PATH = "/watch";

    interface Source { String json(); }

    private final Source source;
    private final int port;
    private volatile ServerSocket socket;

    WatchServer(Source source, int port) { this.source = source; this.port = port; }

    synchronized void start() throws IOException {
        if (socket != null) return;
        final ServerSocket s = new ServerSocket();
        try {
            s.setReuseAddress(true);
            s.bind(new InetSocketAddress(InetAddress.getByAddress(new byte[] { 127, 0, 0, 1 }), port), 4);
        } catch (IOException e) {
            s.close();
            throw e;
        }
        socket = s;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() { loop(s); }
        }, "watch-server");
        t.setDaemon(true);
        t.start();
    }

    synchronized void stop() {
        ServerSocket s = socket;
        socket = null;
        if (s != null) try { s.close(); } catch (IOException ignored) { }
    }

    private void loop(ServerSocket s) {
        while (!s.isClosed()) {
            Socket c = null;
            try {
                c = s.accept();
                c.setSoTimeout(3000);
                answer(c);
            } catch (Exception ignored) {
                // Closed socket, broken or slow client: carry on with the next request.
            } finally {
                if (c != null) try { c.close(); } catch (IOException ignored) { }
            }
        }
    }

    private void answer(Socket c) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(c.getInputStream(), "US-ASCII"), 1024);
        String first = in.readLine();
        if (first == null) return;
        String line;
        int lines = 0;
        while ((line = in.readLine()) != null && line.length() > 0 && lines++ < 100) { /* headers are not needed */ }
        String[] req = first.split(" ");
        String path = req.length > 1 ? req[1].split("\\?")[0] : "";
        boolean ok = "GET".equals(req[0]) && PATH.equals(path);
        byte[] body = (ok ? source.json() : "{}").getBytes("UTF-8");
        String head = "HTTP/1.1 " + (ok ? "200 OK" : "404 Not Found") + "\r\nContent-Type: application/json; charset=utf-8\r\n"
                + "Content-Length: " + body.length + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n";
        OutputStream out = c.getOutputStream();
        out.write(head.getBytes("US-ASCII"));
        out.write(body);
        out.flush();
    }
}
