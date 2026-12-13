package app.lxmusic.sharjeck;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.List;

/** Clicks LX Music's own "enter player" button once after a voice search. */
public final class PlaybackPageAccessibilityService extends AccessibilityService {
    private static final String TAG = "PlaybackPageService";
    private static final String ENTER_PLAYER_LABEL = "进入播放页";
    private static final String SETTINGS_LABEL = "设置";
    private static final long RETRY_DELAY_MS = 250L;
    private static final PlaybackPageRequest REQUEST = new PlaybackPageRequest();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable attempt = new Runnable() {
        @Override
        public void run() {
            attemptOpen();
        }
    };

    static void requestOpen() {
        REQUEST.request();
        PlaybackPageAccessibilityService service = ServiceHolder.instance;
        if (service != null) {
            service.scheduleAttempt(0L);
        }
    }

    static void cancelOpen() {
        REQUEST.complete();
        PlaybackPageAccessibilityService service = ServiceHolder.instance;
        if (service != null) {
            service.handler.removeCallbacks(service.attempt);
        }
    }

    /** Returns null until the first foreground window has been observed. */
    static Boolean isLxMusicInForeground() {
        PlaybackPageAccessibilityService service = ServiceHolder.instance;
        if (service != null) {
            service.updateFocusedApplicationPackage();
        }
        String foregroundPackage = ServiceHolder.foregroundPackage;
        Log.i(TAG, "Foreground package for music command: " + foregroundPackage);
        return foregroundPackage == null
                ? null
                : LxMusicSchemes.LX_MUSIC_PACKAGE.equals(foregroundPackage);
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        ServiceHolder.instance = this;
        updateFocusedApplicationPackage();
        if (REQUEST.isPending()) {
            scheduleAttempt(0L);
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            updateFocusedApplicationPackage();
        }
        if (REQUEST.isPending()
                && event.getPackageName() != null
                && LxMusicSchemes.LX_MUSIC_PACKAGE.contentEquals(event.getPackageName())) {
            scheduleAttempt(0L);
        }
    }

    @Override
    public void onInterrupt() {
        // Nothing to resume: a pending request has its own short expiry time.
    }

    @Override
    public void onDestroy() {
        ServiceHolder.instance = null;
        ServiceHolder.foregroundPackage = null;
        REQUEST.complete();
        handler.removeCallbacks(attempt);
        super.onDestroy();
    }

    /** System overlays can emit window events without becoming the foreground app. */
    private void updateFocusedApplicationPackage() {
        List<AccessibilityWindowInfo> windows = getWindows();
        boolean focusedApplicationSeen = false;
        if (windows != null) {
            for (AccessibilityWindowInfo window : windows) {
                if (window == null) {
                    continue;
                }
                try {
                    if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION
                            || !window.isFocused()) {
                        continue;
                    }
                    focusedApplicationSeen = true;
                    AccessibilityNodeInfo root = window.getRoot();
                    if (root == null) {
                        continue;
                    }
                    try {
                        updateForegroundPackage(root.getPackageName());
                    } finally {
                        root.recycle();
                    }
                } finally {
                    window.recycle();
                }
            }
        }
        if (!focusedApplicationSeen) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null) {
                try {
                    updateForegroundPackage(root.getPackageName());
                } finally {
                    root.recycle();
                }
            }
        }
    }

    private static void updateForegroundPackage(CharSequence packageName) {
        if (packageName != null
                && !SharjeckRegistrar.SHARJECK_PACKAGE.contentEquals(packageName)) {
            ServiceHolder.foregroundPackage = packageName.toString();
            Log.i(TAG, "Foreground window package: " + packageName);
        }
    }

    private void scheduleAttempt(long delayMs) {
        handler.removeCallbacks(attempt);
        handler.postDelayed(attempt, delayMs);
    }

    private void attemptOpen() {
        if (!REQUEST.isPending()) {
            return;
        }
        AccessibilityNodeInfo root = getRootInActiveWindow();
        try {
            if (root != null
                    && LxMusicSchemes.LX_MUSIC_PACKAGE.equals(root.getPackageName())
                    && (clickEnterPlayer(root) || clickMiniPlayer(root))) {
                REQUEST.complete();
                Log.i(TAG, "Opened LX Music playback page after a voice search");
                return;
            }
        } finally {
            if (root != null) {
                root.recycle();
            }
        }
        if (REQUEST.isPending()) {
            scheduleAttempt(RETRY_DELAY_MS);
        }
    }

    private static boolean clickEnterPlayer(AccessibilityNodeInfo root) {
        List<AccessibilityNodeInfo> matches = root.findAccessibilityNodeInfosByText(
                ENTER_PLAYER_LABEL
        );
        for (AccessibilityNodeInfo match : matches) {
            try {
                if (clickSelfOrParent(match)) {
                    return true;
                }
            } finally {
                match.recycle();
            }
        }
        return false;
    }

    /** On non-home screens, the current-song button next to Settings opens the same player. */
    private static boolean clickMiniPlayer(AccessibilityNodeInfo root) {
        List<AccessibilityNodeInfo> matches = root.findAccessibilityNodeInfosByText(SETTINGS_LABEL);
        for (AccessibilityNodeInfo match : matches) {
            try {
                AccessibilityNodeInfo settings = clickableSelfOrParent(match, SETTINGS_LABEL);
                if (settings == null) {
                    continue;
                }
                try {
                    AccessibilityNodeInfo parent = settings.getParent();
                    if (parent == null) {
                        continue;
                    }
                    try {
                        boolean foundSettings = false;
                        for (int i = 0; i < parent.getChildCount(); i++) {
                            AccessibilityNodeInfo child = parent.getChild(i);
                            if (child == null) {
                                continue;
                            }
                            try {
                                CharSequence label = child.getContentDescription();
                                if (!foundSettings) {
                                    foundSettings = child.equals(settings);
                                } else if (child.isClickable()
                                        && child.isEnabled()
                                        && label != null
                                        && label.length() > 0) {
                                    return child.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                                }
                            } finally {
                                child.recycle();
                            }
                        }
                    } finally {
                        parent.recycle();
                    }
                } finally {
                    if (settings != match) {
                        settings.recycle();
                    }
                }
            } finally {
                match.recycle();
            }
        }
        return false;
    }

    private static AccessibilityNodeInfo clickableSelfOrParent(
            AccessibilityNodeInfo node,
            String label
    ) {
        CharSequence nodeLabel = node.getContentDescription();
        if (node.isClickable() && nodeLabel != null && label.contentEquals(nodeLabel)) {
            return node;
        }
        AccessibilityNodeInfo parent = node.getParent();
        if (parent == null) {
            return null;
        }
        CharSequence parentLabel = parent.getContentDescription();
        if (parent.isClickable() && parentLabel != null && label.contentEquals(parentLabel)) {
            return parent;
        }
        parent.recycle();
        return null;
    }

    private static boolean clickSelfOrParent(AccessibilityNodeInfo node) {
        if (node.isClickable() && node.isEnabled()) {
            return node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        }
        AccessibilityNodeInfo parent = node.getParent();
        if (parent == null) {
            return false;
        }
        try {
            return parent.isClickable()
                    && parent.isEnabled()
                    && parent.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        } finally {
            parent.recycle();
        }
    }

    private static final class ServiceHolder {
        private static volatile PlaybackPageAccessibilityService instance;
        private static volatile String foregroundPackage;
    }
}
