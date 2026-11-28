package com.serula.bowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Arrays;
import java.util.HashSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;

final class AppUpdater {
    static final int INSTALL_PERMISSION_REQUEST = 701;
    private static final String APK_URL =
        "https://raw.githubusercontent.com/M93hasan/serula-bowser/main/downloads/Serula-Bowser-debug.apk";
    private final Activity activity;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean closed, cancelled;
    private volatile HttpsURLConnection connection;
    private AlertDialog progress;
    private File ready;
    private boolean busy;

    AppUpdater(Activity activity) { this.activity = activity; }

    void check() {
        if (busy || closed) return;
        if (ready != null && ready.isFile()) { install(); return; }
        busy = true;
        cancelled = false;
        progress = new AlertDialog.Builder(activity).setTitle("Güncelleme")
            .setMessage("Yayınlanan APK indiriliyor ve sürümü kontrol ediliyor…")
            .setNegativeButton("İptal", (dialog, which) -> cancel()).create();
        progress.setOnCancelListener(dialog -> cancel());
        progress.show();
        executor.execute(() -> {
            File file = null;
            String error = null;
            boolean current = false;
            try {
                File directory = new File(activity.getCacheDir(), "updates");
                if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("İndirme klasörü açılamadı.");
                file = File.createTempFile("serula-", ".apk", directory);
                connection = (HttpsURLConnection) new URL(APK_URL).openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setUseCaches(false);
                if (connection.getResponseCode() != 200) throw new IOException("Güncelleme sunucusuna ulaşılamadı.");
                long size = 0;
                try (InputStream input = connection.getInputStream(); FileOutputStream output = new FileOutputStream(file)) {
                    byte[] buffer = new byte[32768];
                    for (int count; (count = input.read(buffer)) != -1;) {
                        if (cancelled || closed) throw new IOException("İndirme iptal edildi.");
                        size += count;
                        if (size > 200L * 1024 * 1024) throw new IOException("Güncelleme dosyası çok büyük.");
                        output.write(buffer, 0, count);
                    }
                    output.getFD().sync();
                }
                PackageManager manager = activity.getPackageManager();
                PackageInfo candidate = manager.getPackageArchiveInfo(file.getAbsolutePath(), PackageManager.GET_SIGNATURES);
                PackageInfo installed = manager.getPackageInfo(activity.getPackageName(), PackageManager.GET_SIGNATURES);
                if (candidate == null || !activity.getPackageName().equals(candidate.packageName))
                    throw new IOException("İndirilen dosya geçerli bir Serula Bowser güncellemesi değil.");
                if (candidate.signatures == null || installed.signatures == null
                        || candidate.signatures.length == 0
                        || !new HashSet<>(Arrays.asList(candidate.signatures)).equals(
                            new HashSet<>(Arrays.asList(installed.signatures))))
                    throw new IOException("Bu APK’nin imzası kurulu uygulamayla uyuşmuyor. Aynı anahtarla imzalanmış sürüm gerekiyor.");
                current = version(candidate) <= version(installed);
            } catch (Exception failure) {
                error = failure.getMessage() == null ? "Güncelleme indirilemedi. İnternet bağlantısını kontrol et." : failure.getMessage();
            } finally {
                if (connection != null) connection.disconnect();
                connection = null;
            }
            File result = file;
            String message = error;
            boolean upToDate = current;
            activity.runOnUiThread(() -> {
                busy = false;
                if (progress != null) { progress.dismiss(); progress = null; }
                if (closed || cancelled || message != null || upToDate) {
                    if (result != null) result.delete();
                    if (!closed && !cancelled) notice(upToDate ? "Yayınlanan en güncel sürüm zaten kurulu." : message);
                    return;
                }
                ready = result;
                new AlertDialog.Builder(activity).setTitle("Güncelleme hazır")
                    .setMessage("Yeni sürüm mevcut uygulamanın üzerine kurulacak.")
                    .setNegativeButton("Daha sonra", null)
                    .setPositiveButton("Güncelle", (dialog, which) -> install()).show();
            });
        });
    }

    private static long version(PackageInfo info) {
        return Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
    }

    private void cancel() {
        cancelled = true;
        HttpsURLConnection active = connection;
        if (active != null) active.disconnect();
    }

    void install() {
        if (closed || ready == null || !ready.isFile()) return;
        try {
            if (Build.VERSION.SDK_INT >= 26 && !activity.getPackageManager().canRequestPackageInstalls()) {
                new AlertDialog.Builder(activity).setTitle("Güncelleme izni")
                    .setMessage("Android ayarlarında Serula Bowser için uygulama yükleme iznini aç. Geri döndüğünde kurulum devam edecek.")
                    .setNegativeButton("Daha sonra", null)
                    .setPositiveButton("Ayarları aç", (dialog, which) -> {
                        try {
                            activity.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + activity.getPackageName())), INSTALL_PERMISSION_REQUEST);
                        } catch (android.content.ActivityNotFoundException error) {
                            notice("Bu TV’de uygulama yükleme izin ekranı açılamadı.");
                        }
                    }).show();
                return;
            }
            Uri uri = FileProvider.getUriForFile(activity, activity.getPackageName() + ".updates", ready);
            Intent intent = new Intent(Intent.ACTION_INSTALL_PACKAGE).setData(uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.setClipData(android.content.ClipData.newRawUri("Serula Bowser güncellemesi", uri));
            activity.startActivity(intent);
        } catch (Exception error) {
            notice("Android kurulum ekranı açılamadı. TV’nin uygulama yükleme izinlerini kontrol et.");
        }
    }

    void permissionResult() {
        if (Build.VERSION.SDK_INT < 26 || activity.getPackageManager().canRequestPackageInstalls()) install();
    }

    private void notice(String message) {
        if (!closed) new AlertDialog.Builder(activity).setTitle("Güncelleme").setMessage(message)
            .setPositiveButton("Tamam", null).show();
    }

    void close() {
        closed = true;
        cancel();
        executor.shutdownNow();
        if (progress != null) { progress.dismiss(); progress = null; }
    }
}
