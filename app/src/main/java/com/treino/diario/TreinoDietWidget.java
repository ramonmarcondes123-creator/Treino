package com.treino.diario;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONObject;

/** Dieta e água: barra de progresso da água, botão "+ Água" e um botão por refeição (marca/desmarca). */
public class TreinoDietWidget extends AppWidgetProvider {
    static final String ACT_WATER = "com.treino.diario.DIET_WATER";
    static final String ACT_MEAL = "com.treino.diario.DIET_MEAL";
    static final int WATER_STEP = 250; // ml por toque (igual ao botão do app)

    private static final int[] CELL = {R.id.d_m0, R.id.d_m1, R.id.d_m2, R.id.d_m3, R.id.d_m4, R.id.d_m5};
    private static final int[] ROW = {R.id.d_r0, R.id.d_r1, R.id.d_r2};

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) update(c, m, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle o) {
        update(c, m, id);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (ACT_WATER.equals(a)) {
            try {
                WStore.enqueue(c, new JSONObject().put("t", "water").put("d", WStore.today()).put("ml", WATER_STEP));
            } catch (Exception e) { /* ignora */ }
            afterOp(c);
        } else if (ACT_MEAL.equals(a)) {
            int idx = i.getIntExtra("i", -1);
            WStore.Diet d = WStore.diet(c);
            if (d.has && idx >= 0 && idx < d.done.length) {
                try {
                    WStore.enqueue(c, new JSONObject().put("t", "meal").put("d", WStore.today())
                        .put("p", d.pk).put("i", idx).put("on", !d.done[idx]));
                } catch (Exception e) { /* ignora */ }
                afterOp(c);
            }
        } else {
            super.onReceive(c, i);
        }
    }

    private static void afterOp(Context c) {
        TreinoWidget.refreshAll(c.getApplicationContext());
        if (QuickActivity.app != null) QuickActivity.app.drainNow(); // app aberto em segundo plano: grava na hora
    }

    private static PendingIntent bcast(Context c, String action, int id, String tag, int idx) {
        Intent it = new Intent(c, TreinoDietWidget.class).setAction(action);
        it.setData(Uri.parse("treino://diet/" + id + "/" + tag));
        if (idx >= 0) it.putExtra("i", idx);
        return PendingIntent.getBroadcast(c, 0, it, PendingIntent.FLAG_UPDATE_CURRENT | TreinoWidget.immutableFlag());
    }

    static void update(Context c, AppWidgetManager m, int id) {
        boolean dark = WStore.dark(c);
        int ink = dark ? 0xFFF1F1F3 : 0xFF1C1B18;
        int mut = dark ? 0xFF8D8E96 : 0xFF6D6A60;
        int okTxt = dark ? 0xFF9BD99F : 0xFF2E7D32;
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_diet);
        v.setInt(R.id.d_root, "setBackgroundResource", dark ? R.drawable.w_bg_dark : R.drawable.w_bg_light);
        v.setInt(R.id.d_wadd, "setBackgroundResource", dark ? R.drawable.w_pill_dark : R.drawable.w_pill_light);
        v.setTextColor(R.id.d_title, ink);
        v.setTextColor(R.id.d_count, mut);
        v.setTextColor(R.id.d_wtxt, mut);
        v.setTextColor(R.id.d_wadd, ink);

        WStore.Diet d = WStore.diet(c);
        int n = d.has ? d.names.length : 0;
        if (d.has) {
            int pct = d.goal > 0 ? Math.min(100, (int) Math.round(d.water * 100.0 / d.goal)) : 0;
            int done = 0, kcal = 0;
            for (int i = 0; i < n; i++) if (d.done[i]) { done++; kcal += d.kcal[i]; }
            v.setTextViewText(R.id.d_title, d.plan.isEmpty() ? "Dieta e água" : "Dieta · " + d.plan);
            v.setTextViewText(R.id.d_count, done + "/" + n + " refeições · " + kcal + " kcal");
            v.setTextViewText(R.id.d_wtxt, "Água  " + WStore.fmt(l(d.water)) + " / " + WStore.fmt(l(d.goal)) + " L  ·  " + pct + "%");
            v.setProgressBar(R.id.d_bar, 100, pct, false);
            v.setOnClickPendingIntent(R.id.d_wadd, bcast(c, ACT_WATER, id, "w", -1));
        } else {
            v.setTextViewText(R.id.d_title, "Dieta e água");
            v.setTextViewText(R.id.d_count, "");
            v.setTextViewText(R.id.d_wtxt, "Abra o app uma vez para carregar a dieta");
            v.setProgressBar(R.id.d_bar, 100, 0, false);
        }

        for (int r = 0; r < ROW.length; r++) v.setViewVisibility(ROW[r], 2 * r < n ? View.VISIBLE : View.GONE);
        for (int i = 0; i < CELL.length; i++) {
            if (i >= n) { v.setViewVisibility(CELL[i], View.INVISIBLE); continue; }
            boolean ok = d.done[i];
            v.setViewVisibility(CELL[i], View.VISIBLE);
            v.setTextViewText(CELL[i], (ok ? "✓ " : "○ ") + d.names[i]);
            v.setInt(CELL[i], "setBackgroundResource",
                ok ? (dark ? R.drawable.w_pill_done_dark : R.drawable.w_pill_done_light)
                   : (dark ? R.drawable.w_pill_dark : R.drawable.w_pill_light));
            v.setTextColor(CELL[i], ok ? okTxt : ink);
            v.setOnClickPendingIntent(CELL[i], bcast(c, ACT_MEAL, id, "m" + i, i));
        }

        // título abre o app
        v.setOnClickPendingIntent(R.id.d_title, PendingIntent.getActivity(c, id + 400000,
            new Intent(c, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | TreinoWidget.immutableFlag()));
        m.updateAppWidget(id, v);
    }

    private static double l(int ml) { return Math.round(ml / 10.0) / 100.0; }
}
