package sk.bambuwidget;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

import org.json.JSONArray;
import org.json.JSONObject;

/** Keeps {@link WatchServer} reachable for the Garmin watch face while the app is in the background. */
public class WatchService extends Service {
    private static final int ID = 2;
    private static final String CHANNEL = "watch";
    private WatchServer server;

    /** Starts or stops the service according to the setting. Safe to call at any time. */
    static void apply(Context c) {
        Intent i = new Intent(c, WatchService.class);
        if (!Store.watch(c)) { c.stopService(i); return; }
        try {
            if (Build.VERSION.SDK_INT >= 26) Context.class.getMethod("startForegroundService", Intent.class).invoke(c, i);
            else c.startService(i);
        } catch (Exception ignored) {
            // Android refused a start from the background; the next app start or reboot tries again.
        }
    }

    @Override
    public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        try {
            startForeground(ID, notification());
        } catch (RuntimeException e) {
            // Restarted by Android while foreground services are not allowed; opening the app starts it again.
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!Store.watch(this)) { stopSelf(); return START_NOT_STICKY; }
        if (server == null) {
            final Context c = getApplicationContext();
            WatchServer s = new WatchServer(new WatchServer.Source() {
                @Override
                public String json() {
                    Store.setWatchReadAt(c, System.currentTimeMillis());
                    return payload(c);
                }
            }, WatchServer.PORT);
            try { s.start(); server = s; } catch (Exception e) { stopSelf(); return START_NOT_STICKY; }
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        if (server != null) server.stop();
        server = null;
        super.onDestroy();
    }

    /**
     * What the watch reads: v = format, s = style (A / B), t = time of the data (s), m = update interval (min),
     * p = printers: n = name, c = color, l = state, q = percent, e = end time (s, 0 = none).
     */
    static String payload(Context c) {
        try {
            JSONArray out = new JSONArray();
            JSONArray ps = Store.watchPrinters(c);
            for (int i = 0; i < ps.length() && out.length() < Store.WATCH_MAX; i++) {
                JSONObject p = ps.getJSONObject(i);
                if (!Store.watchShown(c, p.optString("serial"))) continue;
                out.put(new JSONObject().put("n", Store.watchName(c, p)).put("c", p.optString("color", Fetcher.GREY))
                        .put("l", p.optString("label")).put("q", p.optInt("percent", 0)).put("e", p.optLong("endsAt", 0) / 1000L));
            }
            return new JSONObject().put("v", 1).put("s", Store.watchStyle(c)).put("t", Store.updatedAt(c) / 1000L)
                    .put("m", Store.interval(c)).put("p", out).toString();
        } catch (Exception e) {
            return "{}";
        }
    }

    private Notification notification() {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(this)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("Garmin watch face")
                .setContentText("Printers are available to the watch")
                .setOngoing(true)
                .setShowWhen(false)
                .setPriority(Notification.PRIORITY_MIN)
                .setContentIntent(open);
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                Class<?> ch = Class.forName("android.app.NotificationChannel");
                Object channel = ch.getConstructor(String.class, CharSequence.class, int.class)
                        .newInstance(CHANNEL, "Garmin watch face", 1 /* IMPORTANCE_MIN */);
                ch.getMethod("setShowBadge", boolean.class).invoke(channel, false);
                NotificationManager.class.getMethod("createNotificationChannel", ch)
                        .invoke(getSystemService(Context.NOTIFICATION_SERVICE), channel);
                Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, CHANNEL);
            } catch (Exception ignored) { }
        }
        return b.build();
    }
}
