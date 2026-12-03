package de.hitzler.muskelwerk.uhr;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

/** Trainingsablauf: Start, Satz abhaken, Pause, Abschluss. */
final class Train {
    static Plan.Day day(JSONObject a) { return Plan.day(a.optString("d", "A")); }

    static Plan.Ex curEx(JSONObject a) {
        Plan.Day d = day(a);
        int i = Math.max(0, Math.min(d.ex.length - 1, a.optInt("cur", 0)));
        return Plan.EX.get(d.ex[i]);
    }

    static JSONArray sets(JSONObject a, String exId) {
        JSONObject e = a.optJSONObject("e");
        return e == null ? new JSONArray() : e.optJSONArray(exId);
    }

    static int openSet(JSONArray s) {
        for (int i = 0; i < s.length(); i++) if (!s.optJSONObject(i).optBoolean("ok")) return i;
        return -1;
    }

    static int doneCount(JSONObject a) {
        int n = 0;
        for (String k : day(a).ex) { JSONArray s = sets(a, k); for (int i = 0; i < s.length(); i++) if (s.optJSONObject(i).optBoolean("ok")) n++; }
        return n;
    }

    static int totalCount(JSONObject a) {
        int n = 0;
        for (String k : day(a).ex) n += sets(a, k).length();
        return n;
    }

    /** Vorschlag wie in der Handy-App: letztes Gewicht, +Steigerung wenn alle Sätze das obere Wiederholungsziel erreicht haben. */
    static float[] suggest(Context c, Plan.Ex e) {
        JSONArray last = Store.lastSets(c, e.id);
        float kg = e.dev.equals("kh") ? 5f : 10f;
        int r = e.repsLo;
        boolean up = false;
        if (last != null && last.length() > 0) {
            float mx = 0; boolean allTop = true; int rr = 0;
            for (int i = 0; i < last.length(); i++) {
                JSONObject x = last.optJSONObject(i);
                if (x == null || !x.optBoolean("ok")) { allTop = false; continue; }
                mx = Math.max(mx, (float) x.optDouble("kg", 0));
                rr = Math.max(rr, x.optInt("r", 0));
                if (x.optInt("r", 0) < e.repsHi) allTop = false;
            }
            if (mx > 0) kg = mx;
            if (rr > 0) r = Math.min(rr, e.repsHi);
            if (allTop && mx > 0) { kg = mx + e.inc; r = e.repsLo; up = true; }
        }
        return new float[]{kg, r, up ? 1 : 0};
    }

    static JSONObject start(Context c, String dayId) {
        try {
            Plan.Day d = Plan.day(dayId);
            JSONObject a = new JSONObject();
            a.put("id", "u" + System.currentTimeMillis());
            a.put("d", d.id);
            a.put("t", System.currentTimeMillis());
            a.put("cur", 0);
            a.put("src", "uhr");
            JSONObject e = new JSONObject();
            JSONObject up = new JSONObject();
            for (String k : d.ex) {
                Plan.Ex x = Plan.EX.get(k);
                float[] sg = suggest(c, x);
                JSONArray s = new JSONArray();
                for (int i = 0; i < x.sets; i++) {
                    JSONObject o = new JSONObject();
                    o.put("kg", sg[0]); o.put("r", (int) sg[1]); o.put("ok", false);
                    s.put(o);
                }
                e.put(k, s);
                if (sg[2] > 0) up.put(k, true);
            }
            a.put("e", e);
            a.put("up", up);
            a.put("hrSum", 0); a.put("hrN", 0); a.put("hrMax", 0);
            Store.saveActive(c, a);
            Store.clearRest(c);
            return a;
        } catch (Exception ex) {
            return null;
        }
    }

    /** Ändert Gewicht/Wdh. des offenen Satzes der aktuellen Übung. */
    static void adjust(Context c, JSONObject a, boolean kg, int dir) {
        try {
            Plan.Ex e = curEx(a);
            JSONArray s = sets(a, e.id);
            int i = openSet(s);
            if (i < 0) i = s.length() - 1;
            JSONObject x = s.getJSONObject(i);
            if (kg) x.put("kg", Math.max(0, Math.round((x.optDouble("kg", 0) + dir * e.inc) * 100) / 100.0));
            else x.put("r", Math.max(0, Math.min(99, x.optInt("r", e.repsLo) + dir)));
            Store.saveActive(c, a);
        } catch (Exception ignored) {}
    }

    static String nextHint(JSONObject a) {
        Plan.Day d = day(a);
        Plan.Ex e = curEx(a);
        int o = openSet(sets(a, e.id));
        if (o >= 0) return e.name + " · Satz " + (o + 1);
        for (String k : d.ex) if (openSet(sets(a, k)) >= 0) return Plan.EX.get(k).name;
        return "Training beenden";
    }

    /** Satz abhaken; startet die Pause. Gibt true zurück, wenn alle Sätze erledigt sind. */
    static boolean completeSet(Context c, JSONObject a) {
        try {
            Plan.Day d = day(a);
            Plan.Ex e = curEx(a);
            JSONArray s = sets(a, e.id);
            int i = openSet(s);
            if (i < 0) return allDone(a);
            JSONObject x = s.getJSONObject(i);
            x.put("ok", true);
            x.put("at", System.currentTimeMillis());
            for (int j = i + 1; j < s.length(); j++) {
                JSONObject y = s.getJSONObject(j);
                if (!y.optBoolean("ok")) { y.put("kg", x.optDouble("kg")); y.put("r", x.optInt("r")); }
            }
            // Übung fertig → zur nächsten offenen Übung
            if (openSet(s) < 0) {
                int cur = a.optInt("cur", 0);
                for (int n = 1; n <= d.ex.length; n++) {
                    int k = (cur + n) % d.ex.length;
                    if (openSet(sets(a, d.ex[k])) >= 0) { a.put("cur", k); break; }
                }
            }
            Store.saveActive(c, a);
            if (allDone(a)) { Store.clearRest(c); return true; }
            int rest = Plan.restFor(d, e);
            Store.setRest(c, System.currentTimeMillis() + rest * 1000L, rest, nextHint(a));
            return false;
        } catch (Exception ex) {
            return false;
        }
    }

    static boolean allDone(JSONObject a) {
        for (String k : day(a).ex) if (openSet(sets(a, k)) >= 0) return false;
        return true;
    }

    static void move(Context c, JSONObject a, int dir) {
        try {
            int n = day(a).ex.length;
            a.put("cur", ((a.optInt("cur", 0) + dir) % n + n) % n);
            Store.saveActive(c, a);
        } catch (Exception ignored) {}
    }

    /** Abschluss: nur abgehakte Sätze in den Verlauf, Kennzahlen berechnen. */
    static JSONObject finish(Context c, JSONObject a) {
        try {
            JSONObject s = new JSONObject();
            s.put("id", a.optString("id"));
            s.put("d", a.optString("d"));
            s.put("t", a.optLong("t"));
            s.put("end", System.currentTimeMillis());
            s.put("src", "uhr");
            JSONObject e = new JSONObject();
            double vol = 0; int n = 0;
            JSONObject ae = a.optJSONObject("e");
            for (String k : day(a).ex) {
                JSONArray src = ae.optJSONArray(k), dst = new JSONArray();
                for (int i = 0; i < src.length(); i++) {
                    JSONObject x = src.getJSONObject(i);
                    if (x.optBoolean("ok")) {
                        JSONObject y = new JSONObject();
                        y.put("kg", x.optDouble("kg")); y.put("r", x.optInt("r")); y.put("ok", true);
                        dst.put(y); vol += x.optDouble("kg") * x.optInt("r"); n++;
                    }
                }
                if (dst.length() > 0) e.put(k, dst);
            }
            s.put("e", e);
            int hn = a.optInt("hrN", 0);
            s.put("hrAvg", hn > 0 ? Math.round(a.optDouble("hrSum") / hn) : 0);
            s.put("hrMax", a.optInt("hrMax", 0));
            s.put("vol", Math.round(vol));
            s.put("sets", n);
            if (n > 0) Store.addHistory(c, s);
            Store.saveActive(c, null);
            Store.clearRest(c);
            return s;
        } catch (Exception ex) {
            Store.saveActive(c, null);
            return null;
        }
    }

    static String fmtKg(double kg) {
        if (Math.abs(kg - Math.round(kg)) < 0.01) return String.valueOf(Math.round(kg));
        return String.valueOf(Math.round(kg * 100) / 100.0).replace('.', ',');
    }

    static String fmtT(long s) {
        s = Math.max(0, s);
        return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }

    private Train() {}
}
