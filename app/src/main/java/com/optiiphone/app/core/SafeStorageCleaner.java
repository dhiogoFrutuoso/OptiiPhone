package com.optiiphone.app.core;

import android.content.Context;
import android.os.Build;
import android.os.Environment;

import androidx.annotation.NonNull;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Motor de varredura e limpeza segura com regras rígidas de proteção:
 * - Nunca remove arquivos .apk
 * - Nunca remove fotos (DCIM/Pictures), Downloads, Documentos, WhatsApp, Telegram ou mídia pessoal
 * - Remove apenas caches internos, temporários (.tmp/.temp/.log/.bak), thumbnails obsoletos e pastas vazias residuais
 */
public final class SafeStorageCleaner {

    private static final Set<String> PROTECTED_ROOT_DIRS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "dcim", "pictures", "movies", "music", "download", "downloads",
            "documents", "whatsapp", "telegram", "recordings", "voicerecorder",
            "alarms", "ringtones", "notifications", "podcasts", "audiobooks",
            "snapseed", "lightroom", "samsung", "backups", "backup"
    )));

    private static final Set<String> PROTECTED_EXTENSIONS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            ".apk", ".apks", ".xapk", ".aab",
            ".jpg", ".jpeg", ".png", ".webp", ".heic", ".raw", ".dng",
            ".mp4", ".mkv", ".mov", ".mp3", ".m4a", ".flac", ".ogg", ".wav", ".opus",
            ".pdf", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx", ".txt", ".md",
            ".zip", ".rar", ".7z", ".json", ".db", ".sqlite", ".jks", ".keystore", ".pem"
    )));

    private static final Set<String> CLEANABLE_TEMP_EXTENSIONS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            ".tmp", ".temp", ".log", ".bak", ".dmp", ".chk", ".old", ".cache"
    )));

    private static final Set<String> CLEANABLE_FOLDER_NAMES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "temp", "tmp", "logs", "log", "crash", "crashdumps", ".thumbnails", "cache", "caches"
    )));

    public static final class ScanReport {
        public final long appCacheBytes;
        public final long tempFilesBytes;
        public final long thumbnailsBytes;
        public final int emptyDirsCount;
        public final int protectedApkSkippedCount;
        public final List<File> cleanableFiles;
        public final List<File> cleanableEmptyDirs;
        public final boolean hadFullStorageAccess;

        public ScanReport(
                long appCacheBytes,
                long tempFilesBytes,
                long thumbnailsBytes,
                int emptyDirsCount,
                int protectedApkSkippedCount,
                List<File> cleanableFiles,
                List<File> cleanableEmptyDirs,
                boolean hadFullStorageAccess) {
            this.appCacheBytes = appCacheBytes;
            this.tempFilesBytes = tempFilesBytes;
            this.thumbnailsBytes = thumbnailsBytes;
            this.emptyDirsCount = emptyDirsCount;
            this.protectedApkSkippedCount = protectedApkSkippedCount;
            this.cleanableFiles = cleanableFiles;
            this.cleanableEmptyDirs = cleanableEmptyDirs;
            this.hadFullStorageAccess = hadFullStorageAccess;
        }

        public long getTotalReclaimableBytes() {
            return appCacheBytes + tempFilesBytes + thumbnailsBytes;
        }

        public int getTotalCleanableItems() {
            return cleanableFiles.size() + cleanableEmptyDirs.size();
        }
    }

    public static final class CleanResult {
        public final long bytesFreed;
        public final int filesDeleted;
        public final int emptyDirsDeleted;
        public final int protectedApkPreserved;
        public final long freeStorageBefore;
        public final long freeStorageAfter;

        public CleanResult(
                long bytesFreed,
                int filesDeleted,
                int emptyDirsDeleted,
                int protectedApkPreserved,
                long freeStorageBefore,
                long freeStorageAfter) {
            this.bytesFreed = bytesFreed;
            this.filesDeleted = filesDeleted;
            this.emptyDirsDeleted = emptyDirsDeleted;
            this.protectedApkPreserved = protectedApkPreserved;
            this.freeStorageBefore = freeStorageBefore;
            this.freeStorageAfter = freeStorageAfter;
        }
    }

    private SafeStorageCleaner() {
    }

    public static boolean hasFullStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return true;
    }

    public static boolean isProtectedFileName(@NonNull String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT).trim();
        if ("thumbs.db".equals(lower) || ".ds_store".equals(lower)) {
            return false;
        }
        for (String ext : PROTECTED_EXTENSIONS) {
            if (lower.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isApkFileName(@NonNull String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT).trim();
        return lower.endsWith(".apk") || lower.endsWith(".apks") || lower.endsWith(".xapk");
    }

    public static boolean isProtectedTopLevelFolder(@NonNull String dirName) {
        String lower = dirName.toLowerCase(Locale.ROOT).trim();
        return PROTECTED_ROOT_DIRS.contains(lower);
    }

    public static boolean isCleanableTempFileName(@NonNull String fileName) {
        if (isProtectedFileName(fileName)) {
            return false;
        }
        String lower = fileName.toLowerCase(Locale.ROOT).trim();
        if ("thumbs.db".equals(lower) || ".ds_store".equals(lower)) {
            return true;
        }
        for (String ext : CLEANABLE_TEMP_EXTENSIONS) {
            if (lower.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    @NonNull
    public static ScanReport scan(@NonNull Context context) {
        List<File> cleanableFiles = new ArrayList<>();
        List<File> emptyDirs = new ArrayList<>();
        long[] appCache = {0L};
        long[] tempBytes = {0L};
        long[] thumbBytes = {0L};
        int[] apkSkipped = {0};

        // 1. Caches internos do próprio app
        collectDirectoryContents(context.getCacheDir(), cleanableFiles, appCache, apkSkipped, 0);
        File extCache = context.getExternalCacheDir();
        if (extCache != null) {
            collectDirectoryContents(extCache, cleanableFiles, appCache, apkSkipped, 0);
        }

        boolean fullAccess = hasFullStorageAccess();
        if (fullAccess) {
            File extRoot = Environment.getExternalStorageDirectory();
            if (extRoot != null && extRoot.isDirectory()) {
                // 2. Miniaturas obsoletas (.thumbnails) regeneradas sob demanda
                File dcimThumbs = new File(extRoot, "DCIM/.thumbnails");
                if (dcimThumbs.isDirectory()) {
                    collectThumbnails(dcimThumbs, cleanableFiles, thumbBytes, apkSkipped);
                }
                File picThumbs = new File(extRoot, "Pictures/.thumbnails");
                if (picThumbs.isDirectory()) {
                    collectThumbnails(picThumbs, cleanableFiles, thumbBytes, apkSkipped);
                }

                // 3. Pastas residuais não-protegidas na raiz do armazenamento
                File[] topEntries = extRoot.listFiles();
                if (topEntries != null) {
                    for (File entry : topEntries) {
                        String name = entry.getName();
                        if (entry.isFile()) {
                            if (isApkFileName(name)) {
                                apkSkipped[0]++;
                            } else if (isCleanableTempFileName(name)) {
                                cleanableFiles.add(entry);
                                tempBytes[0] += entry.length();
                            }
                            continue;
                        }
                        if (isProtectedTopLevelFolder(name) || "android".equalsIgnoreCase(name)) {
                            // Conta .apks em Download só para transparência no escudo, sem nunca tocar neles
                            if ("download".equalsIgnoreCase(name) || "downloads".equalsIgnoreCase(name)) {
                                apkSkipped[0] += countApksShallow(entry);
                            }
                            continue;
                        }
                        scanNonProtectedSubtree(entry, cleanableFiles, emptyDirs, tempBytes, apkSkipped, 0);
                    }
                }
            }
        }

        return new ScanReport(
                appCache[0],
                tempBytes[0],
                thumbBytes[0],
                emptyDirs.size(),
                apkSkipped[0],
                cleanableFiles,
                emptyDirs,
                fullAccess
        );
    }

    @NonNull
    public static CleanResult clean(@NonNull Context context, @NonNull ScanReport report) {
        SamsungDeviceInspector.Snapshot before = SamsungDeviceInspector.inspect(context, true);
        long freed = 0L;
        int filesDeleted = 0;
        int dirsDeleted = 0;

        for (File file : report.cleanableFiles) {
            if (file == null || !file.exists() || !file.isFile()) {
                continue;
            }
            // Dupla verificação de segurança antes de apagar qualquer arquivo
            if (isProtectedFileName(file.getName()) || isApkFileName(file.getName())) {
                continue;
            }
            long len = file.length();
            if (file.delete()) {
                freed += len;
                filesDeleted++;
            }
        }

        // Remove pastas vazias da folha para a raiz
        for (int i = report.cleanableEmptyDirs.size() - 1; i >= 0; i--) {
            File dir = report.cleanableEmptyDirs.get(i);
            if (dir != null && dir.isDirectory() && !isProtectedTopLevelFolder(dir.getName())) {
                String[] children = dir.list();
                if (children != null && children.length == 0 && dir.delete()) {
                    dirsDeleted++;
                }
            }
        }

        SamsungDeviceInspector.Snapshot after = SamsungDeviceInspector.inspect(context, true);
        return new CleanResult(
                freed,
                filesDeleted,
                dirsDeleted,
                report.protectedApkSkippedCount,
                before.freeStorageBytes,
                after.freeStorageBytes
        );
    }

    private static void collectDirectoryContents(
            File dir, List<File> out, long[] bytesAcc, int[] apkSkipped, int depth) {
        if (dir == null || !dir.isDirectory() || depth > 4) {
            return;
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                collectDirectoryContents(child, out, bytesAcc, apkSkipped, depth + 1);
            } else if (child.isFile()) {
                if (isApkFileName(child.getName())) {
                    apkSkipped[0]++;
                } else {
                    out.add(child);
                    bytesAcc[0] += child.length();
                }
            }
        }
    }

    private static void collectThumbnails(
            File dir, List<File> out, long[] bytesAcc, int[] apkSkipped) {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File f : children) {
            if (f.isFile()) {
                String lower = f.getName().toLowerCase(Locale.ROOT);
                if (isApkFileName(lower)) {
                    apkSkipped[0]++;
                } else if (lower.startsWith(".thumbdata") || lower.endsWith(".tmp") || lower.endsWith(".cache")) {
                    out.add(f);
                    bytesAcc[0] += f.length();
                }
            }
        }
    }

    private static void scanNonProtectedSubtree(
            File dir,
            List<File> outFiles,
            List<File> outEmptyDirs,
            long[] bytesAcc,
            int[] apkSkipped,
            int depth) {
        if (dir == null || !dir.isDirectory() || depth > 4) {
            return;
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        if (children.length == 0) {
            outEmptyDirs.add(dir);
            return;
        }
        boolean insideCleanableDir = CLEANABLE_FOLDER_NAMES.contains(dir.getName().toLowerCase(Locale.ROOT));
        for (File child : children) {
            if (child.isDirectory()) {
                scanNonProtectedSubtree(child, outFiles, outEmptyDirs, bytesAcc, apkSkipped, depth + 1);
            } else if (child.isFile()) {
                String name = child.getName();
                if (isApkFileName(name)) {
                    apkSkipped[0]++;
                } else if (!isProtectedFileName(name)
                        && (isCleanableTempFileName(name) || insideCleanableDir)) {
                    outFiles.add(child);
                    bytesAcc[0] += child.length();
                }
            }
        }
    }

    private static int countApksShallow(File dir) {
        File[] files = dir.listFiles();
        if (files == null) {
            return 0;
        }
        int count = 0;
        for (File f : files) {
            if (f.isFile() && isApkFileName(f.getName())) {
                count++;
            }
        }
        return count;
    }
}
