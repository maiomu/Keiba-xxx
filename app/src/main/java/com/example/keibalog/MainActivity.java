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
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
        Collections.sort(list, (a, b) -> Long.compare(a.optLong("id"), b.optLong("id")));
        return list;
    }

    private static String nameOf(JSONObject o) {
        String n = o.optString("name");
        if (!n.isEmpty()) return n;
        // older records
        String c = o.optString("course");
        int r = o.optInt("race");
        String s = (c + (r > 0 ? " " + r + "R" : "")).trim();
        return s.isEmpty() ? "RACE" : s;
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
        detailText.setText("IN " + yen(bet) + "   OUT " + yen(ret) + "   " + rate);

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
            empty.setPadding(0, dp(24), 0, 0);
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

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        left.addView(text(nameOf(o), 16, FG, 0.05f));

        boolean settled = o.optBoolean("settled", true);
        String sub = "IN " + yen(o.optLong("bet")) + "   OUT " + (settled ? yen(o.optLong("payout")) : "-");
        TextView subT = text(sub, 11, SUB, 0.15f);
        subT.setPadding(0, dp(4), 0, 0);
        left.addView(subT);
        r.addView(left);

        long p = o.optLong("payout") - o.optLong("bet");
        TextView pt = text(settled ? signed(p) : "…", 18, settled ? profitColor(p) : SUB, 0);
        pt.setGravity(Gravity.END);
        r.addView(pt);

        wrap.addView(r);
        wrap.addView(line(LINE));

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

        String name = existing != null ? nameOf(existing) : "";
        String bet = existing != null ? String.valueOf(existing.optLong("bet")) : "";
        String payout = "";
        if (existing != null && existing.optBoolean("settled", true)) payout = String.valueOf(existing.optLong("payout"));

        EditText eName = field(form, "RACE  レース名", name, false);
        eName.setHint("例: 東京11R ジャパンC");
        eName.setHintTextColor(LINE);
        EditText eBet = field(form, "IN  入れたお金", bet, true);
        EditText ePay = field(form, "OUT  返ってきたお金（まだなら空欄）", payout, true);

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
            if (eBet.getText().toString().trim().isEmpty() || vBet < 0) {
                Toast.makeText(this, "入れたお金を入力してください", Toast.LENGTH_SHORT).show();
                return;
            }
            if (vPay < 0) {
                Toast.makeText(this, "数字で入力してください", Toast.LENGTH_SHORT).show();
                return;
            }
            boolean settled = !ePay.getText().toString().trim().isEmpty();
            try {
                JSONObject o = existing != null ? existing : new JSONObject();
                if (existing == null) {
                    o.put("id", System.currentTimeMillis());
                    o.put("date", dateKey());
                }
                o.put("name", eName.getText().toString().trim());
                o.put("bet", vBet);
                o.put("payout", settled ? vPay : 0);
                o.put("settled", settled);
                if (existing == null) races.put(o);
            } catch (JSONException ex) {
                Toast.makeText(this, "保存できませんでした", Toast.LENGTH_SHORT).show();
                return;
            }
            save();
            refresh();
            dialog.dismiss();
        });
    }

    private void confirmDelete(JSONObject o) {
        new AlertDialog.Builder(this)
                .setMessage(nameOf(o) + " を削除しますか？")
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
