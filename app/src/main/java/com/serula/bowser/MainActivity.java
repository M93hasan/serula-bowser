package com.serula.bowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.*;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.util.Collections;
import java.util.Locale;
import org.json.JSONObject;

@UnstableApi
public final class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences progress, favorites, history;
    private FrameLayout root, stage;
    private LinearLayout chrome, home;
    private EditText address;
    private Button pairButton;
    private WebView web;
    private View cursor, customVideo;
    private WebChromeClient.CustomViewCallback customCallback;
    private PlayerView playerView;
    private ExoPlayer player;
    private String mediaUrl;
    private long liveTarget = C.TIME_UNSET;
    private float pointerX, pointerY;
    private RemoteServer remote;
    private AlertDialog pairingDialog;

    private final Runnable checkpoint = new Runnable() {
        @Override public void run() { saveProgress(); handler.postDelayed(this, 5000); }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        progress = getSharedPreferences("progress", MODE_PRIVATE);
        favorites = getSharedPreferences("favorites", MODE_PRIVATE);
        history = getSharedPreferences("history", MODE_PRIVATE);
        root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xff33486a, 0xff161d32, 0xff0e1321}));
        chrome = new LinearLayout(this);
        chrome.setOrientation(LinearLayout.VERTICAL);
        chrome.setPadding(dp(24), dp(16), dp(24), dp(16));
        root.addView(chrome, match());
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        chrome.addView(bar);
        bar.addView(button("Geri", this::back));
        bar.addView(button("İleri", () -> { if (web.canGoForward()) { showWeb(); web.goForward(); } }));
        bar.addView(button("Yenile", () -> { if (web.getVisibility() == View.VISIBLE) web.reload(); }));
        address = new EditText(this);
        address.setSingleLine();
        address.setHint("Adres yaz veya ara");
        address.setTextColor(Color.WHITE);
        address.setHintTextColor(0xffc0cce0);
        address.setPadding(dp(12), 0, dp(12), 0);
        address.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setBackground(glass());
        bar.addView(address, new LinearLayout.LayoutParams(0, dp(48), 1));
        address.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_GO && !(event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN)) return false;
            open(address.getText().toString());
            return true;
        });
        bar.addView(button("Aç", () -> open(address.getText().toString())));
        bar.addView(button("Ana ekran", this::showHome));
        bar.addView(button("★", () -> command("favorite", "")));
        pairButton = button("Telefon Bağla", this::pair);
        bar.addView(pairButton);
        stage = new FrameLayout(this);
        chrome.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));
        web = new WebView(this);
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setMediaPlaybackRequiresUserGesture(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                if (!request.isForMainFrame()) return false;
                Uri uri = request.getUrl();
                if (!webScheme(uri)) return true;
                if (videoType(uri) == null) return false;
                play(uri.toString(), videoType(uri));
                return true;
            }
            @Override public void onPageFinished(WebView v, String url) {
                if (webScheme(Uri.parse(url))) {
                    history.edit().putLong(url, System.currentTimeMillis()).apply();
                    if (!address.hasFocus()) address.setText(url);
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onShowCustomView(View view, CustomViewCallback cb) {
                if (customVideo != null) { cb.onCustomViewHidden(); return; }
                customVideo = view;
                customCallback = cb;
                chrome.setVisibility(View.GONE);
                root.addView(view, 1, match());
            }
            @Override public void onHideCustomView() { hideWebVideo(); }
        });
        stage.addView(web, match());
        home = new LinearLayout(this);
        home.setOrientation(LinearLayout.VERTICAL);
        home.setPadding(dp(20), dp(20), dp(20), dp(16));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(home);
        stage.addView(scroll, match());
        cursor = new View(this);
        cursor.setBackground(shape(0xffe6f0ff, 0xff597ec0, 16));
        root.addView(cursor, new FrameLayout.LayoutParams(dp(15), dp(15)));
        cursor.setVisibility(View.GONE);
        setContentView(root);
        showHome();
        handler.postDelayed(checkpoint, 5000);
    }

    private int dp(int units) { return Math.round(units * getResources().getDisplayMetrics().density); }
    private FrameLayout.LayoutParams match() { return new FrameLayout.LayoutParams(-1, -1); }

    private GradientDrawable shape(int fill, int border, int radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{fill, (fill & 0x00ffffff) | ((fill >>> 25) << 24)});
        d.setCornerRadius(dp(radius));
        d.setStroke(dp(1), border);
        return d;
    }

    private StateListDrawable glass() {
        StateListDrawable drawable = new StateListDrawable();
        drawable.addState(new int[]{android.R.attr.state_focused}, shape(0xff6481a6, 0xffe9f3ff, 14));
        drawable.addState(new int[0], shape(0x506c8daf, 0x87b6c9e7, 14));
        return drawable;
    }

    private Button button(String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(9), 0, dp(9), 0);
        b.setBackground(glass());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(46));
        params.setMargins(dp(3), dp(3), dp(3), dp(3));
        b.setLayoutParams(params);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private void heading(String value, int size) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(Color.WHITE);
        text.setPadding(0, dp(9), 0, dp(7));
        home.addView(text);
    }

    private void showHome() {
        closePlayer();
        hideWebVideo();
        web.onPause();
        web.setVisibility(View.GONE);
        ((View) home.getParent()).setVisibility(View.VISIBLE);
        address.setText("");
        home.removeAllViews();
        heading("Serula Bowser", 36);
        heading("İzlemeye Devam Et", 20);
        progress.getAll().entrySet().stream().sorted((a,b) -> Long.compare(savedAt(b.getValue()), savedAt(a.getValue())))
            .limit(12).forEach(item -> home.addView(button(label(item.getKey()), () -> open(item.getKey()))));
        heading("Favoriler", 20);
        favorites.getAll().keySet().stream().sorted().limit(24)
            .forEach(url -> home.addView(button(label(url), () -> open(url))));
        heading("Son ziyaretler", 20);
        history.getAll().entrySet().stream().sorted((a,b) -> Long.compare((Long)b.getValue(), (Long)a.getValue()))
            .limit(12).forEach(item -> home.addView(button(label(item.getKey()), () -> open(item.getKey()))));
        home.addView(button("Geçmişi ve çerezleri temizle", () -> new AlertDialog.Builder(this)
            .setMessage("Tarayıcı geçmişi ve çerezler silinsin mi?")
            .setNegativeButton("İptal", null).setPositiveButton("Sil", (d,w) -> {
                history.edit().clear().apply();
                web.clearHistory();
                android.webkit.CookieManager.getInstance().removeAllCookies(ignored -> {
                    android.webkit.CookieManager.getInstance().flush();
                });
                showHome();
            }).show()));
        address.requestFocus();
    }

    private String label(String url) {
        Uri uri = Uri.parse(url);
        String value = uri.getHost() + (uri.getPath() == null ? "" : uri.getPath());
        return value.length() > 72 ? value.substring(0, 69) + "…" : value;
    }

    private void showWeb() {
        ((View) home.getParent()).setVisibility(View.GONE);
        web.setVisibility(View.VISIBLE);
        web.onResume();
        web.requestFocus();
    }

    private static boolean webScheme(Uri uri) {
        return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
            && uri.getHost() != null && !uri.getHost().isEmpty();
    }

    private static String videoType(Uri uri) {
        String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase(Locale.ROOT);
        if (path.endsWith(".m3u8")) return MimeTypes.APPLICATION_M3U8;
        if (path.endsWith(".mpd")) return MimeTypes.APPLICATION_MPD;
        if (path.matches(".*\\.ism[l]?(/manifest)?/?$")) return MimeTypes.APPLICATION_SS;
        if (path.matches(".*\\.(mp4|m4v|mov|mkv|webm|ts|m2ts|3gp|mpg|mpeg)$")) return "video/*";
        return null;
    }

    private void open(String raw) {
        String text = raw.trim();
        if (text.isEmpty()) return;
        Uri uri = Uri.parse(text);
        if (!webScheme(uri) && !text.contains(" ") && !text.contains("://") && text.contains("."))
            uri = Uri.parse("https://" + text);
        if (!webScheme(uri)) {
            if (text.matches("(?i)^[a-z][a-z0-9+.-]*:.*")) { message("HTTP veya HTTPS bağlantısı gir."); return; }
            uri = Uri.parse("https://www.google.com/search?q=" + Uri.encode(text));
        }
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(), 0);
        String type = videoType(uri);
        if (type != null) { play(uri.toString(), type); return; }
        closePlayer();
        hideWebVideo();
        showWeb();
        address.setText(uri.toString());
        web.loadUrl(uri.toString());
    }

    private void play(String url, String type) {
        closePlayer();
        hideWebVideo();
        String stored = progress.getString(url, "");
        String[] parts = stored.split(",");
        if (parts.length == 3) {
            long offset = Long.parseLong(parts[1]);
            boolean live = "live".equals(parts[0]);
            long seconds = offset / 1000;
            String time = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
            new AlertDialog.Builder(this).setTitle("İzlemeye Devam Et")
                .setPositiveButton(live ? "Kaldığın yayına dön" : time + " konumundan devam et",
                    (d,w) -> start(url, type, live ? 0 : offset, live ? offset : C.TIME_UNSET))
                .setNegativeButton(live ? "Güncel yayın" : "Baştan izle", (d,w) -> start(url, type, 0, C.TIME_UNSET))
                .show();
        } else start(url, type, 0, C.TIME_UNSET);
    }

    private void start(String url, String type, long offset, long liveTime) {
        mediaUrl = url;
        liveTarget = liveTime;
        web.onPause();
        chrome.setVisibility(View.GONE);
        player = new ExoPlayer.Builder(this).build();
        playerView = new PlayerView(this);
        playerView.setPlayer(player);
        playerView.setFocusable(true);
        root.addView(playerView, 1, match());
        playerView.requestFocus();
        MediaItem.Builder item = new MediaItem.Builder().setUri(url);
        if (!"video/*".equals(type)) item.setMimeType(type);
        player.setMediaItem(item.build(), offset == 0 ? C.TIME_UNSET : offset);
        player.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_READY) restoreLive();
                if (state == Player.STATE_ENDED) progress.edit().remove(url).apply();
            }
            @Override public void onPlayerError(PlaybackException error) {
                new AlertDialog.Builder(MainActivity.this).setTitle("Video açılamadı")
                    .setMessage("Bağlantıyı ve TV’nin video biçimi desteğini kontrol et.")
                    .setNegativeButton("Geri", (d,w) -> closePlayer())
                    .setPositiveButton("Tekrar Dene", (d,w) -> player.prepare()).show();
            }
        });
        player.prepare();
        player.play();
    }

    private void restoreLive() {
        if (liveTarget == C.TIME_UNSET) return;
        androidx.media3.common.Timeline timeline = player.getCurrentTimeline();
        if (timeline.isEmpty()) return;
        long start = timeline.getWindow(player.getCurrentMediaItemIndex(),
            new androidx.media3.common.Timeline.Window()).windowStartTimeMs;
        long offset = start == C.TIME_UNSET ? -1 : liveTarget - start;
        liveTarget = C.TIME_UNSET;
        if (player.isCurrentMediaItemSeekable() && offset >= 0 && offset < player.getDuration()) player.seekTo(offset);
        else player.seekToDefaultPosition();
    }

    private static long savedAt(Object value) {
        return Long.parseLong(value.toString().split(",")[2]);
    }

    private void saveProgress() {
        if (player == null || player.getPlaybackState() == Player.STATE_ENDED
                || !player.isCurrentMediaItemSeekable() || player.getPlayerError() != null) return;
        long offset = player.getCurrentPosition();
        long now = System.currentTimeMillis();
        String mode = "vod";
        if (player.isCurrentMediaItemLive()) {
            androidx.media3.common.Timeline timeline = player.getCurrentTimeline();
            if (timeline.isEmpty()) return;
            long start = timeline.getWindow(player.getCurrentMediaItemIndex(),
                new androidx.media3.common.Timeline.Window()).windowStartTimeMs;
            if (start == C.TIME_UNSET) return;
            offset += start;
            mode = "live";
        }
        if (offset >= 5000) progress.edit().putString(mediaUrl, mode + "," + offset + "," + now).apply();
        else progress.edit().remove(mediaUrl).apply();
    }

    private void closePlayer() {
        if (player == null) return;
        saveProgress();
        playerView.setPlayer(null);
        root.removeView(playerView);
        player.release();
        player = null;
        playerView = null;
        mediaUrl = null;
        chrome.setVisibility(View.VISIBLE);
        if (web.getVisibility() == View.VISIBLE) web.onResume();
    }

    private void hideWebVideo() {
        if (customVideo == null) return;
        root.removeView(customVideo);
        customVideo = null;
        chrome.setVisibility(View.VISIBLE);
        WebChromeClient.CustomViewCallback callback = customCallback;
        customCallback = null;
        callback.onCustomViewHidden();
    }

    private void back() {
        if (player != null) closePlayer();
        else if (customVideo != null) hideWebVideo();
        else if (web.getVisibility() == View.VISIBLE && web.canGoBack()) web.goBack();
        else if (web.getVisibility() == View.VISIBLE) showHome();
        else finish();
    }

    @Override public void onBackPressed() { back(); }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (player != null && event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            switch (event.getKeyCode()) {
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: command("toggle", ""); return true;
                case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD: command("skip", ""); return true;
                case KeyEvent.KEYCODE_MEDIA_REWIND: command("rewind", ""); return true;
                default: break;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private void message(String text) { Toast.makeText(this, text, Toast.LENGTH_SHORT).show(); }

    private void pair() {
        if (remote != null) { unpair(); return; }
        try {
            String host = null;
            for (NetworkInterface network : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!network.isUp() || network.isLoopback()) continue;
                for (java.net.InetAddress ip : Collections.list(network.getInetAddresses())) {
                    if (ip instanceof Inet4Address && ip.isSiteLocalAddress()) {
                        host = ip.getHostAddress();
                        if (network.getName().startsWith("wlan")) break;
                    }
                }
                if (host != null && network.getName().startsWith("wlan")) break;
            }
            if (host == null) { message("TV’yi yerel ağa bağla."); return; }
            String html;
            try (java.io.InputStream input = getAssets().open("remote/index.html")) {
                java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
                byte[] bytes = new byte[4096];
                for (int count; (count = input.read(bytes)) != -1;) buffer.write(bytes, 0, count);
                html = buffer.toString("UTF-8");
            }
            remote = new RemoteServer(host, 8765, html, (cmd,value) -> handler.post(() -> command(cmd,value)));
            remote.start();
            com.google.zxing.common.BitMatrix bits = new QRCodeWriter().encode(remote.pairingUrl(), BarcodeFormat.QR_CODE, 420, 420);
            Bitmap bitmap = Bitmap.createBitmap(bits.getWidth(), bits.getHeight(), Bitmap.Config.RGB_565);
            int[] pixels = new int[bits.getWidth() * bits.getHeight()];
            for (int y = 0; y < bits.getHeight(); y++)
                for (int x = 0; x < bits.getWidth(); x++) pixels[y * bits.getWidth() + x] = bits.get(x,y) ? Color.BLACK : Color.WHITE;
            bitmap.setPixels(pixels, 0, bits.getWidth(), 0, 0, bits.getWidth(), bits.getHeight());
            ImageView image = new ImageView(this);
            image.setImageBitmap(bitmap);
            image.setAdjustViewBounds(true);
            image.setMaxHeight(dp(260));
            image.setContentDescription("iPhone eşleştirme QR kodu");
            pairingDialog = new AlertDialog.Builder(this).setTitle("iPhone kamerasıyla QR kodu okut")
                .setView(image).setNegativeButton("İptal", (d,w) -> unpair()).create();
            pairingDialog.setOnCancelListener(d -> unpair());
            pairingDialog.show();
            RemoteServer waiting = remote;
            handler.postDelayed(() -> { if (remote == waiting && pairingDialog != null) unpair(); }, 120_000);
        } catch (Exception error) {
            unpair();
            message("Telefon bağlantısı başlatılamadı.");
        }
    }

    private void unpair() {
        if (remote != null) { remote.stop(); remote = null; }
        if (pairingDialog != null) { pairingDialog.dismiss(); pairingDialog = null; }
        pairButton.setText("Telefon Bağla");
        cursor.setVisibility(View.GONE);
    }

    private void scrollPage(int delta) {
        if (player != null || customVideo != null) return;
        if (web.getVisibility() == View.VISIBLE) web.scrollBy(0, delta);
        else ((ScrollView) home.getParent()).smoothScrollBy(0, delta);
    }

    private void scrollAtEdge(int deltaY) {
        if (deltaY == 0 || player != null || customVideo != null) return;
        int[] origin = new int[2];
        int[] rootOrigin = new int[2];
        stage.getLocationOnScreen(origin);
        root.getLocationOnScreen(rootOrigin);
        float top = origin[1] - rootOrigin[1];
        float left = origin[0] - rootOrigin[0];
        if (pointerX < left || pointerX >= left + stage.getWidth()) return;
        if ((deltaY > 0 && pointerY >= top + stage.getHeight() - dp(36))
                || (deltaY < 0 && pointerY <= top + dp(36) && pointerY >= top)) {
            scrollPage(Math.round(deltaY * 2.0f));
        }
    }

    private void command(String cmd, String value) {
        switch (cmd) {
            case "paired":
                if (remote == null) return;
                if (pairingDialog != null) { pairingDialog.dismiss(); pairingDialog = null; }
                pairButton.setText("Bağlantıyı Kes");
                message("iPhone bağlandı");
                break;
            case "open": open(value); break;
            case "back": back(); break;
            case "forward": if (web.canGoForward()) { closePlayer(); hideWebVideo(); showWeb(); web.goForward(); } break;
            case "reload": if (web.getVisibility() == View.VISIBLE) web.reload(); break;
            case "home": showHome(); break;
            case "favorite":
                String url = mediaUrl != null ? mediaUrl : web.getVisibility() == View.VISIBLE ? web.getUrl() : null;
                if (url != null && webScheme(Uri.parse(url))) {
                    favorites.edit().putBoolean(url, true).apply();
                    message("Favorilere eklendi");
                }
                break;
            case "up": case "down":
                scrollPage(dp("up".equals(cmd) ? -200 : 200));
                break;
            case "scroll":
                try { scrollPage(Math.max(-dp(600), Math.min(dp(600), Integer.parseInt(value)))); }
                catch (NumberFormatException ignored) {}
                break;
            case "toggle":
                if (player != null) { if (player.getPlayWhenReady()) player.pause(); else player.play(); }
                else web.evaluateJavascript("(()=>{const v=document.querySelector('video');if(v){if(v.paused)v.play();else v.pause();}})()", null);
                break;
            case "rewind": case "skip":
                int delta = "skip".equals(cmd) ? 10 : -10;
                if (player != null && player.isCurrentMediaItemSeekable()) player.seekTo(Math.max(0, player.getCurrentPosition() + delta * 1000L));
                else if (player == null) web.evaluateJavascript(
                    "(()=>{const v=document.querySelector('video');if(v)v.currentTime=Math.max(0,v.currentTime+(" + delta + "));})()", null);
                break;
            case "text":
                if (address.hasFocus()) address.append(value);
                else if (web.getVisibility() == View.VISIBLE && player == null) web.evaluateJavascript(
                    "(()=>{const e=document.activeElement;if(e&&(e.isContentEditable||e.matches('textarea,input:not([type=password])')))document.execCommand('insertText',false," + JSONObject.quote(value) + ");})()", null);
                break;
            case "move":
                String[] deltaXY = value.split(",");
                if (deltaXY.length == 2) try {
                    if (cursor.getVisibility() != View.VISIBLE) { pointerX = root.getWidth()/2f; pointerY = root.getHeight()/2f; }
                    pointerX = Math.max(0, Math.min(root.getWidth()-1, pointerX + 2.0f * Integer.parseInt(deltaXY[0])));
                    pointerY = Math.max(0, Math.min(root.getHeight()-1, pointerY + 2.0f * Integer.parseInt(deltaXY[1])));
                    cursor.setX(pointerX - dp(7));
                    cursor.setY(pointerY - dp(7));
                    cursor.setVisibility(View.VISIBLE);
                    scrollAtEdge(Integer.parseInt(deltaXY[1]));
                } catch (NumberFormatException ignored) {}
                break;
            case "click":
                if (cursor.getVisibility() == View.VISIBLE) {
                    long time = android.os.SystemClock.uptimeMillis();
                    for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
                        MotionEvent event = MotionEvent.obtain(time, time, action, pointerX, pointerY, 0);
                        root.dispatchTouchEvent(event);
                        event.recycle();
                    }
                }
                break;
            default: break;
        }
    }

    @Override protected void onStop() {
        saveProgress();
        if (player != null) player.pause();
        super.onStop();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        unpair();
        closePlayer();
        hideWebVideo();
        stage.removeView(web);
        web.destroy();
        super.onDestroy();
    }
}
