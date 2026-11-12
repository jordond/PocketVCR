package app.bekindrewind.core.platform.launch

import android.content.Intent

fun Intent?.launchSwitches(): LaunchSwitches = LaunchSwitches.of { key -> this?.getBooleanExtra(key, false) == true }
