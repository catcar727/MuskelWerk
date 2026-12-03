package de.hitzler.muskelwerk.uhr;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

/**
 * Zustand des Trainings. Format der Trainings wie in der Handy-App
 * ({id, d, t, end, e:{übung:[{kg, r, ok}]}}), damit sie später übernommen werden können.
 */
final class Store {
    private static SharedPreferences p(Context c) { return c.getSharedPreferences("gorilla", Context.MODE_PRIVATE); }

    static JSONObject active(Context c) {
        try { String s = p(c).getString("active", null); return s == null ? null : new JSONObject(s); } catch (Exception e) { return null; }
    }

    static void saveActive(Context c, JSONObject a) {
        p(c).edit().putString("active", a == null ? null : a.toString()).apply();
        changed(c);
    }

    static JSONArray history(Context c) {
        try { return new JSONArray(p(c).getString("history", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    static void addHistory(Context c, JSONObject s) {
        JSONArray h = history(c);
        h.put(s);
        // nur die letzten 200 Trainings behalten
        if (h.length() > 200) {
            JSONArray n = new JSONArray();
            for (int i = h.length() - 200; i < h.length(); i++) n.put(h.opt(i));
            h = n;
        }
        p(c).edit().putString("history", h.toString()).apply();
        changed(c);
    }

    // ---------------------------------------------------------------- Pause
    static long restEnd(Context c) { return p(c).getLong("restEnd", 0); }
    static int restDur(Context c) { return p(c).getInt("restDur", 0); }
    static String restNext(Context c) { return p(c).getString("restNext", ""); }

    static void setRest(Context c, long end, int dur, String next) {
        p(c).edit().putLong("restEnd", end).putInt("restDur", dur).putString("restNext", next).apply();
        changed(c);
    }

    static void clearRest(Context c) { setRest(c, 0, 0, ""); }

    static boolean resting(Context c) { return restEnd(c) > System.currentTimeMillis(); }

    // ---------------------------------------------------------------- Auswertung
    /** Letzte Sätze einer Übung aus dem Verlauf (oder null). */
    static JSONArray lastSets(Context c, String exId) {
        JSONArray h = history(c);
        for (int i = h.length() - 1; i >= 0; i--) {
            JSONObject s = h.optJSONObject(i);
            if (s == null) continue;
            JSONObject e = s.optJSONObject("e");
            if (e != null && e.has(exId)) return e.optJSONArray(exId);
        }
        return null;
    }

    static long weekStart() {
        Calendar k = Calendar.getInstance();
        k.setFirstDayOfWeek(Calendar.MONDAY);
        k.set(Calendar.HOUR_OF_DAY, 0); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0);
        k.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        if (k.getTimeInMillis() > System.currentTimeMillis()) k.add(Calendar.DAY_OF_MONTH, -7);
        return k.getTimeInMillis();
    }

    static int weekCount(Context c) {
        JSONArray h = history(c);
        long ws = weekStart();
        int n = 0;
        for (int i = 0; i < h.length(); i++) { JSONObject s = h.optJSONObject(i); if (s != null && s.optLong("t") >= ws) n++; }
        return n;
    }

    static int goal(Context c) { return p(c).getInt("goal", 3); }

    /** Nächster Trainingstag: reihum A → B → C nach dem letzten Training. */
    static String nextDay(Context c) {
        JSONArray h = history(c);
        if (h.length() == 0) return Plan.DAYS[0].id;
        String last = h.optJSONObject(h.length() - 1).optString("d", "C");
        for (int i = 0; i < Plan.DAYS.length; i++) if (Plan.DAYS[i].id.equals(last)) return Plan.DAYS[(i + 1) % Plan.DAYS.length].id;
        return Plan.DAYS[0].id;
    }

    // ---------------------------------------------------------------- Infofelder aktualisieren
    static void changed(Context c) {
        for (Class<?> k : new Class<?>[]{CompRest.class, CompExercise.class, CompProgress.class, CompWeek.class}) {
            try { ComplicationDataSourceUpdateRequester.create(c, new ComponentName(c, k)).requestUpdateAll(); } catch (Throwable ignored) {}
        }
    }

    private Store() {}
}
