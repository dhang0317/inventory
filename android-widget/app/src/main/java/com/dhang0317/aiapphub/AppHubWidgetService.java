package com.dhang0317.aiapphub;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class AppHubWidgetService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        String mode = intent != null ? intent.getStringExtra(AppHubWidgetProvider.EXTRA_MODE) : null;
        if (mode == null) mode = AppHubWidgetProvider.MODE_LIST;
        return new AppListFactory(getApplicationContext(), mode);
    }

    static class AppListFactory implements RemoteViewsFactory {
        private final Context context;
        private final String mode;
        private List<AppItem> items = new ArrayList<>();
        private final Map<String, Bitmap> iconMap = new ConcurrentHashMap<>();

        AppListFactory(Context context, String mode) {
            this.context = context;
            this.mode = mode;
        }

        @Override
        public void onCreate() {
        }

        @Override
        public void onDataSetChanged() {
            items = FirestoreClient.fetchApps(context);
            iconMap.clear();
            if (items.isEmpty()) return;

            ExecutorService pool = Executors.newFixedThreadPool(Math.min(6, items.size()));
            for (final AppItem item : items) {
                pool.submit(() -> {
                    Bitmap bmp = FirestoreClient.loadIconBitmap(context, item.url);
                    if (bmp != null) {
                        iconMap.put(item.id, bmp);
                    }
                });
            }
            pool.shutdown();
            try {
                pool.awaitTermination(10, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
            }
        }

        @Override
        public void onDestroy() {
            items.clear();
            iconMap.clear();
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public RemoteViews getViewAt(int position) {
            if (position < 0 || position >= items.size()) return null;
            AppItem item = items.get(position);

            int layoutId;
            boolean showName;
            if (AppHubWidgetProvider.MODE_GRID_ICON_4.equals(mode)
                    || AppHubWidgetProvider.MODE_GRID_ICON_5.equals(mode)) {
                layoutId = R.layout.widget_grid_icon_item;
                showName = false;
            } else if (AppHubWidgetProvider.MODE_FULLSCREEN.equals(mode)) {
                layoutId = R.layout.widget_fullscreen_item;
                showName = true;
            } else if (AppHubWidgetProvider.MODE_GRID_LABEL_4.equals(mode)
                    || AppHubWidgetProvider.MODE_GRID_LABEL_5.equals(mode)) {
                layoutId = R.layout.widget_grid_label_item;
                showName = true;
            } else {
                layoutId = R.layout.widget_item;
                showName = true;
            }

            RemoteViews rv = new RemoteViews(context.getPackageName(), layoutId);

            Bitmap bmp = iconMap.get(item.id);
            if (bmp != null) {
                rv.setImageViewBitmap(R.id.item_icon, bmp);
                rv.setViewVisibility(R.id.item_icon, View.VISIBLE);
                rv.setViewVisibility(R.id.item_badge, View.GONE);
            } else {
                rv.setTextViewText(R.id.item_badge, item.getBadgeLetter());
                rv.setViewVisibility(R.id.item_badge, View.VISIBLE);
                rv.setViewVisibility(R.id.item_icon, View.GONE);
            }

            if (showName) {
                rv.setTextViewText(R.id.item_name, item.name);
            }

            Intent fillIn = new Intent();
            fillIn.putExtra(AppHubWidgetProvider.EXTRA_URL, item.url);
            fillIn.putExtra(AppHubWidgetProvider.EXTRA_CATEGORY, item.category);
            rv.setOnClickFillInIntent(R.id.item_root, fillIn);
            return rv;
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 1;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean hasStableIds() {
            return false;
        }
    }
}
