package com.serula.bowser;

import android.content.SharedPreferences;
import fi.iki.elonen.NanoHTTPD;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;

final class RemoteServer extends NanoHTTPD {
    interface Receiver { void accept(String command, String value); }

    private final Receiver receiver;
    private final String page, connectPage, origin;
    private final SharedPreferences preferences;
    private String session, pending;
    private volatile boolean keyboard;
    void setKeyboard(boolean value) { keyboard = value; }
    private long pendingExpires;

    RemoteServer(String address, int port, String page, String connectPage,
                 SharedPreferences preferences, Receiver receiver) {
        super(address, port);
        origin = "http://" + address + ":" + port;
        this.page = page;
        this.connectPage = connectPage;
        this.preferences = preferences;
        this.receiver = receiver;
        session = preferences.getString("session", null);
    }

    String address() { return origin + "/"; }

    synchronized boolean approve(String token) {
        if (!token.equals(pending) || android.os.SystemClock.elapsedRealtime() >= pendingExpires) return false;
        session = token;
        preferences.edit().putString("session", session).apply();
        pending = null;
        receiver.accept("paired", "");
        return true;
    }

    synchronized void reject(String token) {
        if (token.equals(pending)) pending = null;
    }

    synchronized void forget() {
        session = null;
        pending = null;
        preferences.edit().remove("session").apply();
    }

    private String cookie(IHTTPSession request) {
        for (String part : request.getHeaders().getOrDefault("cookie", "").split(";")) {
            String value = part.trim();
            if (value.startsWith("serula_remote=")) return value.substring("serula_remote=".length());
        }
        return "";
    }

    private Response remember(Response response, String token) {
        response.addHeader("Set-Cookie", "serula_remote=" + token
            + "; Path=/; Max-Age=31536000; HttpOnly; SameSite=Strict");
        return response;
    }

    @Override public synchronized Response serve(IHTTPSession request) {
        if (!origin.substring(7).equals(request.getHeaders().get("host"))) {
            return reply(Response.Status.FORBIDDEN, "text/plain", "Geçersiz adres");
        }
        String token = cookie(request);
        boolean known = session != null && session.equals(token);
        String path = request.getUri();
        if (request.getMethod() == Method.GET && "/".equals(path)) {
            if (known) {
                receiver.accept("remote_opened", "");
                return remember(reply(Response.Status.OK, "text/html; charset=utf-8",
                    page.replace("__SESSION__", session)), session);
            }
            return reply(Response.Status.OK, "text/html; charset=utf-8", connectPage);
        }
        if (request.getMethod() == Method.GET && "/keyboard-status".equals(path) && known) {
            return reply(Response.Status.OK, "text/plain", keyboard ? "1" : "0");
        }
        if (request.getMethod() == Method.GET && "/pair-status".equals(path)) {
            if (known) return reply(Response.Status.OK, "text/plain", "ready");
            if (token.equals(pending) && android.os.SystemClock.elapsedRealtime() < pendingExpires)
                return reply(Response.Status.ACCEPTED, "text/plain", "waiting");
            return reply(Response.Status.FORBIDDEN, "text/plain", "expired");
        }
        if (request.getMethod() != Method.POST || !origin.equals(request.getHeaders().get("origin")))
            return reply(Response.Status.FORBIDDEN, "text/plain", "Kumanda adresini TV’den aç.");

        if ("/pair".equals(path)) {
            if (known) return reply(Response.Status.OK, "text/plain", "ready");
            long now = android.os.SystemClock.elapsedRealtime();
            if (pending != null && now < pendingExpires) {
                if (pending.equals(token)) return reply(Response.Status.ACCEPTED, "text/plain", "waiting");
                return reply(Response.Status.CONFLICT, "text/plain", "TV’de başka bir bağlantı isteği bekliyor.");
            }
            pending = UUID.randomUUID().toString();
            pendingExpires = now + 120_000;
            receiver.accept("pair_request", pending);
            return remember(reply(Response.Status.ACCEPTED, "text/plain", "waiting"), pending);
        }
        if ("/command".equals(path) && known
                && session.equals(request.getHeaders().get("x-serula-session"))) {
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
        return reply(Response.Status.FORBIDDEN, "text/plain; charset=utf-8", "Telefonu TV’den yeniden onayla.");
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
