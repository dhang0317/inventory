package com.dhang0317.aiapphub;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class QuickSortActivity extends Activity {
    private LinearLayout listContainer;
    private List<AppItem> items = new ArrayList<>();
    private int dp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        dp = Math.max(1, (int) getResources().getDisplayMetrics().density);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(18 * dp, 18 * dp, 18 * dp, 18 * dp);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#111111"));
        bg.setCornerRadius(18 * dp);
        bg.setStroke(dp, Color.parseColor("#262626"));
        root.setBackground(bg);

        TextView title = new TextView(this);
        title.setText("調整 App 順序");
        title.setTextColor(Color.WHITE);
        title.setTextSize(17);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        ScrollView scroll = new ScrollView(this);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.5));
        scrollLp.topMargin = 12 * dp;
        scroll.setLayoutParams(scrollLp);

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer);
        root.addView(scroll);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = 14 * dp;
        btnRow.setLayoutParams(rowLp);

        Button cancelBtn = new Button(this);
        cancelBtn.setText("取消");
        cancelBtn.setTextColor(Color.parseColor("#A1A1AA"));
        cancelBtn.setBackgroundColor(Color.TRANSPARENT);
        cancelBtn.setOnClickListener(v -> finish());

        Button saveBtn = new Button(this);
        saveBtn.setText("儲存順序");
        saveBtn.setTextColor(Color.BLACK);
        GradientDrawable saveBg = new GradientDrawable();
        saveBg.setColor(Color.WHITE);
        saveBg.setCornerRadius(10 * dp);
        saveBtn.setBackground(saveBg);
        saveBtn.setPadding(18 * dp, 8 * dp, 18 * dp, 8 * dp);

        saveBtn.setOnClickListener(v -> {
            if (items.isEmpty()) {
                finish();
                return;
            }
            saveBtn.setEnabled(false);
            saveBtn.setText("儲存中...");
            List<AppItem> snapshot = new ArrayList<>(items);
            new Thread(() -> {
                boolean ok = FirestoreClient.saveOrder(getApplicationContext(), snapshot);
                runOnUiThread(() -> {
                    if (ok) {
                        AppHubWidgetProvider.refreshAllWidgets(getApplicationContext());
                        Toast.makeText(this, "順序已更新並同步！", Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        saveBtn.setEnabled(true);
                        saveBtn.setText("儲存順序");
                        Toast.makeText(this, "儲存失敗，請檢查網路", Toast.LENGTH_SHORT).show();
                    }
                });
            }).start();
        });

        btnRow.addView(cancelBtn);
        btnRow.addView(saveBtn);
        root.addView(btnRow);

        setContentView(root);
        if (getWindow() != null) {
            getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.92),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        showStatusText("載入中...");
        new Thread(() -> {
            List<AppItem> loaded = FirestoreClient.fetchApps(getApplicationContext());
            runOnUiThread(() -> {
                items = loaded;
                renderList();
            });
        }).start();
    }

    private void showStatusText(String msg) {
        listContainer.removeAllViews();
        TextView tv = new TextView(this);
        tv.setText(msg);
        tv.setTextColor(Color.parseColor("#71717A"));
        tv.setTextSize(13);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, 24 * dp, 0, 24 * dp);
        listContainer.addView(tv);
    }

    private void renderList() {
        listContainer.removeAllViews();
        if (items.isEmpty()) {
            showStatusText("目前沒有任何 App");
            return;
        }

        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            AppItem item = items.get(i);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(12 * dp, 10 * dp, 8 * dp, 10 * dp);
            GradientDrawable rowBg = new GradientDrawable();
            rowBg.setColor(Color.parseColor("#000000"));
            rowBg.setCornerRadius(12 * dp);
            rowBg.setStroke(dp, Color.parseColor("#262626"));
            row.setBackground(rowBg);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) rowLp.topMargin = 8 * dp;
            row.setLayoutParams(rowLp);

            TextView badge = new TextView(this);
            badge.setText(String.valueOf(i + 1));
            badge.setTextColor(Color.parseColor("#71717A"));
            badge.setTextSize(12);
            badge.setWidth(24 * dp);
            row.addView(badge);

            TextView name = new TextView(this);
            name.setText(item.name);
            name.setTextColor(Color.parseColor("#F4F4F5"));
            name.setTextSize(14);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            nameLp.rightMargin = 8 * dp;
            name.setLayoutParams(nameLp);
            row.addView(name);

            Button upBtn = makeArrowButton("↑", index > 0);
            upBtn.setOnClickListener(v -> {
                if (index > 0) {
                    Collections.swap(items, index, index - 1);
                    renderList();
                }
            });

            Button downBtn = makeArrowButton("↓", index < items.size() - 1);
            LinearLayout.LayoutParams downLp = (LinearLayout.LayoutParams) downBtn.getLayoutParams();
            downLp.leftMargin = 6 * dp;
            downBtn.setOnClickListener(v -> {
                if (index < items.size() - 1) {
                    Collections.swap(items, index, index + 1);
                    renderList();
                }
            });

            row.addView(upBtn);
            row.addView(downBtn);
            listContainer.addView(row);
        }
    }

    private Button makeArrowButton(String label, boolean enabled) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setEnabled(enabled);
        btn.setTextColor(enabled ? Color.WHITE : Color.parseColor("#3F3F46"));
        btn.setTextSize(14);
        btn.setPadding(0, 0, 0, 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#18181B"));
        bg.setCornerRadius(9 * dp);
        bg.setStroke(dp, Color.parseColor(enabled ? "#3F3F46" : "#262626"));
        btn.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(36 * dp, 36 * dp);
        btn.setLayoutParams(lp);
        return btn;
    }
}
