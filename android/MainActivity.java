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
import android.view.Window;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.util.Log;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private WebView web;
    private TextView hud;
    private LocalServer server;
    private WindowManager wm;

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

        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView v, String url) {
                Log.d("DFY", "page finished: " + url);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                cb.invoke(origin, true, false);
            }
            @Override
            public boolean onConsoleMessage(ConsoleMessage cm) {
                return true;
            }
        });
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
                        // 本机服务起不来就退回 file://
                        web.loadUrl("file:///android_asset/index.html");
                    }
                });
            }
        });
        server.start();
    }

    // ---------- 悬浮小窗 ----------
    public class Bridge {
        @JavascriptInterface
        public void show() {
            runOnUiThread(new Runnable() {
                public void run() { showHud(); }
            });
        }

        @JavascriptInterface
        public void update(final String text) {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (hud != null) hud.setText(text);
                }
            });
        }

        @JavascriptInterface
        public void hide() {
            runOnUiThread(new Runnable() {
                public void run() { hideHud(); }
            });
        }
    }

    private void showHud() {
        if (hud != null) return;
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
        hud = new TextView(this);
        hud.setText("准备中…");
        hud.setTextColor(Color.WHITE);
        hud.setTextSize(13);
        hud.setPadding(dp(16), dp(9), dp(16), dp(9));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xE6101622);
        bg.setCornerRadius(dp(24));
        bg.setStroke(dp(1), 0x804D6BFE);
        hud.setBackground(bg);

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
        lp.y = dp(96);
        try {
            wm.addView(hud, lp);
        } catch (Exception e) {
            hud = null;
        }
    }

    private void hideHud() {
        if (hud != null && wm != null) {
            try { wm.removeView(hud); } catch (Exception ignored) { }
        }
        hud = null;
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
        if (server != null) { server.shutdown(); server = null; }
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
