package com.serula.bowser;

import fi.iki.elonen.NanoHTTPD;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class RemoteServer extends NanoHTTPD {
    interface Receiver { void accept(String command, String value); }

    private final Receiver receiver;
    private final String page;
    private final String origin;
    private final long expires = android.os.SystemClock.elapsedRealtime() + 120_000;
    private String pairing = UUID.randomUUID().toString();
    private String session;

    RemoteServer(String address, int port, String page, Receiver receiver) {
        super(address, port);
        origin = "http://" + address + ":" + port;
        this.page = page;
        this.receiver = receiver;
    }

    String pairingUrl() { return origin + "/?pair=" + pairing; }

    @Override public synchronized Response serve(IHTTPSession request) {
        if (!origin.substring(7).equals(request.getHeaders().get("host"))) {
            return reply(Response.Status.FORBIDDEN, "text/plain", "Geçersiz adres");
        }
        if (request.getMethod() == Method.GET && "/".equals(request.getUri())) {
            List<String> keys = request.getParameters().get("pair");
            if (keys != null && !keys.isEmpty() && pairing != null && pairing.equals(keys.get(0))
                    && android.os.SystemClock.elapsedRealtime() < expires) {
                pairing = null;
                session = UUID.randomUUID().toString();
                receiver.accept("paired", "");
                return reply(Response.Status.OK, "text/html; charset=utf-8", page.replace("__SESSION__", session));
            }
        }
        if (request.getMethod() == Method.POST && "/command".equals(request.getUri())
                && origin.equals(request.getHeaders().get("origin"))
                && session != null && session.equals(request.getHeaders().get("x-serula-session"))) {
            try {
                int length = Integer.parseInt(request.getHeaders().getOrDefault("content-length", "0"));
                if (length < 1 || length > 8192) return reply(Response.Status.BAD_REQUEST, "text/plain", "");
                Map<String, String> body = new java.util.HashMap<>();
                request.parseBody(body);
                org.json.JSONObject json = new org.json.JSONObject(body.getOrDefault("postData", ""));
                receiver.accept(json.getString("command"), json.optString("value"));
                return reply(Response.Status.OK, "text/plain", "OK");
            } catch (IOException | ResponseException | org.json.JSONException | NumberFormatException ignored) {
                return reply(Response.Status.BAD_REQUEST, "text/plain", "Geçersiz komut");
            }
        }
        return reply(Response.Status.FORBIDDEN, "text/plain; charset=utf-8", "TV’den yeni bir QR kod aç.");
    }

    private Response reply(Response.Status status, String type, String body) {
        Response response = newFixedLengthResponse(status, type, body);
        response.addHeader("Cache-Control", "no-store");
        response.addHeader("Referrer-Policy", "no-referrer");
        response.addHeader("X-Content-Type-Options", "nosniff");
        response.addHeader("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'");
        return response;
    }
}
