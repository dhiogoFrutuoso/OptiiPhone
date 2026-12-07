package com.optiiphone.app.core;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.PowerManager;
import android.os.Process;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.optiiphone.app.shizuku.ShizukuBridge;

import java.util.ArrayList;
import java.util.List;

/**
 * Audita todas as permissões necessárias para otimização profunda real
 * e constrói intents exatos das telas do Android / Samsung One UI.
 */
public final class PermissionAuditor {

    public enum PermissionType {
        ALL_FILES_ACCESS,
        USAGE_STATS,
        NOTIFICATIONS,
        BATTERY_UNRESTRICTED,
        WRITE_SECURE_SETTINGS,
        SHIZUKU_POWER_USER
    }

    public static final class PermissionItem {
        public final PermissionType type;
        public final String title;
        public final String description;
        public final boolean granted;
        public final boolean essentialForDeepClean;

        public PermissionItem(
                @NonNull PermissionType type,
                @NonNull String title,
                @NonNull String description,
                boolean granted,
                boolean essentialForDeepClean) {
            this.type = type;
            this.title = title;
            this.description = description;
            this.granted = granted;
            this.essentialForDeepClean = essentialForDeepClean;
        }
    }

    public static final class Status {
        public final boolean allFilesAccess;
        public final boolean usageStatsAccess;
        public final boolean notificationsGranted;
        public final boolean batteryOptimizationIgnored;
        public final boolean writeSecureSettings;
        public final boolean shizukuGranted;

        public Status(
                boolean allFilesAccess,
                boolean usageStatsAccess,
                boolean notificationsGranted,
                boolean batteryOptimizationIgnored,
                boolean writeSecureSettings,
                boolean shizukuGranted) {
            this.allFilesAccess = allFilesAccess;
            this.usageStatsAccess = usageStatsAccess;
            this.notificationsGranted = notificationsGranted;
            this.batteryOptimizationIgnored = batteryOptimizationIgnored;
            this.writeSecureSettings = writeSecureSettings;
            this.shizukuGranted = shizukuGranted;
        }

        public int grantedCount() {
            int c = 0;
            if (allFilesAccess) c++;
            if (usageStatsAccess) c++;
            if (notificationsGranted) c++;
            if (batteryOptimizationIgnored) c++;
            if (writeSecureSettings) c++;
            if (shizukuGranted) c++;
            return c;
        }

        public int totalCount() {
            return 6;
        }

        public boolean hasAllStandardPermissions() {
            return allFilesAccess && usageStatsAccess && notificationsGranted && batteryOptimizationIgnored;
        }

        public boolean hasEverythingGranted() {
            return grantedCount() == totalCount();
        }

        public boolean canAutoToggleDev() {
            return writeSecureSettings;
        }

        @NonNull
        public List<PermissionItem> toItems() {
            List<PermissionItem> list = new ArrayList<>();
            list.add(new PermissionItem(
                    PermissionType.ALL_FILES_ACCESS,
                    "Acesso a Todos os Arquivos (Limpeza Profunda)",
                    "Permite varrer e limpar temporários, logs, miniaturas (.thumbnails), cache de anúncios e pastas vazias em todo o armazenamento (preservando .apk e mídia).",
                    allFilesAccess,
                    true));
            list.add(new PermissionItem(
                    PermissionType.USAGE_STATS,
                    "Acesso a Dados de Uso",
                    "Mede o cache real por app e identifica quais aplicativos estão ociosos para otimização inteligente de RAM e Standby.",
                    usageStatsAccess,
                    true));
            list.add(new PermissionItem(
                    PermissionType.NOTIFICATIONS,
                    "Notificações (Status & Modo Banco)",
                    "Exibe avisos de otimização concluída, atalho 1-toque na bandeja e lembrete ao sair de bancos.",
                    notificationsGranted,
                    true));
            list.add(new PermissionItem(
                    PermissionType.BATTERY_UNRESTRICTED,
                    "Bateria Sem Restrições",
                    "Impede que a One UI interrompa a limpeza profunda ou compilação ART em segundo plano.",
                    batteryOptimizationIgnored,
                    true));
            list.add(new PermissionItem(
                    PermissionType.WRITE_SECURE_SETTINGS,
                    "Chave Autônoma (WRITE_SECURE_SETTINGS)",
                    "Aplica Congelador de Apps, Wi-Fi Throttle, Bateria Adaptável, Resfriamento Térmico, DNS e Modo Banco em 1 clique.",
                    writeSecureSettings,
                    false));
            list.add(new PermissionItem(
                    PermissionType.SHIZUKU_POWER_USER,
                    "Shizuku Power User (Shell sem Root)",
                    "Desbloqueia cache global (pm trim-caches), force-stop real, Standby Buckets, TRIM de flash (sm fstrim) e ART Booster.",
                    shizukuGranted,
                    false));
            return list;
        }

        @NonNull
        public List<PermissionItem> missingItems() {
            List<PermissionItem> missing = new ArrayList<>();
            for (PermissionItem item : toItems()) {
                if (!item.granted) {
                    missing.add(item);
                }
            }
            return missing;
        }
    }

    private PermissionAuditor() {
    }

    @NonNull
    public static Status audit(@NonNull Context context) {
        return new Status(
                hasAllFilesAccess(context),
                hasUsageStatsPermission(context),
                hasNotificationPermission(context),
                isIgnoringBatteryOptimizations(context),
                SamsungDevController.hasWriteSecureSettings(context),
                ShizukuBridge.isReadyForPowerUser()
        );
    }

    public static boolean hasAllFilesAccess(@NonNull Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        boolean readOk = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
        boolean writeOk = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
        return readOk && writeOk;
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

    public static boolean isIgnoringBatteryOptimizations(@NonNull Context context) {
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        if (pm == null) {
            return true;
        }
        return pm.isIgnoringBatteryOptimizations(context.getPackageName());
    }

    @NonNull
    public static Intent buildAllFilesAccessIntent(@NonNull Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
            intent.setData(Uri.parse("package:" + context.getPackageName()));
            return intent;
        }
        return buildAppDetailsIntent(context, context.getPackageName());
    }

    @NonNull
    public static Intent buildAllFilesAccessFallbackIntent() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
        }
        return new Intent(Settings.ACTION_APPLICATION_SETTINGS);
    }

    @SuppressLint("BatteryLife")
    @NonNull
    public static Intent buildIgnoreBatteryOptimizationsIntent(@NonNull Context context) {
        Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
        intent.setData(Uri.parse("package:" + context.getPackageName()));
        return intent;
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
