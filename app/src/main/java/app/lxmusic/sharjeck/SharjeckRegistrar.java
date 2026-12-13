package app.lxmusic.sharjeck;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

/** Implements the public AIOpen registration protocol without bundling Sharjeck code. */
public final class SharjeckRegistrar {
    public static final String SHARJECK_PACKAGE = "com.peasun.aispeech";
    public static final String ACTION_REGISTER = "com.peasun.aispeech.action.app.register";
    public static final String ACTION_REGISTER_REQUIRE = "com.peasun.aispeech.action.app.register.require";
    public static final String ACTION_MUSIC = "com.peasun.aispeech.action.music";
    public static final long CATEGORY_MUSIC = 0x20L;

    private static final String TAG = "SharjeckRegistrar";

    private SharjeckRegistrar() {
    }

    public static boolean register(Context context) {
        Context appContext = context.getApplicationContext();
        Intent intent = new Intent(ACTION_REGISTER);
        intent.setPackage(SHARJECK_PACKAGE);
        intent.putExtra("package_name", appContext.getPackageName());
        intent.putExtra("api_package", appContext.getPackageName());
        intent.putExtra("category", CATEGORY_MUSIC);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(intent);
            } else {
                appContext.startService(intent);
            }
            Log.i(TAG, "Music registration request sent");
            return true;
        } catch (RuntimeException error) {
            Log.e(TAG, "Unable to send music registration request", error);
            return false;
        }
    }

    public static boolean isSharjeckInstalled(Context context) {
        try {
            context.getPackageManager().getPackageInfo(SHARJECK_PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException notInstalled) {
            return false;
        }
    }
}
