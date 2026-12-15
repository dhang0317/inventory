package com.dhang0317.aiapphub;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class QuickAddActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        int dp = (int) getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(20 * dp, 20 * dp, 20 * dp, 20 * dp);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#111111"));
        bg.setCornerRadius(18 * dp);
        bg.setStroke(dp, Color.parseColor("#262626"));
        root.setBackground(bg);

        TextView title = new TextView(this);
        title.setText("新增 App 連結");
        title.setTextColor(Color.WHITE);
        title.setTextSize(17);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        EditText nameInput = makeInput("App 名稱（例如：Vocu 單字）", dp);
        EditText urlInput = makeInput("網址（例如：https://... 或 google）", dp);
        urlInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        EditText catInput = makeInput("分類（選填，例如：學習、工具）", dp);

        root.addView(nameInput);
        root.addView(urlInput);
        root.addView(catInput);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = 16 * dp;
        btnRow.setLayoutParams(rowLp);

        Button cancelBtn = new Button(this);
        cancelBtn.setText("取消");
        cancelBtn.setTextColor(Color.parseColor("#A1A1AA"));
        cancelBtn.setBackgroundColor(Color.TRANSPARENT);
        cancelBtn.setOnClickListener(v -> finish());

        Button saveBtn = new Button(this);
        saveBtn.setText("儲存");
        saveBtn.setTextColor(Color.BLACK);
        GradientDrawable saveBg = new GradientDrawable();
        saveBg.setColor(Color.WHITE);
        saveBg.setCornerRadius(10 * dp);
        saveBtn.setBackground(saveBg);
        saveBtn.setPadding(18 * dp, 8 * dp, 18 * dp, 8 * dp);

        saveBtn.setOnClickListener(v -> {
            String name = nameInput.getText().toString().trim();
            String url = urlInput.getText().toString().trim();
            String cat = catInput.getText().toString().trim();
            if (name.isEmpty() || url.isEmpty()) {
                Toast.makeText(this, "請輸入名稱與網址", Toast.LENGTH_SHORT).show();
                return;
            }
            saveBtn.setEnabled(false);
            saveBtn.setText("儲存中...");
            new Thread(() -> {
                boolean ok = FirestoreClient.addApp(getApplicationContext(), name, url, cat);
                runOnUiThread(() -> {
                    if (ok) {
                        AppHubWidgetProvider.refreshAllWidgets(getApplicationContext());
                        Toast.makeText(this, "已新增並同步！", Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        saveBtn.setEnabled(true);
                        saveBtn.setText("儲存");
                        Toast.makeText(this, "新增失敗，請檢查網路", Toast.LENGTH_SHORT).show();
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
            getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.9),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private EditText makeInput(String hint, int dp) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(Color.parseColor("#71717A"));
        et.setTextColor(Color.WHITE);
        et.setTextSize(14);
        et.setSingleLine(true);
        et.setPadding(12 * dp, 10 * dp, 12 * dp, 10 * dp);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#000000"));
        bg.setCornerRadius(10 * dp);
        bg.setStroke(dp, Color.parseColor("#262626"));
        et.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = 12 * dp;
        et.setLayoutParams(lp);
        return et;
    }
}
