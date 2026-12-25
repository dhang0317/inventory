package com.dhang0317.aiapphub;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;

public class AppHubWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_REFRESH = "com.dhang0317.aiapphub.ACTION_REFRESH";
    public static final String ACTION_OPEN_URL = "com.dhang0317.aiapphub.ACTION_OPEN_URL";
    public static final String EXTRA_URL = "extra_url";
    public static final String EXTRA_CATEGORY = "extra_category";
    public static final String EXTRA_MODE = "extra_mode";

    public static final String MODE_LIST = "list";
    public static final String MODE_GRID_ICON_4 = "grid_icon_4";
    public static final String MODE_GRID_ICON_5 = "grid_icon_5";
    public static final String MODE_GRID_LABEL_4 = "grid_label_4";
    public static final String MODE_GRID_LABEL_5 = "grid_label_5";
    public static final String MODE_FULLSCREEN = "fullscreen";

    protected int getLayoutRes() {
        return R.layout.widget_layout;
    }

    protected String getWidgetMode() {
        return MODE_LIST;
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        StudyReminderManager.scheduleDailyReminder(context);
        for (int appWidgetId : appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId, getLayoutRes(), getWidgetMode(), getClass());
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_REFRESH.equals(action)) {
            // 1. 立即用快取更新清單（秒開不卡頓）
            refreshAllWidgets(context);
            // 2. 使用 goAsync() 確保系統不會提早中止背景執行緒，並行重抓最新圖示後刷新小工具
            final PendingResult pendingResult = goAsync();
            final Context appCtx = context.getApplicationContext();
            FirestoreClient.refreshIconsInBackground(appCtx, () -> {
                try {
                    refreshAllWidgets(appCtx);
                } finally {
                    pendingResult.finish();
                }
            });
        } else if (ACTION_OPEN_URL.equals(action)) {
            String url = intent.getStringExtra(EXTRA_URL);
            String category = intent.getStringExtra(EXTRA_CATEGORY);
            if (category != null && category.contains("學習")) {
                StudyReminderManager.markStudiedToday(context);
            }
            if (url == null || url.isEmpty()) {
                url = FirestoreClient.HUB_URL;
            }
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            browserIntent.putExtra(android.provider.Browser.EXTRA_APPLICATION_ID, context.getPackageName());
            browserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(browserIntent);
        }
    }

    public static void refreshAllWidgets(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        refreshProvider(context, mgr, AppHubWidgetProvider.class, R.layout.widget_layout, MODE_LIST);
        refreshProvider(context, mgr, Grid4IconWidgetProvider.class, R.layout.widget_grid4_layout, MODE_GRID_ICON_4);
        refreshProvider(context, mgr, Grid5IconWidgetProvider.class, R.layout.widget_grid5_layout, MODE_GRID_ICON_5);
        refreshProvider(context, mgr, Grid4LabelWidgetProvider.class, R.layout.widget_grid4_layout, MODE_GRID_LABEL_4);
        refreshProvider(context, mgr, Grid5LabelWidgetProvider.class, R.layout.widget_grid5_layout, MODE_GRID_LABEL_5);
        refreshProvider(context, mgr, FullScreenWidgetProvider.class, R.layout.widget_fullscreen_layout, MODE_FULLSCREEN);
    }

    private static void refreshProvider(Context context, AppWidgetManager mgr, Class<?> cls, int layoutRes, String mode) {
        ComponentName cn = new ComponentName(context, cls);
        int[] ids = mgr.getAppWidgetIds(cn);
        if (ids == null || ids.length == 0) return;
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.widget_list);
        for (int id : ids) {
            updateAppWidget(context, mgr, id, layoutRes, mode, cls);
        }
    }

    private static void updateAppWidget(
            Context context, AppWidgetManager mgr, int appWidgetId, int layoutRes, String mode, Class<?> providerCls) {
        RemoteViews views = new RemoteViews(context.getPackageName(), layoutRes);

        Intent hubIntent = new Intent(context, MainActivity.class);
        hubIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent hubPi = PendingIntent.getActivity(
                context, appWidgetId * 10 + 1, hubIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_title, hubPi);

        Intent sortIntent = new Intent(context, QuickSortActivity.class);
        sortIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent sortPi = PendingIntent.getActivity(
                context, appWidgetId * 10 + 5, sortIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_sort, sortPi);

        Intent addIntent = new Intent(context, QuickAddActivity.class);
        addIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent addPi = PendingIntent.getActivity(
                context, appWidgetId * 10 + 4, addIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_add, addPi);

        Intent refreshIntent = new Intent(context, providerCls);
        refreshIntent.setAction(ACTION_REFRESH);
        PendingIntent refreshPi = PendingIntent.getBroadcast(
                context, appWidgetId * 10 + 2, refreshIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_refresh, refreshPi);

        Intent serviceIntent = new Intent(context, AppHubWidgetService.class);
        serviceIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        serviceIntent.putExtra(EXTRA_MODE, mode);
        serviceIntent.setData(Uri.parse(serviceIntent.toUri(Intent.URI_INTENT_SCHEME)));
        views.setRemoteAdapter(R.id.widget_list, serviceIntent);
        views.setEmptyView(R.id.widget_list, R.id.widget_empty);

        Intent clickTemplate = new Intent(context, providerCls);
        clickTemplate.setAction(ACTION_OPEN_URL);
        PendingIntent clickPi = PendingIntent.getBroadcast(
                context, appWidgetId * 10 + 3, clickTemplate, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        views.setPendingIntentTemplate(R.id.widget_list, clickPi);

        mgr.updateAppWidget(appWidgetId, views);
    }
}
