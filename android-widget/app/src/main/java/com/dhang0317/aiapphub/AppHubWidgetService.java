package com.dhang0317.aiapphub;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import java.util.ArrayList;
import java.util.List;

public class AppHubWidgetService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new AppListFactory(getApplicationContext());
    }

    static class AppListFactory implements RemoteViewsFactory {
        private final Context context;
        private List<AppItem> items = new ArrayList<>();

        AppListFactory(Context context) {
            this.context = context;
        }

        @Override
        public void onCreate() {
        }

        @Override
        public void onDataSetChanged() {
            items = FirestoreClient.fetchApps(context);
        }

        @Override
        public void onDestroy() {
            items.clear();
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public RemoteViews getViewAt(int position) {
            if (position < 0 || position >= items.size()) return null;
            AppItem item = items.get(position);
            RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_item);
            rv.setTextViewText(R.id.item_badge, item.getBadgeLetter());
            rv.setTextViewText(R.id.item_name, item.name);
            rv.setTextViewText(R.id.item_sub, item.getSubtitle());

            Intent fillIn = new Intent();
            fillIn.putExtra(AppHubWidgetProvider.EXTRA_URL, item.url);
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
