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
        /** Bề rộng nhãn số ngày. */
        float pillW(Countdown.Next n, float size) {
            String num = n.days == 0 ? "Hôm nay" : n.days == 1 ? "Ngày mai" : String.valueOf(n.days);
            tp.setTypeface(Typeface.DEFAULT_BOLD); tp.setTextSize(size * u); float w1 = tp.measureText(num);
            float w2 = 0;
            if (n.days > 1) { tp.setTypeface(Typeface.DEFAULT); tp.setTextSize(size * .7f * u); w2 = tp.measureText(" ngày"); }
            return w1 + w2 + size * 1.1f * u;
        }
        /** Nhãn số ngày còn (≤7 ngày: cam đỏ), canh phải tại right, tâm dọc cy. */
        float pill(Countdown.Next n, float right, float cy, float size) {
            String num = n.days == 0 ? "Hôm nay" : n.days == 1 ? "Ngày mai" : String.valueOf(n.days);
            float w = pillW(n, size), h = size * 1.75f * u;
            tp.setTypeface(Typeface.DEFAULT_BOLD); tp.setTextSize(size * u); float w1 = tp.measureText(num);
            RectF r = new RectF(right - w, cy - h / 2, right, cy + h / 2);
            if (n.days <= 7) fp.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, 0xFFFF8A3D, 0xFFFF4D3D, Shader.TileMode.CLAMP));
            else { fp.setShader(null); fp.setColor(light ? 0x1F2D4BA0 : 0x24FFFFFF); }
            cv.drawRoundRect(r, h / 2, h / 2, fp); fp.setShader(null);
            int fg = n.days <= 7 || !light ? 0xFFFFFFFF : p.fg;
            float x = r.left + size * .55f * u, base = cy + size * .36f * u;
            text(num, x, base, size, fg, true, 0, Paint.Align.LEFT);
            if (n.days > 1) text(" ngày", x + w1, base, size * .7f, (fg & 0x00FFFFFF) | 0xD9000000, false, 0, Paint.Align.LEFT);
            return w;
        }
        /** Dòng phụ: [ÂL] 15/11 → 23/12  hoặc  [DL] T2 · 21/12. Canh trái tại x hoặc canh giữa tại cx (center=true). */
        void dateLine(Countdown.Next n, float x, float base, float fs, float maxW, boolean center) {
            String t = n.e.lunar ? n.e.d + "/" + n.e.m + " → " + pad2(n.sd) + "/" + pad2(n.sm)
                                 : WidgetRenderer.THU_NGAN[n.wd] + " · " + pad2(n.sd) + "/" + pad2(n.sm);
            tp.setTextSize(fs * .8f * u); tp.setTypeface(Typeface.DEFAULT_BOLD);
            float cw = tp.measureText(n.cal()) + 6 * u;
            tp.setTextSize(fs * u); tp.setTypeface(Typeface.DEFAULT);
            float tw = Math.min(tp.measureText(t), maxW - cw - 5 * u);
            float x0 = center ? x - (cw + 5 * u + tw) / 2 : x;
            chip(n.cal(), x0, base, fs * .8f);
            text(t, x0 + cw + 5 * u, base, fs, sub(), false, maxW - cw - 5 * u, Paint.Align.LEFT);
        }
        /** 1 dòng sự kiện trong ô (x, y, w, h): nhãn số ngày nằm ngang dòng tên, dòng ngày dùng hết bề rộng. */
        void row(Countdown.Next n, float x, float y, float w, float h, float fs) {
            float is = Math.min(h * .8f, fs * 2.5f * u), cy = y + h / 2;
            icon(n.e.type, x, cy - is / 2, is);
            float nameBase = cy - fs * .15f * u;
            float pw = pill(n, x + w, nameBase - fs * .36f * u, fs * .85f);
            float tx = x + is + 8 * u;
            text(n.e.name, tx, nameBase, fs, p.fg, true, w - (tx - x) - pw - 6 * u, Paint.Align.LEFT);
            dateLine(n, tx, cy + fs * 1.05f * u, fs * .8f, w - (tx - x), false);
        }
        /** Dòng kiểu P2: icon · tên (đủ dòng) / ngày · cột số ngày bên phải (số to, chữ "ngày" dưới). */
        void row2(Countdown.Next n, float x, float y, float w, float h, float fs) {
            float is = Math.min(h * .78f, fs * 2.3f * u), cy = y + h / 2;
            icon(n.e.type, x, cy - is / 2, is);
            String num = n.days == 0 ? "Hôm nay" : n.days == 1 ? "Ngày mai" : String.valueOf(n.days);
            float nf = n.days <= 1 ? fs * .95f : fs * 1.4f;
            tp.setTypeface(Typeface.DEFAULT_BOLD); tp.setTextSize(nf * u);
            float nw = Math.max(tp.measureText(num), 20 * u);
            int ncol = n.days <= 7 ? 0xFFFF8A5C : p.fg;
            text(num, x + w, cy + (n.days <= 1 ? nf * .35f : nf * .2f) * u, nf, ncol, true, 0, Paint.Align.RIGHT);
            if (n.days > 1) text("ngày", x + w, cy + nf * .2f * u + fs * .95f * u, fs * .72f, sub(), false, 0, Paint.Align.RIGHT);
            float tx = x + is + 7 * u, tw = w - (tx - x) - nw - 5 * u;
            text(n.e.name, tx, cy - fs * .12f * u, fs, p.fg, true, tw, Paint.Align.LEFT);
            dateLine(n, tx, cy + fs * 1.05f * u, fs * .76f, tw, false);
        }
        /** Số ngày lớn kiểu 3D trong khung (cx, top, wDp × hDp) + chữ "ngày nữa". Trả về đáy khối. */
        float hero(Countdown.Next n, float cx, float top, float wDp, float hDp, float labelFs) {
            if (n.days <= 1) {
                String s = n.days == 0 ? "Hôm nay" : "Ngày mai";
                tp.setTypeface(Typeface.DEFAULT_BOLD); tp.setTextAlign(Paint.Align.CENTER);
                float size = hDp * .46f * u; tp.setTextSize(size);
                while (tp.measureText(s) > wDp * u * 1.1f && size > 10) { size -= u; tp.setTextSize(size); }
                tp.setShader(new LinearGradient(0, top + hDp * u * .3f, 0, top + hDp * u * .75f, 0xFFFFF6D6, 0xFFFFB020, Shader.TileMode.CLAMP));
                cv.drawText(s, cx, top + hDp * u * .68f, tp); tp.setShader(null);
                return top + hDp * u;
            }
            Bitmap b = Summary.draw3DA(String.valueOf(n.days), 1, p, u, Math.round(wDp), Math.round(hDp), 1f, false);
            cv.drawBitmap(b, cx - b.getWidth() / 2f, top, null);
            float base = top + hDp * u * .9f + labelFs * 1.05f * u;
            text("ngày nữa", cx, base, labelFs, light ? 0xFFB36B00 : 0xFFFFD27A, true, 0, Paint.Align.CENTER);
            return base + labelFs * .3f * u;
        }
        void empty(float W, float H) {
            text("Chưa có sự kiện", W / 2, H / 2 - 2 * u, 14, p.fg, true, 0, Paint.Align.CENTER);
            text("Chạm để thêm · mở app › Đếm ngược", W / 2, H / 2 + 16 * u, 10.5f, sub(), false, W - 16 * u, Paint.Align.CENTER);
        }
    }
    /** Kích thước widget (dp) – máy dọc: rộng nhỏ nhất × cao lớn nhất; máy ngang (tablet): rộng lớn nhất × cao nhỏ nhất. */
    static int[] wDp0(Context c, AppWidgetManager m, int id, String type) {
        Bundle o = m.getAppWidgetOptions(id);
        boolean land = c.getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int w = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
        int h = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        int[] def = "cda".equals(type) ? new int[]{330, 150} : "cdb".equals(type) ? new int[]{160, 165} : new int[]{340, 250};
        if (w < 60 || h < 60) return def;
        return new int[]{w, h};
    }
    static float clamp(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }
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
            v.setImageViewBitmap(R.id.gloss, Summary.glossFor(c, m, id, type, light));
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

        int[] sz = Scale.size(c, m, id, type);
        int wDp = sz[0], hDp = sz[1];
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

    /* ---------- A · 4×2: trái = sự kiện gần nhất, phải = 3 sự kiện kế tiếp ---------- */
    static void drawA(G g, List<Countdown.Next> list, int W, int H, float pad) {
        float u = g.u, Wd = W / u, Hd = H / u;
        float k = clamp(Math.min(Wd / 330f, Hd / 150f), .9f, Scale.tablet(g.c) ? 1.5f : 1f);
        pad = 14 * u * k;
        float leftW = W * .38f, lcx = pad + (leftW - pad) / 2f;
        Countdown.Next n0 = list.get(0);
        float nameFs = 13 * k, subFs = 10 * k, labFs = 11 * k;
        boolean note = !n0.note.isEmpty();
        float infoH = (nameFs * 1.5f + subFs * 1.45f * (note ? 2 : 1)) * u;
        float heroH = clamp((H - pad * 2 - infoH) / u - labFs * 1.5f, 36, 90);
        float heroW = Math.min(heroH * 1.3f, (leftW - pad) / u);
        float blockH = heroH * u * .9f + labFs * 1.35f * u + infoH;
        float top = (H - blockH) / 2f;
        float y = g.hero(n0, lcx, top, heroW, heroH, labFs) + nameFs * 1.25f * u;
        // icon + tên canh giữa
        g.tp.setTextSize(nameFs * u); g.tp.setTypeface(Typeface.DEFAULT_BOLD);
        float is = nameFs * 1.35f * u, nw = Math.min(g.tp.measureText(n0.e.name), leftW - pad - is - 6 * u);
        float x0 = lcx - (is + 5 * u + nw) / 2;
        g.icon(n0.e.type, x0, y - nameFs * .95f * u, is);
        g.text(n0.e.name, x0 + is + 5 * u, y, nameFs, g.p.fg, true, leftW - pad - is - 6 * u, Paint.Align.LEFT);
        y += subFs * 1.5f * u;
        g.dateLine(n0, lcx, y, subFs, leftW - pad, true);
        if (note) g.text(n0.note.substring(0, 1).toUpperCase() + n0.note.substring(1), lcx, y + subFs * 1.45f * u, subFs, g.light ? 0xFFB36B00 : 0xFFFFD27A, true, leftW - pad, Paint.Align.CENTER);
        // vạch chia
        g.fp.setColor(g.light ? 0x1F000000 : 0x24FFFFFF);
        g.cv.drawRect(leftW + 6 * u, pad + 4 * u, leftW + 7 * u, H - pad - 4 * u, g.fp);
        // danh sách
        float x = leftW + 18 * u, w = W - x - pad + 4 * u;
        int rows = Math.min(3, list.size() - 1);
        float hdr = 11 * k;
        g.text(rows > 0 ? "Sắp tới" : "Không còn sự kiện khác", x, pad + hdr * .9f * u, hdr, g.sub(), true, w, Paint.Align.LEFT);
        float y0 = pad + hdr * 1.6f * u, rh = (H - pad - y0) / 3f;
        for (int i = 0; i < rows; i++) g.row2(list.get(i + 1), x, y0 + i * rh, w, rh, 12.5f * k);
    }

    /* ---------- B · 2×2: 1 sự kiện, vòng tiến độ ---------- */
    static void drawB(G g, Countdown.Next n, int W, int H) {
        float u = g.u, Wd = W / u, Hd = H / u;
        float k = clamp(Math.min(Wd / 160f, Hd / 165f), .9f, Scale.tablet(g.c) ? 1.6f : 1f);
        float nameFs = 13 * k, subFs = 9.5f * k, gap = 6 * u * k;
        float textH = nameFs * 1.4f * u + subFs * 1.5f * u;
        float ring = Math.min(W - 16 * u * k, H - textH - gap - 14 * u * k);
        float r = ring / 2, cx = W / 2f, cy = 8 * u * k + r;
        float sw = Math.max(4 * u, ring * .055f);
        Paint pr = new Paint(Paint.ANTI_ALIAS_FLAG); pr.setStyle(Paint.Style.STROKE); pr.setStrokeWidth(sw); pr.setStrokeCap(Paint.Cap.ROUND);
        RectF oval = new RectF(cx - r + sw / 2, cy - r + sw / 2, cx + r - sw / 2, cy + r - sw / 2);
        pr.setColor(g.light ? 0x1F2D4BA0 : 0x1FFFFFFF); g.cv.drawArc(oval, 0, 360, false, pr);
        float frac = clamp(1f - Math.min(n.days, 365) / 365f, .03f, 1f);
        pr.setColor(color(n.e.type)); g.cv.drawArc(oval, -90, 360 * frac, false, pr);
        float inner = (r - sw) / u;                      // bán kính trong (dp)
        float is = inner * .34f * u;
        g.icon(n.e.type, cx - is / 2, cy - inner * .72f * u, is);
        float heroH = inner * .78f, labFs = clamp(inner * .16f, 8.5f, 14);
        g.hero(n, cx, cy - heroH * u * .42f, heroH * 1.5f, heroH, labFs);
        float y = cy + r + gap + nameFs * .95f * u;
        g.text(n.e.name, cx, y, nameFs, g.p.fg, true, W - 14 * u, Paint.Align.CENTER);
        g.dateLine(n, cx, y + subFs * 1.6f * u, subFs, W - 14 * u, true);
    }

    /* ---------- C · 5×3 (PA2): sự kiện gần nhất + thanh điểm (chỉ ngày) + danh sách 2×2, số ngày cột phải ---------- */
    static void drawC(G g, List<Countdown.Next> list, int W, int H, float pad) {
        float u = g.u, Wd = W / u, Hd = H / u;
        float k = clamp(Math.min(Wd / 350f, Hd / 250f), .9f, Scale.tablet(g.c) ? 1.7f : 1f);
        pad = 16 * u * k;
        float inH = H - pad * 2;
        float topH = inH * .40f, tlH = inH * .19f, listH = inH - topH - tlH;
        Countdown.Next n0 = list.get(0);
        // --- khối trên ---
        float labFs = 11 * k;
        float heroH = clamp(topH / u - labFs * 1.4f, 40, 120), heroW = heroH * 1.3f;
        g.hero(n0, pad + heroW * u / 2, pad, heroW, heroH, labFs);
        float x = pad + heroW * u + 14 * u * k;
        boolean today = Wd >= 320;
        float todayW = today ? 62 * u * k : 0;
        float infoW = W - x - pad - todayW;
        float nameFs = 16.5f * k, subFs = 12 * k;
        boolean note = !n0.note.isEmpty();
        float midY = pad + heroH * u * .45f;
        float y = midY - (note ? subFs * 1.1f : subFs * .4f) * u;
        float is = nameFs * 1.45f * u;
        g.icon(n0.e.type, x, y - nameFs * 1.02f * u, is);
        g.text(n0.e.name, x + is + 7 * u, y, nameFs, g.p.fg, true, infoW - is - 7 * u, Paint.Align.LEFT);
        y += subFs * 1.75f * u;
        float cw = g.chip(n0.cal(), x, y, subFs * .8f);
        String dl = (n0.e.lunar ? n0.e.d + "/" + n0.e.m + " → " : "") + WidgetRenderer.THU[n0.wd] + " " + pad2(n0.sd) + "/" + pad2(n0.sm) + "/" + n0.sy;
        g.text(dl, x + cw + 6 * u, y, subFs, g.sub(), false, infoW - cw - 6 * u, Paint.Align.LEFT);
        if (note) g.text(n0.note.substring(0, 1).toUpperCase() + n0.note.substring(1), x, y + subFs * 1.65f * u, subFs * 1.08f, g.light ? 0xFFB36B00 : 0xFFFFD27A, true, infoW, Paint.Align.LEFT);
        if (today) {
            Calendar now = Calendar.getInstance();
            int d = now.get(Calendar.DAY_OF_MONTH), mo = now.get(Calendar.MONTH) + 1;
            Lunar.Date L = Lunar.fromSolar(d, mo, now.get(Calendar.YEAR));
            float fs = 10 * k;
            g.text("Hôm nay", W - pad, pad + fs * 1.0f * u, fs, g.sub(), false, 0, Paint.Align.RIGHT);
            g.text(WidgetRenderer.THU_NGAN[now.get(Calendar.DAY_OF_WEEK) - 1] + " " + d + "/" + mo, W - pad, pad + fs * 2.45f * u, fs * 1.15f, g.p.fg, true, 0, Paint.Align.RIGHT);
            g.text("ÂL " + L.day + "/" + L.month, W - pad, pad + fs * 3.75f * u, fs, g.sub(), false, 0, Paint.Align.RIGHT);
        }
        // --- thanh điểm: chỉ ghi ngày ---
        int kk = Math.min(5, list.size());
        float dotFs = 10.5f * k;
        float ty = pad + topH + tlH * .3f, x0 = pad + 8 * u * k, x1 = W - pad - 8 * u * k;
        if (kk > 1) {
            g.fp.setShader(new LinearGradient(x0, 0, x1, 0, 0xFFFF8A3D, g.light ? 0x332D4BA0 : 0x33FFFFFF, Shader.TileMode.CLAMP));
            g.cv.drawRoundRect(new RectF(x0, ty - 1.5f * u * k, x1, ty + 1.5f * u * k), 2 * u, 2 * u, g.fp);
            g.fp.setShader(null);
        }
        for (int i = 0; i < kk; i++) {
            Countdown.Next n = list.get(i);
            float px = kk == 1 ? x0 : x0 + (x1 - x0) * i / (kk - 1), rr = (i == 0 ? 7.5f : 5f) * u * k;
            if (i == 0) { g.fp.setColor((color(n.e.type) & 0x00FFFFFF) | 0x55000000); g.cv.drawCircle(px, ty, rr + 4 * u * k, g.fp); }
            g.fp.setColor(g.light ? 0xFFFFFFFF : 0xFF1B2240); g.cv.drawCircle(px, ty, rr + 2 * u * k, g.fp);
            g.fp.setColor(color(n.e.type)); g.cv.drawCircle(px, ty, rr, g.fp);
            Paint.Align al = kk > 1 && i == 0 ? Paint.Align.LEFT : kk > 1 && i == kk - 1 ? Paint.Align.RIGHT : Paint.Align.CENTER;
            float lx = al == Paint.Align.LEFT ? px - rr - 2 * u : al == Paint.Align.RIGHT ? px + rr + 2 * u : px;
            g.text(pad2(n.sd) + "/" + pad2(n.sm), lx, ty + rr + dotFs * 1.45f * u, dotFs, i == 0 ? (g.light ? 0xFFB36B00 : 0xFFFFD27A) : g.p.fg, true, 0, al);
        }
        // --- vạch chia + danh sách 2×2 ---
        float gy = pad + topH + tlH;
        g.fp.setColor(g.light ? 0x1A000000 : 0x1FFFFFFF);
        g.cv.drawRect(pad, gy - 1 * u, W - pad, gy, g.fp);
        float colGap = 18 * u * k, colW = (W - pad * 2 - colGap) / 2f, rh = listH / 2f;
        for (int i = 1; i < Math.min(5, list.size()); i++) {
            int j = i - 1;
            g.row2(list.get(i), pad + (j % 2) * (colW + colGap), gy + (j / 2) * rh, colW, rh, 12 * k);
        }
    }
}
