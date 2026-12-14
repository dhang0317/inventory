package com.dhang0317.aiapphub;

public class Grid4LabelWidgetProvider extends AppHubWidgetProvider {
    @Override
    protected int getLayoutRes() {
        return R.layout.widget_grid4_layout;
    }

    @Override
    protected String getWidgetMode() {
        return MODE_GRID_LABEL_4;
    }
}
