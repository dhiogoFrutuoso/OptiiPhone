package com.optiiphone.app.core;

import android.app.ActivityManager;
import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Process;
import android.os.storage.StorageManager;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Audita apps que consomem cache/armazenamento, identifica bloatware ou utilitários
 * redundantes comuns em aparelhos Samsung e executa liberação segura de processos em segundo plano.
 */
public final class BackgroundAppManager {

    private static final Set<String> KNOWN_SAMSUNG_BLOAT_OR_REDUNDANT = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "com.facebook.appmanager",
            "com.facebook.services",
            "com.facebook.system",
            "com.samsung.sree",                        // Samsung Global Goals
            "com.samsung.android.app.spage",           // Samsung Free / Daily
            "com.samsung.android.arzone",              // AR Zone
            "com.samsung.android.game.gamehome",       // Gaming Hub
            "com.samsung.android.bixby.agent",         // Bixby Voice
            "com.microsoft.skydrive",                  // OneDrive pré-instalado
            "com.linkedin.android",                    // LinkedIn pré-instalado
            "com.avast.android.mobilesecurity",        // Antivírus duplicado
            "com.mcafee.vsm_android_sbm",              // McAfee redundante
            "com.aura.oobe.samsung",                   // AppCloud / recomendador
            "com.ironsrc.aura.tmo",                    // AppCloud
            "com.dti.samsung"                          // Digital Turbine / recomendador
    )));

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

        public RamCleanResult(int packagesSignaled, long ramAvailBefore, long ramAvailAfter) {
            this.packagesSignaled = packagesSignaled;
            this.ramAvailBefore = ramAvailBefore;
            this.ramAvailAfter = ramAvailAfter;
        }

        public long getNetRamFreedBytes() {
            return Math.max(0L, ramAvailAfter - ramAvailBefore);
        }
    }

    private BackgroundAppManager() {
    }

    public static boolean isKnownBloatwarePackage(@NonNull String packageName) {
        return KNOWN_SAMSUNG_BLOAT_OR_REDUNDANT.contains(packageName);
    }

    /**
     * Solicita o encerramento seguro de processos em segundo plano de apps de usuário
     * não essenciais (preservando o próprio OptiiPhone e componentes críticos do sistema).
     */
    @NonNull
    public static RamCleanResult trimBackgroundRam(@NonNull Context context) {
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) {
            return new RamCleanResult(0, 0, 0);
        }

        ActivityManager.MemoryInfo before = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(before);

        PackageManager pm = context.getPackageManager();
        List<ApplicationInfo> installed = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        String selfPkg = context.getPackageName();
        int signaled = 0;

        for (ApplicationInfo app : installed) {
            if (selfPkg.equals(app.packageName)) {
                continue;
            }
            boolean isSystem = (app.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            boolean isPersistent = (app.flags & ApplicationInfo.FLAG_PERSISTENT) != 0;
            if (isPersistent) {
                continue;
            }
            if (!isSystem || KNOWN_SAMSUNG_BLOAT_OR_REDUNDANT.contains(app.packageName)) {
                try {
                    am.killBackgroundProcesses(app.packageName);
                    signaled++;
                } catch (Throwable ignored) {
                }
            }
        }

        Runtime.getRuntime().gc();
        try {
            Thread.sleep(220L);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }

        ActivityManager.MemoryInfo after = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(after);

        return new RamCleanResult(signaled, before.availMem, after.availMem);
    }

    /**
     * Retorna os aplicativos ordenados por maior cache (ou total) quando PACKAGE_USAGE_STATS está ativo,
     * mais os candidatos a bloatware/redundância Samsung encontrados no aparelho.
     */
    @NonNull
    public static List<AppStorageEntry> auditApps(@NonNull Context context, int maxItems) {
        PackageManager pm = context.getPackageManager();
        StorageStatsManager ssm = (StorageStatsManager) context.getSystemService(Context.STORAGE_STATS_SERVICE);
        boolean hasUsage = PermissionAuditor.hasUsageStatsPermission(context);

        List<ApplicationInfo> apps = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        List<AppStorageEntry> result = new ArrayList<>();
        String selfPkg = context.getPackageName();

        for (ApplicationInfo info : apps) {
            if (selfPkg.equals(info.packageName)) {
                continue;
            }
            boolean isSystem = (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            boolean isBloat = KNOWN_SAMSUNG_BLOAT_OR_REDUNDANT.contains(info.packageName);

            // Exibe apps instalados pelo usuário + candidatos de bloatware/redundância Samsung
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

    @NonNull
    public static List<AppStorageEntry> findBloatwareCandidates(@NonNull Context context) {
        List<AppStorageEntry> all = auditApps(context, 200);
        List<AppStorageEntry> bloat = new ArrayList<>();
        for (AppStorageEntry entry : all) {
            if (entry.isBloatCandidate) {
                bloat.add(entry);
            }
        }
        return bloat;
    }
}
