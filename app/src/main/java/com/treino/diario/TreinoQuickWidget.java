package com.treino.diario;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;

/** Atalho compacto: "Registrar carga" e "+ Exercício". */
public class TreinoQuickWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) update(c, m, id);
    }

    static void update(Context c, AppWidgetManager m, int id) {
        boolean dark = WStore.dark(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_quick);
        v.setInt(R.id.q_root, "setBackgroundResource", dark ? R.drawable.w_bg_dark : R.drawable.w_bg_light);
        int ink = dark ? 0xFFF1F1F3 : 0xFF1C1B18;
        v.setInt(R.id.q_load, "setBackgroundResource", dark ? R.drawable.w_pill_dark : R.drawable.w_pill_light);
        v.setInt(R.id.q_new, "setBackgroundResource", dark ? R.drawable.w_pill_dark : R.drawable.w_pill_light);
        v.setTextColor(R.id.q_load, ink);
        v.setTextColor(R.id.q_new, ink);

        Intent a = new Intent(c, QuickActivity.class);
        a.setData(Uri.parse("treino://q/" + id + "/load"));
        a.putExtra("mode", "load");
        v.setOnClickPendingIntent(R.id.q_load, PendingIntent.getActivity(c, id, a,
            PendingIntent.FLAG_UPDATE_CURRENT | TreinoWidget.immutableFlag()));

        Intent b = new Intent(c, QuickActivity.class);
        b.setData(Uri.parse("treino://q/" + id + "/new"));
        b.putExtra("mode", "new");
        v.setOnClickPendingIntent(R.id.q_new, PendingIntent.getActivity(c, id + 100000, b,
            PendingIntent.FLAG_UPDATE_CURRENT | TreinoWidget.immutableFlag()));
        m.updateAppWidget(id, v);
    }
}
