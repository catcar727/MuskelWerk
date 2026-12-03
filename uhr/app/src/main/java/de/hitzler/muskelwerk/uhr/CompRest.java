package de.hitzler.muskelwerk.uhr;

import androidx.wear.watchface.complications.data.ComplicationData;
import androidx.wear.watchface.complications.data.ComplicationText;
import androidx.wear.watchface.complications.data.ComplicationType;
import androidx.wear.watchface.complications.data.NoDataComplicationData;

/** Pause: läuft als Countdown direkt auf dem Zifferblatt. */
public class CompRest extends Comp {
    @Override
    ComplicationData data(ComplicationType type, boolean preview) {
        long end = preview ? System.currentTimeMillis() + 72_000 : Store.restEnd(this);
        int dur = preview ? 90 : Store.restDur(this);
        String next = preview ? "Latzug breit · Satz 2" : Store.restNext(this);
        boolean on = end > System.currentTimeMillis();
        boolean training = preview || Store.active(this) != null;
        ComplicationText txt = on ? countdown(end) : t(training ? "bereit" : "–");
        String title = on ? "Pause" : training ? "Satz" : "GoRilla";
        if (type == ComplicationType.SHORT_TEXT) return shortText(txt, title, "Pausen-Timer");
        if (type == ComplicationType.LONG_TEXT) return longText(txt, on ? "Pause · " + next : training ? "Pause vorbei – los geht's" : "Kein Training aktiv", "Pausen-Timer");
        if (type == ComplicationType.RANGED_VALUE) {
            float left = on ? (end - System.currentTimeMillis()) / 1000f : 0;
            return ranged(left, Math.max(1, dur), txt, title, "Pausen-Timer");
        }
        return new NoDataComplicationData();
    }
}
