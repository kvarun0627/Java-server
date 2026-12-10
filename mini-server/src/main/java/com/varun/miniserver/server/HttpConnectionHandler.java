package com.varun.miniserver.server;

import com.varun.miniserver.http.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public class HttpConnectionHandler implements Runnable {
    // Max time a single read may wait for data from the client. Without it, a client
    // that connects and sends nothing (Slowloris) holds a worker thread forever.
    // Note: this is per read() call, so a client trickling one byte at a time can
    // still keep the thread busy; a whole-request deadline is needed for that.
    private static final int READ_TIMEOUT_MS = 5000;

    private final Socket socket;
    private final Router router;

    public HttpConnectionHandler(Socket socket, Router router) {
        this.socket = socket;
        this.router = router;
    }

    public void run() {
        try (Socket client = socket;
             InputStream in = client.getInputStream();
             OutputStream out = client.getOutputStream()
        ) {
            client.setSoTimeout(READ_TIMEOUT_MS);
            HttpRequest req = HttpParser.parse(in);
            System.out.println(req.getMethod() + " " + req.getPath());
            HttpResponse res = router.route(req);
            out.write(res.toHttpString().getBytes(StandardCharsets.UTF_8));
            out.flush();
        } catch (SocketTimeoutException e) {
            System.out.println("Client was silent for " + READ_TIMEOUT_MS
                    + " ms, closing connection " + socket.getRemoteSocketAddress());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
