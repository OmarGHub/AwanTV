package app.awanpro.tv;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;

/**
 * The adhan on, off for a day or off, for all prayers (Home's bell, Settings > Reminders and adhan > Adhan, a remote
 * button) or for one (Today & Qibla). 1.29.0, Omar's design: most who silence an adhan want it for a day (guests, a
 * child asleep) and forget to turn it back on, so "off for a day" comes back by itself, and every screen says when.
 *
 * <p>For a day: five adhans from the press, back with the prayer that was next; for one prayer, its next adhan alone.
 * Off for good is what Settings' switch and each prayer's bell always were ({@link Prefs#adhan}, {@link Prefs#bell}); the
 * day is kept as a moment ({@link #ALL_UNTIL}, {@link #UNTIL}): adhans before it are silent. The moment is halfway
 * between the last silent adhan and the one that is heard again, so a change of place, method or minutes in between
 * doesn't move an adhan over it. All prayers' choice is over each one's own and leaves it as it was.
 */
final class Mute {
    private Mute() {}

    static final int ON = 0, DAY = 1, OFF = 2;
    /** In place of a prayer's index: all of them. */
    static final int ALL = -1;

    private static final String ALL_UNTIL = "adhan_until", UNTIL = "bell_until_";
    /** No real one is further ahead (a day and a half at most): a TV whose clock was wrong when it was set. */
    private static final long FURTHEST_MS = 3 * 24 * 3600_000L;

    /** Counts the changes made here, so a screen in front shows one made by a remote button at once. */
    static volatile int stamp;

    static final class Adhan {
        final int prayer;
        final Date time;

        Adhan(int prayer, Date time) {
            this.prayer = prayer;
            this.time = time;
        }
    }

    // ---------------------------------------------------------------- asked

    /** What this prayer's adhan at this moment does: heard (ON), silent for a day or off; all prayers' choice counted. */
    static int at(Context c, int prayer, Date time) {
        if (!Prefs.adhan(c) || !Prefs.bell(c, prayer)) return OFF;
        return time.getTime() < until(c, ALL) || time.getTime() < until(c, prayer) ? DAY : ON;
    }

    /** The same for this prayer's next adhan: its row in Today & Qibla. */
    static int coming(Context c, int prayer, Date now) {
        if (!Prefs.adhan(c) || !Prefs.bell(c, prayer)) return OFF;
        if (until(c, ALL) == 0 && until(c, prayer) == 0) return ON;
        Adhan a = next(c, prayer, now);
        return a == null ? ON : at(c, prayer, a.time);
    }

    /** The choice itself, of all prayers (ALL) or of one, whatever the other says. */
    static int own(Context c, int prayer, Date now) {
        if (prayer == ALL ? !Prefs.adhan(c) : !Prefs.bell(c, prayer)) return OFF;
        long until = until(c, prayer);
        if (until == 0) return ON;
        Adhan a = next(c, prayer, now);
        return a != null && a.time.getTime() < until ? DAY : ON;
    }

    /** The first adhan heard again: after the day set now, or after one that would be set now. */
    static Adhan back(Context c, int prayer, Date now) {
        if (own(c, prayer, now) == DAY) return next(c, prayer, new Date(until(c, prayer)));
        Adhan first = next(c, prayer, now);
        return first == null ? null : next(c, first.prayer, first.time);
    }

    // ---------------------------------------------------------------- set

    static void set(Context c, int prayer, int state, Date now) {
        SharedPreferences.Editor ed = Prefs.of(c).edit();
        String on = prayer == ALL ? "adhan" : "bell_" + prayer, until = key(prayer);
        // The same day again keeps the day already running.
        if (state == DAY && own(c, prayer, now) == DAY) return;
        ed.putBoolean(on, state != OFF).remove(until);
        if (state == DAY) {
            Adhan heard = back(c, prayer, now);
            if (heard != null) ed.putLong(until, (lastBefore(c, prayer, heard.time).getTime() + heard.time.getTime()) / 2);
        }
        ed.apply();
        stamp++;
    }

    /** A remote button: silent for a day, or heard again, whichever it is not; a card over any app says which. */
    static void toggle(Context c) {
        Date now = new Date();
        set(c, ALL, own(c, ALL, now) == ON ? DAY : ON, now);
        if (RemoteKeys.watch != null) RemoteKeys.watch.showMute();
    }

    // ---------------------------------------------------------------- the adhans around now

    private static String key(int prayer) {
        return prayer == ALL ? ALL_UNTIL : UNTIL + prayer;
    }

    private static long until(Context c, int prayer) {
        long at = Prefs.of(c).getLong(key(prayer), 0);
        long left = at - System.currentTimeMillis();
        // CALL_WINDOW_MS past it still counts: the call for an adhan is due that long after its time.
        return left < -PrayerDay.CALL_WINDOW_MS || left > FURTHEST_MS ? 0 : at;
    }

    /** The first adhan after a moment, of this prayer or (ALL) of any. */
    static Adhan next(Context c, int prayer, Date after) {
        for (Adhan a : around(c)) if ((prayer == ALL || a.prayer == prayer) && a.time.after(after)) return a;
        return null;
    }

    private static Date lastBefore(Context c, int prayer, Date time) {
        Date last = null;
        for (Adhan a : around(c)) if ((prayer == ALL || a.prayer == prayer) && a.time.before(time)) last = a.time;
        return last == null ? time : last;
    }

    private static String aroundKey = "";
    private static List<Adhan> around = new ArrayList<>();

    /** Every adhan from yesterday to four days on, in order, kept until the date or a setting of the times changes. */
    private static synchronized List<Adhan> around(Context c) {
        Calendar day = Calendar.getInstance();
        String key = day.get(Calendar.YEAR) + "/" + day.get(Calendar.DAY_OF_YEAR) + "|" + TimeZone.getDefault().getID() + "|" + Prefs.key(c);
        if (key.equals(aroundKey)) return around;
        List<Adhan> out = new ArrayList<>();
        // The day's first minute: later on, a PrayerDay whose adhans are all past gives tomorrow's Fajr for its own.
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 1);
        day.add(Calendar.DAY_OF_MONTH, -1);
        for (int d = -1; d <= 4; d++) {
            Date[] times = PrayerDay.ofDate(c, day.getTime()).times;
            for (int i = 0; i < 6; i++) if (i != PrayerDay.SUNRISE) out.add(new Adhan(i, times[i]));
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
        Collections.sort(out, (a, b) -> a.time.compareTo(b.time));
        aroundKey = key;
        around = out;
        return out;
    }
}
