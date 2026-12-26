package app.awanpro.tv;

import android.graphics.drawable.GradientDrawable;
import android.icu.util.IslamicCalendar;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * A Hijri month's prayer times, a day a row (1.28.0): in Ramadan the imsakiya, with the imsak (when the viewer set
 * one, Settings > Prayer times), Maghrib as the iftar, the fast's length from Fajr to Maghrib and the last ten nights
 * marked. From Home's month calendar and Today &amp; Qibla. It opens on this month, or on Ramadan through Sha'ban;
 * Left/Right turn the month, Up/Down move a row. The days and times are {@link PrayerDay#ofDate}'s for each civil day
 * (the place, method, adjustments and the Hijri adjustment of Settings, Umm al-Qura's Ramadan Isha included).
 */
public final class MonthActivity extends Screen {
    private static final float TABLE_X = 120, TABLE_W = 1680, TABLE_Y = 196, HEAD_H = 76;
    private static final float ROW_H = 54, ROW_GAP = 6, DIVIDER_H = 34;
    /** Rows in view at once. */
    private static final int VISIBLE = 10;
    private static final float DAY_W = 220, DATE_W = 190, HOURS_W = 110, MINUTES_W = 110;

    /** A civil day of the month shown (noon); null until the first build: this month, or Ramadan through Sha'ban. */
    private Date anchor;
    /** Today as yyyyMMdd and the Hijri adjustment it was built with: a new day moves the gold row. */
    private String builtFor;
    private ScrollView scroll;
    private LinearLayout body;
    /** The row to bring to the top once the table is laid out (today's, less one), or 0. */
    private int firstRow;

    @Override
    void build() {
        newRoot();
        readClockFormat();
        Date now = new Date();
        if (anchor == null) anchor = opening(now);
        builtFor = dayKey(now) + "/" + Prefs.hijriOffset(this);

        Hijri.Month m = Hijri.month(this, anchor);
        if (m.days.isEmpty()) {
            // No day of that month (outside the Umm al-Qura tables): back to where it was opened from.
            finish();
            return;
        }
        boolean ramadan = m.month == IslamicCalendar.RAMADAN;
        int imsak = ramadan ? Prefs.imsak(this) : 0;
        Locale greg = Screen.dateLocale(t);

        // Title and the line under it: the place, the method, the civil dates the month runs over.
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        TextView title = text(displayBold, 60, Tokens.GOLD_400);
        String year = t.d(String.valueOf(m.year)) + t.hijriSuffix();
        title.setText(ramadan ? t.monthTitleRamadan(year) : t.monthTitle(t.d(t.hijriMonths()[m.month] + " ") + year));
        title.setSingleLine(true);
        TextView sub = text(ui400, 24, Tokens.MIST_400);
        sub.setSingleLine(true);
        Date first = m.days.get(0), last = m.days.get(m.days.size() - 1);
        boolean oneYear = year(first) == year(last);
        String from = t.d(new SimpleDateFormat(oneYear ? "d MMMM" : "d MMMM yyyy", greg).format(first));
        String to = t.d(new SimpleDateFormat("d MMMM yyyy", greg).format(last));
        String method = Prefs.calcOn(this) ? t.calcName() : t.methodName(Prefs.method(this));
        sub.setText(t.city() + t.sep() + method + t.sep() + t.monthRange(from, to));
        head.addView(title);
        head.addView(sub);
        lineHeight(title, 1.2f);
        ((LinearLayout.LayoutParams) sub.getLayoutParams()).topMargin += Ui.ipx(4);
        head.setClipChildren(false);
        place(head, TABLE_X, 44, TABLE_W, ViewGroup.LayoutParams.WRAP_CONTENT);
        Screen.fitWidth(sub, 0.8f);

        // Columns: the day, the civil date, [imsak], the six times, [the fast's hours and minutes].
        List<Integer> times = new ArrayList<>();
        if (imsak > 0) times.add(-1);
        for (int p = PrayerDay.FAJR; p <= PrayerDay.ISHA; p++) times.add(p);
        float timeW = (TABLE_W - DAY_W - DATE_W - (ramadan ? HOURS_W + MINUTES_W : 0)) / times.size();

        place(header(ramadan, times, timeW), TABLE_X, TABLE_Y, TABLE_W, HEAD_H);

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFocusable(false);
        // The root draws outside its children's bounds (clipChildren false): the rows scrolled away must not show.
        scroll.setOutlineProvider(ViewOutlineProvider.BOUNDS);
        scroll.setClipToOutline(true);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));

        String today = dayKey(now);
        SimpleDateFormat weekday = new SimpleDateFormat("EEEE", greg);
        SimpleDateFormat dayMonth = new SimpleDateFormat("d MMMM", greg);
        Calendar g = Calendar.getInstance();
        firstRow = 0;
        for (int i = 0; i < m.days.size(); i++) {
            Date d = m.days.get(i);
            if (ramadan && i == 20) body.addView(divider(), rowParams(DIVIDER_H));
            if (dayKey(d).equals(today)) firstRow = Math.max(0, body.getChildCount() - 1);
            g.setTime(d);
            boolean isToday = dayKey(d).equals(today), friday = g.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY;
            PrayerDay p = PrayerDay.ofDate(this, d);
            body.addView(row(i + 1, weekday.format(d), dayMonth.format(d), p, ramadan, imsak, times, timeW, isToday, friday),
                rowParams(ROW_H));
        }
        place(scroll, TABLE_X, TABLE_Y + HEAD_H, TABLE_W, VISIBLE * (ROW_H + ROW_GAP) - ROW_GAP);

        // Notes: Ramadan's imsak (or where to set one), then the sighting and where to adjust the Hijri date.
        if (ramadan) place(note(t.monthImsak(imsak)), TABLE_X, 904, TABLE_W, ViewGroup.LayoutParams.WRAP_CONTENT);
        place(note(t.monthSight(ramadan)), TABLE_X, 938, TABLE_W, ViewGroup.LayoutParams.WRAP_CONTENT);

        LinearLayout hints = new LinearLayout(this);
        hints.setOrientation(LinearLayout.HORIZONTAL);
        place(hints, TABLE_X, 990, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        List<String> h = new ArrayList<>();
        h.add(t.hintMove());
        h.add(t.hintMonths());
        h.add(t.hintClose());
        setHints(hints, h);

        setContentView(root);
        final int top = firstRow;
        scroll.post(() -> {
            if (top > 0 && top < body.getChildCount()) scroll.scrollTo(0, body.getChildAt(top).getTop());
        });
    }

    /** The month this screen opens on: this one, or Ramadan through Sha'ban (its imsakiya is what is looked for then). */
    private Date opening(Date now) {
        Hijri.Month m = Hijri.month(this, now);
        if (m.month != IslamicCalendar.SHABAN || m.days.isEmpty()) return now;
        return addDays(m.days.get(m.days.size() - 1), 1);
    }

    private LinearLayout header(boolean ramadan, List<Integer> times, float timeW) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.BOTTOM);
        r.setPaddingRelative(0, 0, 0, Ui.ipx(8));
        r.setClipToPadding(false);
        r.setClipChildren(false);
        String[] names = t.prayerNames();
        TextView day = headText(t.monthDay());
        day.setGravity(Gravity.START | Gravity.BOTTOM);
        day.setPaddingRelative(Ui.ipx(28), 0, 0, 0);
        r.addView(day, cell(DAY_W));
        r.addView(headText(t.monthDate()), cell(DATE_W));
        for (int p : times) {
            if (p == PrayerDay.MAGHRIB && ramadan) {
                LinearLayout two = new LinearLayout(this);
                two.setOrientation(LinearLayout.VERTICAL);
                two.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
                two.addView(headText(names[p]));
                TextView iftar = text(ui500, 18, Tokens.GOLD_400);
                iftar.setText(t.iftar());
                // Under Maghrib's name, centred as it (1.28.0a sat it at the start: the right in Arabic).
                iftar.setGravity(Gravity.CENTER_HORIZONTAL);
                iftar.setSingleLine(true);
                tight(iftar);
                two.addView(iftar);
                r.addView(two, cell(timeW));
            } else {
                String name = p < 0 ? t.monthImsak() : p == PrayerDay.FAJR ? t.monthFajr(ramadan) : names[p];
                r.addView(headText(name), cell(timeW));
            }
        }
        if (ramadan) {
            // "Fasting" over its hours and minutes, which read as a time does: hours on the left in every language.
            LinearLayout fast = new LinearLayout(this);
            fast.setOrientation(LinearLayout.VERTICAL);
            fast.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            fast.addView(headText(t.monthFast()), new LinearLayout.LayoutParams(-1, -2));
            View line = new View(this);
            line.setBackgroundColor(Tokens.LINE_SOFT);
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, Math.max(1, Ui.ipx(2)));
            ll.topMargin = Ui.ipx(4);
            ll.bottomMargin = Ui.ipx(4);
            ll.setMarginStart(Ui.ipx(12));
            ll.setMarginEnd(Ui.ipx(12));
            fast.addView(line, ll);
            LinearLayout units = new LinearLayout(this);
            units.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            for (String u : new String[] {t.monthHours(), t.monthMinutes()}) {
                TextView v = text(ui500, 18, Tokens.GOLD_400);
                v.setText(u);
                v.setGravity(Gravity.CENTER);
                v.setSingleLine(true);
                tight(v);
                units.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
            }
            fast.addView(units, new LinearLayout.LayoutParams(-1, -2));
            r.addView(fast, cell(HOURS_W + MINUTES_W));
        }
        return r;
    }

    private TextView headText(String s) {
        TextView v = text(ui500, 22, Tokens.MIST_400);
        v.setText(s);
        v.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        v.setSingleLine(true);
        tight(v);
        Screen.fitWidth(v, 0.75f);
        return v;
    }

    private LinearLayout row(int hijriDay, String weekday, String date, PrayerDay p, boolean ramadan, int imsak,
                             List<Integer> times, float timeW, boolean today, boolean friday) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(today ? Tokens.GOLD_400 : Tokens.LAPIS_800);
        bg.setCornerRadius(Ui.px(Tokens.RADIUS_TILE));
        r.setBackground(bg);
        int main = today ? Tokens.LAPIS_900 : Tokens.PLASTER_100;
        int quiet = today ? Tokens.LAPIS_900 : Tokens.MIST_400;
        int gold = today ? Tokens.LAPIS_900 : Tokens.GOLD_400;

        LinearLayout day = new LinearLayout(this);
        day.setGravity(Gravity.CENTER_VERTICAL);
        day.setPaddingRelative(Ui.ipx(28), 0, Ui.ipx(8), 0);
        TextView n = text(ui500, 28, gold);
        n.setText(t.d(String.valueOf(hijriDay)));
        n.setFontFeatureSettings("tnum");
        n.setSingleLine(true);
        TextView w = text(ui400, 26, friday ? gold : main);
        w.setText(weekday);
        w.setSingleLine(true);
        day.addView(n, new LinearLayout.LayoutParams(Ui.ipx(50), -2));
        day.addView(w, new LinearLayout.LayoutParams(0, -2, 1));
        Screen.fitWidth(w, 0.75f);
        r.addView(day, cell(DAY_W));

        TextView dv = cellText(t.d(date), 24, quiet);
        r.addView(dv, cell(DATE_W));
        Screen.fitWidth(dv, 0.8f);

        for (int x : times) {
            Date at = x < 0 ? new Date(p.times[PrayerDay.FAJR].getTime() - imsak * 60_000L) : p.times[x];
            r.addView(cellText(clock(t, at, h24, 0.7f), 28, main), cell(timeW));
        }
        if (ramadan) {
            long minutes = Math.round((p.times[PrayerDay.MAGHRIB].getTime() - p.times[PrayerDay.FAJR].getTime()) / 60_000.0);
            LinearLayout fast = new LinearLayout(this);
            fast.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            fast.setGravity(Gravity.CENTER_VERTICAL);
            fast.addView(cellText(t.d(String.format(Locale.US, "%02d", minutes / 60)), 24, quiet), new LinearLayout.LayoutParams(0, -2, 1));
            fast.addView(cellText(t.d(String.format(Locale.US, "%02d", minutes % 60)), 24, quiet), new LinearLayout.LayoutParams(0, -2, 1));
            r.addView(fast, cell(HOURS_W + MINUTES_W));
        }
        return r;
    }

    private TextView cellText(CharSequence s, float size, int color) {
        TextView v = text(ui400, size, color);
        v.setText(s);
        v.setGravity(Gravity.CENTER);
        v.setSingleLine(true);
        v.setFontFeatureSettings("tnum");
        v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }

    private TextView divider() {
        TextView v = text(ui500, 20, Tokens.GOLD_400);
        v.setText(t.monthLastTen());
        v.setSingleLine(true);
        v.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        v.setPaddingRelative(Ui.ipx(28), 0, 0, 0);
        return v;
    }

    private TextView note(String s) {
        TextView v = text(ui400, 20, Tokens.MIST_400);
        v.setText(s);
        v.setSingleLine(true);
        Screen.fitWidth(v, 0.8f);
        return v;
    }

    private static LinearLayout.LayoutParams cell(float w) {
        return new LinearLayout.LayoutParams(Ui.ipx(w), -1);
    }

    private static LinearLayout.LayoutParams rowParams(float h) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.ipx(h));
        lp.bottomMargin = Ui.ipx(ROW_GAP);
        return lp;
    }

    private static String dayKey(Date d) {
        return new SimpleDateFormat("yyyyMMdd", Locale.US).format(d);
    }

    private static int year(Date d) {
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        return c.get(Calendar.YEAR);
    }

    private static Date addDays(Date d, int n) {
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        c.set(Calendar.HOUR_OF_DAY, 12);
        c.add(Calendar.DAY_OF_MONTH, n);
        return c.getTime();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BACK) {
            if (e.getAction() == KeyEvent.ACTION_UP) finish();
            return true;
        }
        boolean nav = k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN
            || k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT;
        if (!nav) return super.dispatchKeyEvent(e);
        if (e.getAction() != KeyEvent.ACTION_DOWN || scroll == null) return true;
        if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN) {
            step(k == KeyEvent.KEYCODE_DPAD_DOWN);
            return true;
        }
        // The next month lies the way the text runs: Left in Arabic, Right in English.
        boolean next = (k == KeyEvent.KEYCODE_DPAD_LEFT) == rtl;
        Hijri.Month m = Hijri.month(this, anchor);
        if (m.days.isEmpty()) return true;
        anchor = next ? addDays(m.days.get(m.days.size() - 1), 1) : addDays(m.days.get(0), -1);
        build();
        return true;
    }

    /** One row down or up, each stop at a row's top (the screen's last rows show as far as the end allows). */
    private void step(boolean down) {
        int y = scroll.getScrollY();
        int to = -1;
        if (down) {
            for (int i = 0; i < body.getChildCount(); i++) {
                int top = body.getChildAt(i).getTop();
                if (top > y) { to = top; break; }
            }
        } else {
            for (int i = body.getChildCount() - 1; i >= 0; i--) {
                int top = body.getChildAt(i).getTop();
                if (top < y) { to = top; break; }
            }
        }
        if (to >= 0) scroll.smoothScrollTo(0, to);
    }

    @Override
    void onTick() {
        // A new day (or a new Hijri adjustment): today's gold row moves, and this month may be another, so back to
        // the month it opens on.
        String key = dayKey(new Date()) + "/" + Prefs.hijriOffset(this);
        if (!key.equals(builtFor)) {
            anchor = null;
            build();
        }
    }
}
