package app.bayt;

import com.batoulapps.adhan.CalculationMethod;
import com.batoulapps.adhan.CalculationParameters;
import com.batoulapps.adhan.Coordinates;
import com.batoulapps.adhan.HighLatitudeRule;
import com.batoulapps.adhan.Madhab;
import com.batoulapps.adhan.PrayerTimes;
import com.batoulapps.adhan.data.DateComponents;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.chrono.HijrahDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoField;
import java.util.Date;
import java.util.Locale;

/**
 * Prayer times, computed on the stick (no internet) with the Adhan library (batoulapps, MIT) for the
 * location, calculation method, Asr rule, high-latitude rule and minute offsets chosen in Settings.
 * Nothing is shown and no adhan plays until a location is set.
 */
final class Prayer {
    static final String[] NAMES = {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"};
    static final String[] AR = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};
    static final int FAJR = 0, SUNRISE = 1, DHUHR = 2, ASR = 3, MAGHRIB = 4, ISHA = 5;
    static final int[] FIVE = {FAJR, DHUHR, ASR, MAGHRIB, ISHA};

    /** Calculation methods offered in Settings, in the order shown. */
    static final String[][] METHODS = {
            {"MUSLIM_WORLD_LEAGUE", "Muslim World League"},
            {"NORTH_AMERICA", "ISNA (North America)"},
            {"EGYPTIAN", "Egyptian General Authority"},
            {"UMM_AL_QURA", "Umm al-Qura (Makkah)"},
            {"KARACHI", "University of Islamic Sciences, Karachi"},
            {"DUBAI", "Dubai"},
            {"QATAR", "Qatar"},
            {"KUWAIT", "Kuwait"},
            {"SINGAPORE", "Singapore, Malaysia, Indonesia"},
            {"MOON_SIGHTING_COMMITTEE", "Moonsighting Committee"},
    };
    static final String[][] MADHABS = {{"SHAFI", "Standard (Shafi'i, Maliki, Hanbali)"}, {"HANAFI", "Hanafi"}};
    static final String[][] HIGH_LAT = {{"AUTO", "Automatic"}, {"MIDDLE_OF_THE_NIGHT", "Middle of the night"},
            {"SEVENTH_OF_THE_NIGHT", "Seventh of the night"}, {"TWILIGHT_ANGLE", "Twilight angle"}};

    /** The location's time zone (from the city search), else the stick's own. */
    static ZoneId zone() {
        String z = Prefs.str(Prefs.ZONE, null);
        try {
            if (z != null) return ZoneId.of(z);
        } catch (RuntimeException ignored) {}
        return ZoneId.systemDefault();
    }

    static LocalDateTime now() { return LocalDateTime.now(zone()); }

    /** True once a location is set. */
    static boolean ready() { return Prefs.str(Prefs.LAT, null) != null && Prefs.str(Prefs.LNG, null) != null; }

    static String label(String[][] options, String key) {
        for (String[] o : options) if (o[0].equals(key)) return o[1];
        return options[0][1];
    }

    private static CalculationParameters params(double lat) {
        CalculationMethod m;
        try {
            m = CalculationMethod.valueOf(Prefs.str(Prefs.METHOD, METHODS[0][0]));
        } catch (RuntimeException e) {
            m = CalculationMethod.MUSLIM_WORLD_LEAGUE;
        }
        CalculationParameters p = m.getParameters();
        p.madhab = "HANAFI".equals(Prefs.str(Prefs.MADHAB, "SHAFI")) ? Madhab.HANAFI : Madhab.SHAFI;
        String hl = Prefs.str(Prefs.HIGH_LAT, "AUTO");
        if ("AUTO".equals(hl)) { // the library's own recommendation
            p.highLatitudeRule = Math.abs(lat) > 48 ? HighLatitudeRule.SEVENTH_OF_THE_NIGHT : HighLatitudeRule.MIDDLE_OF_THE_NIGHT;
        } else {
            try { p.highLatitudeRule = HighLatitudeRule.valueOf(hl); } catch (RuntimeException ignored) {}
        }
        p.adjustments.fajr = Prefs.offset(FAJR);
        p.adjustments.sunrise = Prefs.offset(SUNRISE);
        p.adjustments.dhuhr = Prefs.offset(DHUHR);
        p.adjustments.asr = Prefs.offset(ASR);
        p.adjustments.maghrib = Prefs.offset(MAGHRIB);
        p.adjustments.isha = Prefs.offset(ISHA);
        return p;
    }

    /** Times for a date, Fajr..Isha, in the location's time zone; null until a location is set. */
    static LocalTime[] times(LocalDate d) {
        if (!ready()) return null;
        double lat, lng;
        try {
            lat = Double.parseDouble(Prefs.str(Prefs.LAT, "0"));
            lng = Double.parseDouble(Prefs.str(Prefs.LNG, "0"));
        } catch (NumberFormatException e) {
            return null;
        }
        PrayerTimes t = new PrayerTimes(new Coordinates(lat, lng),
                new DateComponents(d.getYear(), d.getMonthValue(), d.getDayOfMonth()), params(lat));
        Date[] all = {t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha};
        LocalTime[] out = new LocalTime[6];
        ZoneId z = zone();
        for (int i = 0; i < 6; i++) out[i] = all[i].toInstant().atZone(z).toLocalTime().withSecond(0).withNano(0);
        return out;
    }

    /** True from Fajr until Asr: the time for Adhkar al-Sabah. Otherwise Adhkar al-Masa. */
    static boolean morning(LocalDateTime now) {
        LocalTime[] t = times(now.toLocalDate());
        LocalTime n = now.toLocalTime();
        if (t == null) return n.getHour() >= 4 && n.getHour() < 15;
        return !n.isBefore(t[FAJR]) && n.isBefore(t[ASR]);
    }

    /** Index of the next prayer (skipping sunrise) and its time; after Isha it is tomorrow's Fajr. Null without a location. */
    static Object[] next(LocalDateTime now) {
        LocalTime[] t = times(now.toLocalDate());
        if (t == null) return null;
        for (int i : FIVE) {
            if (now.toLocalTime().isBefore(t[i])) return new Object[] {i, now.toLocalDate().atTime(t[i])};
        }
        LocalDate tomorrow = now.toLocalDate().plusDays(1);
        return new Object[] {FAJR, tomorrow.atTime(times(tomorrow)[FAJR])};
    }

    /** "5:42 AM", or "05:42" with the 24-hour clock on. */
    static String clock(LocalTime t) {
        return Prefs.on(Prefs.CLOCK_24) ? t.format(DateTimeFormatter.ofPattern("HH:mm"))
                : t.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)).toUpperCase(Locale.ROOT);
    }

    static final String[] HIJRI_MONTHS = {"محرم", "صفر", "ربيع الأول", "ربيع الثاني", "جمادى الأولى",
            "جمادى الثانية", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};

    /** Umm al-Qura Hijri date moved by the Settings adjustment (local moon sighting): {"26 جمادى الآخرة", "1448"}. */
    static String[] hijriParts(LocalDate d) {
        try {
            HijrahDate h = HijrahDate.from(d.plusDays(Prefs.num(Prefs.HIJRI_ADJ)));
            return new String[] {h.get(ChronoField.DAY_OF_MONTH) + " " + HIJRI_MONTHS[h.get(ChronoField.MONTH_OF_YEAR) - 1],
                    String.valueOf(h.get(ChronoField.YEAR))};
        } catch (RuntimeException e) {
            return new String[] {"", ""};
        }
    }

    private Prayer() {}
}
