package com.dafeiyu.kuairun;

import android.content.Context;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * 极简本地 HTTP 服务：把 assets 里的界面以 http://127.0.0.1:port 提供，
 * 避免 file:// 页面的跨域/Referer 问题，保证地图瓦片和网络接口正常。
 */
public class LocalServer extends Thread {

    public interface Listener {
        void onReady(int port);
        void onFail(Exception e);
    }

    private final Context ctx;
    private final Listener listener;
    private ServerSocket server;

    public LocalServer(Context c, Listener l) {
        ctx = c.getApplicationContext();
        listener = l;
        setDaemon(true);
    }

    @Override
    public void run() {
        try {
            server = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
            if (listener != null) listener.onReady(server.getLocalPort());
            while (!server.isClosed()) {
                Socket s = server.accept();
                try {
                    handle(s);
                } catch (Exception ignored) {
                } finally {
                    try { s.close(); } catch (Exception ignored) { }
                }
            }
        } catch (Exception e) {
            if (listener != null) listener.onFail(e);
        }
    }

    public void shutdown() {
        try { if (server != null) server.close(); } catch (Exception ignored) { }
    }

    private void handle(Socket s) throws IOException {
        InputStream in = new BufferedInputStream(s.getInputStream());
        String line = readLine(in);
        if (line == null || line.isEmpty()) return;
        String path = "/index.html";
        String[] parts = line.split(" ");
        if (parts.length >= 2) path = parts[1];
        int q = path.indexOf('?');
        if (q >= 0) path = path.substring(0, q);
        if (path.equals("/")) path = "/index.html";
        path = path.replace("..", "");

        byte[] body = null;
        String type = mime(path);
        try {
            String name = path.substring(1);
            InputStream a;
            try {
                a = ctx.getAssets().open(name);
            } catch (Exception e1) {
                a = ctx.getAssets().open(name.replace("/", "\\"));
                Log.d("DFY", "asset opened with backslash: " + name);
            }
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = a.read(buf)) > 0) bo.write(buf, 0, n);
            a.close();
            body = bo.toByteArray();
        } catch (Exception e) {
            body = null;
            Log.d("DFY", "asset miss: " + path + " :: " + e);
        }

        Log.d("DFY", "req " + path + " -> " + (body == null ? 404 : 200) + " (" + (body == null ? 0 : body.length) + "B)");
        OutputStream out = s.getOutputStream();
        if (body == null) {
            String msg = "not found";
            out.write(("HTTP/1.1 404 Not Found\r\nContent-Length: " + msg.length() + "\r\nConnection: close\r\n\r\n" + msg).getBytes("UTF-8"));
            out.flush();
            return;
        }
        String head = "HTTP/1.1 200 OK\r\n"
                + "Content-Type: " + type + "\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Cache-Control: no-cache\r\n"
                + "Connection: close\r\n\r\n";
        out.write(head.getBytes("UTF-8"));
        out.write(body);
        out.flush();
    }

    private static String readLine(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') break;
            if (c != '\r') sb.append((char) c);
            if (sb.length() > 2048) break;
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    private static String mime(String path) {
        if (path.endsWith(".html")) return "text/html; charset=utf-8";
        if (path.endsWith(".css")) return "text/css; charset=utf-8";
        if (path.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (path.endsWith(".json") || path.endsWith(".webmanifest")) return "application/json; charset=utf-8";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".jpg") || path.endsWith(".jpeg")) return "image/jpeg";
        if (path.endsWith(".svg")) return "image/svg+xml";
        if (path.endsWith(".ico")) return "image/x-icon";
        return "application/octet-stream";
    }
}
