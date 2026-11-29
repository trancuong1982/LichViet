package vn.cuong.lichviet;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.util.Calendar;
import java.util.List;
import java.util.Set;

/** Widget 5×3 "Lịch tháng lớn": lịch tháng có ngày âm nhỏ dưới mỗi ngày dương. */
public final class BigCalW {
    private BigCalW() {}

    /** Lịch tháng có ngày âm. Quy tắc màu: lễ đỏ > mùng 1/rằm vàng > T7/CN đỏ. */
    static Bitmap drawMonthLunar(int y, int m, int today, Set<Integer> personal, Summary.P p, float dens) {
        int W = Math.round(204 * dens), H = Math.round(166 * dens);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
        pt.setTextAlign(Paint.Align.CENTER);
        if (!p.darkText) pt.setShadowLayer(2 * dens, 0, dens, 0x55000000);
        String[] hd = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
        float cw = W / 7f, headH = 14 * dens;
        pt.setTypeface(Typeface.DEFAULT_BOLD);
        pt.setTextSize(9.5f * dens);
        for (int i = 0; i < 7; i++) {
            pt.setColor(i >= 5 ? p.red : p.fg2);
            cv.drawText(hd[i], cw * i + cw / 2, 10 * dens, pt);
        }
        Calendar k = Calendar.getInstance();
        k.clear();
        k.set(y, m - 1, 1);
        int start = (k.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        int days = k.getActualMaximum(Calendar.DAY_OF_MONTH);
        int rows = (start + days + 6) / 7;
        float rh = Math.min((H - headH) / rows, 26 * dens);
        k.add(Calendar.DAY_OF_MONTH, -start);
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG), box = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < rows * 7; i++) {
            int dd = k.get(Calendar.DAY_OF_MONTH), mm = k.get(Calendar.MONTH) + 1, yy = k.get(Calendar.YEAR);
            boolean cur = mm == m, isToday = cur && dd == today;
            Lunar.Date L = Lunar.fromSolar(dd, mm, yy);
            boolean hol = Lunar.ngayLe(dd, mm, L) != null, lun = L.day == 1 || L.day == 15;
            int col = i % 7;
            float cx = cw * col + cw / 2, top = headH + rh * (i / 7);
            int kd = hol ? 1 : lun ? 2 : col >= 5 ? 1 : 0;
            int nc = kd == 1 ? p.red : kd == 2 ? p.gold : p.fg;
            int lc = lun ? p.gold : p.fg2;
            if (isToday) {
                box.setColor(kd == 1 ? (p.darkText ? p.red : 0xFFFF5A4E) : kd == 2 ? 0xFFFFB020 : p.todayBg);
                box.setShadowLayer(3 * dens, 0, dens, 0x40000000);
                float r = 9 * dens;
                cv.drawRoundRect(cx - cw / 2 + 1.5f * dens, top + 1 * dens, cx + cw / 2 - 1.5f * dens, top + rh - 1 * dens, r, r, box);
                nc = lc = kd == 1 ? 0xFFFFFFFF : kd == 2 ? 0xFF3A2500 : p.todayFg;
            }
            int alpha = cur ? 255 : 110;
            pt.setTypeface(Typeface.DEFAULT_BOLD);
            pt.setTextSize(11.5f * dens);
            pt.setColor((nc & 0x00FFFFFF) | (alpha << 24));
            cv.drawText(String.valueOf(dd), cx, top + rh * 0.52f, pt);
            pt.setTypeface(lun ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            pt.setTextSize(7.5f * dens);
            pt.setColor((lc & 0x00FFFFFF) | ((cur ? (lun || isToday ? 255 : 200) : 100) << 24));
            cv.drawText(L.day == 1 ? L.day + "/" + L.month : String.valueOf(L.day), cx, top + rh * 0.88f, pt);
            if (!isToday && personal.contains(CalendarEvents.key(yy, mm, dd))) {
                dot.setColor(p.darkText ? p.acc : 0xFF8FC2FF);
                cv.drawCircle(cx + cw / 2 - 4 * dens, top + 4 * dens, 2 * dens, dot);
            }
            k.add(Calendar.DAY_OF_MONTH, 1);
        }
        return b;
    }

    static void render(Context c, AppWidgetManager m, int id, WidgetRenderer.Cfg f) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_bigcal);
        boolean glass = "glass".equals(f.style), solid = "solid".equals(f.style);
        boolean light = "light".equals(f.tone) || ("auto".equals(f.tone) && Summary.wallpaperLight(c));
        Summary.P p = Summary.palette(light);
        float dens = c.getResources().getDisplayMetrics().density;
        if (glass) {
            v.setViewVisibility(R.id.bg, View.VISIBLE); v.setViewVisibility(R.id.gloss, View.VISIBLE); v.setViewVisibility(R.id.rim, View.VISIBLE);
            v.setInt(R.id.bg, "setColorFilter", light ? 0xFFFFFFFF : 0xFF0E1428);
            v.setInt(R.id.bg, "setImageAlpha", light ? 140 : 105);
            v.setImageViewBitmap(R.id.gloss, Summary.gloss(light));
            v.setInt(R.id.rim, "setImageAlpha", light ? 230 : 95);
        } else if (solid) {
            v.setViewVisibility(R.id.bg, View.VISIBLE); v.setViewVisibility(R.id.gloss, View.GONE); v.setViewVisibility(R.id.rim, View.GONE);
            v.setInt(R.id.bg, "setColorFilter", light ? 0xFFF6F8FD : 0xFF1C212B);
            v.setInt(R.id.bg, "setImageAlpha", Math.round(f.opacity * 2.55f));
        } else {
            v.setViewVisibility(R.id.bg, View.GONE); v.setViewVisibility(R.id.gloss, View.GONE); v.setViewVisibility(R.id.rim, View.GONE);
        }
        Intent open = new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        Calendar now = Calendar.getInstance();
        int d = now.get(Calendar.DAY_OF_MONTH), mo = now.get(Calendar.MONTH) + 1, y = now.get(Calendar.YEAR);
        int wd = now.get(Calendar.DAY_OF_WEEK) - 1, hour = now.get(Calendar.HOUR_OF_DAY);
        Lunar.Date L = Lunar.fromSolar(d, mo, y);
        int kind = WidgetRenderer.dayKind(d, mo, wd, L);

        v.setTextViewText(R.id.greet, Summary.greeting(hour));
        v.setTextColor(R.id.greet, p.fg);
        v.setImageViewBitmap(R.id.big3d, Summary.draw3D(String.valueOf(d), kind, p, dens, 56, 50));
        v.setTextViewText(R.id.d_weekday, WidgetRenderer.THU[wd]);
        v.setTextColor(R.id.d_weekday, kind == 1 ? p.red : kind == 2 ? p.gold : p.fg);
        v.setTextViewText(R.id.d_week, "W" + Lunar.isoWeek(d, mo, y));
        v.setTextColor(R.id.d_week, p.fg);
        v.setTextViewText(R.id.d_lunar, "ÂL " + WidgetRenderer.lunarDM(L));
        v.setTextColor(R.id.d_lunar, p.fg2);

        // ----- Lịch tháng -----
        List<CalendarEvents.Ev> all = CalendarEvents.upcoming(c, 90);
        Set<Integer> personal = CalendarEvents.personalDays(all);
        v.setImageViewBitmap(R.id.cal, drawMonthLunar(y, mo, d, personal, p, dens));
        v.setTextViewText(R.id.cal_title, "T" + mo + "/" + y);
        v.setTextColor(R.id.cal_title, p.fg);
        Calendar e1 = Calendar.getInstance(); e1.clear(); e1.set(y, mo - 1, 1);
        Lunar.Date a = Lunar.fromSolar(1, mo, y), z = Lunar.fromSolar(e1.getActualMaximum(Calendar.DAY_OF_MONTH), mo, y);
        v.setTextViewText(R.id.cal_sub, "ÂL tháng " + a.month + (a.month != z.month ? " – " + z.month : "") + " · " + Lunar.canChiYear(z.year));
        v.setTextColor(R.id.cal_sub, p.fg2);

        // ----- Sự kiện: ngày dương trước · nội dung sau -----
        int[] evIds = {R.id.ev0, R.id.ev1, R.id.ev2};
        int n = 0;
        for (CalendarEvents.Ev e : all) {
            if (n >= 3) break;
            int col = e.kind == CalendarEvents.PERSONAL ? (light ? p.acc : 0xFF8FC2FF) : e.kind == CalendarEvents.HOLIDAY ? p.red : p.gold;
            boolean today = e.d == d && e.m == mo && e.y == y;
            String title = e.title;
            if (!e.allDay && e.kind == CalendarEvents.PERSONAL) {
                Calendar t = Calendar.getInstance(); t.setTimeInMillis(e.start);
                title = WidgetRenderer.two(t.get(Calendar.HOUR_OF_DAY)) + ":" + WidgetRenderer.two(t.get(Calendar.MINUTE)) + " " + title;
            }
            SpannableStringBuilder sb = new SpannableStringBuilder();
            Summary.append(sb, "● ", col, true);
            Summary.append(sb, today ? "Hôm nay" : WidgetRenderer.two(e.d) + "/" + WidgetRenderer.two(e.m), p.fg, true);
            Summary.append(sb, " · ", p.fg2, false);
            Summary.append(sb, title, e.kind == CalendarEvents.PERSONAL ? p.fg : col, e.kind != CalendarEvents.PERSONAL);
            v.setViewVisibility(evIds[n], View.VISIBLE);
            v.setTextViewText(evIds[n], sb);
            n++;
        }
        for (; n < 3; n++) v.setViewVisibility(evIds[n], View.GONE);

        // ----- Tuổi gọn 3 dòng -----
        int ct = f.tuoi ? WidgetRenderer.chiTuoi(c) : -1;
        if (ct >= 0) {
            Lunar.DanhGia g = Lunar.danhGia(d, mo, y, ct);
            int mc = g.diem >= 4 ? p.good : (g.diem == 3 ? p.mid : p.red);
            SpannableStringBuilder s0 = new SpannableStringBuilder();
            Summary.append(s0, "● ", mc, true);
            Summary.append(s0, "Tuổi " + Lunar.CHI[ct] + " · ", p.fg, true);
            Summary.append(s0, g.diem == 3 ? "Bình thường" : "Ngày " + g.muc, mc, true);
            v.setTextViewText(R.id.t_l0, s0);
            SpannableStringBuilder s1 = new SpannableStringBuilder();
            Summary.append(s1, g.hoangDao ? "Hoàng đạo" : "Hắc đạo", g.hoangDao ? p.fg2 : p.red, false);
            Summary.append(s1, " · Trực " + g.truc, g.trucDiem < 0 ? p.red : p.fg2, false);
            v.setTextViewText(R.id.t_l1, s1);
            SpannableStringBuilder s2 = new SpannableStringBuilder();
            Summary.append(s2, "Giờ tốt: ", p.fg2, false);
            Summary.append(s2, Lunar.gioTot(L.jd, ct, 3), p.fg, true);
            v.setTextViewText(R.id.t_l2, s2);
            v.setViewVisibility(R.id.tuoi_box, View.VISIBLE);
        } else v.setViewVisibility(R.id.tuoi_box, View.GONE);

        // ----- Châm ngôn 1 dòng, chạm để đổi -----
        v.setTextViewText(R.id.quote, "“ " + Quotes.today(c));
        v.setTextColor(R.id.quote, p.fg);
        v.setInt(R.id.quote_bg, "setColorFilter", light ? 0xFF2D4BA0 : 0xFFFFFFFF);
        v.setInt(R.id.quote_bg, "setImageAlpha", (!glass && !solid) ? 0 : (light ? 20 : 26));
        Intent nq = new Intent(c, BigCalWidget.class).setAction(BaseWidget.ACTION_NEXT_QUOTE);
        v.setOnClickPendingIntent(R.id.quote_box, PendingIntent.getBroadcast(c, 7000 + id, nq, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        // ----- Thời tiết (chạm để cập nhật) -----
        JSONObject w = Weather.cached(c);
        v.setViewVisibility(R.id.wx_col, f.weather ? View.VISIBLE : View.INVISIBLE);
        for (int t : new int[]{R.id.wx_temp, R.id.wx_desc, R.id.rain, R.id.place}) v.setTextColor(t, p.fg);
        v.setTextColor(R.id.wx_hilo, p.fg2);
        if (w != null) {
            try {
                JSONObject cur = w.getJSONObject("current"), dl = w.getJSONObject("daily");
                int code = cur.optInt("weather_code", 3);
                v.setImageViewResource(R.id.wx_icon, Weather.iconVivid(code, cur.optInt("is_day", 1) == 1));
                v.setTextViewText(R.id.wx_temp, Math.round(cur.optDouble("temperature_2m", 0)) + "°");
                v.setTextViewText(R.id.wx_desc, Weather.desc(code));
                v.setTextViewText(R.id.wx_hilo, Math.round(dl.getJSONArray("temperature_2m_max").optDouble(0, 0)) + "°/"
                        + Math.round(dl.getJSONArray("temperature_2m_min").optDouble(0, 0)) + "° · ẩm " + cur.optInt("relative_humidity_2m", 0) + "%");
                String rh = Weather.rainHintShort(w);
                v.setTextViewText(R.id.rain, rh.isEmpty() ? "" : "☂ " + rh);
            } catch (Exception ignored) {}
        } else {
            v.setTextViewText(R.id.wx_temp, "--°");
            v.setTextViewText(R.id.wx_desc, "Chưa có dữ liệu");
            v.setTextViewText(R.id.wx_hilo, "Mở app để lấy vị trí");
            v.setTextViewText(R.id.rain, "");
        }
        if (WidgetRenderer.refreshing) v.setTextViewText(R.id.rain, "Đang cập nhật…");
        v.setTextViewText(R.id.place, f.place ? WidgetRenderer.placeLabel(Weather.place(c), false, p.fg) : "");
        Intent r = new Intent(c, BigCalWidget.class).setAction(BaseWidget.ACTION_REFRESH);
        v.setOnClickPendingIntent(R.id.wx_col, PendingIntent.getBroadcast(c, 8000 + id, r, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id, v);
    }
}
