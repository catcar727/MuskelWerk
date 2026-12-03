package de.hitzler.muskelwerk.uhr;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.TextPaint;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** GoRilla MuskelWerk Uhr – komplett selbst gezeichnet für das runde Display. */
public class MainActivity extends Activity {
    static final int GOLD = Color.parseColor("#D4AF37"), GOLD_D = Color.parseColor("#8A7124"), MU = Color.parseColor("#8A8A8A"),
            LINE = Color.parseColor("#262626"), RED = Color.parseColor("#E5484D"), WHITE = Color.WHITE,
            GREEN = Color.parseColor("#3FBF6A"), ORANGE = Color.parseColor("#F08A3C");

    enum Screen { HOME, TRAIN, REST, SUMMARY }

    private Ui ui;
    private Screen screen = Screen.HOME;
    private String pickDay;
    private boolean focusKg = true;
    private JSONObject summary;
    private float rotAcc = 0;
    private String ver = "";
    private final Handler h = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) {}
        pickDay = Store.nextDay(this);
        ui = new Ui(this);
        setContentView(ui);
        ui.requestFocus();
        TrainService.listener = () -> h.post(this::refresh);
        if (Store.active(this) != null) { screen = Store.resting(this) ? Screen.REST : Screen.TRAIN; TrainService.start(this); keepOn(true); }
        askPermissions();
    }

    private void askPermissions() {
        List<String> p = new ArrayList<>();
        p.add(Build.VERSION.SDK_INT >= 36 ? "android.permission.health.READ_HEART_RATE" : Manifest.permission.BODY_SENSORS);
        if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS);
        List<String> need = new ArrayList<>();
        for (String x : p) if (checkSelfPermission(x) != android.content.pm.PackageManager.PERMISSION_GRANTED) need.add(x);
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 1);
    }

    private void keepOn(boolean on) {
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    /** Wechselt automatisch zwischen Training und Pause. */
    private void refresh() {
        JSONObject a = Store.active(this);
        if (a == null && (screen == Screen.TRAIN || screen == Screen.REST)) screen = Screen.HOME;
        if (a != null && screen == Screen.REST && !Store.resting(this)) screen = Screen.TRAIN;
        if (a != null && screen == Screen.TRAIN && Store.resting(this)) screen = Screen.REST;
        ui.invalidate();
    }

    @Override protected void onResume() { super.onResume(); TrainService.listener = () -> h.post(this::refresh); refresh(); h.post(ticker); }
    @Override protected void onPause() { h.removeCallbacks(ticker); super.onPause(); }
    @Override protected void onDestroy() { TrainService.listener = null; super.onDestroy(); }

    private final Runnable ticker = new Runnable() { @Override public void run() { refresh(); h.postDelayed(this, 500); } };

    private void buzz(int ms) {
        try { getSystemService(Vibrator.class).vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)); } catch (Exception ignored) {}
    }

    // ---------------------------------------------------------------- Aktionen
    private void startTraining() {
        Train.start(this, pickDay);
        TrainService.start(this);
        keepOn(true);
        focusKg = true;
        screen = Screen.TRAIN;
        buzz(30);
    }

    private void setDone(int feel) {
        JSONObject a = Store.active(this);
        if (a == null) return;
        boolean all = Train.completeSet(this, a, feel);
        buzz(40);
        if (all) finishTraining(); else { screen = Screen.REST; focusKg = true; }
    }

    private void finishTraining() {
        JSONObject a = Store.active(this);
        if (a == null) { screen = Screen.HOME; return; }
        summary = Train.finish(this, a);
        TrainService.stop(this);
        keepOn(false);
        screen = summary != null ? Screen.SUMMARY : Screen.HOME;
        pickDay = Store.nextDay(this);
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_SCROLL && ev.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)) {
            float d = -ev.getAxisValue(MotionEvent.AXIS_SCROLL) * ViewConfiguration.get(this).getScaledVerticalScrollFactor();
            rotAcc += d;
            int step = 0;
            while (rotAcc > 40) { step++; rotAcc -= 40; }
            while (rotAcc < -40) { step--; rotAcc += 40; }
            if (step != 0) onRotary(step);
            return true;
        }
        return super.onGenericMotionEvent(ev);
    }

    private void onRotary(int step) {
        if (screen == Screen.HOME && Store.active(this) == null) {
            int i = 0;
            for (int k = 0; k < Plan.DAYS.length; k++) if (Plan.DAYS[k].id.equals(pickDay)) i = k;
            pickDay = Plan.DAYS[((i + step) % Plan.DAYS.length + Plan.DAYS.length) % Plan.DAYS.length].id;
        } else if (screen == Screen.TRAIN) {
            JSONObject a = Store.active(this);
            if (a != null) Train.adjust(this, a, focusKg, step > 0 ? 1 : -1);
        } else if (screen == Screen.REST) {
            long end = Store.restEnd(this);
            if (end > 0) Store.setRest(this, Math.max(System.currentTimeMillis() + 1000, end + step * 5000L), Store.restDur(this), Store.restNext(this));
        }
        buzz(8);
        ui.invalidate();
    }

    // ---------------------------------------------------------------- Zeichnen & Antippen
    final class Ui extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL), med = Typeface.create("sans-serif-medium", Typeface.NORMAL),
                cond = Typeface.create("sans-serif-condensed", Typeface.BOLD);
        Bitmap kong;
        final List<Object[]> hits = new ArrayList<>(); // {RectF, Runnable}
        float W, S;

        Ui(Context c) {
            super(c);
            setFocusable(true);
            setFocusableInTouchMode(true);
            try { kong = BitmapFactory.decodeResource(getResources(), R.drawable.kong_head); } catch (Exception ignored) {}
        }

        float u(float v) { return v * S; } // 1 Einheit = 1/450 der Breite

        void text(Canvas c, String s, float x, float y, float size, int color, Typeface tf, Paint.Align al) {
            tp.setTypeface(tf); tp.setTextSize(u(size)); tp.setColor(color); tp.setTextAlign(al);
            c.drawText(s, u(x), u(y), tp);
        }

        String fit(String s, float size, Typeface tf, float maxW) {
            tp.setTypeface(tf); tp.setTextSize(u(size));
            if (tp.measureText(s) <= u(maxW)) return s;
            while (s.length() > 3 && tp.measureText(s + "…") > u(maxW)) s = s.substring(0, s.length() - 1);
            return s + "…";
        }

        void pill(Canvas c, float cx, float cy, float w, float hgt, int fill, String label, int tc, Runnable r) {
            RectF rr = new RectF(u(cx - w / 2), u(cy - hgt / 2), u(cx + w / 2), u(cy + hgt / 2));
            p.setStyle(Paint.Style.FILL); p.setColor(fill);
            c.drawRoundRect(rr, u(hgt / 2), u(hgt / 2), p);
            text(c, label, cx, cy + 6, 17, tc, med, Paint.Align.CENTER);
            hits.add(new Object[]{rr, r});
        }

        void ghost(Canvas c, float cx, float cy, float w, float hgt, String label, Runnable r) {
            RectF rr = new RectF(u(cx - w / 2), u(cy - hgt / 2), u(cx + w / 2), u(cy + hgt / 2));
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u(1.5f)); p.setColor(Color.parseColor("#444444"));
            c.drawRoundRect(rr, u(hgt / 2), u(hgt / 2), p);
            text(c, label, cx, cy + 6, 15, WHITE, med, Paint.Align.CENTER);
            hits.add(new Object[]{rr, r});
        }

        void zone(float x, float y, float w, float hh, Runnable r) { hits.add(new Object[]{new RectF(u(x), u(y), u(x + w), u(y + hh)), r}); }

        void ring(Canvas c, float r, float sweep, int color, float width) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u(width)); p.setStrokeCap(Paint.Cap.ROUND);
            RectF o = new RectF(u(225 - r), u(225 - r), u(225 + r), u(225 + r));
            p.setColor(LINE); c.drawArc(o, 0, 360, false, p);
            if (sweep > 0) { p.setColor(color); c.drawArc(o, -90, sweep, false, p); }
        }

        void heart(Canvas c, float x, float y, float s, int color) {
            Path hp = new Path();
            hp.moveTo(u(x), u(y + s * .9f));
            hp.cubicTo(u(x - s * 1.2f), u(y + s * .1f), u(x - s * .6f), u(y - s * .7f), u(x), u(y - s * .15f));
            hp.cubicTo(u(x + s * .6f), u(y - s * .7f), u(x + s * 1.2f), u(y + s * .1f), u(x), u(y + s * .9f));
            p.setStyle(Paint.Style.FILL); p.setColor(color); c.drawPath(hp, p);
        }

        void kongRing(Canvas c, float cx, float cy, float r) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u(4)); p.setColor(GOLD);
            c.drawCircle(u(cx), u(cy), u(r + 3), p);
            if (kong != null) {
                Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
                BitmapShader sh = new BitmapShader(kong, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                float sc = u(2 * r) / Math.min(kong.getWidth(), kong.getHeight());
                Matrix m = new Matrix(); m.setScale(sc, sc);
                m.postTranslate(u(cx) - kong.getWidth() * sc / 2, u(cy) - kong.getHeight() * sc / 2);
                sh.setLocalMatrix(m); bp.setShader(sh);
                c.drawCircle(u(cx), u(cy), u(r), bp);
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            W = getWidth(); S = W / 450f;
            c.drawColor(Color.BLACK);
            hits.clear();
            JSONObject a = Store.active(getContext());
            switch (screen) {
                case HOME: home(c, a); break;
                case TRAIN: if (a != null) train(c, a); else home(c, null); break;
                case REST: if (a != null) rest(c, a); else home(c, null); break;
                case SUMMARY: summary(c); break;
            }
        }

        void title(Canvas c, float y) {
            tp.setTypeface(med); tp.setTextSize(u(15));
            float w1 = tp.measureText("GoRilla MuskelWerk");
            tp.setTextSize(u(10));
            float w2 = tp.measureText(ver);
            float x0 = 225 - (w1 / S + 4 + w2 / S) / 2;
            text(c, "GoRilla MuskelWerk", x0, y, 15, WHITE, med, Paint.Align.LEFT);
            text(c, ver, x0 + w1 / S + 4, y - 6, 10, MU, med, Paint.Align.LEFT);
        }

        void home(Canvas c, JSONObject a) {
            title(c, 70);
            kongRing(c, 225, 148, 54);
            if (a != null) {
                Plan.Day d = Train.day(a);
                text(c, d.name, 225, 248, 30, WHITE, light, Paint.Align.CENTER);
                text(c, Train.doneCount(a) + " von " + Train.totalCount(a) + " Sätzen erledigt", 225, 276, 14, MU, med, Paint.Align.CENTER);
                pill(c, 225, 322, 210, 54, GOLD, "Weiter trainieren", Color.BLACK, () -> { screen = Store.resting(getContext()) ? Screen.REST : Screen.TRAIN; invalidate(); });
                ghost(c, 225, 380, 160, 40, "Beenden", () -> { finishTraining(); invalidate(); });
                return;
            }
            Plan.Day d = Plan.day(pickDay);
            boolean next = pickDay.equals(Store.nextDay(getContext()));
            text(c, next ? "HEUTE DRAN" : "TRAINING " + d.id, 225, 228, 11, GOLD, med, Paint.Align.CENTER);
            text(c, d.name, 225, 262, 32, WHITE, light, Paint.Align.CENTER);
            text(c, "‹", 62, 262, 32, MU, light, Paint.Align.CENTER);
            text(c, "›", 388, 262, 32, MU, light, Paint.Align.CENTER);
            zone(20, 220, 90, 60, () -> onRotary(-1));
            zone(340, 220, 90, 60, () -> onRotary(1));
            text(c, d.ex.length + " Übungen · 3 Sätze · Pause " + Train.fmtT(d.rest), 225, 288, 13, MU, med, Paint.Align.CENTER);
            pill(c, 225, 336, 220, 56, GOLD, "Training starten", Color.BLACK, MainActivity.this::startTraining);
            int wk = Store.weekCount(getContext()), g = Store.goal(getContext());
            text(c, "Woche " + wk + "/" + g, 225, 396, 13, wk >= g ? GOLD : MU, med, Paint.Align.CENTER);
        }

        void train(Canvas c, JSONObject a) {
            Plan.Day d = Train.day(a);
            Plan.Ex e = Train.curEx(a);
            JSONArray s = Train.sets(a, e.id);
            int o = Train.openSet(s);
            int done = Train.doneCount(a), total = Train.totalCount(a);
            ring(c, 216, 360f * done / Math.max(1, total), GOLD, 6);
            // Kopfzeile: Puls und Dauer
            int hr = TrainService.hr;
            heart(c, 172, 58, 8, RED);
            text(c, hr > 0 ? String.valueOf(hr) : "–", 186, 64, 16, WHITE, med, Paint.Align.LEFT);
            long sec = (System.currentTimeMillis() - a.optLong("t")) / 1000;
            text(c, Train.fmtT(sec), 278, 64, 16, MU, med, Paint.Align.RIGHT);
            int idx = a.optInt("cur", 0);
            text(c, "ÜBUNG " + (idx + 1) + " VON " + d.ex.length, 225, 100, 11, GOLD, med, Paint.Align.CENTER);
            text(c, fit(e.name, 21, med, 320), 225, 128, 21, WHITE, med, Paint.Align.CENTER);
            // Satz-Punkte
            float sx = 225 - (s.length() - 1) * 14;
            for (int i = 0; i < s.length(); i++) {
                boolean ok = s.optJSONObject(i).optBoolean("ok");
                p.setStyle(ok ? Paint.Style.FILL : Paint.Style.STROKE); p.setStrokeWidth(u(2));
                p.setColor(i == o ? WHITE : ok ? GOLD : MU);
                c.drawCircle(u(sx + i * 28), u(152), u(6), p);
            }
            text(c, o < 0 ? "Alle Sätze erledigt" : "Satz " + (o + 1) + " von " + s.length(), 225, 182, 13, MU, med, Paint.Align.CENTER);
            JSONObject x = s.optJSONObject(o < 0 ? s.length() - 1 : o);
            // Werte-Kästen: Gewicht und Wiederholungen (Lünette ändert den gewählten Wert)
            box(c, 150, 236, "kg", Train.fmtKg(x.optDouble("kg", 0)), focusKg, () -> { focusKg = true; invalidate(); });
            box(c, 300, 236, "Wdh.", String.valueOf(x.optInt("r", e.repsLo)), !focusKg, () -> { focusKg = false; invalidate(); });
            int up = a.optJSONObject("up") != null ? a.optJSONObject("up").optInt(e.id, 0) : 0;
            String hint = up > 0 ? "▲ Steigern · Ziel " : up < 0 ? "▼ Etwas leichter · Ziel " : "Ziel ";
            text(c, hint + e.repsLo + "–" + e.repsHi + " Wdh.", 225, 290, 12, up > 0 ? GOLD : up < 0 ? ORANGE : MU, med, Paint.Align.CENTER);
            text(c, "‹", 44, 242, 34, MU, light, Paint.Align.CENTER);
            text(c, "›", 406, 242, 34, MU, light, Paint.Align.CENTER);
            zone(14, 190, 56, 90, () -> { Train.move(getContext(), a, -1); invalidate(); });
            zone(380, 190, 56, 90, () -> { Train.move(getContext(), a, 1); invalidate(); });
            if (o >= 0) {
                // Daumen wie in der Handy-App: Satz fertig + Gefühl in einem Tipp
                thumb(c, 150, 346, GREEN, "👍", "leicht", () -> setDone(1));
                thumb(c, 225, 346, ORANGE, "👊", "passend", () -> setDone(2));
                thumb(c, 300, 346, RED, "👎", "zu schwer", () -> setDone(3));
            } else pill(c, 225, 344, 220, 58, GOLD, "Nächste Übung", Color.BLACK, () -> { Train.move(getContext(), a, 1); invalidate(); });
            text(c, "Training beenden", 225, 414, 11, MU, med, Paint.Align.CENTER);
            zone(150, 400, 150, 26, () -> { finishTraining(); invalidate(); });
        }

        void thumb(Canvas c, float cx, float cy, int color, String emoji, String label, Runnable r) {
            p.setStyle(Paint.Style.FILL); p.setColor(color);
            c.drawCircle(u(cx), u(cy), u(30), p);
            tp.setTypeface(Typeface.DEFAULT); tp.setTextSize(u(26)); tp.setTextAlign(Paint.Align.CENTER); tp.setColor(Color.WHITE);
            c.drawText(emoji, u(cx), u(cy + 9), tp);
            text(c, label, cx, cy + 46, 10, color, med, Paint.Align.CENTER);
            hits.add(new Object[]{new RectF(u(cx - 36), u(cy - 36), u(cx + 36), u(cy + 50)), r});
        }

        void box(Canvas c, float cx, float cy, String label, String val, boolean focus, Runnable r) {
            RectF rr = new RectF(u(cx - 64), u(cy - 40), u(cx + 64), u(cy + 40));
            p.setStyle(Paint.Style.FILL); p.setColor(Color.parseColor("#141414"));
            c.drawRoundRect(rr, u(20), u(20), p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u(focus ? 2.5f : 1.2f)); p.setColor(focus ? GOLD : Color.parseColor("#333333"));
            c.drawRoundRect(rr, u(20), u(20), p);
            text(c, val, cx, cy + 12, 36, WHITE, light, Paint.Align.CENTER);
            text(c, label, cx, cy + 32, 11, focus ? GOLD : MU, med, Paint.Align.CENTER);
            hits.add(new Object[]{rr, r});
        }

        void rest(Canvas c, JSONObject a) {
            long end = Store.restEnd(getContext());
            int dur = Math.max(1, Store.restDur(getContext()));
            long left = Math.max(0, end - System.currentTimeMillis());
            float frac = Math.min(1f, left / (dur * 1000f));
            int col = left <= 10_000 ? RED : GOLD;
            ring(c, 206, 360f * frac, col, 12);
            text(c, "PAUSE", 225, 120, 13, col, med, Paint.Align.CENTER);
            int lf = a.optInt("lastF", 0);
            if (lf > 0) text(c, lf == 1 ? "👍 leicht" : lf == 2 ? "👊 passend" : "👎 zu schwer", 225, 146, 12, lf == 1 ? GREEN : lf == 2 ? ORANGE : RED, med, Paint.Align.CENTER);
            text(c, Train.fmtT((left + 999) / 1000), 225, 222, 92, WHITE, light, Paint.Align.CENTER);
            int hr = TrainService.hr;
            heart(c, 205, 258, 7, RED);
            text(c, hr > 0 ? hr + " bpm" : "– bpm", 218, 264, 15, MU, med, Paint.Align.LEFT);
            text(c, "ALS NÄCHSTES", 225, 296, 10, MU, med, Paint.Align.CENTER);
            text(c, fit(Store.restNext(getContext()), 15, med, 300), 225, 318, 15, WHITE, med, Paint.Align.CENTER);
            ghost(c, 158, 366, 104, 46, "+15 s", () -> {
                Store.setRest(getContext(), Store.restEnd(getContext()) + 15_000, Store.restDur(getContext()) + 15, Store.restNext(getContext()));
                invalidate();
            });
            pill(c, 292, 366, 116, 46, GOLD, "Weiter ›", Color.BLACK, () -> { Store.clearRest(getContext()); screen = Screen.TRAIN; invalidate(); });
        }

        void summary(Canvas c) {
            JSONObject s = summary;
            ring(c, 216, 360, GOLD, 4);
            kongRing(c, 225, 96, 36);
            text(c, "Stark! Kong ist stolz.", 225, 168, 19, WHITE, med, Paint.Align.CENTER);
            if (s != null) {
                long min = Math.max(1, (s.optLong("end") - s.optLong("t")) / 60000);
                kv(c, 120, 214, String.valueOf(min), "MIN");
                kv(c, 225, 214, String.valueOf(s.optInt("sets")), "SÄTZE");
                kv(c, 330, 214, String.valueOf(s.optLong("vol")), "KG VOLUMEN");
                kv(c, 170, 286, s.optInt("hrAvg") > 0 ? String.valueOf(s.optInt("hrAvg")) : "–", "Ø PULS");
                kv(c, 280, 286, s.optInt("hrMax") > 0 ? String.valueOf(s.optInt("hrMax")) : "–", "MAX PULS");
                int[] fc = new int[4]; JSONObject ee = s.optJSONObject("e");
                if (ee != null) for (java.util.Iterator<String> it = ee.keys(); it.hasNext(); ) {
                    org.json.JSONArray arr = ee.optJSONArray(it.next()); if (arr == null) continue;
                    for (int k = 0; k < arr.length(); k++) { JSONObject x = arr.optJSONObject(k); if (x != null && x.optBoolean("ok")) fc[Math.max(0, Math.min(3, x.optInt("f", 0)))]++; }
                }
                if (fc[1] + fc[2] + fc[3] > 0) {
                    text(c, "👍 " + fc[1], 160, 322, 13, GREEN, med, Paint.Align.CENTER);
                    text(c, "👊 " + fc[2], 225, 322, 13, ORANGE, med, Paint.Align.CENTER);
                    text(c, "👎 " + fc[3], 290, 322, 13, RED, med, Paint.Align.CENTER);
                }
            }
            pill(c, 225, 372, 170, 48, GOLD, "Fertig", Color.BLACK, () -> { screen = Screen.HOME; summary = null; invalidate(); });
        }

        void kv(Canvas c, float x, float y, String v, String l) {
            text(c, v, x, y, 30, WHITE, light, Paint.Align.CENTER);
            text(c, l, x, y + 20, 10, MU, med, Paint.Align.CENTER);
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            if (ev.getAction() == MotionEvent.ACTION_UP) {
                for (int i = hits.size() - 1; i >= 0; i--) {
                    RectF r = (RectF) hits.get(i)[0];
                    if (r.contains(ev.getX(), ev.getY())) { ((Runnable) hits.get(i)[1]).run(); invalidate(); return true; }
                }
            }
            return true;
        }
    }
}
