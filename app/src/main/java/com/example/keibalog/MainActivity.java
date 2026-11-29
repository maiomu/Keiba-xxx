package com.example.keibalog;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int BG = Color.BLACK;
    private static final int FG = Color.WHITE;
    private static final int SUB = 0xFF9E9E9E;
    private static final int LINE = 0xFF5A5A5A;
    private static final int PLUS = 0xFF8FD3A8;
    private static final int MINUS = 0xFFE57373;

    private static final String[] TYPES = {
            "単勝", "複勝", "枠連", "馬連", "ワイド", "馬単", "3連複", "3連単", "WIN5", "その他"
    };

    private SharedPreferences prefs;
    private JSONArray races;
    private final Calendar current = Calendar.getInstance();

    private Typeface light;
    private TextView dateText, profitText, detailText, totalText;
    private LinearLayout listLayout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        prefs = getSharedPreferences("keiba", MODE_PRIVATE);
        light = Typeface.create("sans-serif-light", Typeface.NORMAL);
        load();
        buildUi();
        refresh();
    }

    // ---------- data ----------

    private void load() {
        try {
            races = new JSONArray(prefs.getString("races", "[]"));
        } catch (JSONException e) {
            races = new JSONArray();
        }
    }

    private void save() {
        prefs.edit().putString("races", races.toString()).apply();
    }

    private String dateKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(current.getTime());
    }

    // ---------- ui helpers ----------

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView text(String s, float sp, int color, float spacing) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(light);
        t.setLetterSpacing(spacing);
        return t;
    }

    private View line(int color) {
        View v = new View(this);
        v.setBackgroundColor(color);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return v;
    }

    private static String yen(long v) {
        return String.format(Locale.JAPAN, "%,d", v);
    }

    private static String signed(long v) {
        return (v > 0 ? "+" : v < 0 ? "-" : "±") + yen(Math.abs(v));
    }

    private static int profitColor(long v) {
        return v > 0 ? PLUS : v < 0 ? MINUS : FG;
    }

    // ---------- layout ----------

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(44), dp(64), dp(44), dp(48));
        scroll.addView(root);

        // date row
        LinearLayout dateRow = new LinearLayout(this);
        dateRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev = text("‹", 26, SUB, 0);
        prev.setPadding(0, 0, dp(16), 0);
        prev.setOnClickListener(v -> shiftDay(-1));
        dateText = text("", 15, SUB, 0.05f);
        dateText.setOnClickListener(v -> pickDate());
        dateText.setOnLongClickListener(v -> {
            Calendar now = Calendar.getInstance();
            current.setTimeInMillis(now.getTimeInMillis());
            refresh();
            return true;
        });
        TextView next = text("›", 26, SUB, 0);
        next.setPadding(dp(16), 0, 0, 0);
        next.setOnClickListener(v -> shiftDay(1));
        dateRow.addView(prev);
        dateRow.addView(dateText);
        dateRow.addView(next);
        root.addView(dateRow);

        // big profit
        profitText = text("", 56, FG, 0);
        profitText.setPadding(0, dp(28), 0, dp(4));
        root.addView(profitText);
        root.addView(line(0xFFBDBDBD));

        detailText = text("", 12, SUB, 0.15f);
        detailText.setPadding(0, dp(10), 0, 0);
        root.addView(detailText);

        totalText = text("", 12, SUB, 0.15f);
        totalText.setPadding(0, dp(4), 0, 0);
        root.addView(totalText);

        // add button
        LinearLayout addRow = new LinearLayout(this);
        addRow.setGravity(Gravity.CENTER_VERTICAL);
        addRow.setPadding(0, dp(48), 0, dp(14));
        TextView plus = text("+", 24, FG, 0);
        plus.setLayoutParams(new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView addLabel = text("ADD RACE", 14, 0xFFCFCFCF, 0.3f);
        addRow.addView(plus);
        addRow.addView(addLabel);
        addRow.setOnClickListener(v -> showEditor(null));
        root.addView(addRow);
        LinearLayout addLineWrap = new LinearLayout(this);
        addLineWrap.setPadding(dp(56), 0, 0, 0);
        addLineWrap.addView(line(LINE));
        root.addView(addLineWrap);

        listLayout = new LinearLayout(this);
        listLayout.setOrientation(LinearLayout.VERTICAL);
        listLayout.setPadding(0, dp(8), 0, 0);
        root.addView(listLayout);

        setContentView(scroll);
    }

    private void shiftDay(int d) {
        current.add(Calendar.DAY_OF_MONTH, d);
        refresh();
    }

    private void pickDate() {
        new DatePickerDialog(this, (view, y, m, d) -> {
            current.set(y, m, d);
            refresh();
        }, current.get(Calendar.YEAR), current.get(Calendar.MONTH),
                current.get(Calendar.DAY_OF_MONTH)).show();
    }

    // ---------- render ----------

    private List<JSONObject> racesOfDay() {
        List<JSONObject> list = new ArrayList<>();
        String key = dateKey();
        for (int i = 0; i < races.length(); i++) {
            JSONObject o = races.optJSONObject(i);
            if (o != null && key.equals(o.optString("date"))) list.add(o);
        }
        Collections.sort(list, (a, b) -> {
            int c = a.optString("course").compareTo(b.optString("course"));
            if (c != 0) return c;
            c = Integer.compare(a.optInt("race"), b.optInt("race"));
            if (c != 0) return c;
            return Long.compare(a.optLong("id"), b.optLong("id"));
        });
        return list;
    }

    private void refresh() {
        String d = new SimpleDateFormat("yyyy.MM.dd", Locale.US).format(current.getTime());
        String w = new SimpleDateFormat("EEE", Locale.US).format(current.getTime()).toLowerCase(Locale.US);
        dateText.setText(d + "  " + w);

        List<JSONObject> day = racesOfDay();
        long bet = 0, ret = 0;
        for (JSONObject o : day) {
            bet += o.optLong("bet");
            ret += o.optLong("payout");
        }
        long profit = ret - bet;
        profitText.setText(signed(profit));
        profitText.setTextColor(day.isEmpty() ? SUB : profitColor(profit));
        String rate = bet > 0 ? Math.round(ret * 100.0 / bet) + "%" : "-";
        detailText.setText("BET " + yen(bet) + "   RETURN " + yen(ret) + "   " + rate);

        long tBet = 0, tRet = 0;
        for (int i = 0; i < races.length(); i++) {
            JSONObject o = races.optJSONObject(i);
            if (o == null) continue;
            tBet += o.optLong("bet");
            tRet += o.optLong("payout");
        }
        totalText.setText("TOTAL " + signed(tRet - tBet));

        listLayout.removeAllViews();
        if (day.isEmpty()) {
            TextView empty = text("NO RACE", 12, LINE, 0.3f);
            empty.setPadding(dp(56), dp(24), 0, 0);
            listLayout.addView(empty);
            return;
        }
        for (JSONObject o : day) listLayout.addView(row(o));
    }

    private View row(JSONObject o) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);

        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(20), 0, dp(14));

        TextView no = text(o.optInt("race") > 0 ? o.optInt("race") + "R" : "-", 18, FG, 0);
        no.setLayoutParams(new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(no);

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        String head = o.optString("course");
        String type = o.optString("type");
        mid.addView(text((head.isEmpty() ? "" : head + "  ") + type, 14, 0xFFCFCFCF, 0.1f));
        String sub = "BET " + yen(o.optLong("bet"));
        if (o.optBoolean("settled", true)) sub += "  →  " + yen(o.optLong("payout"));
        else sub += "  →  未確定";
        TextView subT = text(sub, 11, SUB, 0.05f);
        subT.setPadding(0, dp(3), 0, 0);
        mid.addView(subT);
        String memo = o.optString("memo");
        if (!memo.isEmpty()) {
            TextView m = text(memo, 11, LINE, 0.05f);
            m.setPadding(0, dp(2), 0, 0);
            mid.addView(m);
        }
        r.addView(mid);

        long p = o.optLong("payout") - o.optLong("bet");
        boolean settled = o.optBoolean("settled", true);
        TextView pt = text(settled ? signed(p) : "…", 16, settled ? profitColor(p) : SUB, 0);
        pt.setGravity(Gravity.END);
        r.addView(pt);

        wrap.addView(r);
        LinearLayout lw = new LinearLayout(this);
        lw.setPadding(dp(56), 0, 0, 0);
        lw.addView(line(LINE));
        wrap.addView(lw);

        wrap.setOnClickListener(v -> showEditor(o));
        wrap.setOnLongClickListener(v -> {
            confirmDelete(o);
            return true;
        });
        return wrap;
    }

    // ---------- editor ----------

    private EditText field(LinearLayout form, String label, String value, boolean number) {
        TextView l = text(label, 11, SUB, 0.2f);
        l.setPadding(0, dp(14), 0, 0);
        form.addView(l);
        EditText e = new EditText(this);
        e.setText(value);
        e.setTextColor(FG);
        e.setTypeface(light);
        e.setSingleLine(true);
        e.setInputType(number ? InputType.TYPE_CLASS_NUMBER : InputType.TYPE_CLASS_TEXT);
        form.addView(e);
        return e;
    }

    private static long parse(EditText e) {
        String s = e.getText().toString().replace(",", "").trim();
        if (s.isEmpty()) return 0;
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private void showEditor(JSONObject existing) {
        ScrollView sv = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(4), dp(24), dp(8));
        sv.addView(form);

        int nextRace = 1;
        for (JSONObject o : racesOfDay()) nextRace = Math.max(nextRace, Math.min(12, o.optInt("race") + 1));

        String course = existing != null ? existing.optString("course") : prefs.getString("lastCourse", "");
        String raceNo = existing != null ? String.valueOf(existing.optInt("race")) : String.valueOf(nextRace);
        String bet = existing != null ? String.valueOf(existing.optLong("bet")) : "";
        String payout = "";
        if (existing != null && existing.optBoolean("settled", true)) payout = String.valueOf(existing.optLong("payout"));
        String memo = existing != null ? existing.optString("memo") : "";

        EditText eCourse = field(form, "COURSE  競馬場", course, false);
        EditText eRace = field(form, "RACE  レース番号", raceNo, true);

        TextView tl = text("TYPE  券種", 11, SUB, 0.2f);
        tl.setPadding(0, dp(14), 0, 0);
        form.addView(tl);
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, TYPES);
        sp.setAdapter(ad);
        String t = existing != null ? existing.optString("type") : prefs.getString("lastType", TYPES[3]);
        for (int i = 0; i < TYPES.length; i++) if (TYPES[i].equals(t)) sp.setSelection(i);
        form.addView(sp);

        EditText eBet = field(form, "BET  購入金額", bet, true);
        EditText ePay = field(form, "RETURN  払戻（未確定なら空欄）", payout, true);
        EditText eMemo = field(form, "MEMO  買い目など", memo, false);

        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "ADD RACE" : "EDIT RACE")
                .setView(sv)
                .setPositiveButton("保存", null)
                .setNegativeButton("キャンセル", null);
        if (existing != null) b.setNeutralButton("削除", (dlg, w) -> confirmDelete(existing));
        AlertDialog dialog = b.create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            long vBet = parse(eBet);
            long vPay = parse(ePay);
            long vRace = parse(eRace);
            if (eBet.getText().toString().trim().isEmpty() || vBet < 0) {
                Toast.makeText(this, "購入金額を入れてください", Toast.LENGTH_SHORT).show();
                return;
            }
            if (vPay < 0 || vRace < 0) {
                Toast.makeText(this, "数字で入れてください", Toast.LENGTH_SHORT).show();
                return;
            }
            boolean settled = !ePay.getText().toString().trim().isEmpty();
            String c = eCourse.getText().toString().trim();
            String type = TYPES[sp.getSelectedItemPosition()];
            try {
                JSONObject o = existing != null ? existing : new JSONObject();
                if (existing == null) {
                    o.put("id", System.currentTimeMillis());
                    o.put("date", dateKey());
                }
                o.put("course", c);
                o.put("race", (int) vRace);
                o.put("type", type);
                o.put("bet", vBet);
                o.put("payout", settled ? vPay : 0);
                o.put("settled", settled);
                o.put("memo", eMemo.getText().toString().trim());
                if (existing == null) races.put(o);
            } catch (JSONException ex) {
                Toast.makeText(this, "保存できませんでした", Toast.LENGTH_SHORT).show();
                return;
            }
            prefs.edit().putString("lastCourse", c).putString("lastType", type).apply();
            save();
            refresh();
            dialog.dismiss();
        });
    }

    private void confirmDelete(JSONObject o) {
        new AlertDialog.Builder(this)
                .setMessage(o.optInt("race") + "R " + o.optString("type") + " を削除しますか？")
                .setPositiveButton("削除", (d, w) -> {
                    long id = o.optLong("id");
                    for (int i = 0; i < races.length(); i++) {
                        JSONObject x = races.optJSONObject(i);
                        if (x != null && x.optLong("id") == id) {
                            races.remove(i);
                            break;
                        }
                    }
                    save();
                    refresh();
                })
                .setNegativeButton("キャンセル", null)
                .show();
    }
}
