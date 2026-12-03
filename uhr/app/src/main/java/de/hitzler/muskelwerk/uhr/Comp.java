package de.hitzler.muskelwerk.uhr;

import androidx.wear.watchface.complications.data.ComplicationData;
import androidx.wear.watchface.complications.data.ComplicationText;
import androidx.wear.watchface.complications.data.ComplicationType;
import androidx.wear.watchface.complications.data.CountDownTimeReference;
import androidx.wear.watchface.complications.data.LongTextComplicationData;
import androidx.wear.watchface.complications.data.NoDataComplicationData;
import androidx.wear.watchface.complications.data.PlainComplicationText;
import androidx.wear.watchface.complications.data.RangedValueComplicationData;
import androidx.wear.watchface.complications.data.ShortTextComplicationData;
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText;
import androidx.wear.watchface.complications.data.TimeDifferenceStyle;
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceService;
import androidx.wear.watchface.complications.datasource.ComplicationRequest;

import java.time.Instant;

/** Gemeinsame Basis der Infofelder (Komplikationen) für Zifferblätter. */
public abstract class Comp extends ComplicationDataSourceService {
    /** Inhalt des Infofelds; preview = Beispielwerte für die Auswahl am Zifferblatt. */
    abstract ComplicationData data(ComplicationType type, boolean preview);

    @Override
    public void onComplicationRequest(ComplicationRequest request, ComplicationRequestListener listener) {
        ComplicationData d;
        try { d = data(request.getComplicationType(), false); } catch (Throwable t) { d = null; }
        try { listener.onComplicationData(d != null ? d : new NoDataComplicationData()); } catch (Exception ignored) {}
    }

    @Override
    public ComplicationData getPreviewData(ComplicationType type) {
        try { return data(type, true); } catch (Throwable t) { return null; }
    }

    static ComplicationText t(String s) { return new PlainComplicationText.Builder(s).build(); }

    static ComplicationText countdown(long endMs) {
        return new TimeDifferenceComplicationText.Builder(TimeDifferenceStyle.STOPWATCH, new CountDownTimeReference(Instant.ofEpochMilli(endMs))).build();
    }

    static ComplicationData shortText(ComplicationText text, String title, String desc) {
        return new ShortTextComplicationData.Builder(text, t(desc)).setTitle(t(title)).build();
    }

    static ComplicationData longText(ComplicationText text, String title, String desc) {
        return new LongTextComplicationData.Builder(text, t(desc)).setTitle(t(title)).build();
    }

    static ComplicationData ranged(float v, float max, ComplicationText text, String title, String desc) {
        return new RangedValueComplicationData.Builder(Math.max(0, Math.min(v, max)), 0f, Math.max(1f, max), t(desc)).setText(text).setTitle(t(title)).build();
    }
}
