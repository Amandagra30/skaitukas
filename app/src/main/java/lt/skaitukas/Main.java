package lt.skaitukas;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;

/**
 * Skaitukas: the game is a web page in a WebView.
 * The page lives in files/www. It is first copied from the APK's assets/www,
 * and when the phone is on Wi-Fi a newer version is downloaded from GitHub
 * (UPDATE_BASE/version.txt and the files listed in files.txt).
 */
public class Main extends Activity {
    static final String UPDATE_BASE =
        "https://raw.githubusercontent.com/Amandagra30/skaitukas/main/app/src/main/assets/www/";
    private WebView web;
    private PermissionRequest pendingMic;
    private ValueCallback<Uri[]> pendingFiles;

    private File wwwDir() { return new File(getFilesDir(), "www"); }

    private static int parseVer(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
    }

    private static String readAll(InputStream in) throws Exception {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, Charset.forName("UTF-8")));
        StringBuilder b = new StringBuilder();
        String l;
        while ((l = r.readLine()) != null) b.append(l).append('\n');
        r.close();
        return b.toString();
    }

    private static void copy(InputStream in, File f) throws Exception {
        f.getParentFile().mkdirs();
        OutputStream o = new FileOutputStream(f);
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
        o.close();
        in.close();
    }

    private int localVersion() {
        try { return parseVer(readAll(new java.io.FileInputStream(new File(wwwDir(), "version.txt")))); }
        catch (Exception e) { return 0; }
    }

    /** Copy the bundled page when nothing newer is installed. */
    private void installBundled() {
        try {
            int bundled = parseVer(readAll(getAssets().open("www/version.txt")));
            if (bundled <= localVersion() && new File(wwwDir(), "index.html").exists()) return;
            String[] list = readAll(getAssets().open("www/files.txt")).split("\n");
            for (String name : list) {
                name = name.trim();
                if (name.length() == 0) continue;
                copy(getAssets().open("www/" + name), new File(wwwDir(), name));
            }
            copy(getAssets().open("www/version.txt"), new File(wwwDir(), "version.txt"));
        } catch (Exception e) { /* keep what is there */ }
    }

    private boolean onWifi() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            Network n = cm.getActiveNetwork();
            if (n == null) return false;
            NetworkCapabilities c = cm.getNetworkCapabilities(n);
            return c != null && (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                || c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
        } catch (Exception e) { return false; }
    }

    private static InputStream open(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url + "?t=" + System.currentTimeMillis()).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(60000);
        c.setUseCaches(false);
        if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
        return c.getInputStream();
    }

    /** On Wi-Fi: download a newer page into files/www.new, then swap it in. */
    private void checkUpdate() {
        new Thread(new Runnable() {
            public void run() {
                try {
                    if (!onWifi()) return;
                    int remote = parseVer(readAll(open(UPDATE_BASE + "version.txt")));
                    if (remote <= localVersion()) return;
                    File tmp = new File(getFilesDir(), "www.new");
                    deleteTree(tmp);
                    String[] list = readAll(open(UPDATE_BASE + "files.txt")).split("\n");
                    for (String name : list) {
                        name = name.trim();
                        if (name.length() == 0 || name.contains("..")) continue;
                        copy(open(UPDATE_BASE + name), new File(tmp, name));
                    }
                    copy(open(UPDATE_BASE + "version.txt"), new File(tmp, "version.txt"));
                    File old = new File(getFilesDir(), "www.old");
                    deleteTree(old);
                    wwwDir().renameTo(old);
                    if (!tmp.renameTo(wwwDir())) { old.renameTo(wwwDir()); return; }
                    deleteTree(old);
                    runOnUiThread(new Runnable() {
                        public void run() {
                            Toast.makeText(Main.this, "Skaitukas atnaujintas! Nauja versija įsijungs kitą kartą atidarius.", Toast.LENGTH_LONG).show();
                        }
                    });
                } catch (Exception e) { /* try again next time */ }
            }
        }).start();
    }

    private static void deleteTree(File f) {
        if (!f.exists()) return;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        f.delete();
    }

    /** Called from the page. */
    public class Bridge {
        @JavascriptInterface
        public String saveFile(String name, String text) {
            try {
                byte[] data = text.getBytes(Charset.forName("UTF-8"));
                Uri shareUri = null;
                String where;
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues v = new ContentValues();
                    v.put("_display_name", name);
                    v.put("mime_type", "application/json");
                    v.put("relative_path", "Download/");
                    Uri u = getContentResolver().insert(Uri.parse("content://media/external/downloads"), v);
                    OutputStream o = getContentResolver().openOutputStream(u);
                    o.write(data);
                    o.close();
                    shareUri = u;
                    where = "Failas išsaugotas aplanke „Atsisiuntimai“ (Download): " + name;
                } else {
                    File d = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    d.mkdirs();
                    File f = new File(d, name);
                    FileOutputStream o = new FileOutputStream(f);
                    o.write(data);
                    o.close();
                    where = "Failas išsaugotas: " + f.getAbsolutePath();
                }
                if (shareUri != null) {
                    final Uri su = shareUri;
                    runOnUiThread(new Runnable() {
                        public void run() {
                            try {
                                Intent s = new Intent(Intent.ACTION_SEND);
                                s.setType("application/json");
                                s.putExtra(Intent.EXTRA_STREAM, su);
                                s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                startActivity(Intent.createChooser(s, "Siųsti įrašus"));
                            } catch (Exception e) { /* saved anyway */ }
                        }
                    });
                }
                return where;
            } catch (Exception e) {
                return "Nepavyko išsaugoti: " + e.getMessage();
            }
        }

        @JavascriptInterface
        public int version() { return localVersion(); }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.parseColor("#ffd84d"));
        installBundled();
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#ffd84d"));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest req) {
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            req.grant(req.getResources());
                        } else {
                            pendingMic = req;
                            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
                        }
                    }
                });
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (pendingFiles != null) pendingFiles.onReceiveValue(null);
                pendingFiles = cb;
                try {
                    Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("*/*");
                    startActivityForResult(i, 2);
                } catch (Exception e) {
                    pendingFiles = null;
                    return false;
                }
                return true;
            }
        });
        web.loadUrl(Uri.fromFile(new File(wwwDir(), "index.html")).toString());
        setContentView(web);
        checkUpdate();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        if (code == 1 && pendingMic != null) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) pendingMic.grant(pendingMic.getResources());
            else pendingMic.deny();
            pendingMic = null;
        }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        if (code == 2 && pendingFiles != null) {
            Uri u = (result == RESULT_OK && data != null) ? data.getData() : null;
            pendingFiles.onReceiveValue(u == null ? null : new Uri[]{u});
            pendingFiles = null;
        }
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript(
            "(function(){var s=document.querySelector('.scr:not([hidden])');if(!s)return false;" +
            "var b=s.querySelector('[data-back],#quit,#tomap,#cwmap');if(b){b.click();return true;}" +
            "if(s.id==='map'){var m=document.getElementById('mebtn');if(m){m.click();return true;}}return false;})()",
            new ValueCallback<String>() {
                @Override
                public void onReceiveValue(String v) {
                    if (!"true".equals(v)) finish();
                }
            });
    }

    @Override
    protected void onPause() { super.onPause(); web.onPause(); }

    @Override
    protected void onResume() { super.onResume(); web.onResume(); }
}
