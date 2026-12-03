package de.hitzler.muskelwerk.uhr;

import androidx.wear.watchface.complications.data.ComplicationData;
import androidx.wear.watchface.complications.data.ComplicationType;
import androidx.wear.watchface.complications.data.NoDataComplicationData;

import org.json.JSONArray;
import org.json.JSONObject;

/** Aktuelle Übung mit Satz, Gewicht und Wiederholungen. */
public class CompExercise extends Comp {
    @Override
    ComplicationData data(ComplicationType type, boolean preview) {
        String name, sat, detail;
        if (preview) { name = "Latzug breit"; sat = "2/3"; detail = "40 kg × 10"; }
        else {
            JSONObject a = Store.active(this);
            if (a == null) {
                Plan.Day d = Plan.day(Store.nextDay(this));
                name = d.name; sat = "–"; detail = "Nächstes Training";
            } else {
                Plan.Ex e = Train.curEx(a);
                JSONArray s = Train.sets(a, e.id);
                int o = Train.openSet(s);
                JSONObject x = s.optJSONObject(o < 0 ? s.length() - 1 : o);
                name = e.name;
                sat = o < 0 ? "✓" : (o + 1) + "/" + s.length();
                detail = Train.fmtKg(x.optDouble("kg", 0)) + " kg × " + x.optInt("r", e.repsLo);
            }
        }
        if (type == ComplicationType.SHORT_TEXT) return shortText(t(sat), name.split(" ")[0], "Aktuelle Übung");
        if (type == ComplicationType.LONG_TEXT) return longText(t(name), (sat.equals("–") ? "" : "Satz " + sat + " · ") + detail, "Aktuelle Übung");
        return new NoDataComplicationData();
    }
}
