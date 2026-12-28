package com.doubao.arksim;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipboardManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class MainActivity extends Activity {
    private static final int FILE_CHOOSER_REQUEST = 1001;
    private static final int PICK_BASE_REQUEST = 2001;
    private static final String HOST = "appassets.androidplatform.net";
    private static final String MAIN_URL = "https://appassets.androidplatform.net/assets/index.html";
    private static final String BG = "#0B1220";

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;

    private final Object zipLock = new Object();
    private File baseFile;
    private File webOverrideFile;
    private ZipFile baseZip;

    private SharedPreferences prefs;
    private volatile boolean busy = false;
    private volatile boolean webSyncing = false;
    private volatile long copyDone = 0;
    private volatile long copyTotal = -1;
    private volatile String statusMsg = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("arksim", MODE_PRIVATE);

        Window window = getWindow();
        window.setStatusBarColor(Color.parseColor(BG));
        window.setNavigationBarColor(Color.parseColor(BG));
        window.getDecorView().setSystemUiVisibility(0);

        File dir = getExternalFilesDir(null);
        if (dir == null) dir = getFilesDir();
        if (!dir.exists()) dir.mkdirs();
        baseFile = new File(dir, "akdata_base.zip");
        webOverrideFile = new File(getFilesDir(), "web_index.html");
        openDataLocked();

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor(BG));

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        WebView.setWebContentsDebuggingEnabled(false);
        webView.addJavascriptInterface(new Bridge(), "AKShell");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                Uri uri = Uri.parse(url);
                if (HOST.equals(uri.getHost())) return false;
                if (url.startsWith("file://")) return false;
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); } catch (Exception ignored) {}
                    return true;
                }
                return false;
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (!HOST.equals(uri.getHost())) return null;
                String path = uri.getPath();
                if (path == null) return null;
                try {
                    if (path.equals("/") || path.equals("/assets") || path.equals("/assets/")
                            || path.equals("/assets/index.html") || path.equals("/assets/web/index.html")) {
                        return serveWebIndex();
                    }
                    if (path.equals("/assets/setup.html")) {
                        return serveApkAsset("setup.html", "text/html");
                    }
                    if (path.startsWith("/assets/web/")) {
                        return serveApkAsset("web/" + path.substring("/assets/web/".length()), mimeOf(path));
                    }
                    if (path.startsWith("/assets/")) {
                        String rel = path.substring("/assets/".length());
                        byte[] data = readData(rel);
                        if (data == null) data = readApkAsset(rel);
                        if (data == null) return textResponse("text/plain", 404, "Not Found", new byte[0], "UTF-8");
                        String mime = mimeOf(rel.toLowerCase(Locale.US));
                        String enc = isText(mime) ? "UTF-8" : null;
                        return textResponse(mime, 200, "OK", data, enc);
                    }
                } catch (Exception ignored) {}
                return null;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/*");
                try {
                    startActivityForResult(Intent.createChooser(intent, "选择图片"), FILE_CHOOSER_REQUEST);
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }
        });

        setContentView(webView);
        if (hasBaseData()) loadMain(); else loadSetup();
        syncWeb(false);
    }

    private class Bridge {
        @JavascriptInterface
        public String getStatus() {
            try {
                JSONObject o = new JSONObject();
                o.put("base", hasBaseData());
                o.put("baseSize", baseFile != null && baseFile.exists() ? baseFile.length() : 0);
                o.put("busy", busy);
                o.put("done", copyDone);
                o.put("total", copyTotal);
                o.put("msg", statusMsg == null ? "" : statusMsg);
                return o.toString();
            } catch (Exception e) { return "{}"; }
        }

        @JavascriptInterface
        public void pickBasePack() {
            runOnUiThread(new Runnable() {
                public void run() { if (!busy) launchZipPicker(); }
            });
        }

        /** 原「更新」入口：现在直接检查 GitHub 上的最新网页，不再需要 akupdate 包 */
        @JavascriptInterface
        public void pickUpdatePack() {
            runOnUiThread(new Runnable() {
                public void run() {
                    toast("正在检查网页更新…");
                    syncWeb(true);
                }
            });
        }

        @JavascriptInterface
        public void importBaseFromUrl() {
            final String url = configValue("data_url", "").trim();
            if (url.isEmpty() || url.contains("YOUR_GITHUB_USERNAME")) {
                runOnUiThread(new Runnable() { public void run() { toast("尚未配置数据包下载地址，请从本地导入"); } });
                return;
            }
            runOnUiThread(new Runnable() { public void run() { beginUrlImport(url, true); } });
        }

        @JavascriptInterface
        public void importFromUrlDialog() {
            runOnUiThread(new Runnable() { public void run() { if (!busy) showUrlDialog(); } });
        }

        @JavascriptInterface
        public void importFromUrl(final String url) {
            runOnUiThread(new Runnable() {
                public void run() { if (!busy) beginUrlImport(url, true); }
            });
        }

        @JavascriptInterface
        public void openApp() {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (busy) return;
                    loadMain();
                }
            });
        }
    }

    private String configValue(String key, String def) {
        try {
            InputStream in = getAssets().open("update_config.json");
            byte[] b;
            try { b = readAll(in); } finally { try { in.close(); } catch (Exception ignored) {} }
            JSONObject o = new JSONObject(new String(b, "UTF-8"));
            return o.optString(key, def);
        } catch (Exception e) { return def; }
    }

    /** 后台检查 GitHub 上的 web/index.html，有新版就覆盖本地缓存，下次启动/当前页面立即使用 */
    private void syncWeb(final boolean manual) {
        if (webSyncing) return;
        final String url = configValue("web_url", "").trim();
        if (url.isEmpty() || url.contains("YOUR_GITHUB_USERNAME")) {
            if (manual) toast("尚未配置网页更新地址");
            return;
        }
        long hours = 24;
        try { hours = Long.parseLong(configValue("check_hours", "24")); } catch (Exception ignored) {}
        final long last = prefs.getLong("lastWebCheck", 0L);
        if (!manual && System.currentTimeMillis() - last < hours * 3600000L) return;
        webSyncing = true;
        new Thread(new Runnable() {
            public void run() {
                boolean changed = false;
                String err = null;
                try {
                    HttpURLConnection conn = openConn(url);
                    try {
                        int code = conn.getResponseCode();
                        if (code == 200) {
                            InputStream in = conn.getInputStream();
                            byte[] data;
                            try { data = readAll(in); } finally { try { in.close(); } catch (Exception ignored) {} }
                            String txt = new String(data, "UTF-8");
                            if (data.length > 100000 && txt.contains("</html>") && txt.contains("<script")) {
                                byte[] old = null;
                                if (webOverrideFile.exists() && webOverrideFile.length() > 1000) {
                                    try { old = readFile(webOverrideFile); } catch (Exception ignored) {}
                                }
                                boolean same = old != null && java.util.Arrays.equals(old, data);
                                if (!same) {
                                    File tmp = new File(getFilesDir(), "web_index.tmp");
                                    FileOutputStream fo = new FileOutputStream(tmp);
                                    try { fo.write(data); fo.flush(); } finally { try { fo.close(); } catch (Exception ignored) {} }
                                    webOverrideFile.delete();
                                    if (!tmp.renameTo(webOverrideFile)) throw new IOException("保存网页更新失败");
                                    changed = true;
                                }
                                prefs.edit().putLong("lastWebCheck", System.currentTimeMillis()).apply();
                            } else {
                                err = "返回内容不是有效网页";
                            }
                        } else {
                            err = "HTTP " + code;
                        }
                    } finally { try { conn.disconnect(); } catch (Exception ignored) {} }
                } catch (Exception e) {
                    err = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                webSyncing = false;
                final boolean ch = changed;
                final String finalErr = err;
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (ch) {
                            toast("网页已更新到最新版");
                            try { webView.clearCache(true); } catch (Exception ignored) {}
                            loadMain();
                        } else if (manual) {
                            toast(finalErr == null ? "当前已是最新版本" : ("检查更新失败：" + finalErr));
                        }
                    }
                });
            }
        }).start();
    }

    private void launchZipPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(Intent.createChooser(intent, "选择离线数据包 akdata_base.zip"), PICK_BASE_REQUEST);
        } catch (Exception e) { toast("无法打开文件选择器"); }
    }

    private void toast(final String msg) {
        runOnUiThread(new Runnable() {
            public void run() {
                try { Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show(); } catch (Exception ignored) {}
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == PICK_BASE_REQUEST) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) beginImport(data.getData());
            return;
        }
        if (requestCode == FILE_CHOOSER_REQUEST) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getData() != null) result = new Uri[]{data.getData()};
                else if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    result = new Uri[count];
                    for (int i = 0; i < count; i++) result[i] = data.getClipData().getItemAt(i).getUri();
                }
            }
            if (filePathCallback != null) filePathCallback.onReceiveValue(result);
            filePathCallback = null;
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    private void beginImport(final Uri uri) {
        if (busy) return;
        busy = true; copyDone = 0; copyTotal = -1;
        statusMsg = "正在复制离线数据包（约 1.2GB，请保持应用在前台）…";
        new Thread(new Runnable() {
            public void run() {
                File tmp = null;
                try {
                    File dir = baseFile.getParentFile();
                    if (dir == null) dir = getFilesDir();
                    if (!dir.exists()) dir.mkdirs();
                    tmp = new File(dir, "import_" + System.currentTimeMillis() + ".tmp");
                    long total = -1;
                    try {
                        Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.SIZE}, null, null, null);
                        if (c != null) { if (c.moveToFirst() && !c.isNull(0)) total = c.getLong(0); c.close(); }
                    } catch (Exception ignored) {}
                    copyTotal = total;
                    InputStream in = getContentResolver().openInputStream(uri);
                    if (in == null) throw new IOException("无法读取所选文件");
                    OutputStream out = new BufferedOutputStream(new FileOutputStream(tmp), 131072);
                    byte[] buf = new byte[131072];
                    int n; long done = 0, last = 0;
                    try {
                        while ((n = in.read(buf)) > 0) {
                            out.write(buf, 0, n); done += n; copyDone = done;
                            long now = System.currentTimeMillis();
                            if (now - last > 300) {
                                last = now;
                                statusMsg = "正在导入数据包 " + humanSize(done) + (total > 0 ? " / " + humanSize(total) : "");
                            }
                        }
                        out.flush();
                    } finally {
                        try { out.close(); } catch (Exception ignored) {}
                        try { in.close(); } catch (Exception ignored) {}
                    }
                    commitBaseImport(tmp);
                    tmp = null;
                } catch (Exception e) {
                    if (tmp != null) tmp.delete();
                    failImport(e);
                }
            }
        }).start();
    }

    private void commitBaseImport(File tmp) throws Exception {
        statusMsg = "正在校验数据包…";
        ZipFile zf = new ZipFile(tmp);
        try {
            if (zf.size() < 1) throw new IOException("数据包是空的");
            boolean hasData = zf.getEntry("index.html") != null || zf.getEntry("images/") != null;
            if (!hasData) {
                java.util.Enumeration<? extends ZipEntry> en = zf.entries();
                while (en.hasMoreElements()) {
                    ZipEntry ze = en.nextElement();
                    if (!ze.isDirectory()) { hasData = true; break; }
                }
            }
            if (!hasData) throw new IOException("不是有效的数据包");
        } finally { try { zf.close(); } catch (Exception ignored) {} }
        synchronized (zipLock) {
            closeZipLocked();
            baseFile.delete();
            if (!tmp.renameTo(baseFile)) throw new IOException("保存数据包失败");
            openDataLocked();
        }
        statusMsg = "离线数据导入完成";
        busy = false;
        runOnUiThread(new Runnable() {
            public void run() {
                try { webView.clearCache(true); } catch (Exception ignored) {}
                loadMain();
                toast("离线数据包导入完成");
            }
        });
    }

    private void failImport(Exception e) {
        busy = false;
        statusMsg = "导入失败：" + (e.getMessage() == null ? e.toString() : e.getMessage());
        toast(statusMsg);
    }

    private void beginUrlImport(final String url, final boolean isBase) {
        if (busy) return;
        if (url == null || url.trim().length() < 10) { toast("链接无效"); return; }
        busy = true; copyDone = 0; copyTotal = -1;
        statusMsg = "正在连接数据服务器…";
        new Thread(new Runnable() {
            public void run() {
                File tmp = null;
                try {
                    File dir = baseFile.getParentFile();
                    if (dir == null) dir = getFilesDir();
                    if (!dir.exists()) dir.mkdirs();
                    tmp = new File(dir, "dl_" + System.currentTimeMillis() + ".tmp");
                    HttpURLConnection conn = openConn(url.trim());
                    try {
                        int code = conn.getResponseCode();
                        if (code >= 400) throw new IOException("服务器返回 " + code);
                        long total = conn.getContentLength();
                        if (total > 0) copyTotal = total;
                        InputStream in = conn.getInputStream();
                        OutputStream out = new BufferedOutputStream(new FileOutputStream(tmp), 131072);
                        byte[] buf = new byte[131072];
                        int n; long done = 0, last = 0;
                        try {
                            while ((n = in.read(buf)) > 0) {
                                out.write(buf, 0, n); done += n; copyDone = done;
                                long now = System.currentTimeMillis();
                                if (now - last > 300) {
                                    last = now;
                                    statusMsg = "正在下载数据包 " + humanSize(done) + (total > 0 ? " / " + humanSize(total) : "");
                                }
                            }
                            out.flush();
                        } finally {
                            try { out.close(); } catch (Exception ignored) {}
                            try { in.close(); } catch (Exception ignored) {}
                        }
                    } finally { try { conn.disconnect(); } catch (Exception ignored) {} }
                    statusMsg = "下载完成，正在校验…";
                    commitBaseImport(tmp);
                    tmp = null;
                } catch (Exception e) {
                    if (tmp != null) tmp.delete();
                    failImport(e);
                }
            }
        }).start();
    }

    private HttpURLConnection openConn(String url) throws IOException {
        String cur = url;
        for (int i = 0; i < 6; i++) {
            HttpURLConnection c = (HttpURLConnection) new URL(cur).openConnection();
            c.setConnectTimeout(20000);
            c.setReadTimeout(45000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) ArkSim/3.0");
            int code = c.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = c.getHeaderField("Location");
                try { c.disconnect(); } catch (Exception ignored) {}
                if (loc == null) throw new IOException("重定向地址缺失");
                cur = new URL(new URL(cur), loc).toString();
                continue;
            }
            return c;
        }
        throw new IOException("重定向次数过多");
    }

    private void showUrlDialog() {
        try {
            final EditText et = new EditText(this);
            et.setHint("https://…/akdata_base.zip");
            et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            int pad = (int) (18 * getResources().getDisplayMetrics().density);
            String clip = "";
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
                    CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                    if (t != null && t.toString().trim().startsWith("http")) clip = t.toString().trim();
                }
            } catch (Exception ignored) {}
            if (clip.length() > 0) et.setText(clip);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(pad, pad / 3, pad, 0);
            box.addView(et);
            new AlertDialog.Builder(this)
                    .setTitle("下载离线数据包")
                    .setMessage("粘贴 akdata_base.zip 直链，下载完成后自动导入并离线可用。")
                    .setView(box)
                    .setNegativeButton("取消", null)
                    .setPositiveButton("下载并导入", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) {
                            String u = et.getText() == null ? "" : et.getText().toString().trim();
                            if (!(u.startsWith("http://") || u.startsWith("https://"))) { toast("请填写以 http:// 或 https:// 开头的直链"); return; }
                            beginUrlImport(u, true);
                        }
                    }).show();
        } catch (Exception e) { toast("无法打开输入框"); }
    }

    private static String humanSize(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024L * 1024L) return String.format(Locale.US, "%.1f KB", b / 1024.0);
        if (b < 1024L * 1024L * 1024L) return String.format(Locale.US, "%.1f MB", b / 1048576.0);
        return String.format(Locale.US, "%.2f GB", b / 1073741824.0);
    }

    private boolean hasBaseData() {
        synchronized (zipLock) { return baseZip != null; }
    }

    private void openDataLocked() {
        closeZipLocked();
        try {
            if (baseFile != null && baseFile.exists() && baseFile.length() > 1000) {
                ZipFile z = new ZipFile(baseFile);
                if (z.size() > 0) baseZip = z; else z.close();
            }
        } catch (Exception e) { baseZip = null; }
    }

    private void closeZipLocked() {
        if (baseZip != null) {
            try { baseZip.close(); } catch (Exception ignored) {}
            baseZip = null;
        }
    }

    private byte[] readData(String rel) {
        synchronized (zipLock) {
            if (baseZip != null) {
                try {
                    ZipEntry e = baseZip.getEntry(rel);
                    if (e != null && !e.isDirectory()) {
                        InputStream in = baseZip.getInputStream(e);
                        try { return readAll(in); } finally { try { in.close(); } catch (Exception ignored) {} }
                    }
                } catch (Exception ignored) {}
            }
        }
        return null;
    }

    private byte[] readApkAsset(String rel) {
        try {
            InputStream in = getAssets().open(rel);
            try { return readAll(in); } finally { try { in.close(); } catch (Exception ignored) {} }
        } catch (Exception e) { return null; }
    }

    private WebResourceResponse serveWebIndex() {
        byte[] data = null;
        try {
            if (webOverrideFile != null && webOverrideFile.exists() && webOverrideFile.length() > 1000) {
                data = readFile(webOverrideFile);
            }
        } catch (Exception ignored) {}
        if (data == null) data = readApkAsset("web/index.html");
        if (data == null) return textResponse("text/html", 404, "Not Found", "缺少网页资源".getBytes(), "UTF-8");
        return textResponse("text/html", 200, "OK", data, "UTF-8");
    }

    private WebResourceResponse serveApkAsset(String rel, String mime) {
        byte[] data = readApkAsset(rel);
        if (data == null) return textResponse("text/plain", 404, "Not Found", new byte[0], "UTF-8");
        return textResponse(mimeOf(rel.toLowerCase(Locale.US)), 200, "OK", data, "UTF-8");
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return bo.toByteArray();
    }

    private static byte[] readFile(File f) throws IOException {
        InputStream in = new java.io.FileInputStream(f);
        try { return readAll(in); } finally { try { in.close(); } catch (Exception ignored) {} }
    }

    private static boolean isText(String mime) {
        return mime.startsWith("text/") || mime.contains("json") || mime.contains("javascript") || mime.contains("xml");
    }

    private static WebResourceResponse textResponse(String mime, int code, String reason, byte[] body, String enc) {
        Map<String, String> headers = new HashMap<String, String>();
        headers.put("Cache-Control", "no-store, no-cache, must-revalidate");
        headers.put("Pragma", "no-cache");
        headers.put("Access-Control-Allow-Origin", "*");
        return new WebResourceResponse(mime, enc, code, reason, headers, new ByteArrayInputStream(body));
    }

    private void loadMain() {
        if (webView == null) return;
        webView.loadUrl(MAIN_URL + "?v=" + System.currentTimeMillis());
    }

    private void loadSetup() {
        if (webView == null) return;
        webView.loadUrl("https://appassets.androidplatform.net/assets/setup.html?v=" + System.currentTimeMillis());
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        synchronized (zipLock) { closeZipLocked(); }
        super.onDestroy();
    }

    private static String mimeOf(String p) {
        if (p.endsWith(".html") || p.endsWith(".htm")) return "text/html";
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".jpg") || p.endsWith(".jpeg")) return "image/jpeg";
        if (p.endsWith(".webp")) return "image/webp";
        if (p.endsWith(".gif")) return "image/gif";
        if (p.endsWith(".svg")) return "image/svg+xml";
        if (p.endsWith(".css")) return "text/css";
        if (p.endsWith(".js")) return "application/javascript";
        if (p.endsWith(".json")) return "application/json";
        if (p.endsWith(".woff2")) return "font/woff2";
        if (p.endsWith(".woff")) return "font/woff";
        if (p.endsWith(".ttf")) return "font/ttf";
        if (p.endsWith(".mp3")) return "audio/mpeg";
        if (p.endsWith(".ogg")) return "audio/ogg";
        return "application/octet-stream";
    }
}
