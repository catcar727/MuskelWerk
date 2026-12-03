package de.hitzler.muskelwerk.uhr;

import androidx.wear.watchface.complications.data.ComplicationData;
import androidx.wear.watchface.complications.data.ComplicationType;
import androidx.wear.watchface.complications.data.NoDataComplicationData;

/** Trainings in dieser Woche gegen das Wochenziel. */
public class CompWeek extends Comp {
    @Override
    ComplicationData data(ComplicationType type, boolean preview) {
        int n = preview ? 2 : Store.weekCount(this), g = preview ? 3 : Store.goal(this);
        String txt = n + "/" + g;
        if (type == ComplicationType.RANGED_VALUE) return ranged(n, g, t(txt), "Woche", "Trainings diese Woche");
        if (type == ComplicationType.SHORT_TEXT) return shortText(t(txt), "Woche", "Trainings diese Woche");
        return new NoDataComplicationData();
    }
}
