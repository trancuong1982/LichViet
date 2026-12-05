package vn.cuong.lichviet;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Đếm ngược ngày sự kiện cá nhân (âm & dương lịch): lưu trữ, tính lần tới, nhắc 7:00 hôm trước & hôm đó. */
public final class Countdown {
    private Countdown() {}

    /** Loại: bd = Sinh nhật, gio = Ngày giỗ, love = Kỷ niệm, other = Khác. */
    public static final class Ev {
        public String id = "", name = "", type = "other";
        public boolean lunar, yearly = true, noti = true;
        public int d, m, y;               // y = năm gốc (0 = không có) / năm diễn ra với sự kiện 1 lần

        JSONObject toJson() throws Exception {
            return new JSONObject().put("id", id).put("name", name).put("type", type).put("lunar", lunar)
                    .put("yearly", yearly).put("noti", noti).put("d", d).put("m", m).put("y", y);
        }
        static Ev from(JSONObject o) {
            Ev e = new Ev();
            e.id = o.optString("id"); e.name = o.optString("name"); e.type = o.optString("type", "other");
            e.lunar = o.optBoolean("lunar"); e.yearly = o.optBoolean("yearly", true); e.noti = o.optBoolean("noti", true);
            e.d = o.optInt("d"); e.m = o.optInt("m"); e.y = o.optInt("y");
            return e;
        }
    }

    /** Kết quả tính: ngày dương lần tới, số ngày còn lại, ghi chú tuổi / lần. */
    public static final class Next {
        public Ev e;
        public int sd, sm, sy, days, wd;  // wd: 0 = Chủ nhật
        public boolean past;
        public String note = "";
        public String origin() { return e.d + "/" + e.m + (!e.yearly && e.y > 0 ? "/" + e.y : ""); }
        public String cal() { return e.lunar ? "ÂL" : "DL"; }
    }

    static SharedPreferences prefs(Context c) { return Weather.prefs(c); }

    public static List<Ev> load(Context c) {
        List<Ev> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("cd_events", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(Ev.from(a.getJSONObject(i)));
        } catch (Exception ignored) {}
        return out;
    }
    static void store(Context c, List<Ev> list) {
        JSONArray a = new JSONArray();
        try { for (Ev e : list) a.put(e.toJson()); } catch (Exception ignored) {}
        prefs(c).edit().putString("cd_events", a.toString()).apply();
    }
    /** Thêm / sửa (theo id). Trả về id. */
    public static String save(Context c, JSONObject o) {
        Ev e = Ev.from(o);
        if (e.id.isEmpty()) e.id = Long.toString(System.currentTimeMillis(), 36);
        List<Ev> list = load(c);
        boolean found = false;
        for (int i = 0; i < list.size(); i++) if (list.get(i).id.equals(e.id)) { list.set(i, e); found = true; }
        if (!found) list.add(e);
        store(c, list);
        scheduleDaily(c);
        return e.id;
    }
    public static void delete(Context c, String id) {
        List<Ev> list = load(c), keep = new ArrayList<>();
        for (Ev e : list) if (!e.id.equals(id)) keep.add(e);
        store(c, keep);
    }

    private static long dayNum(int d, int m, int y) { return Lunar.jdFromDate(d, m, y); }

    public static Next compute(Ev e, Calendar today) {
        int td = today.get(Calendar.DAY_OF_MONTH), tm = today.get(Calendar.MONTH) + 1, ty = today.get(Calendar.YEAR);
        long t0 = dayNum(td, tm, ty);
        Next n = new Next(); n.e = e;
        int[] s = null; int occ = 0;
        if (e.yearly) {
            if (!e.lunar) {
                for (int yr = ty; yr <= ty + 1 && s == null; yr++) {
                    int dd = e.d;
                    if (e.m == 2 && e.d == 29 && !isLeap(yr)) dd = 28;
                    if (dayNum(dd, e.m, yr) >= t0) { s = new int[]{dd, e.m, yr}; occ = yr; }
                }
            } else {
                Lunar.Date L = Lunar.fromSolar(td, tm, ty);
                for (int ly = L.year - 1; ly <= L.year + 1 && s == null; ly++) {
                    int[] r = Lunar.toSolar(e.d, e.m, ly, false);
                    if (r != null && dayNum(r[0], r[1], r[2]) >= t0) { s = r; occ = ly; }
                }
            }
        } else {
            s = e.lunar ? Lunar.toSolar(e.d, e.m, e.y, false) : new int[]{e.d, e.m, e.y};
            if (s == null) s = new int[]{e.d, e.m, e.y};
        }
        if (s == null) { n.past = true; n.days = -1; return n; }
        n.sd = s[0]; n.sm = s[1]; n.sy = s[2];
        n.days = (int) (dayNum(n.sd, n.sm, n.sy) - t0);
        n.past = n.days < 0;
        n.wd = (int) ((dayNum(n.sd, n.sm, n.sy) + 1) % 7);
        if (e.yearly && e.y > 0 && occ > e.y) {
            int k = occ - e.y;
            if ("bd".equals(e.type)) n.note = "tròn " + k + " tuổi";
            else if ("gio".equals(e.type)) n.note = "giỗ lần thứ " + k;
            else if ("love".equals(e.type)) n.note = "năm thứ " + k;
        }
        return n;
    }
    static boolean isLeap(int y) { return (y % 4 == 0 && y % 100 != 0) || y % 400 == 0; }

    /** Tất cả sự kiện (cả đã qua), sắp: sắp tới theo ngày gần nhất, đã qua cuối. */
    public static List<Next> all(Context c) {
        Calendar now = Calendar.getInstance();
        List<Next> out = new ArrayList<>();
        for (Ev e : load(c)) out.add(compute(e, now));
        Collections.sort(out, (a, b) -> {
            if (a.past != b.past) return a.past ? 1 : -1;
            if (a.past) return Integer.compare(b.days, a.days);
            int x = Integer.compare(a.days, b.days);
            return x != 0 ? x : a.e.name.compareToIgnoreCase(b.e.name);
        });
        return out;
    }
    public static List<Next> upcoming(Context c) {
        List<Next> out = new ArrayList<>();
        for (Next n : all(c)) if (!n.past) out.add(n);
        return out;
    }

    public static String listJson(Context c) {
        JSONArray a = new JSONArray();
        try {
            for (Next n : all(c)) {
                JSONObject o = n.e.toJson();
                o.put("sd", n.sd).put("sm", n.sm).put("sy", n.sy).put("days", n.days).put("past", n.past)
                        .put("wd", n.wd).put("note", n.note);
                a.put(o);
            }
        } catch (Exception ignored) {}
        return a.toString();
    }

    /** Xem trước khi nhập form (không lưu). */
    public static String preview(JSONObject o) {
        try {
            Next n = compute(Ev.from(o), Calendar.getInstance());
            return new JSONObject().put("sd", n.sd).put("sm", n.sm).put("sy", n.sy).put("days", n.days)
                    .put("past", n.past).put("wd", n.wd).put("note", n.note).toString();
        } catch (Exception e) { return "{}"; }
    }

    /* ---------------- Nhắc: 7:00 hôm trước & 7:00 hôm diễn ra ---------------- */
    static final String CH = "countdown";
    public static final String ACTION_NOTIFY = "vn.cuong.lichviet.CD_NOTIFY";

    /** Đặt báo thức 7:00 sáng kế tiếp. */
    public static void scheduleDaily(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, 7); t.set(Calendar.MINUTE, 0); t.set(Calendar.SECOND, 0); t.set(Calendar.MILLISECOND, 0);
        if (t.getTimeInMillis() <= System.currentTimeMillis()) t.add(Calendar.DAY_OF_MONTH, 1);
        Intent i = new Intent(c, CountdownReceiver.class).setAction(ACTION_NOTIFY);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(),
                PendingIntent.getBroadcast(c, 91, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    /** Gửi thông báo cho sự kiện hôm nay & ngày mai (mỗi ngày 1 lần, kể cả khi máy mở lại sau 7:00). */
    public static void notifyNow(Context c) {
        Calendar now = Calendar.getInstance();
        if (now.get(Calendar.HOUR_OF_DAY) < 7) return;
        String key = String.format(Locale.US, "%d-%d-%d", now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH));
        if (key.equals(prefs(c).getString("cd_noti_day", ""))) return;
        prefs(c).edit().putString("cd_noti_day", key).apply();
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CH) == null)
            nm.createNotificationChannel(new NotificationChannel(CH, "Đếm ngược sự kiện", NotificationManager.IMPORTANCE_DEFAULT));
        Intent open = new Intent(c, MainActivity.class).putExtra("open", "cd")
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 92, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        for (Next n : upcoming(c)) {
            if (!n.e.noti || n.days > 1) continue;
            String lunar = n.e.lunar ? "ÂL " + n.e.d + "/" + n.e.m : "";
            String title, body;
            if (n.days == 1) {
                title = "Ngày mai: " + n.e.name;
                body = WidgetRenderer.THU[n.wd] + " " + n.sd + "/" + n.sm + (lunar.isEmpty() ? "" : " (" + lunar + ")") + (n.note.isEmpty() ? "" : " · " + n.note);
            } else {
                title = "Hôm nay: " + n.e.name;
                body = (lunar.isEmpty() ? WidgetRenderer.THU[n.wd] + " " + n.sd + "/" + n.sm : lunar) + (n.note.isEmpty() ? "" : " · " + n.note);
            }
            Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH) : new Notification.Builder(c);
            b.setSmallIcon(R.drawable.ic_stat_cd).setContentTitle(title).setContentText(body)
                    .setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(pi).setAutoCancel(true);
            try { nm.notify(("cd" + n.e.id + n.days).hashCode(), b.build()); } catch (SecurityException ignored) {}
        }
    }
}
