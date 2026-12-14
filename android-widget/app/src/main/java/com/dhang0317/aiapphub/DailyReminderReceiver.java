package com.dhang0317.aiapphub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class DailyReminderReceiver extends BroadcastReceiver {
    public static final String ACTION_DAILY_CHECK = "com.dhang0317.aiapphub.ACTION_DAILY_CHECK";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent != null ? intent.getAction() : null;
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            StudyReminderManager.scheduleDailyReminder(context);
            return;
        }

        if (ACTION_DAILY_CHECK.equals(action)) {
            if (!StudyReminderManager.hasStudiedToday(context)) {
                StudyReminderManager.showReminderNotification(context);
            }
            // 重新排程明天晚上 21:00
            StudyReminderManager.scheduleDailyReminder(context);
        }
    }
}
