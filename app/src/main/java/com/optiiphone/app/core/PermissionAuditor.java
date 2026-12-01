package com.optiiphone.app.core;

import android.Manifest;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Process;
import android.provider.Settings;
import android.view.accessibility.AccessibilityManager;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import java.util.List;

/**
 * Audita todas as permissões necessárias para operação autônoma no Samsung
 * e abre as telas exatas do sistema para concessão em 1 toque.
 */
public final class PermissionAuditor {

    public static final class Status {
        public final boolean writeSecureSettings;
        public final boolean allFilesAccess;
        public final boolean usageStatsAccess;
        public final boolean writeSystemSettings;
        public final boolean accessibilityServiceActive;
        public final boolean notificationsGranted;

        public Status(
                boolean writeSecureSettings,
                boolean allFilesAccess,
                boolean usageStatsAccess,
                boolean writeSystemSettings,
                boolean accessibilityServiceActive,
                boolean notificationsGranted) {
            this.writeSecureSettings = writeSecureSettings;
            this.allFilesAccess = allFilesAccess;
            this.usageStatsAccess = usageStatsAccess;
            this.writeSystemSettings = writeSystemSettings;
            this.accessibilityServiceActive = accessibilityServiceActive;
            this.notificationsGranted = notificationsGranted;
        }

        public int grantedCount() {
            int c = 0;
            if (writeSecureSettings) c++;
            if (allFilesAccess) c++;
            if (usageStatsAccess) c++;
            if (writeSystemSettings) c++;
            if (accessibilityServiceActive) c++;
            if (notificationsGranted) c++;
            return c;
        }

        public int totalCount() {
            return 6;
        }

        public boolean canAutoToggleDev() {
            return writeSecureSettings || accessibilityServiceActive;
        }
    }

    private PermissionAuditor() {
    }

    @NonNull
    public static Status audit(@NonNull Context context) {
        return new Status(
                SamsungDevController.hasWriteSecureSettings(context),
                hasAllFilesAccess(context),
                hasUsageStatsPermission(context),
                Settings.System.canWrite(context),
                isAccessibilityServiceEnabled(context),
                hasNotificationPermission(context)
        );
    }

    public static boolean hasAllFilesAccess(@NonNull Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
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

    public static boolean isAccessibilityServiceEnabled(@NonNull Context context) {
        AccessibilityManager am = (AccessibilityManager) context.getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am == null) {
            return false;
        }
        List<AccessibilityServiceInfo> enabled = am.getEnabledAccessibilityServiceList(
                AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
        String pkg = context.getPackageName();
        for (AccessibilityServiceInfo info : enabled) {
            if (info.getId() != null && info.getId().contains(pkg)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasNotificationPermission(@NonNull Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    @NonNull
    public static Intent buildAllFilesSettingsIntent(@NonNull Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
            intent.setData(Uri.parse("package:" + context.getPackageName()));
            return intent;
        }
        return buildAppDetailsIntent(context, context.getPackageName());
    }

    @NonNull
    public static Intent buildUsageStatsIntent() {
        return new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
    }

    @NonNull
    public static Intent buildWriteSettingsIntent(@NonNull Context context) {
        Intent intent = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS);
        intent.setData(Uri.parse("package:" + context.getPackageName()));
        return intent;
    }

    @NonNull
    public static Intent buildAccessibilitySettingsIntent() {
        return new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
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
