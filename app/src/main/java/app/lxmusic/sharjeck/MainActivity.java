package app.lxmusic.sharjeck;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.TextView;

public final class MainActivity extends Activity {
    private TextView statusView;
    private TextView accessibilityStatusView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        statusView = findViewById(R.id.status);
        accessibilityStatusView = findViewById(R.id.accessibility_status);
        Button registerButton = findViewById(R.id.register_button);
        Button openLxButton = findViewById(R.id.open_lx_button);
        Button accessibilityButton = findViewById(R.id.accessibility_button);
        registerButton.setOnClickListener(view -> register());
        openLxButton.setOnClickListener(view -> openLxMusic());
        accessibilityButton.setOnClickListener(view -> openAccessibilitySettings());
        register();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateInstallationStatus();
        updateAccessibilityStatus();
    }

    private void register() {
        boolean sent = SharjeckRegistrar.register(this);
        statusView.setText(sent ? R.string.registration_sent : R.string.registration_failed);
    }

    private void updateInstallationStatus() {
        if (!SharjeckRegistrar.isSharjeckInstalled(this)) {
            statusView.setText(R.string.sharjeck_not_installed);
        } else if (!isLxMusicInstalled()) {
            statusView.setText(R.string.lx_not_installed);
        }
    }

    private boolean isLxMusicInstalled() {
        try {
            getPackageManager().getPackageInfo(LxMusicSchemes.LX_MUSIC_PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException notInstalled) {
            return false;
        }
    }

    private void openLxMusic() {
        Intent launchIntent = getPackageManager().getLaunchIntentForPackage(LxMusicSchemes.LX_MUSIC_PACKAGE);
        if (launchIntent == null) {
            statusView.setText(R.string.lx_not_installed);
            return;
        }
        try {
            startActivity(launchIntent);
        } catch (ActivityNotFoundException error) {
            statusView.setText(R.string.lx_not_installed);
        }
    }

    private void openAccessibilitySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (ActivityNotFoundException error) {
            accessibilityStatusView.setText(R.string.accessibility_settings_unavailable);
        }
    }

    private void updateAccessibilityStatus() {
        accessibilityStatusView.setText(isPlaybackPageServiceEnabled()
                ? R.string.auto_player_enabled
                : R.string.auto_player_disabled);
    }

    private boolean isPlaybackPageServiceEnabled() {
        String enabledServices = Settings.Secure.getString(
                getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        );
        if (enabledServices == null) {
            return false;
        }
        String expected = new ComponentName(
                this,
                PlaybackPageAccessibilityService.class
        ).flattenToString();
        TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':');
        splitter.setString(enabledServices);
        for (String service : splitter) {
            if (expected.equals(service)) {
                return true;
            }
        }
        return false;
    }
}
