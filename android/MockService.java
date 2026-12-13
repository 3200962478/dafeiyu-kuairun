package com.dafeiyu.kuairun;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.util.Log;

import org.json.JSONArray;

/**
 * 前台服务：即使切到支付宝等其它 App，也持续沿路线注入坐标。
 */
public class MockService extends Service {

    public static final String ACTION_START = "com.dafeiyu.kuairun.MOCK_START";
    public static final String ACTION_STOP = "com.dafeiyu.kuairun.MOCK_STOP";
    public static final String EXTRA_ROUTE = "route";
    public static final String EXTRA_SPEED = "speed";
    public static final String EXTRA_LOOP = "loop";
    public static final String EXTRA_GENTLE = "gentle";

    private static final String CH = "dafeiyu_mock";
    private static final int NOTI_ID = 1001;

    private MockLocation mock;
    private HandlerThread thread;
    private Handler handler;

    private double[] lats = new double[0];
    private double[] lngs = new double[0];
    private double[] cum = new double[0];
    private double total = 0;
    private double speed = 2.7;
    private boolean loop = true;
    private boolean gentle = false;
    private double traveled = 0;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            try {
                step();
            } catch (Exception e) {
                Log.d("DFY", "mock tick failed: " + e);
            }
            if (handler != null) handler.postDelayed(this, 1000);
        }
    };

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            shutdown();
            return START_NOT_STICKY;
        }
        if (intent != null && ACTION_START.equals(intent.getAction())) {
            parseRoute(intent.getStringExtra(EXTRA_ROUTE));
            speed = intent.getDoubleExtra(EXTRA_SPEED, 2.7);
            loop = intent.getBooleanExtra(EXTRA_LOOP, true);
            gentle = intent.getBooleanExtra(EXTRA_GENTLE, false);
            traveled = 0;
        }
        startForeground(NOTI_ID, buildNotification());
        if (mock == null) mock = new MockLocation(this);
        if (mock.start(gentle) != null) {
            Log.d("DFY", "service: mock not allowed");
        }
        if (thread == null) {
            thread = new HandlerThread("mock-loc");
            thread.start();
            handler = new Handler(thread.getLooper());
            handler.post(tick);
        }
        return START_STICKY;
    }

    private void parseRoute(String json) {
        if (json == null) return;
        try {
            JSONArray arr = new JSONArray(json);
            int n = arr.length();
            lats = new double[n];
            lngs = new double[n];
            for (int i = 0; i < n; i++) {
                JSONArray p = arr.getJSONArray(i);
                lats[i] = p.getDouble(0);
                lngs[i] = p.getDouble(1);
            }
            cum = new double[n];
            total = 0;
            for (int i = 1; i < n; i++) {
                total += dist(lats[i - 1], lngs[i - 1], lats[i], lngs[i]);
                cum[i] = total;
            }
            Log.d("DFY", "service route: " + n + " pts, " + Math.round(total) + " m");
        } catch (Exception e) {
            Log.d("DFY", "route parse failed: " + e);
        }
    }

    private void step() {
        if (lats.length < 2 || total <= 0 || mock == null || !mock.isActive()) return;
        traveled += speed;
        double d = traveled;
        if (loop) {
            d = d % total;
        } else if (d > total) {
            d = total;
        }
        int i = 1;
        while (i < cum.length - 1 && cum[i] < d) i++;
        double segLen = cum[i] - cum[i - 1];
        double t = segLen <= 0 ? 0 : (d - cum[i - 1]) / segLen;
        double lat = lats[i - 1] + (lats[i] - lats[i - 1]) * t;
        double lng = lngs[i - 1] + (lngs[i] - lngs[i - 1]) * t;
        mock.push(lat, lng, (float) speed);
    }

    private static double dist(double la1, double lo1, double la2, double lo2) {
        double r = 6371000.0;
        double p1 = Math.toRadians(la1), p2 = Math.toRadians(la2);
        double dp = p2 - p1, dl = Math.toRadians(lo2 - lo1);
        double a = Math.sin(dp / 2) * Math.sin(dp / 2)
                + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 2 * r * Math.asin(Math.sqrt(a));
    }

    private Notification buildNotification() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm.getNotificationChannel(CH) == null) {
                NotificationChannel c = new NotificationChannel(CH, "模拟定位", NotificationManager.IMPORTANCE_LOW);
                c.setShowBadge(false);
                nm.createNotificationChannel(c);
            }
        }
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CH)
                : new Notification.Builder(this);
        b.setContentTitle("大肥鱼快跑")
                .setContentText("模拟定位运行中 · 切换 App 也不会停")
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentIntent(pi)
                .setOngoing(true);
        return b.build();
    }

    private void shutdown() {
        if (handler != null) { handler.removeCallbacksAndMessages(null); handler = null; }
        if (thread != null) { thread.quitSafely(); thread = null; }
        if (mock != null) { mock.stop(); mock = null; }
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        shutdown();
        super.onDestroy();
    }
}
