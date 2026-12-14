package com.dhang0317.aiapphub;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class StudyReminderManager {
    private static final String PREFS = "ai_app_hub_study";
    private static final String KEY_LAST_STUDY_DATE = "last_study_date";
    private static final String KEY_STREAK = "study_streak";
    private static final String CHANNEL_ID = "study_reminder_channel";
    private static final int ALARM_REQUEST_CODE = 2100;
    private static final int NOTIFICATION_ID = 2101;

    private static String todayString() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private static String yesterdayString() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -1);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.getTime());
    }

    public static void markStudiedToday(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String today = todayString();
        String last = prefs.getString(KEY_LAST_STUDY_DATE, "");
        if (today.equals(last)) {
            return;
        }
        int streak = prefs.getInt(KEY_STREAK, 0);
        if (yesterdayString().equals(last)) {
            streak += 1;
        } else {
            streak = 1;
        }
        prefs.edit()
                .putString(KEY_LAST_STUDY_DATE, today)
                .putInt(KEY_STREAK, streak)
                .apply();
    }

    public static boolean hasStudiedToday(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return todayString().equals(prefs.getString(KEY_LAST_STUDY_DATE, ""));
    }

    public static int getStreak(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String last = prefs.getString(KEY_LAST_STUDY_DATE, "");
        if (todayString().equals(last) || yesterdayString().equals(last)) {
            return prefs.getInt(KEY_STREAK, 0);
        }
        return 0;
    }

    public static void scheduleDailyReminder(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        Intent intent = new Intent(context, DailyReminderReceiver.class);
        intent.setAction(DailyReminderReceiver.ACTION_DAILY_CHECK);
        PendingIntent pi = PendingIntent.getBroadcast(
                context,
                ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Calendar target = Calendar.getInstance();
        target.set(Calendar.HOUR_OF_DAY, 21);
        target.set(Calendar.MINUTE, 0);
        target.set(Calendar.SECOND, 0);
        target.set(Calendar.MILLISECOND, 0);

        if (target.getTimeInMillis() <= System.currentTimeMillis()) {
            target.add(Calendar.DAY_OF_YEAR, 1);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.getTimeInMillis(), pi);
        } else {
            am.set(AlarmManager.RTC_WAKEUP, target.getTimeInMillis(), pi);
        }
    }

    public static void showReminderNotification(Context context) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "每日學習提醒",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("每天晚上 21:00 檢查今日是否已進入學習 App 做題目");
            nm.createNotificationChannel(channel);
        }

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentPi = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        int streak = getStreak(context);
        String body = streak > 0
                ? "目前已經連續學習 " + streak + " 天 🔥，快點進去維持紀錄！"
                : "點我打開 AI App Hub，進去「學習」分類做幾題吧！";

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);

        Notification notification = builder
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("今天還沒做題目喔！")
                .setContentText(body)
                .setAutoCancel(true)
                .setContentIntent(contentPi)
                .build();

        nm.notify(NOTIFICATION_ID, notification);
    }
}
