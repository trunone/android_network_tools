package io.github.trunone.network_tools;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Foreground host watcher. Keeps monitoring while the app is in the
 * background and publishes each probe result to the watcher screen.
 */
public class WatcherService extends Service {

    public static final String ACTION_START = "io.github.trunone.network_tools.WATCHER_START";
    public static final String ACTION_STOP = "io.github.trunone.network_tools.WATCHER_STOP";
    public static final String ACTION_LOG = "io.github.trunone.network_tools.WATCHER_LOG";
    public static final String ACTION_STATE = "io.github.trunone.network_tools.WATCHER_STATE";

    public static final String EXTRA_HOST = "host";
    public static final String EXTRA_INTERVAL = "interval";
    public static final String EXTRA_TIMEOUT = "timeout";
    public static final String EXTRA_SOUND = "sound";
    public static final String EXTRA_LINE = "line";
    public static final String EXTRA_RUNNING = "running";

    private static final String CHANNEL_ID = "watcher";
    private static final int NOTIFICATION_ID = 42;

    private static volatile boolean running;
    private static volatile String currentHost = "";
    private static volatile int currentInterval = 5;
    private static volatile int currentTimeout = 1;
    private static volatile boolean currentSound;

    private Thread worker;
    private NotificationManager notificationManager;
    private ToneGenerator tone;

    public static boolean isRunning() {
        return running;
    }

    public static String getHost() {
        return currentHost;
    }

    public static int getInterval() {
        return currentInterval;
    }

    public static int getTimeout() {
        return currentTimeout;
    }

    public static boolean isSoundEnabled() {
        return currentSound;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        notificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.watcher_notification_channel),
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription(getString(R.string.watcher_notification_channel_desc));
            notificationManager.createNotificationChannel(channel);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            return START_NOT_STICKY;
        }
        if (ACTION_STOP.equals(intent.getAction())) {
            stopWatcher();
            return START_NOT_STICKY;
        }
        if (!ACTION_START.equals(intent.getAction())) {
            return START_NOT_STICKY;
        }

        currentHost = intent.getStringExtra(EXTRA_HOST);
        if (currentHost == null) {
            currentHost = "";
        }
        currentInterval = Math.max(2, intent.getIntExtra(EXTRA_INTERVAL, 5));
        currentTimeout = Math.max(1, intent.getIntExtra(EXTRA_TIMEOUT, 1));
        currentSound = intent.getBooleanExtra(EXTRA_SOUND, false);

        running = true;
        WatcherLog.clear();
        try {
            startForeground(NOTIFICATION_ID, buildNotification(
                    getString(R.string.watcher_notification_starting)));
        } catch (Exception e) {
            running = false;
            stopSelf();
            return START_NOT_STICKY;
        }
        broadcastState();
        startWorker();
        return START_NOT_STICKY;
    }

    private void startWorker() {
        stopWorker();
        Thread newWorker = new Thread(() -> {
            SimpleDateFormat format = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);
            String lastState = "";
            while (running && worker == Thread.currentThread()
                    && !Thread.currentThread().isInterrupted()) {
                String result = NetworkUtils.pingOnce(currentHost, currentTimeout);
                String line = format.format(new Date()) + "  " + result;
                WatcherLog.add(line);
                broadcastLine(line);

                String state = result.startsWith("UP") ? "UP"
                        : result.startsWith("DOWN") ? "DOWN" : result;
                if (!state.equals(lastState)) {
                    lastState = state;
                    updateNotification(state + " — " + currentHost);
                    if ("DOWN".equals(state) && currentSound) {
                        beep();
                    }
                }

                try {
                    Thread.sleep(currentInterval * 1000L);
                } catch (InterruptedException e) {
                    break;
                }
            }
            if (running && worker == Thread.currentThread()) {
                running = false;
                broadcastState();
            }
        }, "watcher");
        worker = newWorker;
        newWorker.start();
    }

    private void stopWorker() {
        if (worker != null) {
            worker.interrupt();
            worker = null;
        }
    }

    private void stopWatcher() {
        running = false;
        stopWorker();
        broadcastState();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private Notification buildNotification(String status) {
        Intent openApp = new Intent(this, MainActivity.class);
        PendingIntent contentIntent = PendingIntent.getActivity(
                this, 0, openApp,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stop = new Intent(this, WatcherService.class).setAction(ACTION_STOP);
        PendingIntent stopIntent = PendingIntent.getService(
                this, 1, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_watch)
                .setContentTitle(getString(R.string.watcher_notification_title, currentHost))
                .setContentText(status)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(contentIntent)
                .addAction(R.drawable.ic_notification_watch,
                        getString(R.string.watcher_notification_stop), stopIntent)
                .build();
    }

    private void updateNotification(String status) {
        if (notificationManager == null) {
            return;
        }
        try {
            notificationManager.notify(NOTIFICATION_ID, buildNotification(status));
        } catch (SecurityException ignored) {
            // Notification permission was denied; the service still runs.
        }
    }

    private void beep() {
        try {
            if (tone == null) {
                tone = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80);
            }
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 250);
        } catch (Exception ignored) {
            // Audio may be unavailable; monitoring continues.
        }
    }

    private void broadcastLine(String line) {
        Intent intent = new Intent(ACTION_LOG)
                .setPackage(getPackageName())
                .putExtra(EXTRA_LINE, line);
        sendBroadcast(intent);
    }

    private void broadcastState() {
        Intent intent = new Intent(ACTION_STATE)
                .setPackage(getPackageName())
                .putExtra(EXTRA_RUNNING, running)
                .putExtra(EXTRA_HOST, currentHost);
        sendBroadcast(intent);
    }

    @Override
    public void onDestroy() {
        running = false;
        stopWorker();
        broadcastState();
        if (tone != null) {
            tone.release();
            tone = null;
        }
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
