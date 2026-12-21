package com.treino.diario;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;
import org.json.JSONObject;

/** Peso: mostra o último peso e abre a janela rápida para digitar o peso de hoje. */
public class TreinoWeightWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) update(c, m, id);
    }

    static void update(Context c, AppWidgetManager m, int id) {
        boolean dark = WStore.dark(c);
        int ink = dark ? 0xFFF1F1F3 : 0xFF1C1B18;
        int mut = dark ? 0xFF8D8E96 : 0xFF6D6A60;
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_weight);
        v.setInt(R.id.wt_root, "setBackgroundResource", dark ? R.drawable.w_bg_dark : R.drawable.w_bg_light);
        v.setInt(R.id.wt_btn, "setBackgroundResource", dark ? R.drawable.w_pill_dark : R.drawable.w_pill_light);
        v.setTextColor(R.id.wt_label, mut);
        v.setTextColor(R.id.wt_val, ink);
        v.setTextColor(R.id.wt_sub, mut);
        v.setTextColor(R.id.wt_btn, ink);

        JSONObject w = WStore.weight(c);
        if (w.optBoolean("has")) {
            double val = w.optDouble("v");
            v.setTextViewText(R.id.wt_val, WStore.fmt(round1(val)) + " kg");
            String d = w.optString("d", "");
            String when = d.equals(WStore.today()) ? "hoje"
                : d.length() == 10 ? d.substring(8) + "/" + d.substring(5, 7) : "";
            String sub = when;
            if (w.has("pv")) {
                double diff = round1(val - w.optDouble("pv"));
                sub += (sub.isEmpty() ? "" : " · ") + (diff > 0 ? "+" : "") + WStore.fmt(diff) + " kg";
            }
            v.setTextViewText(R.id.wt_sub, sub);
        } else {
            v.setTextViewText(R.id.wt_val, "– kg");
            v.setTextViewText(R.id.wt_sub, "abra o app uma vez");
        }

        Intent a = new Intent(c, QuickActivity.class);
        a.setData(Uri.parse("treino://wt/" + id));
        a.putExtra("mode", "weight");
        PendingIntent pi = PendingIntent.getActivity(c, id + 300000, a,
            PendingIntent.FLAG_UPDATE_CURRENT | TreinoWidget.immutableFlag());
        v.setOnClickPendingIntent(R.id.wt_btn, pi);
        v.setOnClickPendingIntent(R.id.wt_root, pi);
        m.updateAppWidget(id, v);
    }

    private static double round1(double x) { return Math.round(x * 10.0) / 10.0; }
}
