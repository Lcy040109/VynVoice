package com.vynvoice.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class CrashActivity extends Activity {
    public static final String EXTRA_TRACE = "trace";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String trace = getIntent() != null ? getIntent().getStringExtra(EXTRA_TRACE) : null;
        if (trace == null || trace.trim().isEmpty()) {
            trace = getSharedPreferences("vynvoice_crash", MODE_PRIVATE).getString("last_crash", "无堆栈记录");
        }
        final String finalTrace = trace;

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF0E1320);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 18, getResources().getDisplayMetrics()));
        box.setPadding(p, p * 2, p, p * 2);
        sv.addView(box, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("VynVoice（灵语） 捕获到异常（请复制发我修复）");
        title.setTextColor(0xFFFF6B6B);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(title);

        Button copyBtn = new Button(this);
        copyBtn.setText("一键复制报错堆栈");
        copyBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("VynVoiceCrash", finalTrace));
                Toast.makeText(this, "已复制报错堆栈", Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = p / 2;
        box.addView(copyBtn, blp);

        Button retryBtn = new Button(this);
        retryBtn.setText("重新打开主界面");
        retryBtn.setOnClickListener(v -> {
            Intent it = new Intent(this, MainActivity.class);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(it);
            finish();
        });
        box.addView(retryBtn, blp);

        TextView tv = new TextView(this);
        tv.setText(finalTrace);
        tv.setTextColor(0xFFE2E8F0);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextIsSelectable(true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = p;
        box.addView(tv, tlp);

        setContentView(sv);
    }
}
