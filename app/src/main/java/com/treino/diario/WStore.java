package com.treino.diario;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Acesso compartilhado (app, widgets e QuickActivity) aos dados do widget. */
final class WStore {
    private WStore() {}

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("w", Context.MODE_PRIVATE); }
    static SharedPreferences cfg(Context c) { return c.getSharedPreferences("wcfg", Context.MODE_PRIVATE); }

    static String today() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }

    /** Tema efetivo: preferência do app (light/dark/auto) ou tema do sistema. */
    static boolean dark(Context c) {
        String t = sp(c).getString("th", "dark");
        if ("light".equals(t)) return false;
        if ("dark".equals(t)) return true;
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
            == Configuration.UI_MODE_NIGHT_YES;
    }

    static JSONObject snapshot(Context c) {
        try { return new JSONObject(sp(c).getString("d", "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    // ---------- fila de operações (o app web é o único que grava o localStorage) ----------
    static synchronized JSONArray queue(Context c) {
        try { return new JSONArray(sp(c).getString("q", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    static synchronized void enqueue(Context c, JSONObject op) {
        try {
            op.put("id", UUID.randomUUID().toString());
            JSONArray q = queue(c);
            q.put(op);
            sp(c).edit().putString("q", q.toString()).commit();
        } catch (Exception e) { /* ignora */ }
    }

    static synchronized void ack(Context c, JSONArray ids) {
        try {
            JSONArray q = queue(c), n = new JSONArray();
            for (int i = 0; i < q.length(); i++) {
                JSONObject o = q.getJSONObject(i);
                boolean done = false;
                for (int j = 0; j < ids.length(); j++) if (o.optString("id").equals(ids.optString(j))) done = true;
                if (!done) n.put(o);
            }
            sp(c).edit().putString("q", n.toString()).commit();
        } catch (Exception e) { /* ignora */ }
    }

    /** Lista de exercícios com as operações pendentes já refletidas (para o widget mostrar a carga nova). */
    static List<JSONObject> exercises(Context c, String filter) {
        List<JSONObject> out = new ArrayList<>();
        try {
            JSONObject s = snapshot(c);
            JSONArray ex = s.optJSONArray("ex");
            if (ex == null) ex = new JSONArray();
            JSONArray q = queue(c);
            String cur = s.optString("t", "");
            for (int i = 0; i < ex.length(); i++) {
                JSONObject x = new JSONObject(ex.getJSONObject(i).toString());
                for (int k = 0; k < q.length(); k++) {
                    JSONObject o = q.getJSONObject(k);
                    if (x.optString("n").equals(o.optString("n"))) x.put("l", opToLast(o));
                }
                out.add(x);
            }
            // exercícios criados pelo widget e ainda não importados pelo app
            for (int k = 0; k < q.length(); k++) {
                JSONObject o = q.getJSONObject(k);
                if (!"new".equals(o.optString("t"))) continue;
                boolean has = false;
                for (JSONObject x : out) if (x.optString("m").equalsIgnoreCase(o.optString("name"))) has = true;
                if (has) continue;
                JSONObject x = new JSONObject();
                x.put("n", o.optString("name")).put("m", o.optString("name")).put("g", o.optString("g"))
                    .put("s", "f").put("p", 9e8).put("l", opToLast(o));
                out.add(x);
            }
            List<JSONObject> res = new ArrayList<>();
            for (JSONObject x : out) {
                if ("all".equals(filter)) { res.add(x); continue; }
                if ("cur".equals(filter)) { if ("f".equals(x.optString("s"))) res.add(x); continue; }
                if (filter.equals(x.optString("g"))) res.add(x);
            }
            // "Treino atual" vazio → mostra tudo para o widget nunca ficar inútil
            if (res.isEmpty() && "cur".equals(filter)) res = out;
            java.util.Collections.sort(res, (a, b) -> Double.compare(a.optDouble("p", 0), b.optDouble("p", 0)));
            return res;
        } catch (Exception e) { return out; }
    }

    static JSONObject opToLast(JSONObject o) throws Exception {
        JSONObject l = new JSONObject();
        l.put("lab", "agora");
        if (o.has("v")) {
            l.put("v", o.opt("v")).put("u", o.optString("u", "kg")).put("r", o.opt("r")).put("sr", o.opt("sr"));
            l.put("raw", fmt(o.optDouble("v")) + " " + o.optString("u", "kg") + " / "
                + (o.isNull("r") || !o.has("r") ? "–" : o.optString("r"))
                + (o.has("sr") && !o.isNull("sr") ? " ×" + o.optString("sr") : ""));
        } else if (o.has("c") || o.has("i") || o.has("s")) {
            l.put("raw", "cardio registrado");
        } else l.put("raw", "novo exercício");
        return l;
    }

    static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v).replace('.', ',');
    }

    /**
     * Último peso conhecido: {has, v, pv (anterior, se houver), d (yyyy-MM-dd)}.
     * Já considera pesos digitados no widget que ainda não entraram no app.
     */
    static JSONObject weight(Context c) {
        JSONObject r = new JSONObject();
        try {
            JSONObject s = snapshot(c);
            double v = s.isNull("lw") || !s.has("lw") ? Double.NaN : s.optDouble("lw");
            double pv = s.isNull("pw") || !s.has("pw") ? Double.NaN : s.optDouble("pw");
            String d = s.optString("lwd", "");
            JSONArray q = queue(c);
            for (int k = 0; k < q.length(); k++) {
                JSONObject o = q.getJSONObject(k);
                if (!"weight".equals(o.optString("t"))) continue;
                String nd = o.optString("d");
                if (!nd.equals(d)) pv = v; // mesmo dia substitui; outro dia vira o novo "atual"
                v = o.optDouble("v");
                d = nd;
            }
            r.put("has", !Double.isNaN(v));
            if (!Double.isNaN(v)) r.put("v", v);
            if (!Double.isNaN(pv)) r.put("pv", pv);
            r.put("d", d);
        } catch (Exception e) { /* devolve o que tiver */ }
        return r;
    }

    /** Estado da dieta de hoje para o widget (já com água e refeições pendentes na fila). */
    static final class Diet {
        boolean has;
        String pk = "", plan = "";
        String[] names = new String[0];
        int[] kcal = new int[0];
        boolean[] done = new boolean[0];
        int water, goal = 4000;
    }

    static Diet diet(Context c) {
        Diet r = new Diet();
        try {
            JSONObject s = snapshot(c);
            JSONArray mn = s.optJSONArray("mn");
            if (mn == null || mn.length() == 0) return r;
            String today = today();
            boolean same = today.equals(s.optString("d")); // snapshot de outro dia: começa zerado
            int n = Math.min(mn.length(), 6);
            r.names = new String[n];
            r.kcal = new int[n];
            r.done = new boolean[n];
            JSONArray mk = s.optJSONArray("mk"), dn = s.optJSONArray("dn");
            for (int i = 0; i < n; i++) {
                r.names[i] = mn.optString(i);
                r.kcal[i] = mk == null ? 0 : mk.optInt(i);
            }
            if (same && dn != null) {
                for (int i = 0; i < dn.length(); i++) {
                    int x = dn.optInt(i, -1);
                    if (x >= 0 && x < n) r.done[x] = true;
                }
            }
            r.pk = s.optString("pk");
            r.plan = s.optString("pn");
            r.water = same ? s.optInt("w") : 0;
            r.goal = s.optInt("wg", 4000);
            JSONArray q = queue(c);
            for (int k = 0; k < q.length(); k++) {
                JSONObject o = q.getJSONObject(k);
                if (!today.equals(o.optString("d"))) continue;
                String t = o.optString("t");
                if ("water".equals(t)) {
                    r.water += o.optInt("ml");
                } else if ("meal".equals(t) && r.pk.equals(o.optString("p"))) {
                    int i = o.optInt("i", -1);
                    if (i >= 0 && i < n) r.done[i] = o.optBoolean("on");
                }
            }
            r.has = true;
        } catch (Exception e) { /* devolve o que tiver */ }
        return r;
    }

    static String filterOf(Context c, int id) { return cfg(c).getString("f" + id, "cur"); }
}
