package vn.cuong.lichviet;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Calendars;
import android.provider.CalendarContract.Events;
import android.provider.CalendarContract.Instances;
import android.provider.CalendarContract.Reminders;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;
import java.util.TimeZone;

/** Ghi sự kiện vào lịch của máy (đồng bộ Google/HONOR) + lịch "Lịch Việt – Ngày lễ". */
public final class CalendarWriter {
    private CalendarWriter() {}

    static final String HOLIDAY_CAL = "Lịch Việt – Ngày lễ";
    static final int LUNAR_YEARS = 10;          // lặp âm lịch hằng năm: tạo sẵn 10 năm

    public static boolean canWrite(Context c) {
        return c.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED
                && c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    static SharedPreferences prefs(Context c) { return Weather.prefs(c); }

    /* ---------------- Danh sách lịch ---------------- */
    public static JSONArray listCalendars(Context c) {
        JSONArray a = new JSONArray();
        if (!CalendarEvents.hasPermission(c)) return a;
        Set<String> hidden = CalendarEvents.hiddenCalendars(c);
        String[] proj = {Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME, Calendars.ACCOUNT_TYPE,
                Calendars.CALENDAR_COLOR, Calendars.CALENDAR_ACCESS_LEVEL, Calendars.VISIBLE, Calendars.IS_PRIMARY};
        try (Cursor cur = c.getContentResolver().query(Calendars.CONTENT_URI, proj, null, null, null)) {
            while (cur != null && cur.moveToNext()) {
                String name = cur.getString(1) == null ? "" : cur.getString(1), acc = cur.getString(2) == null ? "" : cur.getString(2);
                boolean own = CalendarEvents.OWN_ACCOUNT.equals(acc);
                boolean lunar = CalendarEvents.isLunarCalendar(name) || CalendarEvents.isLunarCalendar(acc);
                a.put(new JSONObject().put("id", cur.getLong(0)).put("name", name).put("account", acc)
                        .put("color", String.format("#%06X", cur.getInt(4) & 0xFFFFFF))
                        .put("writable", cur.getInt(5) >= Calendars.CAL_ACCESS_CONTRIBUTOR && !own)
                        .put("primary", cur.getInt(7) == 1)
                        .put("holiday", CalendarEvents.isHolidayCalendar(name)).put("lunar", lunar).put("own", own)
                        .put("shown", !hidden.contains(String.valueOf(cur.getLong(0))) && !lunar && !own));
            }
        } catch (Exception ignored) {}
        return a;
    }

    public static void setHidden(Context c, long calId, boolean hide) {
        Set<String> h = CalendarEvents.hiddenCalendars(c);
        if (hide) h.add(String.valueOf(calId)); else h.remove(String.valueOf(calId));
        prefs(c).edit().putStringSet("cal_hidden", h).apply();
    }

    /** Lịch mặc định để ghi: lịch đã chọn lần trước → lịch chính của Google → lịch ghi được đầu tiên. */
    public static long defaultCalendar(Context c) {
        long last = prefs(c).getLong("cal_target", -1);
        long primary = -1, any = -1;
        try {
            JSONArray a = listCalendars(c);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                if (!o.getBoolean("writable") || o.getBoolean("lunar") || o.getBoolean("holiday")) continue;
                long id = o.getLong("id");
                if (id == last) return id;
                if (o.getBoolean("primary") && primary < 0) primary = id;
                if (any < 0) any = id;
            }
        } catch (Exception ignored) {}
        return primary >= 0 ? primary : any;
    }

    /* ---------------- Thêm / sửa / xoá ---------------- */
    /**
     * json: title, note, y,m,d (dương), allDay, start "HH:mm", end "HH:mm", repeat none|weekly|monthly|yearly|lunar,
     * lunar {d,m,leap} khi repeat=lunar, remind (phút, -1 = không nhắc), cal (id lịch)
     * Trả về {ok, count} hoặc {ok:false, err}.
     */
    public static JSONObject save(Context c, JSONObject j) throws Exception {
        if (!canWrite(c)) return new JSONObject().put("ok", false).put("err", "Chưa cấp quyền ghi lịch");
        long cal = j.optLong("cal", -1);
        if (cal < 0) cal = defaultCalendar(c);
        if (cal < 0) return new JSONObject().put("ok", false).put("err", "Không tìm thấy lịch có thể ghi");
        prefs(c).edit().putLong("cal_target", cal).apply();
        String repeat = j.optString("repeat", "none");
        int count = 0;
        if ("lunar".equals(repeat)) {
            JSONObject l = j.getJSONObject("lunar");
            int ld = l.getInt("d"), lm = l.getInt("m");
            int startY = Lunar.fromSolar(j.getInt("d"), j.getInt("m"), j.getInt("y")).year;
            String group = "g" + System.currentTimeMillis();
            Set<String> ids = new HashSet<>();
            for (int k = 0; k < LUNAR_YEARS; k++) {
                int[] s = Lunar.toSolar(ld, lm, startY + k, false);
                if (s == null) continue;
                long id = insert(c, cal, j, s[2], s[1], s[0], null);
                if (id > 0) { ids.add(String.valueOf(id)); count++; }
            }
            prefs(c).edit().putStringSet("grp_" + group, ids).apply();
            for (String id : ids) prefs(c).edit().putString("evgrp_" + id, group).apply();
        } else {
            String rule = "weekly".equals(repeat) ? "FREQ=WEEKLY" : "monthly".equals(repeat) ? "FREQ=MONTHLY"
                    : "yearly".equals(repeat) ? "FREQ=YEARLY" : null;
            if (insert(c, cal, j, j.getInt("y"), j.getInt("m"), j.getInt("d"), rule) > 0) count = 1;
        }
        WidgetRenderer.updateAll(c);
        return new JSONObject().put("ok", count > 0).put("count", count).put("err", count > 0 ? "" : "Không ghi được sự kiện");
    }

    private static long insert(Context c, long cal, JSONObject j, int y, int m, int d, String rrule) throws Exception {
        ContentResolver cr = c.getContentResolver();
        boolean allDay = j.optBoolean("allDay", true);
        ContentValues v = new ContentValues();
        long dtStart, durMin;
        if (allDay) {
            Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            u.clear(); u.set(y, m - 1, d);
            dtStart = u.getTimeInMillis();
            durMin = 24 * 60;
            v.put(Events.EVENT_TIMEZONE, "UTC");
        } else {
            int[] s = hm(j.optString("start", "08:00")), e = hm(j.optString("end", ""));
            Calendar k = Calendar.getInstance();
            k.clear(); k.set(y, m - 1, d, s[0], s[1]);
            dtStart = k.getTimeInMillis();
            int sm = s[0] * 60 + s[1], em = e == null ? sm + 60 : e[0] * 60 + e[1];
            durMin = Math.max(15, em - sm);
            v.put(Events.EVENT_TIMEZONE, TimeZone.getDefault().getID());
        }
        v.put(Events.CALENDAR_ID, cal);
        v.put(Events.TITLE, j.getString("title"));
        String note = j.optString("note", "");
        if (!note.isEmpty()) v.put(Events.DESCRIPTION, note);
        v.put(Events.DTSTART, dtStart);
        v.put(Events.ALL_DAY, allDay ? 1 : 0);
        if (rrule != null) {
            v.put(Events.RRULE, rrule);
            v.put(Events.DURATION, allDay ? "P1D" : "PT" + durMin + "M");
        } else v.put(Events.DTEND, dtStart + durMin * 60_000L);
        int remind = j.optInt("remind", -1);
        v.put(Events.HAS_ALARM, remind >= 0 ? 1 : 0);
        Uri uri = cr.insert(Events.CONTENT_URI, v);
        if (uri == null) return -1;
        long id = ContentUris.parseId(uri);
        if (remind >= 0) {
            ContentValues r = new ContentValues();
            r.put(Reminders.EVENT_ID, id);
            r.put(Reminders.MINUTES, remind);   // cả ngày: tính ngược từ 0h ngày đó
            r.put(Reminders.METHOD, Reminders.METHOD_ALERT);
            cr.insert(Reminders.CONTENT_URI, r);
        }
        return id;
    }

    static int[] hm(String s) {
        try { String[] p = s.split(":"); return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1])}; } catch (Exception e) { return null; }
    }

    /** Xoá sự kiện (kể cả cả nhóm lặp âm lịch). */
    public static boolean delete(Context c, long eventId) {
        if (!canWrite(c)) return false;
        ContentResolver cr = c.getContentResolver();
        String group = prefs(c).getString("evgrp_" + eventId, null);
        Set<String> ids = new HashSet<>();
        ids.add(String.valueOf(eventId));
        if (group != null) ids.addAll(prefs(c).getStringSet("grp_" + group, new HashSet<>()));
        SharedPreferences.Editor ed = prefs(c).edit();
        int n = 0;
        for (String id : ids) {
            try { n += cr.delete(ContentUris.withAppendedId(Events.CONTENT_URI, Long.parseLong(id)), null, null); } catch (Exception ignored) {}
            ed.remove("evgrp_" + id);
        }
        if (group != null) ed.remove("grp_" + group);
        ed.apply();
        WidgetRenderer.updateAll(c);
        return n > 0;
    }

    /** Sửa = xoá cũ (cả nhóm) + ghi mới với nội dung mới. */
    public static JSONObject update(Context c, long eventId, JSONObject j) throws Exception {
        JSONObject r = save(c, j);
        if (r.optBoolean("ok")) delete(c, eventId);
        return r;
    }

    /** Sự kiện của 1 ngày (cho màn hình Lịch trong app), kèm id để sửa/xoá. */
    public static JSONArray dayEvents(Context c, int y, int m, int d) {
        JSONArray a = new JSONArray();
        if (!CalendarEvents.hasPermission(c)) return a;
        Set<String> hidden = CalendarEvents.hiddenCalendars(c), seen = new HashSet<>();
        Set<Long> writable = new HashSet<>();
        try {
            JSONArray cals = listCalendars(c);
            for (int i = 0; i < cals.length(); i++) if (cals.getJSONObject(i).getBoolean("writable")) writable.add(cals.getJSONObject(i).getLong("id"));
        } catch (Exception ignored) {}
        Calendar k = Calendar.getInstance(); k.clear(); k.set(y, m - 1, d);
        long from = k.getTimeInMillis();
        Uri.Builder b = Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(b, from - 86_400_000L);
        ContentUris.appendId(b, from + 2 * 86_400_000L);
        String[] proj = {Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.CALENDAR_DISPLAY_NAME,
                Instances.OWNER_ACCOUNT, Instances.VISIBLE, Instances.CALENDAR_ID, Instances.EVENT_ID, Instances.DESCRIPTION,
                Instances.RRULE, Instances.CALENDAR_COLOR};
        try (Cursor cur = c.getContentResolver().query(b.build(), proj, null, null, Instances.BEGIN + " ASC")) {
            while (cur != null && cur.moveToNext()) {
                if (cur.getInt(6) == 0) continue;
                String title = cur.getString(0), calName = cur.getString(4) == null ? "" : cur.getString(4), owner = cur.getString(5) == null ? "" : cur.getString(5);
                if (title == null || title.trim().isEmpty()) continue;
                if (hidden.contains(String.valueOf(cur.getLong(7)))) continue;
                if (CalendarEvents.OWN_ACCOUNT.equals(owner) || calName.startsWith(CalendarEvents.OWN_ACCOUNT)) continue;
                if (CalendarEvents.isLunarCalendar(calName) || CalendarEvents.isLunarTitle(title)) continue;
                boolean allDay = cur.getInt(3) == 1;
                long begin = cur.getLong(1), end = cur.getLong(2);
                Calendar s = allDay ? Calendar.getInstance(TimeZone.getTimeZone("UTC")) : Calendar.getInstance();
                s.setTimeInMillis(begin);
                if (s.get(Calendar.YEAR) != y || s.get(Calendar.MONTH) + 1 != m || s.get(Calendar.DAY_OF_MONTH) != d) continue;
                String time = "", endT = "";
                if (!allDay) {
                    time = WidgetRenderer.two(s.get(Calendar.HOUR_OF_DAY)) + ":" + WidgetRenderer.two(s.get(Calendar.MINUTE));
                    Calendar e = Calendar.getInstance(); e.setTimeInMillis(end);
                    endT = WidgetRenderer.two(e.get(Calendar.HOUR_OF_DAY)) + ":" + WidgetRenderer.two(e.get(Calendar.MINUTE));
                }
                if (!seen.add(CalendarEvents.norm(title) + "|" + time)) continue;
                long evId = cur.getLong(8);
                String rr = cur.getString(10) == null ? "" : cur.getString(10);
                String rep = prefs(c).getString("evgrp_" + evId, null) != null ? "lunar"
                        : rr.contains("WEEKLY") ? "weekly" : rr.contains("MONTHLY") ? "monthly" : rr.contains("YEARLY") ? "yearly" : "none";
                a.put(new JSONObject().put("id", evId).put("title", title.trim()).put("allDay", allDay).put("time", time).put("end", endT)
                        .put("note", cur.getString(9) == null ? "" : cur.getString(9)).put("repeat", rep)
                        .put("cal", cur.getLong(7)).put("calName", calName).put("color", String.format("#%06X", cur.getInt(11) & 0xFFFFFF))
                        .put("holiday", CalendarEvents.isHolidayCalendar(calName)).put("editable", writable.contains(cur.getLong(7))));
            }
        } catch (Exception ignored) {}
        return a;
    }

    /* ---------------- Lịch "Lịch Việt – Ngày lễ" trên máy ---------------- */
    private static Uri asSync(Uri u) {
        return u.buildUpon().appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
                .appendQueryParameter(Calendars.ACCOUNT_NAME, CalendarEvents.OWN_ACCOUNT)
                .appendQueryParameter(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL).build();
    }

    static long findHolidayCal(Context c) {
        try (Cursor cur = c.getContentResolver().query(Calendars.CONTENT_URI, new String[]{Calendars._ID},
                Calendars.ACCOUNT_NAME + "=? AND " + Calendars.ACCOUNT_TYPE + "=?",
                new String[]{CalendarEvents.OWN_ACCOUNT, CalendarContract.ACCOUNT_TYPE_LOCAL}, null)) {
            if (cur != null && cur.moveToFirst()) return cur.getLong(0);
        } catch (Exception ignored) {}
        return -1;
    }

    public static boolean holidaySyncOn(Context c) { return prefs(c).getBoolean("hol_sync", true); }

    /** Bật/tắt & làm mới lịch ngày lễ VN trên máy (năm nay + năm sau). */
    public static void syncHolidays(Context c, boolean on) {
        prefs(c).edit().putBoolean("hol_sync", on).apply();
        if (!canWrite(c)) return;
        ContentResolver cr = c.getContentResolver();
        long id = findHolidayCal(c);
        if (!on) {
            if (id >= 0) cr.delete(asSync(ContentUris.withAppendedId(Calendars.CONTENT_URI, id)), null, null);
            prefs(c).edit().remove("hol_year").apply();
            return;
        }
        int year = Calendar.getInstance().get(Calendar.YEAR);
        String mark = year + "-v1";
        if (id >= 0 && mark.equals(prefs(c).getString("hol_year", ""))) return;   // đã cập nhật
        if (id < 0) {
            ContentValues v = new ContentValues();
            v.put(Calendars.ACCOUNT_NAME, CalendarEvents.OWN_ACCOUNT);
            v.put(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL);
            v.put(Calendars.NAME, "lichviet_holidays");
            v.put(Calendars.CALENDAR_DISPLAY_NAME, HOLIDAY_CAL);
            v.put(Calendars.CALENDAR_COLOR, 0xFFE5392C);
            v.put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_READ);
            v.put(Calendars.OWNER_ACCOUNT, CalendarEvents.OWN_ACCOUNT);
            v.put(Calendars.VISIBLE, 1);
            v.put(Calendars.SYNC_EVENTS, 1);
            v.put(Calendars.CALENDAR_TIME_ZONE, "Asia/Ho_Chi_Minh");
            Uri u = cr.insert(asSync(Calendars.CONTENT_URI), v);
            if (u == null) return;
            id = ContentUris.parseId(u);
        } else {
            cr.delete(asSync(Events.CONTENT_URI), Events.CALENDAR_ID + "=?", new String[]{String.valueOf(id)});
        }
        Calendar k = Calendar.getInstance();
        k.clear(); k.set(year, 0, 1);
        java.util.GregorianCalendar gc = new java.util.GregorianCalendar();
        int days = (gc.isLeapYear(year) ? 366 : 365) + (gc.isLeapYear(year + 1) ? 366 : 365);
        for (int i = 0; i < days; i++) {
            int y = k.get(Calendar.YEAR), m = k.get(Calendar.MONTH) + 1, d = k.get(Calendar.DAY_OF_MONTH);
            Lunar.Date L = Lunar.fromSolar(d, m, y);
            String le = Lunar.ngayLe(d, m, L);
            if (le != null) {
                Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                u.clear(); u.set(y, m - 1, d);
                ContentValues v = new ContentValues();
                v.put(Events.CALENDAR_ID, id);
                v.put(Events.TITLE, le + (Lunar.nghiLe(d, m, L) ? " (nghỉ lễ)" : ""));
                v.put(Events.DESCRIPTION, Lunar.LE_DUONG.containsKey(d + "/" + m) ? "Ngày lễ Việt Nam" : "Âm lịch " + L.day + "/" + L.month + " · Ngày lễ Việt Nam");
                v.put(Events.DTSTART, u.getTimeInMillis());
                v.put(Events.DTEND, u.getTimeInMillis() + 86_400_000L);
                v.put(Events.ALL_DAY, 1);
                v.put(Events.EVENT_TIMEZONE, "UTC");
                try { cr.insert(asSync(Events.CONTENT_URI), v); } catch (Exception ignored) {}
            }
            k.add(Calendar.DAY_OF_MONTH, 1);
        }
        prefs(c).edit().putString("hol_year", mark).apply();
    }

    /** Âm → dương cho màn hình thêm sự kiện. */
    public static String lunarToSolar(int d, int m, int y, boolean leap) {
        int[] s = Lunar.toSolar(d, m, y, leap);
        return s == null ? "" : s[2] + "-" + s[1] + "-" + s[0];
    }
}
