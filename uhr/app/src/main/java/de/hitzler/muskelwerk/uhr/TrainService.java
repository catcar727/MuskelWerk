package de.hitzler.muskelwerk.uhr;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;

import org.json.JSONObject;

/** Läuft während des Trainings: misst den Puls und überwacht die Pause (Vibration auch bei dunklem Display). */
public class TrainService extends Service implements SensorEventListener {
    interface Listener { void onUpdate(); }
    static Listener listener;
    static volatile boolean running = false;
    static volatile int hr = 0;

    private final Handler h = new Handler(Looper.getMainLooper());
    private SensorManager sm;
    private PowerManager.WakeLock wl;
    private boolean warned = false;
    private long lastRestEnd = 0, lastSave = 0;

    static boolean hrAllowed(Context c) {
        String p = Build.VERSION.SDK_INT >= 36 ? "android.permission.health.READ_HEART_RATE" : Manifest.permission.BODY_SENSORS;
        return c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    static void start(Context c) {
        try { c.startForegroundService(new Intent(c, TrainService.class)); } catch (Exception ignored) {}
    }

    static void stop(Context c) {
        c.stopService(new Intent(c, TrainService.class));
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (running) return START_STICKY;
        running = true;
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("training", "Training", NotificationManager.IMPORTANCE_LOW));
        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "training")
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("Training läuft")
                .setContentText("GoRilla MuskelWerk")
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
        boolean hrOk = hrAllowed(this);
        try {
            if (Build.VERSION.SDK_INT >= 34)
                startForeground(7, n, hrOk ? ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH : ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(7, n);
        } catch (Exception e) {
            try { startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); } catch (Exception ignored) {}
        }
        PowerManager pm = getSystemService(PowerManager.class);
        wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "gorilla:training");
        wl.acquire(3 * 60 * 60 * 1000L);
        if (hrOk) {
            sm = getSystemService(SensorManager.class);
            Sensor s = sm.getDefaultSensor(Sensor.TYPE_HEART_RATE);
            if (s != null) sm.registerListener(this, s, SensorManager.SENSOR_DELAY_NORMAL);
        }
        h.post(tick);
        return START_STICKY;
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            long end = Store.restEnd(TrainService.this);
            long now = System.currentTimeMillis();
            if (end != lastRestEnd) { lastRestEnd = end; warned = false; }
            if (end > 0) {
                long left = end - now;
                if (!warned && left <= 10_000 && left > 0) { warned = true; vibrate(new long[]{0, 120}); }
                if (left <= 0) {
                    vibrate(new long[]{0, 350, 150, 350, 150, 600});
                    Store.clearRest(TrainService.this);
                    lastRestEnd = 0;
                }
            }
            if (listener != null) listener.onUpdate();
            h.postDelayed(this, 250);
        }
    };

    private void vibrate(long[] pattern) {
        try {
            Vibrator v = getSystemService(Vibrator.class);
            v.vibrate(VibrationEffect.createWaveform(pattern, -1));
        } catch (Exception ignored) {}
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        int v = Math.round(e.values[0]);
        if (v <= 0) return;
        hr = v;
        long now = System.currentTimeMillis();
        if (now - lastSave > 5000) {
            lastSave = now;
            JSONObject a = Store.active(this);
            if (a != null) {
                try {
                    a.put("hrSum", a.optDouble("hrSum", 0) + v);
                    a.put("hrN", a.optInt("hrN", 0) + 1);
                    a.put("hrMax", Math.max(a.optInt("hrMax", 0), v));
                    a.put("hr", v);
                    Store.saveActive(this, a);
                } catch (Exception ignored) {}
            }
        }
    }

    @Override public void onAccuracyChanged(Sensor s, int a) {}

    @Override
    public void onDestroy() {
        running = false;
        hr = 0;
        h.removeCallbacksAndMessages(null);
        if (sm != null) sm.unregisterListener(this);
        if (wl != null && wl.isHeld()) wl.release();
        super.onDestroy();
    }
}
