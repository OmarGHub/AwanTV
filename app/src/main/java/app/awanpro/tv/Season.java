package app.awanpro.tv;

import android.content.Context;
import android.icu.util.IslamicCalendar;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * The season's lines in the one line under Home's countdown and the screensaver's (1.28.0): before Ramadan, from
 * the first of Rajab, a dua to reach it; in Ramadan the day's juz, the iftar dua from Maghrib to Isha, the dua of the
 * last ten nights after Isha, and Zakat al-Fitr from the 28th to Eid's sunrise. When the line has more than one thing
 * to say (Friday's Al-Kahf, Ramadan's suhoor), they take turns a minute each, on Home and the screensaver alike.
 */
final class Season {
    private Season() {}

    /** A dua the viewer's people say as Ramadan nears: not a hadith, so shown with no source (Omar, 1.28.0). */
    static final String REACH_RAMADAN = "اللهم بلّغنا رمضان لا فاقدين ولا مفقودين، وبلّغنا أيامه ولياليه";
    /** The iftar dua: Abu Dawud 2357 (hasan), the words checked against fawazahmed0/hadith-api's ara-abudawud. */
    static final String IFTAR = "ذَهَبَ الظَّمَأُ وَابْتَلَّتِ الْعُرُوقُ وَثَبَتَ الأَجْرُ إِنْ شَاءَ اللَّهُ";
    /**
     * Laylat al-Qadr's dua: al-Tirmidhi 3513, with «كَرِيمٌ» as his printed editions and the mosques have it (Omar's
     * choice, 1.28.0: Ibn Majah 3850 and the oldest copies of al-Tirmidhi have it without).
     */
    static final String LAST_TEN = "اللَّهُمَّ إِنَّكَ عَفُوٌّ كَرِيمٌ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي";

    /** One line and whether it is a sacred text, drawn in Amiri as the adhkar. */
    static final class Line {
        final String text;
        final boolean sacred;

        Line(String text, boolean sacred) {
            this.text = text;
            this.sacred = sacred;
        }
    }

    /** One of the lines, a minute each: the same on every screen at the same minute. */
    static <T> T turn(List<T> lines, Date now) {
        return lines.get((int) ((now.getTime() / 60_000L) % lines.size()));
    }

    /** The season's lines for this moment, after the line already there (Friday's, Ramadan's), or none. */
    static List<Line> lines(Context c, Text t, PrayerDay day, Date now) {
        List<Line> out = new ArrayList<>();
        int month = day.hijriMonth, d = day.hijriDay;
        boolean afterMaghrib = !now.before(day.times[PrayerDay.MAGHRIB]);
        // Before Fajr the Fajr slot is today's and Maghrib still ahead; after Isha it holds tomorrow's.
        boolean beforeFajr = day.nextIndex == PrayerDay.FAJR && !afterMaghrib;
        boolean afterIsha = day.nextIndex == PrayerDay.FAJR && afterMaghrib;
        if (month == IslamicCalendar.RAJAB || month == IslamicCalendar.SHABAN) {
            // Until Ramadan's first night begins, at the last day of Sha'ban's Maghrib.
            if (!(day.ishaRamadan && afterMaghrib)) out.add(new Line(REACH_RAMADAN, true));
        }
        if (day.ramadan) {
            if (!beforeFajr && !afterMaghrib) out.add(new Line(t.juzToday(d), false));
            if (day.nextIndex == PrayerDay.ISHA) out.add(new Line(IFTAR, true));
            // The last ten nights: the 21st's begins at the 20th's Maghrib (after the iftar dua, from Isha).
            if ((afterIsha && d >= 20 && day.ishaRamadan) || (beforeFajr && d >= 21)) out.add(new Line(LAST_TEN, true));
            if (d >= 28) out.add(new Line(t.zakatFitr(), false));
        }
        // Eid's night and dawn, until sunrise: before the Eid prayer (al-Bukhari 1509).
        if (month == IslamicCalendar.SHAWWAL && d == 1 && now.before(day.times[PrayerDay.SUNRISE])) {
            out.add(new Line(t.zakatFitr(), false));
        }
        return out;
    }
}
