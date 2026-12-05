package vn.cuong.lichviet;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Bundle;

/** Co giãn widget theo kích thước thật: chọn layout phóng to (x1.2 / x1.4 / x1.6) và mật độ vẽ ảnh tương ứng. */
public final class Scale {
    private Scale() {}

    /** Kích thước thiết kế chuẩn (dp) của từng loại – trên điện thoại hệ số ≈ 1. */
    static int[] base(String type) {
        switch (type) {
            case "compact": return new int[]{340, 70};
            case "clock": case "date": return new int[]{340, 150};
            case "cda": return new int[]{340, 160};
            case "cdb": return new int[]{170, 170};
            default: return new int[]{380, 260};          // 5×3: summaryq, map, art, bigcal, cdc
        }
    }

    /** Kích thước widget (dp): máy dọc = rộng nhỏ nhất × cao lớn nhất; máy ngang = rộng lớn nhất × cao nhỏ nhất. */
    static int[] size(Context c, AppWidgetManager m, int id, String type) {
        Bundle o = m.getAppWidgetOptions(id);
        boolean land = c.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int w = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
        int h = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        if (w < 40 || h < 40) return base(type);
        return new int[]{w, h};
    }

    /** Hệ số phóng: 1.0 / 1.2 / 1.4 / 1.6 theo cạnh "chật" hơn của widget. */
    /** Máy tính bảng (cạnh nhỏ nhất ≥ 600dp). Điện thoại luôn giữ cỡ chuẩn đã thiết kế. */
    static boolean tablet(Context c) { return c.getResources().getConfiguration().smallestScreenWidthDp >= 600; }

    static float step(Context c, AppWidgetManager m, int id, String type) {
        if (!tablet(c)) return 1f;
        int[] s = size(c, m, id, type), b = base(type);
        float k = Math.min(s[0] / (float) b[0], s[1] / (float) b[1]);
        return k < 1.15f ? 1f : k < 1.32f ? 1.2f : k < 1.52f ? 1.4f : 1.6f;
    }

    /** Layout theo hệ số (widget_x, widget_x_s120 …). */
    static int layout(Context c, int baseLayout, float k) {
        if (k <= 1f) return baseLayout;
        String name = c.getResources().getResourceEntryName(baseLayout) + (k <= 1.2f ? "_s120" : k <= 1.4f ? "_s140" : "_s160");
        int id = c.getResources().getIdentifier(name, "layout", c.getPackageName());
        return id != 0 ? id : baseLayout;
    }

    /** Mật độ dùng vẽ ảnh (số 3D, lịch tháng, bản đồ…) khớp với layout phóng to; giới hạn để ảnh không quá nặng. */
    static float dens(Context c, float k) {
        float d = c.getResources().getDisplayMetrics().density;
        return Math.min(d * k, Math.max(d, 3.6f));
    }
}
