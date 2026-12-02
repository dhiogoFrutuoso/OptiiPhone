package com.optiiphone.app.core;

import android.app.ActivityManager;
import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Process;
import android.os.storage.StorageManager;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Audita aplicativos instalados (usando ACTION_MAIN + CATEGORY_LAUNCHER + catálogo seguro de bloatware,
 * sem precisar de QUERY_ALL_PACKAGES) e executa gestão honesta de memória em Android 8–16.
 */
public final class BackgroundAppManager {

    public static final class AppStorageEntry {
        public final String packageName;
        public final String label;
        public final long cacheBytes;
        public final long totalBytes;
        public final boolean isBloatCandidate;
        public final boolean isSystemApp;

        public AppStorageEntry(
                String packageName,
                String label,
                long cacheBytes,
                long totalBytes,
                boolean isBloatCandidate,
                boolean isSystemApp) {
            this.packageName = packageName;
            this.label = label;
            this.cacheBytes = cacheBytes;
            this.totalBytes = totalBytes;
            this.isBloatCandidate = isBloatCandidate;
            this.isSystemApp = isSystemApp;
        }
    }

    public static final class RamCleanResult {
        public final int packagesSignaled;
        public final long ramAvailBefore;
        public final long ramAvailAfter;
        public final boolean restrictedByAndroid14Plus;

        public RamCleanResult(
                int packagesSignaled,
                long ramAvailBefore,
                long ramAvailAfter,
                boolean restrictedByAndroid14Plus) {
            this.packagesSignaled = packagesSignaled;
            this.ramAvailBefore = ramAvailBefore;
            this.ramAvailAfter = ramAvailAfter;
            this.restrictedByAndroid14Plus = restrictedByAndroid14Plus;
        }

        public long getNetRamFreedBytes() {
            return Math.max(0L, ramAvailAfter - ramAvailBefore);
        }
    }

    private BackgroundAppManager() {
    }

    public static boolean isKnownBloatwarePackage(@NonNull String packageName) {
        return BloatwareCatalog.findByPackage(packageName) != null;
    }

    /**
     * Em Android 8–13 solicita encerramento de processos ociosos via ActivityManager.
     * Em Android 14+ (API 34+), o sistema bloqueia killBackgroundProcesses para outros apps;
     * retornamos restrictedByAndroid14Plus = true (zero efeito placebo) para orientar Shizuku ou Assistência Samsung.
     */
    @NonNull
    public static RamCleanResult trimBackgroundRam(@NonNull Context context) {
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) {
            return new RamCleanResult(0, 0, 0, Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE);
        }

        ActivityManager.MemoryInfo before = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(before);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Android 14+ restringe killBackgroundProcesses a processos do próprio app; não mascaramos com placebo.
            return new RamCleanResult(0, before.availMem, before.availMem, true);
        }

        List<ApplicationInfo> targets = collectVisibleApps(context);
        String selfPkg = context.getPackageName();
        int signaled = 0;

        for (ApplicationInfo app : targets) {
            if (selfPkg.equals(app.packageName)) {
                continue;
            }
            boolean isPersistent = (app.flags & ApplicationInfo.FLAG_PERSISTENT) != 0;
            if (isPersistent) {
                continue;
            }
            try {
                am.killBackgroundProcesses(app.packageName);
                signaled++;
            } catch (Throwable ignored) {
            }
        }

        ActivityManager.MemoryInfo after = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(after);
        return new RamCleanResult(signaled, before.availMem, after.availMem, false);
    }

    /**
     * Lista aplicativos do launcher + candidatos do catálogo seguro de bloatware Samsung
     * com leitura de cache via StorageStatsManager quando PACKAGE_USAGE_STATS está concedido.
     */
    @NonNull
    public static List<AppStorageEntry> auditApps(@NonNull Context context, int maxItems) {
        PackageManager pm = context.getPackageManager();
        StorageStatsManager ssm = (StorageStatsManager) context.getSystemService(Context.STORAGE_STATS_SERVICE);
        boolean hasUsage = PermissionAuditor.hasUsageStatsPermission(context);

        List<ApplicationInfo> visible = collectVisibleApps(context);
        List<AppStorageEntry> result = new ArrayList<>();
        String selfPkg = context.getPackageName();

        for (ApplicationInfo info : visible) {
            if (selfPkg.equals(info.packageName)) {
                continue;
            }
            boolean isSystem = (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            boolean isBloat = isKnownBloatwarePackage(info.packageName);
            if (isSystem && !isBloat) {
                continue;
            }

            long cacheBytes = 0L;
            long totalBytes = 0L;
            if (hasUsage && ssm != null) {
                try {
                    StorageStats stats = ssm.queryStatsForPackage(
                            StorageManager.UUID_DEFAULT, info.packageName, Process.myUserHandle());
                    cacheBytes = stats.getCacheBytes();
                    totalBytes = stats.getAppBytes() + stats.getDataBytes() + cacheBytes;
                } catch (Throwable ignored) {
                }
            }

            String label = String.valueOf(pm.getApplicationLabel(info));
            result.add(new AppStorageEntry(
                    info.packageName, label, cacheBytes, totalBytes, isBloat, isSystem));
        }

        Collections.sort(result, new Comparator<AppStorageEntry>() {
            @Override
            public int compare(AppStorageEntry a, AppStorageEntry b) {
                int cmpCache = Long.compare(b.cacheBytes, a.cacheBytes);
                if (cmpCache != 0) {
                    return cmpCache;
                }
                int cmpBloat = Boolean.compare(b.isBloatCandidate, a.isBloatCandidate);
                if (cmpBloat != 0) {
                    return cmpBloat;
                }
                return a.label.compareToIgnoreCase(b.label);
            }
        });

        if (result.size() > maxItems) {
            return new ArrayList<>(result.subList(0, maxItems));
        }
        return result;
    }

    /**
     * Coleta apps visíveis via intent LAUNCHER + pacotes explícitos do catálogo sem usar GET_META_DATA.
     */
    @NonNull
    public static List<ApplicationInfo> collectVisibleApps(@NonNull Context context) {
        PackageManager pm = context.getPackageManager();
        Map<String, ApplicationInfo> byPkg = new LinkedHashMap<>();

        Intent launcherIntent = new Intent(Intent.ACTION_MAIN);
        launcherIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(launcherIntent, 0);
        for (ResolveInfo ri : resolved) {
            if (ri.activityInfo != null && ri.activityInfo.applicationInfo != null) {
                ApplicationInfo ai = ri.activityInfo.applicationInfo;
                byPkg.put(ai.packageName, ai);
            }
        }

        for (BloatwareCatalog.Entry entry : BloatwareCatalog.allEntries()) {
            if (!byPkg.containsKey(entry.packageName)) {
                try {
                    ApplicationInfo ai = pm.getApplicationInfo(entry.packageName, 0);
                    byPkg.put(ai.packageName, ai);
                } catch (PackageManager.NameNotFoundException ignored) {
                }
            }
        }
        return new ArrayList<>(byPkg.values());
    }
}
