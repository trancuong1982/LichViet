package vn.cuong.lichviet;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 7:00 sáng mỗi ngày & khi khởi động máy: gửi nhắc đếm ngược, cập nhật widget, đặt lại báo thức. */
public class CountdownReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        try { Countdown.notifyNow(c); } catch (Exception ignored) {}
        Countdown.scheduleDaily(c);
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) {
            WidgetRenderer.scheduleMidnight(c);
            WidgetRenderer.schedulePeriodic(c);
        }
        WidgetRenderer.updateAll(c);
    }
}
