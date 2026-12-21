package com.treino.diario;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Janela de registro rápido aberta pelos widgets: registrar carga ou criar exercício. */
public class QuickActivity extends Activity {
    static MainActivity app; // definido pelo MainActivity enquanto estiver aberto

    private boolean dark, isNew;
    private int ink, mut;
    private List<JSONObject> list = new ArrayList<>();
    private JSONArray groups = new JSONArray();
    private Spinner spEx, spGrp;
    private TextView hint, err;
    private EditText etName;
    private LinearLayout fields;
    private EditText f1, f2, f3, f4;
    private Spinner spUnit;
    private boolean cardio;
    private boolean isWeight;
    private EditText etW;

    @Override
    protected void onCreate(Bundle b) {
        dark = WStore.dark(this);
        setTheme(dark ? R.style.QDark : R.style.QLight);
        super.onCreate(b);
        ink = dark ? 0xFFF1F1F3 : 0xFF1C1B18;
        mut = dark ? 0xFF8D8E96 : 0xFF6D6A60;
        isNew = "new".equals(getIntent().getStringExtra("mode"));
        isWeight = "weight".equals(getIntent().getStringExtra("mode"));
        if (isWeight) { buildWeight(); return; }
        list = WStore.exercises(this, "all");
        JSONArray g = WStore.snapshot(this).optJSONArray("gr");
        if (g != null) groups = g;
        // ordem: grupo, depois ordem do treino
        final JSONArray gg = groups;
        java.util.Collections.sort(list, (x, y) -> {
            int a = gi(gg, x.optString("g")), c = gi(gg, y.optString("g"));
            return a != c ? Integer.compare(a, c) : Double.compare(x.optDouble("p", 0), y.optDouble("p", 0));
        });

        if (isNew && groups.length() == 0) { fail("Abra o app uma vez para carregar os dados."); return; }
        if (!isNew && list.isEmpty()) { fail("Abra o app uma vez para carregar os exercícios."); return; }
        build();
    }

    private void fail(String m) {
        Toast.makeText(this, m, Toast.LENGTH_LONG).show();
        finish();
    }

    private static int gi(JSONArray g, String k) {
        for (int i = 0; i < g.length(); i++) if (k.equals(g.optJSONObject(i).optString("k"))) return i;
        return 99;
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + .5f); }

    private TextView label(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(12);
        v.setTextColor(mut);
        v.setPadding(0, dp(10), 0, dp(2));
        return v;
    }

    private EditText edit(String hintTxt, boolean decimal) {
        EditText e = new EditText(this);
        e.setHint(hintTxt);
        e.setSingleLine(true);
        e.setTextColor(ink);
        e.setHintTextColor(mut);
        e.setInputType(decimal ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
            : InputType.TYPE_CLASS_NUMBER);
        return e;
    }

    private LinearLayout.LayoutParams lp(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    private void build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(16), dp(20), dp(8));

        TextView title = new TextView(this);
        title.setText(isNew ? "Novo exercício" : "Registrar carga");
        title.setTextSize(20);
        title.setTextColor(ink);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        if (isNew) {
            root.addView(label("Nome do exercício"));
            etName = new EditText(this);
            etName.setSingleLine(true);
            etName.setHint("Ex.: Supino inclinado");
            etName.setTextColor(ink);
            etName.setHintTextColor(mut);
            etName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            etName.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});
            root.addView(etName);
            root.addView(label("Grupo muscular"));
            spGrp = new Spinner(this);
            List<String> gn = new ArrayList<>();
            for (int i = 0; i < groups.length(); i++) gn.add(groups.optJSONObject(i).optString("n"));
            spGrp.setAdapter(adapter(gn));
            spGrp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> p, View v, int i, long id) { renderFields(); }
                @Override public void onNothingSelected(AdapterView<?> p) {}
            });
            root.addView(spGrp);
            root.addView(label("Primeiro registro"));
        } else {
            root.addView(label("Exercício"));
            spEx = new Spinner(this);
            List<String> names = new ArrayList<>();
            int sel = 0;
            String want = getIntent().getStringExtra("ex");
            for (int i = 0; i < list.size(); i++) {
                names.add(list.get(i).optString("m", list.get(i).optString("n")));
                if (want != null && want.equals(list.get(i).optString("n"))) sel = i;
            }
            spEx.setAdapter(adapter(names));
            spEx.setSelection(sel);
            spEx.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> p, View v, int i, long id) { renderFields(); }
                @Override public void onNothingSelected(AdapterView<?> p) {}
            });
            root.addView(spEx);
            hint = new TextView(this);
            hint.setTextSize(13);
            hint.setTextColor(mut);
            hint.setPadding(0, dp(4), 0, 0);
            root.addView(hint);
        }

        fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        root.addView(fields);

        err = new TextView(this);
        err.setTextColor(0xFFE5484D);
        err.setTextSize(13);
        err.setPadding(0, dp(8), 0, 0);
        root.addView(err);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.END);
        bar.setPadding(0, dp(12), 0, 0);
        Button cancel = new Button(this);
        cancel.setText("Cancelar");
        cancel.setOnClickListener(v -> finish());
        Button ok = new Button(this);
        ok.setText("Salvar");
        ok.setOnClickListener(v -> save());
        bar.addView(cancel);
        bar.addView(ok);
        root.addView(bar);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
        renderFields();
    }

    /** Janela do widget de peso: um campo numérico e o botão Salvar. */
    private void buildWeight() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(16), dp(20), dp(8));

        TextView title = new TextView(this);
        title.setText("Registrar peso");
        title.setTextSize(20);
        title.setTextColor(ink);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        org.json.JSONObject w = WStore.weight(this);
        if (w.optBoolean("has")) {
            String d = w.optString("d", "");
            String when = d.equals(WStore.today()) ? "hoje"
                : d.length() == 10 ? d.substring(8) + "/" + d.substring(5, 7) : "";
            TextView last = new TextView(this);
            last.setText("Último: " + WStore.fmt(Math.round(w.optDouble("v") * 10.0) / 10.0) + " kg"
                + (when.isEmpty() ? "" : " (" + when + ")"));
            last.setTextSize(13);
            last.setTextColor(mut);
            last.setPadding(0, dp(4), 0, 0);
            root.addView(last);
        }

        root.addView(label("Peso de hoje (kg)"));
        etW = edit("Ex.: 81,7", true);
        etW.setTextSize(24);
        etW.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        etW.setOnEditorActionListener((v, actionId, ev) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) { saveWeight(); return true; }
            return false;
        });
        root.addView(etW);

        err = new TextView(this);
        err.setTextColor(0xFFE5484D);
        err.setTextSize(13);
        err.setPadding(0, dp(8), 0, 0);
        root.addView(err);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.END);
        bar.setPadding(0, dp(12), 0, 0);
        Button cancel = new Button(this);
        cancel.setText("Cancelar");
        cancel.setOnClickListener(v -> finish());
        Button ok = new Button(this);
        ok.setText("Salvar");
        ok.setOnClickListener(v -> saveWeight());
        bar.addView(cancel);
        bar.addView(ok);
        root.addView(bar);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
        etW.requestFocus();
    }

    private void saveWeight() {
        try {
            Double v = num(etW);
            if (v == null || v < 20 || v > 400) { err.setText("Informe um peso válido (em kg)."); return; }
            double r = Math.round(v * 10.0) / 10.0;
            JSONObject op = new JSONObject();
            op.put("t", "weight").put("d", WStore.today()).put("v", r);
            WStore.enqueue(this, op);
            TreinoWidget.refreshAll(getApplicationContext());
            if (app != null) app.drainNow(); // app aberto em segundo plano: grava na hora
            Toast.makeText(this, "Peso registrado: " + WStore.fmt(r) + " kg", Toast.LENGTH_SHORT).show();
            finish();
        } catch (Exception e) {
            err.setText("Não foi possível salvar.");
        }
    }

    private ArrayAdapter<String> adapter(List<String> items) {
        ArrayAdapter<String> a = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
            private View tint(View v) {
                if (v instanceof TextView) ((TextView) v).setTextColor(ink);
                return v;
            }
            @Override public View getView(int p, View c, ViewGroup g) { return tint(super.getView(p, c, g)); }
            @Override public View getDropDownView(int p, View c, ViewGroup g) { return tint(super.getDropDownView(p, c, g)); }
        };
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return a;
    }

    private JSONObject selected() {
        int i = spEx == null ? -1 : spEx.getSelectedItemPosition();
        return i >= 0 && i < list.size() ? list.get(i) : null;
    }

    private String selectedGroup() {
        int i = spGrp == null ? -1 : spGrp.getSelectedItemPosition();
        return i >= 0 && i < groups.length() ? groups.optJSONObject(i).optString("k") : "";
    }

    private void renderFields() {
        String g;
        JSONObject x = null;
        if (isNew) g = selectedGroup();
        else {
            x = selected();
            g = x == null ? "" : x.optString("g");
            JSONObject l = x == null ? null : x.optJSONObject("l");
            hint.setText(l == null ? "" : "Última: " + l.optString("raw") + (l.optString("lab").isEmpty() ? "" : "  (" + l.optString("lab") + ")"));
        }
        cardio = "cardio".equals(g);
        fields.removeAllViews();
        err.setText("");
        spUnit = null;
        f1 = f2 = f3 = f4 = null;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        if (cardio) {
            f1 = edit("Inclinação", true);
            f2 = edit("Km/h", true);
            f3 = edit("Calorias", true);
            row.addView(f1, lp(1));
            row.addView(f2, lp(1));
            row.addView(f3, lp(1));
            fields.addView(row);
        } else {
            f1 = edit("Carga", true);
            spUnit = new Spinner(this);
            List<String> u = new ArrayList<>();
            u.add("kg");
            u.add("u");
            spUnit.setAdapter(adapter(u));
            f2 = edit("Reps", false);
            f3 = edit("Séries", false);
            row.addView(f1, lp(1.3f));
            row.addView(spUnit, lp(1));
            fields.addView(row);
            LinearLayout row2 = new LinearLayout(this);
            row2.setOrientation(LinearLayout.HORIZONTAL);
            row2.addView(f2, lp(1));
            row2.addView(f3, lp(1));
            fields.addView(row2);
            // sugere a última carga
            if (x != null && x.optJSONObject("l") != null) {
                JSONObject l = x.optJSONObject("l");
                if (!l.isNull("v") && l.has("v")) {
                    f1.setText(WStore.fmt(l.optDouble("v")).replace(',', '.'));
                    if ("u".equals(l.optString("u"))) spUnit.setSelection(1);
                    if (!l.isNull("r") && l.has("r")) f2.setText(l.optString("r"));
                    if (!l.isNull("sr") && l.has("sr")) f3.setText(l.optString("sr"));
                    f1.selectAll();
                }
            }
        }
        f1.requestFocus();
    }

    private static Double num(EditText e) {
        if (e == null) return null;
        String s = e.getText().toString().trim().replace(',', '.');
        if (s.isEmpty()) return null;
        try { return Double.valueOf(s); } catch (Exception ex) { return null; }
    }

    private void save() {
        if (isWeight) { saveWeight(); return; }
        try {
            JSONObject op = new JSONObject();
            op.put("d", WStore.today());
            String key, name = "";
            if (isNew) {
                name = etName.getText().toString().trim();
                if (name.isEmpty()) { err.setText("Informe o nome do exercício."); return; }
                op.put("t", "new").put("name", name).put("g", selectedGroup());
                key = name;
            } else {
                JSONObject x = selected();
                if (x == null) { err.setText("Selecione um exercício."); return; }
                key = x.optString("n");
                op.put("t", "load").put("n", key);
            }
            if (cardio) {
                Double i = num(f1), s = num(f2), c = num(f3);
                if (i == null && s == null && c == null) { err.setText("Preencha ao menos um campo."); return; }
                if (i != null) op.put("i", i);
                if (s != null) op.put("s", s);
                if (c != null) op.put("c", c);
            } else {
                Double v = num(f1);
                if (v == null || v <= 0) { err.setText("Informe a carga."); return; }
                op.put("v", v).put("u", spUnit.getSelectedItemPosition() == 1 ? "u" : "kg");
                Double r = num(f2), sr = num(f3);
                if (r != null) op.put("r", r.intValue());
                if (sr != null) op.put("sr", sr.intValue());
            }
            WStore.enqueue(this, op);
            TreinoWidget.refreshAll(getApplicationContext());
            if (app != null) app.drainNow(); // app aberto em segundo plano: grava na hora
            Toast.makeText(this, isNew ? "Exercício criado: " + name : "Carga registrada", Toast.LENGTH_SHORT).show();
            finish();
        } catch (Exception e) {
            err.setText("Não foi possível salvar.");
        }
    }
}
