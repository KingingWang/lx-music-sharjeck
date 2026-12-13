package app.lxmusic.sharjeck;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class RegistrationReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !SharjeckRegistrar.ACTION_REGISTER_REQUIRE.equals(intent.getAction())) {
            return;
        }
        if (intent.getLongExtra("category", -1L) == SharjeckRegistrar.CATEGORY_MUSIC) {
            SharjeckRegistrar.register(context);
        }
    }
}
