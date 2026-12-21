package com.treino.diario;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor(Bridge.night(getApplicationContext()) ? "#0C0C0E" : "#F4F2EC"));
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(getApplicationContext()), "Android");
        QuickActivity.app = this;
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    public void onConfigurationChanged(Configuration n) {
        super.onConfigurationChanged(n);
        if (web != null) web.evaluateJavascript("window.applyTheme&&applyTheme()", null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        QuickActivity.app = this;
        if (web != null) web.evaluateJavascript("window.takeW&&takeW();window.drainQ&&drainQ()", null);
    }

    private static final int REQ_BACKUP = 4711;

    /** Abre o seletor de arquivos para restaurar um backup (.json). */
    void pickBackup() {
        runOnUiThread(() -> {
            try {
                android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(android.content.Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                startActivityForResult(i, REQ_BACKUP);
            } catch (Exception e) {
                if (web != null) web.evaluateJavascript("importBackup('')", null);
            }
        });
    }

    @Override
    protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_BACKUP || res != RESULT_OK || data == null || data.getData() == null || web == null) return;
        String txt = "";
        try (java.io.InputStream in = getContentResolver().openInputStream(data.getData());
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            if (in != null) {
                byte[] b = new byte[8192];
                int n;
                while ((n = in.read(b)) > 0) {
                    out.write(b, 0, n);
                    if (out.size() > 20 * 1024 * 1024) { out.reset(); break; } // arquivo grande demais
                }
                txt = out.toString("UTF-8");
            }
        } catch (Exception e) { txt = ""; }
        web.evaluateJavascript("window.importBackup&&importBackup(" + JSONObject.quote(txt) + ")", null);
    }

    @Override
    protected void onDestroy() {
        if (QuickActivity.app == this) QuickActivity.app = null;
        super.onDestroy();
    }

    /** Pede ao app web para importar os registros feitos pelos widgets. */
    void drainNow() {
        runOnUiThread(() -> {
            if (web != null) web.evaluateJavascript("window.drainQ&&drainQ()", null);
        });
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript(
            "(function(){var o=document.querySelectorAll('dialog[open]'),d=o[o.length-1];if(d){d.close();return 1}return 0})()",
            r -> { if (!"1".equals(r)) finish(); });
    }

    static class Bridge {
        private final Context c;
        Bridge(Context c) { this.c = c; }

        static boolean night(Context c) {
            return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        }

        @JavascriptInterface
        public boolean isDark() { return night(c); }

        @JavascriptInterface
        public void sync(String json) {
            SharedPreferences p = c.getSharedPreferences("w", Context.MODE_PRIVATE);
            SharedPreferences.Editor e = p.edit().putString("d", json);
            boolean changed = false;
            try {
                JSONObject o = new JSONObject(json);
                String key = o.optString("th") + "|" + o.optString("t") + "|" + o.optString("ex") + "|" + o.optString("gr") + "|" + o.optString("lw") + o.optString("lwd")
                    + "|" + o.optString("d") + o.optString("w") + o.optString("pk") + o.optString("mn") + o.optString("dn") + o.optString("wg") + o.optString("mk");
                String h = Integer.toHexString(key.hashCode()) + ":" + key.length();
                if (!h.equals(p.getString("wh", ""))) { e.putString("wh", h).putString("th", o.optString("th", "dark")); changed = true; }
                String d = o.optString("d");
                int pend = d.equals(p.getString("wpd", "")) ? p.getInt("wpend", 0) : 0;
                e.putString("wd", d).putInt("wml", o.optInt("w") + pend);
            } catch (Exception x) {
                // mantém os valores anteriores
            }
            e.commit();
            if (changed) TreinoWidget.refreshAll(c);
        }

        @JavascriptInterface
        public String peekQ() { return WStore.queue(c).toString(); }

        @JavascriptInterface
        public void ackQ(String ids) {
            try { WStore.ack(c, new JSONArray(ids)); } catch (Exception x) { /* ignora */ }
            TreinoWidget.refreshAll(c);
        }

        @JavascriptInterface
        public void refreshWidgets() { TreinoWidget.refreshAll(c); }

        @JavascriptInterface
        public void setWidgetFilter(int id, String f) {
            WStore.cfg(c).edit().putString("f" + id, f).apply();
            TreinoWidget.refreshAll(c);
        }

        @JavascriptInterface
        public String widgetInfo() {
            JSONObject r = new JSONObject();
            try {
                AppWidgetManager m = AppWidgetManager.getInstance(c);
                boolean pin = Build.VERSION.SDK_INT >= 26 && m.isRequestPinAppWidgetSupported();
                r.put("pin", pin);
                JSONArray a = new JSONArray();
                Object[][] types = {{"list", TreinoWidget.class}, {"quick", TreinoQuickWidget.class}, {"weight", TreinoWeightWidget.class}, {"diet", TreinoDietWidget.class}};
                for (Object[] t : types) {
                    for (int id : m.getAppWidgetIds(new ComponentName(c, (Class<?>) t[1]))) {
                        JSONObject w = new JSONObject();
                        android.os.Bundle o = m.getAppWidgetOptions(id);
                        w.put("id", id).put("type", t[0]).put("filter", WStore.filterOf(c, id))
                            .put("w", o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0))
                            .put("h", o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0));
                        a.put(w);
                    }
                }
                r.put("widgets", a);
            } catch (Exception x) { /* devolve o que tiver */ }
            return r.toString();
        }

        @JavascriptInterface
        public String pinWidget(String type) {
            try {
                if (Build.VERSION.SDK_INT < 26) return "unsupported";
                AppWidgetManager m = AppWidgetManager.getInstance(c);
                if (!m.isRequestPinAppWidgetSupported()) return "unsupported";
                Class<?> k = "quick".equals(type) ? TreinoQuickWidget.class
                    : "weight".equals(type) ? TreinoWeightWidget.class
                    : "diet".equals(type) ? TreinoDietWidget.class : TreinoWidget.class;
                return m.requestPinAppWidget(new ComponentName(c, k), null, null) ? "ok" : "error";
            } catch (Exception x) { return "error"; }
        }

        @JavascriptInterface
        public void pickBackup() {
            if (QuickActivity.app != null) QuickActivity.app.pickBackup();
        }

        /** Salva um arquivo (base64) na pasta Downloads. Devolve "ok|nome" ou "error". */
        @JavascriptInterface
        public String saveFile(String name, String mime, String b64) {
            try {
                byte[] data = android.util.Base64.decode(b64, android.util.Base64.DEFAULT);
                if (Build.VERSION.SDK_INT >= 29) {
                    android.content.ContentValues v = new android.content.ContentValues();
                    v.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
                    v.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime);
                    v.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS);
                    android.net.Uri u = c.getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                    if (u == null) return "error";
                    java.io.OutputStream o = c.getContentResolver().openOutputStream(u);
                    if (o == null) return "error";
                    try { o.write(data); } finally { o.close(); }
                    String shown = name;
                    try {
                        android.database.Cursor q = c.getContentResolver().query(u,
                            new String[]{android.provider.MediaStore.MediaColumns.DISPLAY_NAME}, null, null, null);
                        if (q != null) {
                            try { if (q.moveToFirst()) shown = q.getString(0); } finally { q.close(); }
                        }
                    } catch (Exception x) { /* mantém o nome pedido */ }
                    return "ok|" + shown;
                }
                java.io.File dir = c.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS);
                if (dir == null) return "error";
                dir.mkdirs();
                java.io.File f = new java.io.File(dir, name);
                java.io.FileOutputStream o = new java.io.FileOutputStream(f);
                try { o.write(data); } finally { o.close(); }
                return "ok|" + f.getAbsolutePath();
            } catch (Exception x) {
                return "error";
            }
        }

        @JavascriptInterface
        public String takeWater() {
            SharedPreferences p = c.getSharedPreferences("w", Context.MODE_PRIVATE);
            String d = p.getString("wpd", "");
            int m = p.getInt("wpend", 0);
            if (m <= 0) return "";
            p.edit().putInt("wpend", 0).apply();
            return d + "|" + m;
        }
    }
}
