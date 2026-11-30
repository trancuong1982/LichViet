package vn.cuong.lichviet;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.Shader;
import android.os.Build;
import android.text.SpannableStringBuilder;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.util.Calendar;
import java.util.List;

/** Widget 5×3 "Nghệ thuật": icon thời tiết như thật, số ngày 3D cao, châm ngôn, lịch sắp tới, đồng hồ kim lồng số. */
public final class ArtW {
    private ArtW() {}

    static int iconReal(int code, boolean day) {
        if (code == 0) return day ? R.drawable.wxr_sun : R.drawable.wxr_moon;
        if (code == 1 || code == 2) return day ? R.drawable.wxr_partly : R.drawable.wxr_partly_night;
        if (code >= 95) return R.drawable.wxr_thunder;
        if (code >= 51) return R.drawable.wxr_rain;
        return R.drawable.wxr_cloud;
    }

    /** Số ngày 3D cao, chữ hẹp (2 chữ số). kind: 0 thường, 1 đỏ, 2 vàng. */
    static Bitmap tall3D(String num, int kind, Summary.P p, float dens, int wDp, int hDp) {
        int W = Math.round(wDp * dens), H = Math.round(hDp * dens);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
        pt.setTypeface(Summary.heavy());
        pt.setTextScaleX(0.62f);
        float pad = 6 * dens, exX = 3.6f * dens, exY = 5.4f * dens;
        pt.setTextSize(100 * dens);
        Rect bd = new Rect();
        pt.getTextBounds(num, 0, num.length(), bd);
        float sc = Math.min((H - exY - 2 * pad) / bd.height(), (W - exX - 2 * pad) / pt.measureText(num));
        pt.setTextSize(100 * dens * sc);
        pt.getTextBounds(num, 0, num.length(), bd);
        float tw = pt.measureText(num);
        float x = W - pad - exX - tw, yb = pad - bd.top;           // canh phải, sát trên
        boolean red = kind == 1, gold = kind == 2;
        int ex, fTop, fBot;
        if (red) { ex = p.exRed; fTop = p.faceRedTop; fBot = p.faceRedBot; }
        else if (gold) { ex = p.exGold; fTop = p.faceGoldTop; fBot = p.faceGoldBot; }
        else if (p.darkText) { ex = 0xFF8C97B8; fTop = 0xFF3A4566; fBot = 0xFF0E1426; }
        else { ex = 0xFF3F6BE8; fTop = 0xFFFFFFFF; fBot = 0xFFE4ECFF; }
        // bóng mềm (nằm gọn trong lề, không tạo khung)
        pt.setColor(ex);
        pt.setShadowLayer(3.5f * dens, 1.5f * dens, 2.5f * dens, 0x59000000);
        cv.drawText(num, x + exX, yb + exY, pt);
        pt.clearShadowLayer();
        // khối nổi xiên
        int steps = 6;
        for (int i = steps; i >= 1; i--) cv.drawText(num, x + exX * i / steps, yb + exY * i / steps, pt);
        float top = yb + bd.top, bot = yb + bd.bottom;
        pt.setShader(new LinearGradient(0, top, 0, bot, fTop, fBot, Shader.TileMode.CLAMP));
        cv.drawText(num, x, yb, pt);
        pt.setShader(new LinearGradient(0, top, 0, top + (bot - top) * 0.32f, 0x8CFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        cv.drawText(num, x, yb, pt);
        return b;
    }


    /* ---------------- Vòng trăng âm lịch ---------------- */
    static String phaseName(int ld) {
        if (ld == 1) return "Trăng non";
        if (ld <= 7) return "Lưỡi liềm đầu";
        if (ld == 8) return "Thượng huyền";
        if (ld <= 14) return "Trăng khuyết";
        if (ld == 15) return "Trăng rằm";
        if (ld <= 21) return "Trăng khuyết";
        if (ld <= 23) return "Hạ huyền";
        return "Lưỡi liềm cuối";
    }

    /** Vẽ pha trăng thật theo ngày âm (1..30). */
    static void drawPhase(Canvas cv, float cx, float cy, float r, int ld, int lit, int dark) {
        Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
        pt.setColor(dark);
        cv.drawCircle(cx, cy, r, pt);
        double f = (ld - 1) / 29.53;
        if (ld == 1) return;
        boolean waxing = f < 0.5;
        float k = (float) Math.abs(r * Math.cos(f * 2 * Math.PI));
        boolean crescent = f < 0.25 || f > 0.75;
        RectF circ = new RectF(cx - r, cy - r, cx + r, cy + r), ell = new RectF(cx - k, cy - r, cx + k, cy + r);
        Path path = new Path();
        path.moveTo(cx, cy - r);
        if (waxing) {
            path.arcTo(circ, -90, 180);
            path.arcTo(ell, 90, crescent ? -180 : 180);
        } else {
            path.arcTo(circ, -90, -180);
            path.arcTo(ell, 90, crescent ? 180 : -180);
        }
        path.close();
        pt.setColor(lit);
        cv.drawPath(path, pt);
    }

    /** Vòng cung 30 chấm = 30 ngày tháng âm; chấm vàng = mùng 1 & rằm; trăng hôm nay đúng pha; đếm ngược. */
    static Bitmap moonRing(int d, int mo, int y, Lunar.Date L, Summary.P p, float dens) {
        // độ dài tháng âm & số ngày tới mùng 1 / rằm kế tiếp
        Calendar k = Calendar.getInstance(); k.clear(); k.set(y, mo - 1, d);
        int toNew = 0, monthLen = 30;
        for (int i = 1; i <= 31; i++) {
            k.add(Calendar.DAY_OF_MONTH, 1);
            Lunar.Date n = Lunar.fromSolar(k.get(Calendar.DAY_OF_MONTH), k.get(Calendar.MONTH) + 1, k.get(Calendar.YEAR));
            if (n.day == 1) { toNew = i; monthLen = L.day + i - 1; break; }
        }
        String big, small;
        if (L.day == 1) { big = "Hôm nay"; small = "Mùng 1"; }
        else if (L.day == 15) { big = "Hôm nay"; small = "Rằm"; }
        else if (L.day < 15) { big = "còn " + (15 - L.day) + " ngày"; small = "tới Rằm"; }
        else { big = "còn " + toNew + " ngày"; small = "tới Mùng 1"; }

        int W = Math.round(88 * dens), H = Math.round(80 * dens);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        float cx = W / 2f, cy = 46 * dens, R = 36 * dens;
        int fg = p.fg, gold = p.darkText ? p.gold : 0xFFFFD27A;
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        double a0 = Math.toRadians(200), span = Math.toRadians(140);
        float tx = 0, ty = 0;
        for (int i = 1; i <= monthLen; i++) {
            double a = a0 + span * (i - 1) / (monthLen - 1);
            float x = cx + (float) (R * Math.cos(a)), yy = cy + (float) (R * Math.sin(a));
            if (i == L.day) { tx = x; ty = yy; continue; }
            boolean key = i == 1 || i == 15;
            int col = key ? gold : fg;
            int alpha = key ? 240 : (i < L.day ? 180 : 75);
            dot.setColor((col & 0x00FFFFFF) | (alpha << 24));
            cv.drawCircle(x, yy, (key ? 1.9f : 1.3f) * dens, dot);
        }
        // trăng hôm nay + quầng sáng
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setShader(new RadialGradient(tx, ty, 9 * dens, new int[]{0x66FFD27A, 0x00FFD27A}, null, Shader.TileMode.CLAMP));
        cv.drawCircle(tx, ty, 9 * dens, glow);
        drawPhase(cv, tx, ty, 5 * dens, L.day, 0xFFFFF3CF, p.darkText ? 0x332D4BA0 : 0x40FFFFFF);
        // chữ
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setTextAlign(Paint.Align.CENTER);
        if (!p.darkText) t.setShadowLayer(2 * dens, 0, dens, 0x55000000);
        t.setTextSize(8 * dens);
        t.setColor(p.fg2);
        cv.drawText(phaseName(L.day), cx, cy - 2 * dens, t);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextSize(10 * dens);
        t.setColor(gold);
        cv.drawText(big, cx, cy + 10 * dens, t);
        t.setTypeface(Typeface.DEFAULT);
        t.setTextSize(8 * dens);
        t.setColor(p.fg2);
        cv.drawText(small, cx, cy + 21 * dens, t);
        return b;
    }


    /* ---------------- Bầu trời: chòm sao (đêm) / đàn chim (ngày) ---------------- */
    static Bitmap sky(boolean night, Summary.P p, float dens) {
        int W = Math.round(78 * dens), H = Math.round(38 * dens);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        float s = W / 92f;                       // hệ toạ độ thiết kế 92×44
        Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
        int gold = p.darkText ? p.gold : 0xFFFFD27A;
        if (night) {
            float[][] dust = {{14, 6, .5f}, {30, 36, .4f}, {46, 40, .35f}, {60, 30, .5f}, {74, 36, .3f}, {88, 24, .45f}, {4, 14, .3f}};
            int star = p.darkText ? 0xFF2D4BA0 : 0xFFFFF6DA;
            for (float[] d : dust) { pt.setColor((star & 0x00FFFFFF) | ((int) (d[2] * 255) << 24)); cv.drawCircle(d[0] * s, d[1] * s, .6f * s, pt); }
            float[][] st = {{8, 30}, {22, 18}, {38, 24}, {52, 10}, {66, 16}, {80, 6}};
            Paint ln = new Paint(Paint.ANTI_ALIAS_FLAG);
            ln.setStyle(Paint.Style.STROKE); ln.setStrokeWidth(.8f * s);
            ln.setColor((p.fg & 0x00FFFFFF) | 0x48000000);
            for (int i = 0; i + 1 < st.length; i++) cv.drawLine(st[i][0] * s, st[i][1] * s, st[i + 1][0] * s, st[i + 1][1] * s, ln);
            for (int i = 0; i < st.length; i++) {
                float r = (i == 3 || i == 5 ? 1.9f : 1.3f) * s;
                pt.setColor((gold & 0x00FFFFFF) | 0x1F000000); cv.drawCircle(st[i][0] * s, st[i][1] * s, r * 2.6f, pt);
                pt.setColor(star); cv.drawCircle(st[i][0] * s, st[i][1] * s, r, pt);
            }
            for (float[] sp : new float[][]{{52, 10, 4.5f}, {80, 6, 3.5f}}) {      // sao lấp lánh 4 cánh
                float x = sp[0] * s, y = sp[1] * s, z = sp[2] * s, q = z * .25f;
                Path pa = new Path();
                pa.moveTo(x, y - z); pa.lineTo(x + q, y - q); pa.lineTo(x + z, y); pa.lineTo(x + q, y + q);
                pa.lineTo(x, y + z); pa.lineTo(x - q, y + q); pa.lineTo(x - z, y); pa.lineTo(x - q, y - q); pa.close();
                pt.setColor((star & 0x00FFFFFF) | 0xD9000000); cv.drawPath(pa, pt);
            }
        } else {
            Paint tr = new Paint(Paint.ANTI_ALIAS_FLAG);
            tr.setStyle(Paint.Style.STROKE); tr.setStrokeWidth(.9f * s);
            tr.setColor((gold & 0x00FFFFFF) | 0x73000000);
            tr.setPathEffect(new DashPathEffect(new float[]{1.5f * s, 3 * s}, 0));
            Path t = new Path();
            t.moveTo(4 * s, 38 * s); t.quadTo(30 * s, 34 * s, 46 * s, 22 * s); t.quadTo(62 * s, 10 * s, 88 * s, 8 * s);
            cv.drawPath(t, tr);
            int bc = p.darkText ? 0xFF2A3350 : 0xFFF4F7FF;
            float[][] birds = {{62, 14, 8, .95f}, {46, 24, 6, .8f}, {78, 26, 5, .65f}, {30, 30, 4, .5f}};
            for (float[] bd : birds) {
                float x = bd[0] * s, y = bd[1] * s, z = bd[2] * s;
                Path pa = new Path();
                pa.moveTo(x - z, y - z * .35f);
                pa.quadTo(x - z * .45f, y - z * .75f, x, y);
                pa.quadTo(x + z * .45f, y - z * .75f, x + z, y - z * .35f);
                pa.quadTo(x + z * .45f, y - z * .45f, x, y + z * .15f);
                pa.quadTo(x - z * .45f, y - z * .45f, x - z, y - z * .35f);
                pa.close();
                pt.setColor((bc & 0x00FFFFFF) | ((int) (bd[3] * 255) << 24));
                cv.drawPath(pa, pt);
            }
        }
        return b;
    }

    static void render(Context c, AppWidgetManager m, int id, WidgetRenderer.Cfg f) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_art);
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
        int kc = kind == 1 ? p.red : kind == 2 ? p.gold : p.fg;

        // ----- Châm ngôn (thay lời chào), chạm để đổi -----
        v.setTextViewText(R.id.quote, "“" + Quotes.today(c));
        v.setTextColor(R.id.quote, p.fg2);
        Intent nq = new Intent(c, ArtWidget.class).setAction(BaseWidget.ACTION_NEXT_QUOTE);
        v.setOnClickPendingIntent(R.id.quote_box, PendingIntent.getBroadcast(c, 4000 + id, nq, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        // ----- Số ngày 3D + thứ, tháng, âm lịch -----
        v.setImageViewBitmap(R.id.big3d, tall3D((d < 10 ? "0" : "") + d, kind, p, dens, 150, 92));
        v.setTextViewText(R.id.d_weekday, WidgetRenderer.THU[wd]);
        v.setTextColor(R.id.d_weekday, kc);
        v.setTextViewText(R.id.d_month, "Tháng " + mo + " · " + y);
        v.setTextColor(R.id.d_month, p.fg);
        v.setInt(R.id.d_rule, "setColorFilter", p.darkText ? p.gold : 0xFFFFD27A);
        v.setTextViewText(R.id.d_lunar, "ÂL " + WidgetRenderer.lunarDM(L) + " · " + Lunar.canChiYear(L.year));
        v.setTextColor(R.id.d_lunar, p.fg2);

        // ----- Vòng trăng âm lịch -----
        v.setImageViewBitmap(R.id.moonring, moonRing(d, mo, y, L, p, dens));

        // ----- Tuổi tốt / xấu -----
        int ct = f.tuoi ? WidgetRenderer.chiTuoi(c) : -1;
        if (ct >= 0) {
            Lunar.DanhGia g = Lunar.danhGia(d, mo, y, ct);
            int mc = g.diem >= 4 ? p.good : (g.diem == 3 ? p.mid : p.red);
            SpannableStringBuilder sb = new SpannableStringBuilder();
            Summary.append(sb, "● ", mc, true);
            Summary.append(sb, "Tuổi " + Lunar.CHI[ct] + " · ", p.fg2, false);
            Summary.append(sb, g.diem == 3 ? "Bình thường" : g.muc, mc, true);
            v.setViewVisibility(R.id.tuoi, View.VISIBLE);
            v.setTextViewText(R.id.tuoi, sb);
        } else v.setViewVisibility(R.id.tuoi, View.GONE);

        // ----- Lịch sắp tới: 3 mục gần nhất -----
        int[] evIds = {R.id.ev0, R.id.ev1, R.id.ev2};
        List<CalendarEvents.Ev> evs = CalendarEvents.upcoming(c, 60);
        int n = 0;
        for (CalendarEvents.Ev e : evs) {
            if (n >= 3) break;
            int col = e.kind == CalendarEvents.PERSONAL ? (light ? p.acc : 0xFF8FC2FF) : e.kind == CalendarEvents.HOLIDAY ? p.red : p.gold;
            boolean today = e.d == d && e.m == mo && e.y == y;
            String date = today ? "Hôm nay" : WidgetRenderer.two(e.d) + "/" + WidgetRenderer.two(e.m);
            String title = e.title;
            if (!e.allDay && e.kind == CalendarEvents.PERSONAL) {
                Calendar t = Calendar.getInstance(); t.setTimeInMillis(e.start);
                title = WidgetRenderer.two(t.get(Calendar.HOUR_OF_DAY)) + ":" + WidgetRenderer.two(t.get(Calendar.MINUTE)) + " " + title;
            }
            SpannableStringBuilder sb = new SpannableStringBuilder();
            Summary.append(sb, "● ", col, true);
            Summary.append(sb, date, p.fg, true);
            Summary.append(sb, "  ·  ", p.fg2, false);
            Summary.append(sb, title, e.kind == CalendarEvents.PERSONAL ? p.fg : col, e.kind != CalendarEvents.PERSONAL);
            v.setViewVisibility(evIds[n], View.VISIBLE);
            v.setTextViewText(evIds[n], sb);
            n++;
        }
        for (; n < 3; n++) v.setViewVisibility(evIds[n], View.GONE);

        // ----- Đồng hồ kim lồng số -----
        String fmt = f.h24 ? "HH:mm" : "h:mm";
        v.setCharSequence(R.id.clock, "setFormat24Hour", fmt);
        v.setCharSequence(R.id.clock, "setFormat12Hour", fmt);
        v.setTextColor(R.id.clock, (p.fg & 0x00FFFFFF) | 0x8C000000);
        v.setViewVisibility(R.id.ampm, f.h24 ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.ampm, hour < 12 ? "AM" : "PM");
        v.setTextColor(R.id.ampm, p.fg2);
        if (Build.VERSION.SDK_INT >= 31)
            v.setColorStateList(R.id.aclock, "setMinuteHandTintList", ColorStateList.valueOf(light ? 0xFF16203A : 0xFFFFFFFF));

        // ----- Thời tiết -----
        JSONObject w = Weather.cached(c);
        v.setViewVisibility(R.id.wx_col, f.weather ? View.VISIBLE : View.INVISIBLE);
        v.setViewVisibility(R.id.wx_icon, f.weather ? View.VISIBLE : View.INVISIBLE);
        v.setTextColor(R.id.wx_temp, p.fg);
        v.setTextColor(R.id.wx_desc, p.fg);
        v.setTextColor(R.id.wx_hilo, p.fg2);
        if (w != null) {
            try {
                JSONObject cur = w.getJSONObject("current"), dl = w.getJSONObject("daily");
                int code = cur.optInt("weather_code", 3);
                v.setImageViewResource(R.id.wx_icon, iconReal(code, cur.optInt("is_day", 1) == 1));
                v.setTextViewText(R.id.wx_temp, Math.round(cur.optDouble("temperature_2m", 0)) + "°");
                v.setTextViewText(R.id.wx_desc, Weather.desc(code));
                v.setTextViewText(R.id.wx_hilo, Math.round(dl.getJSONArray("temperature_2m_max").optDouble(0, 0)) + "°/"
                        + Math.round(dl.getJSONArray("temperature_2m_min").optDouble(0, 0)) + "° · ẩm " + cur.optInt("relative_humidity_2m", 0) + "%");
            } catch (Exception ignored) {}
        } else {
            v.setTextViewText(R.id.wx_temp, "--°");
            v.setTextViewText(R.id.wx_desc, "Chưa có dữ liệu");
            v.setTextViewText(R.id.wx_hilo, "Mở app để lấy vị trí");
        }
        if (WidgetRenderer.refreshing) v.setTextViewText(R.id.wx_hilo, "Đang cập nhật…");
        Intent r = new Intent(c, ArtWidget.class).setAction(BaseWidget.ACTION_REFRESH);
        v.setOnClickPendingIntent(R.id.wx_col, PendingIntent.getBroadcast(c, 5000 + id, r, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        v.setOnClickPendingIntent(R.id.wx_icon, PendingIntent.getBroadcast(c, 6000 + id, r, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        // ----- Bầu trời: đêm = chòm sao, ngày = đàn chim -----
        boolean night = hour < 6 || hour >= 18;
        if (w != null) { JSONObject cu = w.optJSONObject("current"); if (cu != null && cu.has("is_day")) night = cu.optInt("is_day", 1) == 0; }
        v.setImageViewBitmap(R.id.sky, sky(night, p, dens));

        String place = Weather.place(c);
        String s = WidgetRenderer.shortPlace(place), pv = WidgetRenderer.province(place);
        SpannableStringBuilder ps = new SpannableStringBuilder();
        if (f.place && !s.isEmpty()) {
            Summary.append(ps, "● ", 0xFFFF8A00, true);
            Summary.append(ps, s, p.fg, true);
            if (!pv.isEmpty() && !pv.equals(s)) Summary.append(ps, " · " + pv, p.fg2, false);
        }
        v.setTextViewText(R.id.place, ps);
        m.updateAppWidget(id, v);
    }
}
