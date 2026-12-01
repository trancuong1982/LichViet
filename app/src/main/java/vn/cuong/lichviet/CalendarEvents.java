package vn.cuong.lichviet;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.Set;
import java.util.TimeZone;

/** Gộp sự kiện từ lịch của máy với ngày lễ Việt Nam, mùng 1 và rằm. */
public final class CalendarEvents {
    private CalendarEvents() {}

    public static final int PERSONAL = 0, HOLIDAY = 1, LUNAR = 2;

    public static final class Ev implements Comparable<Ev> {
        public long start;          // ms, với sự kiện cả ngày: 0h giờ địa phương
        public boolean allDay;
        public String title;
        public int kind;
        public int y, m, d;          // ngày (giờ địa phương)
        public long eventId = -1;    // id sự kiện trên lịch máy (-1: do app tự tính)
        public boolean off;          // ngày nghỉ lễ chính thức
        @Override public int compareTo(Ev o) {
            if (start != o.start) return Long.compare(start, o.start);
            return Integer.compare(kind, o.kind);
        }
    }

    public static boolean hasPermission(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    static int key(int y, int m, int d) { return y * 10000 + m * 100 + d; }

    /* ---------- Lọc & khử trùng ---------- */
    static final String OWN_ACCOUNT = "Lịch Việt";
    private static final Pattern LUNAR_TITLE = Pattern.compile(
            "^(\\(?(al|âl|am|âm)\\)?\\s*)?\\d{1,2}\\s*[/\\-.]\\s*\\d{1,2}(\\s*(n|nhuận))?(\\s*\\(?(al|âl|âm lịch|am lich)\\)?)?$"
            + "|^(mùng|mồng|mung|mong)\\s*\\d{1,2}(\\s*tháng\\s*[\\p{L}\\d]+(\\s+[\\p{L}]+)?)?(\\s*\\(?(al|âl|âm lịch)\\)?)?$"
            + "|^rằm(\\s*tháng\\s*[\\p{L}\\d]+(\\s+[\\p{L}]+)?)?(\\s*\\(?(al|âl|âm lịch)\\)?)?$|^ngày\\s*\\d{1,2}\\s*tháng\\s*\\d{1,2}\\s*(âm lịch|âl|al)$"
            + "|^[初十廿卅][一二三四五六七八九十]?.*$|^.*(农历|陰曆|阴历).*$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Lịch âm của máy / app khác (tạo sự kiện ngày âm mỗi ngày) – app đã tự tính nên bỏ qua. */
    static boolean isLunarCalendar(String name) {
        String n = norm(name);
        return n.contains("am lich") || n.contains("lich am") || n.contains("lunar") || n.contains("农历") || n.contains("阴历") || n.contains("陰曆");
    }
    static boolean isLunarTitle(String title) { return LUNAR_TITLE.matcher(title.trim()).matches(); }
    static boolean isHolidayCalendar(String name) {
        String n = norm(name);
        return n.contains("holiday") || n.contains("ngay le") || n.contains("#holiday");
    }

    /** Chuẩn hoá để so trùng: bỏ dấu, chữ thường, gộp khoảng trắng. */
    static String norm(String s) {
        if (s == null) return "";
        String t = java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT).replace('đ', 'd'), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return t.replaceAll("\\s+", " ").trim();
    }

    static java.util.Set<String> hiddenCalendars(Context c) {
        return new HashSet<>(Weather.prefs(c).getStringSet("cal_hidden", new HashSet<>()));
    }


    /** Sự kiện từ hôm nay (0h) trong {@code days} ngày tới, đã sắp xếp. */
    public static List<Ev> upcoming(Context c, int days) {
        List<Ev> out = new ArrayList<>();
        Calendar t0 = Calendar.getInstance();
        t0.set(Calendar.HOUR_OF_DAY, 0); t0.set(Calendar.MINUTE, 0); t0.set(Calendar.SECOND, 0); t0.set(Calendar.MILLISECOND, 0);
        long from = t0.getTimeInMillis();
        long to = from + days * 86_400_000L;
        List<Ev> deviceHolidays = new ArrayList<>();
        Set<Integer> builtinDays = new HashSet<>();
        long now = System.currentTimeMillis();

        // 1) Lịch của máy
        if (hasPermission(c)) {
            Cursor cur = null;
            try {
                Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
                ContentUris.appendId(b, from - 86_400_000L);
                ContentUris.appendId(b, to);
                String[] proj = {CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
                        CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
                        CalendarContract.Instances.OWNER_ACCOUNT, CalendarContract.Instances.VISIBLE,
                        CalendarContract.Instances.CALENDAR_ID, CalendarContract.Instances.EVENT_ID};
                Set<String> hidden = hiddenCalendars(c), seen = new HashSet<>();
                cur = c.getContentResolver().query(b.build(), proj, null, null, CalendarContract.Instances.BEGIN + " ASC");
                if (cur != null) {
                    while (cur.moveToNext()) {
                        if (cur.getInt(6) == 0) continue;
                        String title = cur.getString(0);
                        if (title == null || title.trim().isEmpty()) continue;
                        String calName = cur.getString(4) == null ? "" : cur.getString(4), owner = cur.getString(5) == null ? "" : cur.getString(5);
                        if (hidden.contains(String.valueOf(cur.getLong(7)))) continue;          // người dùng tắt lịch này
                        if (OWN_ACCOUNT.equals(owner) || OWN_ACCOUNT.equals(calName) || calName.startsWith(OWN_ACCOUNT)) continue; // lịch ngày lễ do app ghi (app đã có sẵn)
                        if (isLunarCalendar(calName) || isLunarCalendar(owner) || isLunarTitle(title)) continue; // ngày âm: app tự tính
                        long begin = cur.getLong(1), end = cur.getLong(2);
                        boolean allDay = cur.getInt(3) == 1;
                        Ev e = new Ev();
                        e.title = title.trim();
                        e.allDay = allDay;
                        Calendar k;
                        if (allDay) {
                            // Sự kiện cả ngày lưu theo UTC
                            Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                            u.setTimeInMillis(begin);
                            k = Calendar.getInstance();
                            k.clear();
                            k.set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH));
                        } else {
                            if (end < now) continue;
                            k = Calendar.getInstance();
                            k.setTimeInMillis(begin);
                        }
                        e.start = k.getTimeInMillis();
                        e.y = k.get(Calendar.YEAR); e.m = k.get(Calendar.MONTH) + 1; e.d = k.get(Calendar.DAY_OF_MONTH);
                        if (key(e.y, e.m, e.d) < key(t0.get(Calendar.YEAR), t0.get(Calendar.MONTH) + 1, t0.get(Calendar.DAY_OF_MONTH))) continue;
                        boolean holidayCal = isHolidayCalendar(calName) || isHolidayCalendar(owner);
                        e.kind = holidayCal ? HOLIDAY : PERSONAL;
                        e.eventId = cur.getLong(8);
                        // khử trùng: cùng ngày + cùng tên (bỏ dấu) + cùng giờ (vd. 1 sự kiện có ở cả lịch Google & HONOR)
                        Calendar hm = Calendar.getInstance(); hm.setTimeInMillis(e.start);
                        String dk = key(e.y, e.m, e.d) + "|" + norm(e.title) + "|" + (allDay ? -1 : hm.get(Calendar.HOUR_OF_DAY) * 60 + hm.get(Calendar.MINUTE));
                        if (!seen.add(dk)) continue;
                        if (holidayCal) deviceHolidays.add(e); else out.add(e);
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (cur != null) cur.close();
            }
        }

        // 2) Ngày lễ Việt Nam + mùng 1, rằm (có sẵn trong app)
        Calendar k = (Calendar) t0.clone();
        for (int i = 0; i < days; i++) {
            int y = k.get(Calendar.YEAR), m = k.get(Calendar.MONTH) + 1, d = k.get(Calendar.DAY_OF_MONTH);
            Lunar.Date L = Lunar.fromSolar(d, m, y);
            String le = Lunar.ngayLe(d, m, L);
            if (le != null) { Ev h = make(k, le, HOLIDAY); h.off = Lunar.nghiLe(d, m, L); out.add(h); builtinDays.add(key(y, m, d)); }
            else if (L.day == 1 || L.day == 15)
                out.add(make(k, (L.day == 1 ? "Mùng 1 tháng " : "Rằm tháng ") + L.month + " ÂL", LUNAR));
            k.add(Calendar.DAY_OF_MONTH, 1);
        }
        // Ngày lễ từ lịch máy (vd. Google "Ngày lễ ở Việt Nam"): chỉ thêm ngày app chưa có – chủ yếu ngày nghỉ bù
        Set<Integer> added = new HashSet<>();
        for (Ev e : deviceHolidays) {
            int kk = key(e.y, e.m, e.d);
            if (builtinDays.contains(kk) || !added.add(kk)) continue;
            out.add(e);
        }
        Collections.sort(out);
        return out;
    }

    private static Ev make(Calendar k, String title, int kind) {
        Ev e = new Ev();
        e.start = k.getTimeInMillis(); e.allDay = true; e.title = title; e.kind = kind;
        e.y = k.get(Calendar.YEAR); e.m = k.get(Calendar.MONTH) + 1; e.d = k.get(Calendar.DAY_OF_MONTH);
        return e;
    }

    /** Ngày trong tháng có sự kiện cá nhân (để đánh dấu trên lịch). */
    public static Set<Integer> personalDays(List<Ev> evs) {
        Set<Integer> s = new HashSet<>();
        for (Ev e : evs) if (e.kind == PERSONAL) s.add(key(e.y, e.m, e.d));
        return s;
    }
}
