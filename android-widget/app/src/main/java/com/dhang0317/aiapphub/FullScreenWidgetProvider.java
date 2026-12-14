package com.dhang0317.aiapphub;

public class FullScreenWidgetProvider extends AppHubWidgetProvider {
    @Override
    protected int getLayoutRes() {
        return R.layout.widget_fullscreen_layout;
    }

    @Override
    protected String getWidgetMode() {
        return MODE_FULLSCREEN;
    }
}
