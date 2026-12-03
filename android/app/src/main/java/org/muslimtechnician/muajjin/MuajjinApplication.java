package org.muslimtechnician.muajjin;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;

/**
 * Registers dynamic in-process screen/unlock/minute-tick reconciliation while alive
 * so any OS/OEM alarm delay heals immediately when the user turns on or uses their device.
 */
public class MuajjinApplication extends Application {
    private final BroadcastReceiver screenSignalReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String action = intent.getAction();
            boolean wake = Intent.ACTION_SCREEN_ON.equals(action) || Intent.ACTION_USER_PRESENT.equals(action);
            boolean tick = Intent.ACTION_TIME_TICK.equals(action);
            if (!wake && !tick) return;

            Context app = getApplicationContext();
            long now = System.currentTimeMillis();
            if (PrayerWidgetHelper.shouldDispatchOnScreenSignal(app, now, wake)) {
                boolean overdue = PrayerWidgetHelper.hasReachedScheduledTransition(app, now);
                PrayerUpdateCoordinator.dispatch(app, overdue || wake);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        Context app = getApplicationContext();
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        filter.addAction(Intent.ACTION_TIME_TICK);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            app.registerReceiver(screenSignalReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            app.registerReceiver(screenSignalReceiver, filter);
        }

        PrayerUpdateCoordinator.execute(() -> {
            if (PrayerWidgetHelper.hasReachedScheduledTransition(app, System.currentTimeMillis())) {
                PrayerUpdateCoordinator.dispatchNow(app, true);
            }
        });
    }
}
