package com.dafeiyu.kuairun;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private WebView web;
    private LocalServer server;

    private LinearLayout hudBox;
    private TextView hudText;
    private Button hudBtn;
    private WindowManager wm;
    private MockLocation mock;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Window w = getWindow();
        w.setStatusBarColor(Color.parseColor("#0B0F16"));
        w.setNavigationBarColor(Color.parseColor("#0B0F16"));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setGeolocationEnabled(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        web.setBackgroundColor(Color.parseColor("#0B0F16"));

        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                cb.invoke(origin, true, false);
            }
            @Override
            public boolean onConsoleMessage(ConsoleMessage cm) {
                android.util.Log.d("DFYJS", cm.message() + " @" + cm.lineNumber());
                return true;
            }
        });
        mock = new MockLocation(this);
        web.addJavascriptInterface(new Bridge(), "Native");

        setContentView(web);
        startLocalServer();

        if (Build.VERSION.SDK_INT >= 23 &&
                checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
        }
    }

    private void startLocalServer() {
        server = new LocalServer(this, new LocalServer.Listener() {
            @Override
            public void onReady(final int port) {
                runOnUiThread(new Runnable() {
                    public void run() {
                        web.loadUrl("http://127.0.0.1:" + port + "/index.html");
                    }
                });
            }

            @Override
            public void onFail(Exception e) {
                runOnUiThread(new Runnable() {
                    public void run() {
                        web.loadUrl("file:///android_asset/index.html");
                    }
                });
            }
        });
        server.start();
    }

    // ---------- 与网页交互 ----------
    public class Bridge {

        @JavascriptInterface
        public void show() {
            runOnUiThread(new Runnable() {
                public void run() { showHud(); }
            });
        }

        @JavascriptInterface
        public void update(final String text, final String running) {
            runOnUiThread(new Runnable() {
                public void run() {
                    try {
                        if (hudText != null) hudText.setText(text);
                        if (hudBtn != null) hudBtn.setText("1".equals(running) ? "停止" : "开始");
                    } catch (Exception e) {
                        android.util.Log.d("DFY", "update failed: " + e);
                    }
                }
            });
        }

        @JavascriptInterface
        public void hide() {
            runOnUiThread(new Runnable() {
                public void run() { hideHud(); }
            });
        }

        @JavascriptInterface
        public String mockStart(final boolean gentleMode) {
            if (mock == null) return "初始化失败";
            final String err = mock.start(gentleMode);
            if (err != null) {
                runOnUiThread(new Runnable() {
                    public void run() {
                        Toast.makeText(MainActivity.this, err, Toast.LENGTH_LONG).show();
                    }
                });
            }
            return err == null ? "ok" : err;
        }

        @JavascriptInterface
        public void startMockRun(final String routeJson, final double speedMps, final boolean loopRoute, final boolean gentleMode) {
            runOnUiThread(new Runnable() {
                public void run() {
                    try {
                        Intent i = new Intent(MainActivity.this, MockService.class);
                        i.setAction(MockService.ACTION_START);
                        i.putExtra(MockService.EXTRA_ROUTE, routeJson);
                        i.putExtra(MockService.EXTRA_SPEED, speedMps);
                        i.putExtra(MockService.EXTRA_LOOP, loopRoute);
                        i.putExtra(MockService.EXTRA_GENTLE, gentleMode);
                        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
                        else startService(i);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "后台模拟定位启动失败：" + e, Toast.LENGTH_LONG).show();
                    }
                }
            });
        }

        @JavascriptInterface
        public void mockStop() {
            runOnUiThread(new Runnable() {
                public void run() {
                    try {
                        Intent i = new Intent(MainActivity.this, MockService.class);
                        i.setAction(MockService.ACTION_STOP);
                        startService(i);
                    } catch (Exception ignored) { }
                }
            });
            if (mock != null) mock.stop();
        }

        @JavascriptInterface
        public void pushPos(final double lat, final double lng, final double speed) {
            if (mock != null && mock.isActive()) {
                mock.push(lat, lng, (float) speed);
            }
        }

        @JavascriptInterface
        public void openApp(final String app) {
            runOnUiThread(new Runnable() {
                public void run() {
                    try {
                        String pkg = "alipay".equals(app) ? "com.eg.android.AlipayGphone" : "com.tencent.mm";
                        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
                        if (i != null) {
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(i);
                        } else {
                            Toast.makeText(MainActivity.this,
                                    "alipay".equals(app) ? "没装支付宝" : "没装微信", Toast.LENGTH_SHORT).show();
                        }
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "打开失败", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }
    }

    // ---------- 悬浮小窗（带开始/停止按钮） ----------
    private void showHud() {
        if (hudBox != null) return;
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "请允许「显示在其他应用上层」，小窗才能显示", Toast.LENGTH_LONG).show();
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception ignored) { }
            return;
        }
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        hudBox = new LinearLayout(this);
        hudBox.setOrientation(LinearLayout.HORIZONTAL);
        hudBox.setGravity(Gravity.CENTER_VERTICAL);
        hudBox.setPadding(dp(14), dp(6), dp(6), dp(6));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xEE101622);
        bg.setCornerRadius(dp(26));
        bg.setStroke(dp(1), 0x994D6BFE);
        hudBox.setBackground(bg);

        hudText = new TextView(this);
        hudText.setText("准备中…");
        hudText.setTextColor(Color.WHITE);
        hudText.setTextSize(12.5f);
        hudText.setPadding(0, 0, dp(10), 0);

        hudBtn = new Button(this);
        hudBtn.setText("开始");
        hudBtn.setTextSize(12f);
        hudBtn.setTextColor(Color.WHITE);
        hudBtn.setAllCaps(false);
        hudBtn.setPadding(dp(10), 0, dp(10), 0);
        hudBtn.setMinWidth(0);
        hudBtn.setMinimumWidth(0);
        hudBtn.setMinHeight(0);
        hudBtn.setMinimumHeight(0);
        GradientDrawable bb = new GradientDrawable();
        bb.setColor(0xFF34D07F);
        bb.setCornerRadius(dp(20));
        hudBtn.setBackground(bb);
        hudBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (web != null) web.evaluateJavascript("window.toggleRun && window.toggleRun();", null);
            }
        });

        hudBox.addView(hudText);
        hudBox.addView(hudBtn);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = dp(92);
        try {
            wm.addView(hudBox, lp);
        } catch (Exception e) {
            hudBox = null;
        }
    }

    private void hideHud() {
        if (hudBox != null && wm != null) {
            try { wm.removeView(hudBox); } catch (Exception ignored) { }
        }
        hudBox = null;
        hudText = null;
        hudBtn = null;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        hideHud();
        if (mock != null) { mock.stop(); mock = null; }
        if (server != null) { server.shutdown(); server = null; }
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
