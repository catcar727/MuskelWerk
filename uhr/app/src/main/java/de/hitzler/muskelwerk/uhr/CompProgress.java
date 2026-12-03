package de.hitzler.muskelwerk.uhr;

import androidx.wear.watchface.complications.data.ComplicationData;
import androidx.wear.watchface.complications.data.ComplicationType;
import androidx.wear.watchface.complications.data.NoDataComplicationData;

import org.json.JSONObject;

/** Fortschritt des laufenden Trainings: abgehakte Sätze. */
public class CompProgress extends Comp {
    @Override
    ComplicationData data(ComplicationType type, boolean preview) {
        int done = 7, total = 15;
        if (!preview) {
            JSONObject a = Store.active(this);
            if (a == null) { done = 0; total = 0; }
            else { done = Train.doneCount(a); total = Train.totalCount(a); }
        }
        String txt = total == 0 ? "–" : done + "/" + total;
        if (type == ComplicationType.RANGED_VALUE) return ranged(done, Math.max(1, total), t(txt), "Sätze", "Trainingsfortschritt");
        if (type == ComplicationType.SHORT_TEXT) return shortText(t(txt), "Sätze", "Trainingsfortschritt");
        return new NoDataComplicationData();
    }
}
