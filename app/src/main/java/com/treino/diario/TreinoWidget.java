package com.treino.diario;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;

/** Widget em lista: toque no exercício para registrar uma carga. */
public class TreinoWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) update(c, m, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle o) {
        update(c, m, id);
    }

    @Override
    public void onDeleted(Context c, int[] ids) {
        android.content.SharedPreferences.Editor e = WStore.cfg(c).edit();
        for (int id : ids) e.remove("f" + id);
        e.apply();
    }

    static int immutableFlag() { return Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0; }
    static int mutableFlag() { return Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0; }

    static void update(Context c, AppWidgetManager m, int id) {
        boolean dark = WStore.dark(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_list);
        v.setInt(R.id.w_root, "setBackgroundResource", dark ? R.drawable.w_bg_dark : R.drawable.w_bg_light);
        v.setTextColor(R.id.w_title, dark ? 0xFFF1F1F3 : 0xFF1C1B18);
        v.setTextColor(R.id.w_empty, dark ? 0xFF8D8E96 : 0xFF6D6A60);
        v.setInt(R.id.w_add, "setBackgroundResource", dark ? R.drawable.w_pill_dark : R.drawable.w_pill_light);
        v.setTextColor(R.id.w_add, dark ? 0xFFF1F1F3 : 0xFF1C1B18);
        String f = WStore.filterOf(c, id);
        String title = "Registrar carga";
        if ("cur".equals(f)) {
            String t = WStore.snapshot(c).optString("t", "");
            if (!t.isEmpty()) title = t;
        }
        v.setTextViewText(R.id.w_title, title);

        // lista
        Intent svc = new Intent(c, ExListService.class);
        svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
        v.setRemoteAdapter(R.id.w_list, svc);
        v.setEmptyView(R.id.w_list, R.id.w_empty);

        // toque em uma linha → QuickActivity (modo carga)
        Intent tpl = new Intent(c, QuickActivity.class);
        tpl.setData(Uri.parse("treino://w/" + id + "/load"));
        tpl.putExtra("mode", "load");
        v.setPendingIntentTemplate(R.id.w_list, PendingIntent.getActivity(c, id, tpl,
            PendingIntent.FLAG_UPDATE_CURRENT | mutableFlag()));

        // botão "+ Exercício"
        Intent add = new Intent(c, QuickActivity.class);
        add.setData(Uri.parse("treino://w/" + id + "/new"));
        add.putExtra("mode", "new");
        v.setOnClickPendingIntent(R.id.w_add, PendingIntent.getActivity(c, id + 100000, add,
            PendingIntent.FLAG_UPDATE_CURRENT | immutableFlag()));

        // título abre o app
        Intent open = new Intent(c, MainActivity.class);
        v.setOnClickPendingIntent(R.id.w_title, PendingIntent.getActivity(c, id + 200000, open,
            PendingIntent.FLAG_UPDATE_CURRENT | immutableFlag()));

        m.updateAppWidget(id, v);
        m.notifyAppWidgetViewDataChanged(id, R.id.w_list);
    }

    /** Atualiza todos os widgets (lista e atalho). */
    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, TreinoWidget.class))) update(c, m, id);
        for (int id : m.getAppWidgetIds(new ComponentName(c, TreinoQuickWidget.class)))
            TreinoQuickWidget.update(c, m, id);
        for (int id : m.getAppWidgetIds(new ComponentName(c, TreinoWeightWidget.class)))
            TreinoWeightWidget.update(c, m, id);
        for (int id : m.getAppWidgetIds(new ComponentName(c, TreinoDietWidget.class)))
            TreinoDietWidget.update(c, m, id);
    }
}
