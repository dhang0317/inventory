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

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_REFRESH.equals(action)) {
            refreshAllWidgets(context);
        } else if (ACTION_OPEN_URL.equals(action)) {
            String url = intent.getStringExtra(EXTRA_URL);
            if (url == null || url.isEmpty()) {
                url = FirestoreClient.HUB_URL;
            }
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            browserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(browserIntent);
        }
    }

    public static void refreshAllWidgets(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        ComponentName cn = new ComponentName(context, AppHubWidgetProvider.class);
        int[] ids = mgr.getAppWidgetIds(cn);
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.widget_list);
        for (int id : ids) {
            updateAppWidget(context, mgr, id);
        }
    }

    private static void updateAppWidget(Context context, AppWidgetManager mgr, int appWidgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_layout);

        // 點擊標題開啟 AI App Hub 網頁
        Intent hubIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(FirestoreClient.HUB_URL));
        PendingIntent hubPi = PendingIntent.getActivity(
                context, 0, hubIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_title, hubPi);

        // 點擊同步按鈕刷新清單
        Intent refreshIntent = new Intent(context, AppHubWidgetProvider.class);
        refreshIntent.setAction(ACTION_REFRESH);
        PendingIntent refreshPi = PendingIntent.getBroadcast(
                context, 1, refreshIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_refresh, refreshPi);

        // 綁定 ListView RemoteViewsService
        Intent serviceIntent = new Intent(context, AppHubWidgetService.class);
        serviceIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        serviceIntent.setData(Uri.parse(serviceIntent.toUri(Intent.URI_INTENT_SCHEME)));
        views.setRemoteAdapter(R.id.widget_list, serviceIntent);
        views.setEmptyView(R.id.widget_list, R.id.widget_empty);

        // 每個項目的點擊模板
        Intent clickTemplate = new Intent(context, AppHubWidgetProvider.class);
        clickTemplate.setAction(ACTION_OPEN_URL);
        PendingIntent clickPi = PendingIntent.getBroadcast(
                context, 2, clickTemplate, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        views.setPendingIntentTemplate(R.id.widget_list, clickPi);

        mgr.updateAppWidget(appWidgetId, views);
    }
}
