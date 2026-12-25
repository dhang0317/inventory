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

        private boolean usesFreeSlots() {
            return AppHubWidgetProvider.MODE_GRID_ICON_4.equals(mode)
                    || AppHubWidgetProvider.MODE_GRID_LABEL_4.equals(mode)
                    || AppHubWidgetProvider.MODE_FULLSCREEN.equals(mode);
        }

        private List<AppItem> buildSlotList(List<AppItem> raw) {
            if (raw.isEmpty()) return new ArrayList<>();
            Map<Integer, AppItem> slotMap = new java.util.HashMap<>();
            List<AppItem> unslotted = new ArrayList<>();
            for (AppItem item : raw) {
                if (item.slot != null && item.slot >= 0 && !slotMap.containsKey(item.slot)) {
                    slotMap.put(item.slot, item);
                } else {
                    unslotted.add(item);
                }
            }
            int cursor = 0;
            for (AppItem item : unslotted) {
                while (slotMap.containsKey(cursor)) cursor++;
                slotMap.put(cursor, item);
                cursor++;
            }
            int maxSlot = 0;
            for (Integer s : slotMap.keySet()) {
                if (s > maxSlot) maxSlot = s;
            }
            int totalCells = ((maxSlot / 4) + 1) * 4;
            List<AppItem> result = new ArrayList<>(totalCells);
            for (int s = 0; s < totalCells; s++) {
                result.add(slotMap.get(s));
            }
            return result;
        }

        @Override
        public void onDataSetChanged() {
            List<AppItem> fetched = FirestoreClient.fetchApps(context);
            iconMap.clear();
            for (final AppItem item : fetched) {
                iconMap.put(item.id, DuotoneIconRenderer.render(item));
            }
            items = usesFreeSlots() ? buildSlotList(fetched) : fetched;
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

            if (item == null) {
                rv.setViewVisibility(R.id.item_icon, View.INVISIBLE);
                rv.setViewVisibility(R.id.item_badge, View.GONE);
                if (showName) {
                    rv.setViewVisibility(R.id.item_name, View.INVISIBLE);
                }
                return rv;
            }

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
                rv.setViewVisibility(R.id.item_name, View.VISIBLE);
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
