package de.hitzler.muskelwerk.uhr;

import java.util.LinkedHashMap;
import java.util.Map;

/** Trainingsplan – 1:1 aus GoRilla MuskelWerk 3.1 übernommen. */
final class Plan {
    static final class Ex {
        final String id, name, muscles, dev, setup;
        final int repsLo, repsHi, sets;
        final float inc;
        final boolean shortRest;
        Ex(String id, String name, String muscles, String dev, int lo, int hi, int sets, float inc, boolean shortRest, String setup) {
            this.id = id; this.name = name; this.muscles = muscles; this.dev = dev; this.repsLo = lo; this.repsHi = hi;
            this.sets = sets; this.inc = inc; this.shortRest = shortRest; this.setup = setup;
        }
    }

    static final class Day {
        final String id, name, muscles, color, warm;
        final int rest;
        final String[] ex;
        Day(String id, String name, String muscles, String color, int rest, String[] ex, String warm) {
            this.id = id; this.name = name; this.muscles = muscles; this.color = color; this.rest = rest; this.ex = ex; this.warm = warm;
        }
    }

    static final Map<String, Ex> EX = new LinkedHashMap<>();
    static final Day[] DAYS = {
        new Day("A", "Oberkörper", "Rücken · Brust · Schultern", "#38e1ff", 90, new String[]{"latzug", "brust", "rudern", "schulter", "facepull"}, "5 Min: Arm- und Schulterkreisen, dann ein leichter Satz Latzug mit 15 Wiederholungen."),
        new Day("B", "Unterkörper", "Beine · Gesäß · Waden", "#39ff88", 90, new String[]{"kniebeuge", "rdl", "ausfall", "pullthrough", "waden"}, "5 Min: Auf der Stelle gehen, Hüftkreisen, 10 Kniebeugen ohne Gewicht."),
        new Day("C", "Arme & Bauch", "Bizeps · Trizeps · Bauch", "#c58bff", 60, new String[]{"curl", "pushdown", "hammer", "overhead", "crunch", "pallof"}, "5 Min: Armkreisen, Katze-Kuh, ein leichter Satz Trizepsdrücken.")
    };

    static {
        Ex[] all = {
        new Ex("latzug", "Latzug breit", "Breiter Rücken (Latissimus) · Bizeps", "latzug", 8, 12, 3, 2.5f, false, "Knie fest unter die Polster, Stange oben im Karabiner."),
        new Ex("brust", "Brustpresse stehend am Kabel", "Brust · vordere Schulter · Trizeps", "turm", 8, 12, 3, 2.5f, false, "Beide seitlichen Rollen auf Brusthöhe – links und rechts im gleichen Loch."),
        new Ex("rudern", "Rudern stehend am Kabelturm", "Mittlerer Rücken · hintere Schulter · Bizeps", "turm", 8, 12, 3, 2.5f, false, "Beide seitlichen Rollen auf Brusthöhe – links und rechts im gleichen Loch. Mit dem Gesicht zum Turm stellen, je einen roten Griff nehmen und zwei Schritte zurück, bis die Seile gespannt sind."),
        new Ex("schulter", "Schulterdrücken mit Kurzhanteln", "Schultern · Trizeps", "kh", 8, 12, 3, 2.5f, false, "Auf den Sitz des Latzugs setzen (Rücken gerade) oder stehend mit leicht gebeugten Knien."),
        new Ex("facepull", "Face Pulls am Seil", "Hintere Schulter · oberer Rücken · Haltung", "turm", 12, 15, 3, 2.5f, true, "Seil per Karabiner an eine seitliche Rolle hängen, Rolle auf Kopfhöhe oder etwas höher."),
        new Ex("kniebeuge", "Kniebeuge am Kabel (Goblet)", "Oberschenkel vorn · Gesäß · Rumpf", "turm", 8, 12, 3, 2.5f, false, "Seil unten in der Mitte des Turms einhängen. Seilenden vor der Brust halten und einen Schritt zurück."),
        new Ex("rdl", "Rumänisches Kreuzheben (Kurzhanteln)", "Beinbeuger · Gesäß · unterer Rücken", "kh", 8, 12, 3, 2.5f, false, "Aufrecht stehen, Hanteln vor den Oberschenkeln."),
        new Ex("ausfall", "Ausfallschritte rückwärts", "Oberschenkel · Gesäß · Gleichgewicht", "kh", 8, 10, 3, 2.5f, false, "Aufrecht stehen, Hanteln seitlich in den Händen. Anfangs gern ohne Gewicht."),
        new Ex("pullthrough", "Pull-Through am Kabel", "Gesäß · Beinbeuger", "turm", 10, 15, 3, 2.5f, false, "Mit dem Rücken zum Turm stellen, Seil zwischen den Beinen hindurch greifen, zwei Schritte nach vorn."),
        new Ex("waden", "Wadenheben mit Kurzhanteln", "Waden", "kh", 12, 15, 3, 2.5f, true, "Mit den Fußballen auf eine Stufe oder Hantelscheibe stellen, Fersen frei."),
        new Ex("curl", "Bizeps-Curls am Kabel", "Bizeps", "turm", 8, 12, 3, 2.5f, false, "Eine seitliche Rolle ganz nach unten stellen. Neben die Rolle stellen, ein kleiner Schritt weg."),
        new Ex("pushdown", "Trizepsdrücken am Seil", "Trizeps", "turm", 8, 12, 3, 2.5f, false, "Seil oben an der mittleren Rolle einhängen."),
        new Ex("hammer", "Hammer-Curls mit Kurzhanteln", "Bizeps · Unterarm", "kh", 8, 12, 3, 2.5f, false, "Aufrecht stehen, Hanteln seitlich, Daumen zeigen nach vorn – wie beim Hämmern."),
        new Ex("overhead", "Trizeps über Kopf am Seil", "Trizeps (langer Kopf)", "turm", 10, 12, 3, 2.5f, false, "Seil an eine seitliche Rolle hängen, Rolle ganz unten. Mit dem Rücken zur Rolle drehen, Seil hinter den Kopf führen."),
        new Ex("crunch", "Kabel-Crunch kniend", "Gerader Bauchmuskel", "turm", 12, 15, 3, 2.5f, false, "Seil oben in der Mitte einhängen, vor dem Turm hinknien (Unterlage für die Knie)."),
        new Ex("pallof", "Pallof-Press", "Seitliche Bauchmuskeln · Rumpfstabilität", "turm", 10, 12, 3, 2.5f, false, "Seitliche Rolle auf Brusthöhe. Seitlich zum Turm stellen, Griff mit beiden Händen vor der Brust, 1–2 Schritte weg.")
        };
        for (Ex e : all) EX.put(e.id, e);
    }

    static Day day(String id) {
        for (Day d : DAYS) if (d.id.equals(id)) return d;
        return DAYS[0];
    }

    /** Pausenlänge wie in der Handy-App: kurze Übungen ×0,67, auf 5 s gerundet. */
    static int restFor(Day d, Ex e) {
        float s = d.rest * (e.shortRest ? 0.67f : 1f);
        return Math.round(s / 5f) * 5;
    }

    private Plan() {}
}
