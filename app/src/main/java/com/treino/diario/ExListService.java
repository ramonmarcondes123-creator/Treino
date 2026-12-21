package com.treino.diario;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class ExListService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext(),
            intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0));
    }

    static class Factory implements RemoteViewsFactory {
        private final Context c;
        private final int id;
        private List<JSONObject> rows = new ArrayList<>();
        private JSONArray groups = new JSONArray();
        private boolean dark = true;

        Factory(Context c, int id) { this.c = c; this.id = id; }

        @Override public void onCreate() {}

        @Override
        public void onDataSetChanged() {
            rows = WStore.exercises(c, WStore.filterOf(c, id));
            groups = WStore.snapshot(c).optJSONArray("gr");
            if (groups == null) groups = new JSONArray();
            dark = WStore.dark(c);
        }

        @Override public void onDestroy() { rows.clear(); }
        @Override public int getCount() { return rows.size(); }

        private int groupColor(String g) {
            for (int i = 0; i < groups.length(); i++) {
                JSONObject o = groups.optJSONObject(i);
                if (o != null && g.equals(o.optString("k"))) {
                    try { return Color.parseColor(o.optString("c")); } catch (Exception e) { /* padrão */ }
                }
            }
            return Color.parseColor("#8D8E96");
        }

        @Override
        public RemoteViews getViewAt(int pos) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_row);
            if (pos < 0 || pos >= rows.size()) return v;
            JSONObject x = rows.get(pos);
            JSONObject l = x.optJSONObject("l");
            String last = l == null ? "" : l.optString("raw", "");
            v.setTextViewText(R.id.row_name, x.optString("m", x.optString("n")));
            v.setTextViewText(R.id.row_last, last);
            v.setTextColor(R.id.row_name, dark ? 0xFFF1F1F3 : 0xFF1C1B18);
            v.setTextColor(R.id.row_last, dark ? 0xFF8D8E96 : 0xFF6D6A60);
            v.setInt(R.id.row_bar, "setBackgroundColor", groupColor(x.optString("g")));
            Intent fill = new Intent();
            fill.putExtra("ex", x.optString("n"));
            v.setOnClickFillInIntent(R.id.row_root, fill);
            return v;
        }

        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public long getItemId(int p) { return p; }
        @Override public boolean hasStableIds() { return false; }
    }
}
