package com.optiiphone.app.core;

import android.Manifest;
import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Process;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

/**
 * Audita as permissões enxutas e seguras (compatíveis com Google Play Protect)
 * e abre as telas exatas do Samsung One UI para configuração em 1 toque.
 */
public final class PermissionAuditor {

    public static final class Status {
        public final boolean writeSecureSettings;
        public final boolean usageStatsAccess;
        public final boolean notificationsGranted;

        public Status(
                boolean writeSecureSettings,
                boolean usageStatsAccess,
                boolean notificationsGranted) {
            this.writeSecureSettings = writeSecureSettings;
            this.usageStatsAccess = usageStatsAccess;
            this.notificationsGranted = notificationsGranted;
        }

        public int grantedCount() {
            int c = 0;
            if (writeSecureSettings) c++;
            if (usageStatsAccess) c++;
            if (notificationsGranted) c++;
            return c;
        }

        public int totalCount() {
            return 3;
        }

        public boolean canAutoToggleDev() {
            return writeSecureSettings;
        }
    }

    private PermissionAuditor() {
    }

    @NonNull
    public static Status audit(@NonNull Context context) {
        return new Status(
                SamsungDevController.hasWriteSecureSettings(context),
                hasUsageStatsPermission(context),
                hasNotificationPermission(context)
        );
    }

    public static boolean hasUsageStatsPermission(@NonNull Context context) {
        AppOpsManager appOps = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
        if (appOps == null) {
            return false;
        }
        int mode;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            mode = appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.getPackageName());
        } else {
            //noinspection deprecation
            mode = appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.getPackageName());
        }
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    public static boolean hasNotificationPermission(@NonNull Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    @NonNull
    public static Intent buildUsageStatsIntent() {
        return new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
    }

    @NonNull
    public static Intent buildDeveloperOptionsIntent() {
        return new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
    }

    @NonNull
    public static Intent buildAboutPhoneIntent() {
        return new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS);
    }

    @NonNull
    public static Intent buildAppDetailsIntent(@NonNull Context context, @NonNull String packageName) {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.parse("package:" + packageName));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return intent;
    }
}
