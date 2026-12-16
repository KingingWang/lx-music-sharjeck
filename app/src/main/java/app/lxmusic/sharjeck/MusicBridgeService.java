package app.lxmusic.sharjeck;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

/** Receives Sharjeck music commands and forwards them to LX Music's public Scheme URL API. */
public final class MusicBridgeService extends Service {
    private static final String TAG = "MusicBridgeService";
    private static final String CHANNEL_ID = "music_bridge";
    private static final int NOTIFICATION_ID = 1001;
    private static final long COLD_SEARCH_DELAY_MS = 8_000L;
    private static final long IDLE_STOP_MS = 2_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingForward;
    private long lxReadyNotBefore;
    private final Runnable idleStop = new Runnable() {
        @Override
        public void run() {
            stopForeground(true);
            stopSelf();
        }
    };

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForegroundCompat();
        handler.removeCallbacks(idleStop);
        cancelPendingForward();
        PlaybackPageAccessibilityService.cancelOpen();
        long dispatchDelay = 0L;
        if (intent != null && SharjeckRegistrar.ACTION_MUSIC.equals(intent.getAction())) {
            dispatchDelay = dispatch(intent);
        }
        handler.postDelayed(idleStop, dispatchDelay + IDLE_STOP_MS);
        return START_NOT_STICKY;
    }

    private long dispatch(Intent intent) {
        try {
            Bundle extras = intent.getExtras();
            if (extras == null) {
                return 0L;
            }
            MusicCommand command = MusicCommandParser.parse(
                    extras.getString("common"),
                    extras.getString("keyword"),
                    extras.getString("singerName"),
                    extras.getString("songName"),
                    extras.getString("action")
            );
            if (command.getType() == MusicCommand.Type.UNSUPPORTED) {
                Log.w(TAG, "Ignored an unsupported or empty music command");
                return 0L;
            }

            boolean singerRadio = command.isSingerOnly() && isSingerRadioSupported();
            String scheme = singerRadio
                    ? LxMusicSchemes.singerRadio(command.getSingerName())
                    : LxMusicSchemes.forCommand(command);
            boolean openPlaybackPage = command.getType() == MusicCommand.Type.SEARCH
                    && !singerRadio
                    && !isLxMusicInForeground();
            long delay = command.getType() == MusicCommand.Type.SEARCH ? launchForSearch() : 0L;
            Intent target = createLxIntent(scheme);
            pendingForward = new Runnable() {
                @Override
                public void run() {
                    pendingForward = null;
                    forward(target, command.getType(), singerRadio, openPlaybackPage);
                }
            };
            handler.postDelayed(pendingForward, delay);
            return delay;
        } catch (ActivityNotFoundException error) {
            Log.e(TAG, "LX Music is not installed or does not accept Scheme URLs", error);
        } catch (RuntimeException error) {
            Log.e(TAG, "Unable to forward music command", error);
        }
        return 0L;
    }

    private long launchForSearch() {
        long remainingDelay = lxReadyNotBefore - SystemClock.elapsedRealtime();
        if (remainingDelay > 0L) {
            return remainingDelay;
        }
        if (isLxMusicRunning()) {
            return 0L;
        }
        Intent launchIntent = getPackageManager().getLaunchIntentForPackage(
                LxMusicSchemes.LX_MUSIC_PACKAGE
        );
        if (launchIntent == null) {
            throw new ActivityNotFoundException("LX Music launcher activity is unavailable");
        }
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(launchIntent);
        lxReadyNotBefore = SystemClock.elapsedRealtime() + COLD_SEARCH_DELAY_MS;
        Log.i(TAG, "Launched LX Music before a cold-start search");
        return COLD_SEARCH_DELAY_MS;
    }

    private boolean isLxMusicRunning() {
        ActivityManager manager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        if (manager == null) {
            return false;
        }
        java.util.List<ActivityManager.RunningAppProcessInfo> processes = manager.getRunningAppProcesses();
        if (processes == null) {
            return false;
        }
        for (ActivityManager.RunningAppProcessInfo process : processes) {
            if (LxMusicSchemes.LX_MUSIC_PACKAGE.equals(process.processName)) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("deprecation")
    private boolean isSingerRadioSupported() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(LxMusicSchemes.LX_MUSIC_PACKAGE, 0);
            long versionCode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? info.getLongVersionCode()
                    : info.versionCode;
            return LxMusicSchemes.supportsSingerRadio(versionCode);
        } catch (PackageManager.NameNotFoundException error) {
            return false;
        }
    }

    private boolean isLxMusicInForeground() {
        Boolean accessibilityResult = PlaybackPageAccessibilityService.isLxMusicInForeground();
        if (accessibilityResult != null) {
            return accessibilityResult;
        }
        ActivityManager manager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        if (manager == null) {
            return false;
        }
        java.util.List<ActivityManager.RunningAppProcessInfo> processes = manager.getRunningAppProcesses();
        if (processes == null) {
            return false;
        }
        for (ActivityManager.RunningAppProcessInfo process : processes) {
            if (LxMusicSchemes.LX_MUSIC_PACKAGE.equals(process.processName)) {
                return process.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND;
            }
        }
        return false;
    }

    private static Intent createLxIntent(String scheme) {
        Intent target = new Intent(Intent.ACTION_VIEW, Uri.parse(scheme));
        target.setPackage(LxMusicSchemes.LX_MUSIC_PACKAGE);
        target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return target;
    }

    private void forward(
            Intent target,
            MusicCommand.Type type,
            boolean singerRadio,
            boolean openPlaybackPage
    ) {
        try {
            startActivity(target);
            Log.i(TAG, "Forwarded music command type " + type
                    + (singerRadio ? " via singer radio" : "")
                    + ", requestPlaybackPage=" + openPlaybackPage);
            if (openPlaybackPage) {
                PlaybackPageAccessibilityService.requestOpen();
            }
        } catch (ActivityNotFoundException error) {
            Log.e(TAG, "LX Music is not installed or does not accept Scheme URLs", error);
        } catch (RuntimeException error) {
            Log.e(TAG, "Unable to forward music command", error);
        }
    }

    private void cancelPendingForward() {
        if (pendingForward != null) {
            handler.removeCallbacks(pendingForward);
            pendingForward = null;
        }
    }

    private void startForegroundCompat() {
        try {
            Notification.Builder builder;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                if (manager != null) {
                    manager.createNotificationChannel(new NotificationChannel(
                            CHANNEL_ID,
                            getString(R.string.notification_channel),
                            NotificationManager.IMPORTANCE_LOW
                    ));
                }
                builder = new Notification.Builder(this, CHANNEL_ID);
            } else {
                builder = new Notification.Builder(this);
            }
            Notification notification = builder
                    .setContentTitle(getString(R.string.notification_text))
                    .setSmallIcon(R.drawable.ic_music)
                    .setOngoing(true)
                    .setShowWhen(false)
                    .build();
            startForeground(NOTIFICATION_ID, notification);
        } catch (RuntimeException error) {
            Log.e(TAG, "Unable to show the transient service notification", error);
        }
    }

    @Override
    public void onDestroy() {
        cancelPendingForward();
        handler.removeCallbacks(idleStop);
        stopForeground(true);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
