package com.dafeiyu.kuairun;

import android.content.Context;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationManager;
import android.os.SystemClock;
import android.util.Log;

/**
 * 系统级模拟定位：通过 LocationManager 的测试提供者注入坐标。
 * 需要用户在「开发者选项 → 选择模拟位置信息应用」里选中本应用。
 */
public class MockLocation {

    private final LocationManager lm;
    private boolean active = false;
    private boolean gpsInjected = false;

    public MockLocation(Context c) {
        lm = (LocationManager) c.getApplicationContext().getSystemService(Context.LOCATION_SERVICE);
    }

    public boolean start() { return start(false) == null; }

    /** gentle=true 时只注入网络定位，保留真实 GPS 可用 */
    /** 返回 null 表示成功，否则返回失败原因 */
    public String start(boolean gentle) {
        if (active) return null;
        try {
            gpsInjected = !gentle;
            if (!gentle) addProvider(LocationManager.GPS_PROVIDER);
            addProvider(LocationManager.NETWORK_PROVIDER);
            active = true;
            Log.d("DFY", "mock location started");
            return null;
        } catch (SecurityException e) {
            Log.d("DFY", "mock location not allowed: " + e);
            active = false;
            String m = String.valueOf(e.getMessage());
            if (m.contains("AppOps") || m.contains("mock")) {
                return "系统拒绝了模拟定位权限：请在 开发者选项 → 选择模拟位置信息应用 里选中「大肥鱼快跑」，然后完全退出本应用重开";
            }
            if (m.toLowerCase().contains("location")) {
                return "缺少定位权限：请到 设置 → 应用 → 大肥鱼快跑 → 权限 里允许定位（精确位置）";
            }
            return "无法启用模拟定位：" + m;
        } catch (Exception e) {
            Log.d("DFY", "mock location failed: " + e);
            active = false;
            return "无法启用模拟定位：" + e;
        }
    }

    private void addProvider(String name) {
        try {
            lm.removeTestProvider(name);
        } catch (Exception ignored) { }
        lm.addTestProvider(name, false, true, false, false, true, true, true,
                Criteria.POWER_LOW, Criteria.ACCURACY_FINE);
        lm.setTestProviderEnabled(name, true);
    }

    public void push(double lat, double lng, float speed) {
        if (!active) return;
        try {
            if (gpsInjected) set(LocationManager.GPS_PROVIDER, lat, lng, speed);
            set(LocationManager.NETWORK_PROVIDER, lat, lng, speed);
        } catch (Exception e) {
            Log.d("DFY", "push failed: " + e);
        }
    }

    private void set(String provider, double lat, double lng, float speed) {
        Location loc = new Location(provider);
        loc.setLatitude(lat);
        loc.setLongitude(lng);
        loc.setAltitude(20);
        loc.setAccuracy(3f);
        loc.setSpeed(speed);
        loc.setBearing(0f);
        loc.setTime(System.currentTimeMillis());
        loc.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            loc.setVerticalAccuracyMeters(3f);
            loc.setSpeedAccuracyMetersPerSecond(0.5f);
            loc.setBearingAccuracyDegrees(1f);
        }
        lm.setTestProviderLocation(provider, loc);
    }

    public void stop() {
        if (!active) return;
        try {
            lm.setTestProviderEnabled(LocationManager.GPS_PROVIDER, false);
            lm.removeTestProvider(LocationManager.GPS_PROVIDER);
        } catch (Exception ignored) { }
        try {
            lm.setTestProviderEnabled(LocationManager.NETWORK_PROVIDER, false);
            lm.removeTestProvider(LocationManager.NETWORK_PROVIDER);
        } catch (Exception ignored) { }
        active = false;
        Log.d("DFY", "mock location stopped");
    }

    public boolean isActive() {
        return active;
    }
}
