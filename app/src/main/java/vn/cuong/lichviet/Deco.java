package vn.cuong.lichviet;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

/** Hình trang trí (sticker hoạt hình) theo ngày lễ cho các widget 5×3. */
final class Deco {
    private Deco() {}

    /** Trả về drawable sticker của ngày, 0 nếu không có. Tết ưu tiên trước ngày dương. */
    static int res(int d, int mo, Lunar.Date L) {
        if (!L.leap) {
            if (L.month == 1 && L.day <= 3) return R.drawable.deco_tet;          // mùng 1–3 Tết
            if (L.month == 12 && L.day >= 29) return R.drawable.deco_tet;        // 29, 30 tháng Chạp
            if (L.month == 3 && L.day == 10) return R.drawable.deco_drum;        // Giỗ Tổ Hùng Vương
        }
        switch (d + "/" + mo) {
            case "1/1": return R.drawable.deco_fireworks;
            case "14/2": return R.drawable.deco_cupid;
            case "8/3": case "20/10": return R.drawable.deco_rose;
            case "30/4": case "1/9": case "2/9": return R.drawable.deco_flag;
            case "1/5": return R.drawable.deco_labor;
            case "1/6": return R.drawable.deco_kids;
            case "21/6": return R.drawable.deco_news;
            case "27/7": return R.drawable.deco_soldier;
            case "20/11": return R.drawable.deco_teacher;
            case "24/11": return R.drawable.deco_culture;
            case "22/12": return R.drawable.deco_army;
            case "25/12": return R.drawable.deco_xmas;
            default: return 0;
        }
    }

    static Bitmap bitmap(Context c, int d, int mo, Lunar.Date L) {
        int r = res(d, mo, L);
        if (r == 0) return null;
        try { return BitmapFactory.decodeResource(c.getResources(), r); } catch (Throwable t) { return null; }
    }
}
