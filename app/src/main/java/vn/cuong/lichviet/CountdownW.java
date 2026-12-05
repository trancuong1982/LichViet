package vn.cuong.lichviet;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.TextPaint;
import android.view.View;
import android.widget.RemoteViews;

import java.util.Calendar;
import java.util.List;

/** 3 widget Đếm ngược: A 4×2, B 2×2 (1 sự kiện), C 5×3 (thanh các điểm sự kiện). Vẽ toàn bộ nội dung thành 1 ảnh. */
public final class CountdownW {
    private CountdownW() {}

    static int color(String t) {
        switch (t) { case "bd": return 0xFFFF7AA2; case "gio": return 0xFFB39DDB; case "love": return 0xFFFF5C6C; default: return 0xFFFFC107; }
    }
    static int iconRes(String t) {
        switch (t) { case "bd": return R.drawable.cd_bd; case "gio": return R.drawable.cd_gio; case "love": return R.drawable.cd_love; default: return R.drawable.cd_other; }
    }

    /** Vẽ nội dung; u = số px cho 1dp. */
    static final class G {
        final Context c; final Canvas cv; final float u; final Summary.P p; final boolean light;
        final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        final Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        G(Context c, Canvas cv, float u, Summary.P p, boolean light) { this.c = c; this.cv = cv; this.u = u; this.p = p; this.light = light;
            if (!light) tp.setShadowLayer(1.5f * u, 0, 0.6f * u, 0x40000000); }
        int sub() { return light ? 0xFF5B6478 : 0xFFC9D2EA; }
        /** Vẽ chữ, cắt "…" nếu quá rộng; trả về bề rộng đã vẽ. */
        float text(String s, float x, float y, float size, int col, boolean bold, float maxW, Paint.Align al) {
            tp.setTextSize(size * u); tp.setColor(col); tp.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT); tp.setTextAlign(al);
            String t = maxW > 0 ? TextUtils.ellipsize(s, tp, maxW, TextUtils.TruncateAt.END).toString() : s;
            cv.drawText(t, x, y, tp);
            return tp.measureText(t);
        }
        void icon(String type, float x, float y, float s) {
            int col = color(type);
            fp.setStyle(Paint.Style.FILL); fp.setColor((col & 0x00FFFFFF) | 0x33000000);
            cv.drawRoundRect(new RectF(x, y, x + s, y + s), s * .32f, s * .32f, fp);
            Drawable d = c.getDrawable(iconRes(type));
            if (d != null) { int pad = Math.round(s * .12f); d.setBounds(Math.round(x) + pad, Math.round(y) + pad, Math.round(x + s) - pad, Math.round(y + s) - pad); d.draw(cv); }
        }
        /** Nhãn ÂL / DL viền; trả về bề rộng. */
        float chip(String s, float x, float yBase, float size) {
            int col = "ÂL".equals(s) ? (light ? 0xFFB36B00 : 0xFFFFD27A) : (light ? 0xFF2F55D4 : 0xFF9CC2FF);
            tp.setTextSize(size * u); tp.setTypeface(Typeface.DEFAULT_BOLD); tp.setTextAlign(Paint.Align.LEFT);
            float w = tp.measureText(s) + 6 * u, h = size * u + 3 * u;
            fp.setStyle(Paint.Style.STROKE); fp.setStrokeWidth(u); fp.setColor(col);
            cv.drawRoundRect(new RectF(x, yBase - h + 2.2f * u, x + w, yBase + 2.2f * u), 4 * u, 4 * u, fp);
            fp.setStyle(Paint.Style.FILL);
            tp.setColor(col); cv.drawText(s, x + 3 * u, yBase, tp);
            return w;
        }
        /** Nhãn số ngày còn (≤7 ngày: cam đỏ). x là mép phải. */
        void pill(Countdown.Next n, float right, float cy, float size) {
            String num = n.days == 0 ? "Hôm nay" : n.days == 1 ? "Ngày mai" : String.valueOf(n.days);
            String unit = n.days <= 1 ? "" : " ngày";
            tp.setTypeface(Typeface.DEFAULT_BOLD); tp.setTextSize(size * u); float w1 = tp.measureText(num);
            tp.setTypeface(Typeface.DEFAULT); tp.setTextSize(size * .72f * u); float w2 = tp.measureText(unit);
            float w = Math.max(w1 + w2 + 12 * u, 40 * u), h = size * u + 7 * u;
            RectF r = new RectF(right - w, cy - h / 2, right, cy + h / 2);
            if (n.days <= 7) fp.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, 0xFFFF8A3D, 0xFFFF4D3D, Shader.TileMode.CLAMP));
            else { fp.setShader(null); fp.setColor(light ? 0x1F2D4BA0 : 0x26FFFFFF); }
            cv.drawRoundRect(r, h / 2, h / 2, fp); fp.setShader(null);
            int fg = n.days <= 7 || !light ? 0xFFFFFFFF : p.fg;
            float x = r.centerX() - (w1 + w2) / 2;
            text(num, x, cy + size * .36f * u, size, fg, true, 0, Paint.Align.LEFT);
            if (!unit.isEmpty()) text(unit, x + w1, cy + size * .36f * u, size * .72f, (fg & 0x00FFFFFF) | 0xD9000000, false, 0, Paint.Align.LEFT);
        }
        /** 1 dòng sự kiện: icon · tên · ÂL/DL gốc → ngày dương · nhãn số ngày. */
        void row(Countdown.Next n, float x, float y, float w, float fs) {
            float is = fs * 2.1f * u;
            icon(n.e.type, x, y, is);
            float tx = x + is + 7 * u, pillW = 50 * u;
            text(n.e.name, tx, y + fs * 1.0f * u, fs, p.fg, true, w - (tx - x) - pillW - 4 * u, Paint.Align.LEFT);
            float cw = chip(n.cal(), tx, y + fs * 2.05f * u, fs * .78f);
            text(n.e.d + "/" + n.e.m + "  →  " + pad2(n.sd) + "/" + pad2(n.sm), tx + cw + 4 * u, y + fs * 2.05f * u, fs * .86f, sub(), false, w - (tx - x) - pillW - cw, Paint.Align.LEFT);
            pill(n, x + w, y + is / 2, fs * 1.05f);
        }
        /** Số ngày lớn kiểu 3D (Hôm nay / Ngày mai: chữ vàng). Trả về đáy. */
        float hero(Countdown.Next n, float cx, float top, float wDp, float hDp) {
            if (n.days <= 1) {
                String s = n.days == 0 ? "Hôm nay" : "Ngày mai";
                tp.setTypeface(Typeface.DEFAULT_BOLD); tp.setTextAlign(Paint.Align.CENTER);
                float size = hDp * .42f * u; tp.setTextSize(size);
                while (tp.measureText(s) > wDp * u * 1.15f && size > 10) { size -= u; tp.setTextSize(size); }
                tp.setShader(new LinearGradient(0, top + hDp * u * .3f, 0, top + hDp * u * .75f, 0xFFFFF6D6, 0xFFFFB020, Shader.TileMode.CLAMP));
                cv.drawText(s, cx, top + hDp * u * .68f, tp); tp.setShader(null);
            } else {
                Bitmap b = Summary.draw3DA(String.valueOf(n.days), 1, p, u, Math.round(wDp), Math.round(hDp), 1f, false);
                cv.drawBitmap(b, cx - b.getWidth() / 2f, top, null);
            }
            if (n.days > 1) text("ngày nữa", cx, top + hDp * u + 11 * u, 11, light ? 0xFFB36B00 : 0xFFFFD27A, true, 0, Paint.Align.CENTER);
            return top + hDp * u + 14 * u;
        }
        void empty(float W, float H) {
            text("Chưa có sự kiện", W / 2, H / 2 - 2 * u, 14, p.fg, true, 0, Paint.Align.CENTER);
            text("Chạm để thêm · mở app › Đếm ngược", W / 2, H / 2 + 16 * u, 10.5f, sub(), false, W - 16 * u, Paint.Align.CENTER);
        }
    }
    static String pad2(int n) { return (n < 10 ? "0" : "") + n; }
    static String dateLine(Countdown.Next n) { return WidgetRenderer.THU[n.wd] + " " + pad2(n.sd) + "/" + pad2(n.sm); }

    static void render(Context c, AppWidgetManager m, int id, WidgetRenderer.Cfg f, String type) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_cd);
        boolean glass = "glass".equals(f.style), solid = "solid".equals(f.style);
        boolean light = "light".equals(f.tone) || ("auto".equals(f.tone) && Summary.wallpaperLight(c));
        Summary.P p = Summary.palette(light);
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
        Intent open = new Intent(c, MainActivity.class).putExtra("open", "cd").setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 9300 + id, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        // Kích thước widget (dp) – dọc: rộng nhỏ nhất × cao lớn nhất
        Bundle o = m.getAppWidgetOptions(id);
        int wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        int[] def = "cda".equals(type) ? new int[]{330, 150} : "cdb".equals(type) ? new int[]{160, 165} : new int[]{340, 250};
        if (wDp < 60 || hDp < 60) { wDp = def[0]; hDp = def[1]; }
        float dens = c.getResources().getDisplayMetrics().density;
        float u = (float) Math.min(dens, Math.sqrt(900_000.0 / (wDp * hDp)));
        int W = Math.round(wDp * u), H = Math.round(hDp * u);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        G g = new G(c, new Canvas(bmp), u, p, light);
        List<Countdown.Next> list = Countdown.upcoming(c);
        float pad = 14 * u;
        if ("cdb".equals(type)) {
            String pick = WidgetRenderer.cfgRaw(c, id).optString("cdId", "auto");
            Countdown.Next n = null;
            for (Countdown.Next x : list) if (x.e.id.equals(pick)) n = x;
            if (n == null && !list.isEmpty()) n = list.get(0);
            if (n == null) g.empty(W, H); else drawB(g, n, W, H);
        } else if (list.isEmpty()) g.empty(W, H);
        else if ("cda".equals(type)) drawA(g, list, W, H, pad);
        else drawC(g, list, W, H, pad);
        v.setImageViewBitmap(R.id.cd_img, bmp);
        m.updateAppWidget(id, v);
    }

    /* ---------- A · 4×2 ---------- */
    static void drawA(G g, List<Countdown.Next> list, int W, int H, float pad) {
        float u = g.u, leftW = Math.min(W * .34f, 140 * u);
        Countdown.Next n0 = list.get(0);
        float heroH = Math.min(H / u * .46f, 72);
        float bottom = g.hero(n0, pad + leftW / 2 - 4 * u, H / 2f - (heroH * u + 44 * u) / 2, heroH * 1.3f, heroH);
        float nameY = bottom + 14 * u;
        g.icon(n0.e.type, pad, nameY - 13 * u, 17 * u);
        g.text(n0.e.name, pad + 21 * u, nameY, 12, g.p.fg, true, leftW - 24 * u, Paint.Align.LEFT);
        String sub = dateLine(n0) + (n0.note.isEmpty() ? "" : " · " + n0.note);
        g.text(sub, pad + leftW / 2 - 4 * u, nameY + 15 * u, 9.5f, g.sub(), false, leftW - 2 * u, Paint.Align.CENTER);
        // vạch chia
        g.fp.setColor(g.light ? 0x22000000 : 0x26FFFFFF); g.cv.drawRect(pad + leftW + 4 * u, pad, pad + leftW + 5 * u, H - pad, g.fp);
        float x = pad + leftW + 14 * u, w = W - x - pad + 2 * u;
        int rows = Math.min(3, list.size() - 1);
        g.text(rows > 0 ? "Sắp tới" : "Không còn sự kiện khác", x, pad + 10 * u, 10, g.sub(), true, 0, Paint.Align.LEFT);
        float rh = (H - pad * 2 - 16 * u) / 3f;
        for (int i = 0; i < rows; i++) g.row(list.get(i + 1), x, pad + 18 * u + i * rh + (rh - 24 * u) / 2, w, 11.5f);
    }

    /* ---------- B · 2×2 ---------- */
    static void drawB(G g, Countdown.Next n, int W, int H) {
        float u = g.u, cx = W / 2f;
        float ring = Math.min(W, H - 40 * u) * .86f, r = ring / 2, cy = 8 * u + r + 2 * u;
        Paint pr = new Paint(Paint.ANTI_ALIAS_FLAG); pr.setStyle(Paint.Style.STROKE); pr.setStrokeWidth(6 * u); pr.setStrokeCap(Paint.Cap.ROUND);
        pr.setColor(g.light ? 0x1F2D4BA0 : 0x1FFFFFFF);
        RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);
        g.cv.drawArc(oval, 0, 360, false, pr);
        float frac = n.e.yearly ? Math.max(0.03f, 1f - n.days / 365f) : Math.max(0.03f, 1f - Math.min(n.days, 365) / 365f);
        pr.setColor(color(n.e.type));
        g.cv.drawArc(oval, -90, 360 * frac, false, pr);
        float is = 18 * u;
        g.icon(n.e.type, cx - is / 2, cy - r * .62f - is / 2, is);
        float hh = r * .62f / u;
        g.hero(n, cx, cy - hh * u * .45f, hh * 1.4f, hh);
        g.text(n.e.name, cx, cy + r + 18 * u, 12.5f, g.p.fg, true, W - 12 * u, Paint.Align.CENTER);
        String sub = n.cal() + " " + n.e.d + "/" + n.e.m + " → " + dateLine(n);
        g.text(sub, cx, cy + r + 32 * u, 9.5f, g.sub(), false, W - 10 * u, Paint.Align.CENTER);
    }

    /* ---------- C · 5×3 ---------- */
    static void drawC(G g, List<Countdown.Next> list, int W, int H, float pad) {
        float u = g.u;
        Countdown.Next n0 = list.get(0);
        float heroH = Math.min(H / u * .3f, 78);
        float heroW = heroH * 1.35f;
        g.hero(n0, pad + heroW * u / 2, pad - 2 * u, heroW, heroH);
        float x = pad + heroW * u + 10 * u;
        g.icon(n0.e.type, x, pad + 8 * u, 22 * u);
        boolean wide = W / u >= 380;                       // đủ rộng mới hiện khối "Hôm nay" góc phải
        g.text(n0.e.name, x + 28 * u, pad + 25 * u, 15, g.p.fg, true, W - x - 28 * u - pad - (wide ? 72 * u : 0), Paint.Align.LEFT);
        float cw = g.chip(n0.cal(), x, pad + 45 * u, 9.5f);
        g.text(n0.e.d + "/" + n0.e.m + "  →  " + dateLine(n0) + "/" + n0.sy, x + cw + 5 * u, pad + 45 * u, 11, g.sub(), false, W - x - cw - pad, Paint.Align.LEFT);
        if (!n0.note.isEmpty()) g.text(n0.note.substring(0, 1).toUpperCase() + n0.note.substring(1), x, pad + 62 * u, 11.5f, g.light ? 0xFFB36B00 : 0xFFFFD27A, true, 0, Paint.Align.LEFT);
        // Hôm nay (góc phải trên)
        Calendar now = Calendar.getInstance();
        int d = now.get(Calendar.DAY_OF_MONTH), mo = now.get(Calendar.MONTH) + 1;
        Lunar.Date L = Lunar.fromSolar(d, mo, now.get(Calendar.YEAR));
        if (wide) {
            g.text("Hôm nay", W - pad, pad + 8 * u, 9.5f, g.sub(), false, 0, Paint.Align.RIGHT);
            g.text(WidgetRenderer.THU[now.get(Calendar.DAY_OF_WEEK) - 1] + " " + d + "/" + mo, W - pad, pad + 21 * u, 10.5f, g.p.fg, true, 0, Paint.Align.RIGHT);
            g.text("ÂL " + L.day + "/" + L.month, W - pad, pad + 33 * u, 9.5f, g.sub(), false, 0, Paint.Align.RIGHT);
        }
        // Thanh các điểm sự kiện sắp tới
        int k = Math.min(5, list.size());
        float ty = pad + heroH * u + 26 * u, x0 = pad + 14 * u, x1 = W - pad - 14 * u;
        g.fp.setShader(new LinearGradient(x0, 0, x1, 0, 0xFFFF8A3D, g.light ? 0x332D4BA0 : 0x2EFFFFFF, Shader.TileMode.CLAMP));
        if (k > 1) g.cv.drawRoundRect(new RectF(x0, ty - 1.5f * u, x1, ty + 1.5f * u), 2 * u, 2 * u, g.fp);
        g.fp.setShader(null);
        for (int i = 0; i < k; i++) {
            Countdown.Next n = list.get(i);
            float px = k == 1 ? x0 : x0 + (x1 - x0) * i / (k - 1), rr = (i == 0 ? 8 : 5.5f) * u;
            if (i == 0) { g.fp.setColor((color(n.e.type) & 0x00FFFFFF) | 0x55000000); g.cv.drawCircle(px, ty, rr + 3.5f * u, g.fp); }
            g.fp.setColor(g.light ? 0xFFFFFFFF : 0xFF1B2240); g.cv.drawCircle(px, ty, rr + 1.6f * u, g.fp);
            g.fp.setColor(color(n.e.type)); g.cv.drawCircle(px, ty, rr, g.fp);
            g.text(pad2(n.sd) + "/" + pad2(n.sm), px, ty + 20 * u, 9.5f, i == 0 ? (g.light ? 0xFFB36B00 : 0xFFFFD27A) : g.p.fg, true, 0, Paint.Align.CENTER);
            g.text(n.days == 0 ? "Hôm nay" : n.days == 1 ? "Ngày mai" : n.days + " ngày", px, ty + 31 * u, 8.5f, g.sub(), false, 0, Paint.Align.CENTER);
        }
        // 4 sự kiện kế tiếp (2 cột)
        float gy = ty + 44 * u, colW = (W - pad * 2 - 14 * u) / 2f, rh = Math.min((H - pad - gy) / 2f, 40 * u);
        for (int i = 1; i < Math.min(5, list.size()); i++) {
            int j = i - 1;
            g.row(list.get(i), pad + (j % 2) * (colW + 14 * u), gy + (j / 2) * rh + (rh - 24 * u) / 2, colW, 11);
        }
    }
}
