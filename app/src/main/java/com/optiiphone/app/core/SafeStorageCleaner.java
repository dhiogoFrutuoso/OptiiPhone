package com.optiiphone.app.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.documentfile.provider.DocumentFile;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Motor de varredura e limpeza profunda transparente com All Files Access + SAF (DocumentFile).
 * Regras imutáveis do Escudo de Proteção:
 * - Nunca remove arquivos .apk, .apks, .xapk ou .aab
 * - Nunca remove fotos (DCIM/Pictures), Downloads, Documentos, WhatsApp, Telegram ou mídia pessoal
 * - Remove apenas caches internos/externos, miniaturas obsoletas (.thumbnails / .thumbdata*),
 *   temporários (.tmp/.temp/.log/.bak/.dmp/.chk/.old/.cache/.exo/.part/.crdownload),
 *   caches de SDKs de anúncios/crash, Thumbs.db, .DS_Store e pastas vazias residuais.
 */
public final class SafeStorageCleaner {

    private static final String PREFS_SAF = "optiiphone_saf_prefs";
    private static final String KEY_SAF_URIS = "saf_authorized_trees";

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
            ".tmp", ".temp", ".log", ".bak", ".dmp", ".chk", ".old", ".cache",
            ".exo", ".part", ".crdownload", ".trace"
    )));

    private static final Set<String> CLEANABLE_FOLDER_NAMES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "temp", "tmp", "logs", "log", "crash", "crashdumps", ".thumbnails", "cache", "caches",
            "unityadscache", "vungle_cache", "adcache", "mintegral", "applovin", "chartboost",
            "pangle", "msflogs", "debug_log", "tombstones", "anr"
    )));

    private static final Set<String> AD_AND_LOG_FOLDER_NAMES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "unityadscache", "vungle_cache", "adcache", "mintegral", "applovin", "chartboost",
            "pangle", "msflogs", "debug_log", "crash", "crashdumps", "logs", "log", "tombstones", "anr"
    )));

    private static final String[] THUMBNAIL_CACHE_PATHS = new String[]{
            "DCIM/.thumbnails",
            "Pictures/.thumbnails",
            "Movies/.thumbnails",
            ".thumbnails"
    };

    public static final class PreviewItem {
        public final String displayName;
        public final String originLabel;
        public final long sizeBytes;
        @Nullable public final File localFile;
        @Nullable public final Uri safDocumentUri;

        public PreviewItem(
                String displayName,
                String originLabel,
                long sizeBytes,
                @Nullable File localFile,
                @Nullable Uri safDocumentUri) {
            this.displayName = displayName;
            this.originLabel = originLabel;
            this.sizeBytes = sizeBytes;
            this.localFile = localFile;
            this.safDocumentUri = safDocumentUri;
        }
    }

    public static final class ScanReport {
        public final long appCacheBytes;
        public final long thumbnailCacheBytes;
        public final long adAndLogCacheBytes;
        public final long tempFilesBytes;
        public final long safBytes;
        public final int emptyDirsCount;
        public final int protectedApkSkippedCount;
        public final int safFoldersAuthorized;
        public final List<PreviewItem> previewItems;
        public final List<File> cleanableEmptyDirs;
        public final boolean hadLegacyStorageAccess;

        public ScanReport(
                long appCacheBytes,
                long thumbnailCacheBytes,
                long adAndLogCacheBytes,
                long tempFilesBytes,
                long safBytes,
                int emptyDirsCount,
                int protectedApkSkippedCount,
                int safFoldersAuthorized,
                List<PreviewItem> previewItems,
                List<File> cleanableEmptyDirs,
                boolean hadLegacyStorageAccess) {
            this.appCacheBytes = appCacheBytes;
            this.thumbnailCacheBytes = thumbnailCacheBytes;
            this.adAndLogCacheBytes = adAndLogCacheBytes;
            this.tempFilesBytes = tempFilesBytes;
            this.safBytes = safBytes;
            this.emptyDirsCount = emptyDirsCount;
            this.protectedApkSkippedCount = protectedApkSkippedCount;
            this.safFoldersAuthorized = safFoldersAuthorized;
            this.previewItems = previewItems;
            this.cleanableEmptyDirs = cleanableEmptyDirs;
            this.hadLegacyStorageAccess = hadLegacyStorageAccess;
        }

        public long getTotalReclaimableBytes() {
            return appCacheBytes + thumbnailCacheBytes + adAndLogCacheBytes + tempFilesBytes + safBytes;
        }

        public int getTotalCleanableItems() {
            return previewItems.size() + cleanableEmptyDirs.size();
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

    public static boolean hasLegacyStorageAccess() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.R;
    }

    public static boolean hasFullStorageAccess(@NonNull Context context) {
        return PermissionAuditor.hasAllFilesAccess(context);
    }

    public static void addAuthorizedSafUri(@NonNull Context context, @NonNull Uri treeUri) {
        SharedPreferences sp = context.getSharedPreferences(PREFS_SAF, Context.MODE_PRIVATE);
        Set<String> current = new HashSet<>(sp.getStringSet(KEY_SAF_URIS, Collections.emptySet()));
        current.add(treeUri.toString());
        sp.edit().putStringSet(KEY_SAF_URIS, current).apply();
    }

    @NonNull
    public static List<Uri> getAuthorizedSafUris(@NonNull Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS_SAF, Context.MODE_PRIVATE);
        Set<String> raw = sp.getStringSet(KEY_SAF_URIS, Collections.emptySet());
        List<Uri> uris = new ArrayList<>();
        if (raw != null) {
            for (String s : raw) {
                try {
                    uris.add(Uri.parse(s));
                } catch (Throwable ignored) {
                }
            }
        }
        return uris;
    }

    public static boolean isProtectedFileName(@NonNull String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT).trim();
        if ("thumbs.db".equals(lower) || ".ds_store".equals(lower) || lower.startsWith(".thumbdata")) {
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
        return lower.endsWith(".apk") || lower.endsWith(".apks") || lower.endsWith(".xapk") || lower.endsWith(".aab");
    }

    public static boolean isProtectedTopLevelFolder(@NonNull String dirName) {
        String lower = dirName.toLowerCase(Locale.ROOT).trim();
        return PROTECTED_ROOT_DIRS.contains(lower);
    }

    public static boolean isAdOrLogFolderName(@NonNull String dirName) {
        return AD_AND_LOG_FOLDER_NAMES.contains(dirName.toLowerCase(Locale.ROOT).trim());
    }

    public static boolean isCleanableTempFileName(@NonNull String fileName) {
        if (isProtectedFileName(fileName)) {
            return false;
        }
        String lower = fileName.toLowerCase(Locale.ROOT).trim();
        if ("thumbs.db".equals(lower)
                || ".ds_store".equals(lower)
                || lower.startsWith(".thumbdata")
                || lower.startsWith("tombstone")
                || lower.startsWith("anr_")
                || lower.contains(".log.")) {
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
        List<PreviewItem> items = new ArrayList<>();
        List<File> emptyDirs = new ArrayList<>();
        Set<String> seenPaths = new HashSet<>();
        long[] appCache = {0L};
        long[] thumbBytes = {0L};
        long[] adLogBytes = {0L};
        long[] tempBytes = {0L};
        long[] safBytes = {0L};
        int[] apkSkipped = {0};

        // 1. Caches internos, externos e codeCache do próprio app
        collectDirectoryContents(context.getCacheDir(), "Cache interno", items, appCache, apkSkipped, seenPaths, 0);
        collectDirectoryContents(context.getCodeCacheDir(), "Code cache", items, appCache, apkSkipped, seenPaths, 0);
        File extCache = context.getExternalCacheDir();
        if (extCache != null) {
            collectDirectoryContents(extCache, "Cache externo", items, appCache, apkSkipped, seenPaths, 0);
        }

        // 2. Pastas autorizadas pelo usuário via SAF (DocumentFile)
        List<Uri> safUris = getAuthorizedSafUris(context);
        int validSafCount = 0;
        for (Uri uri : safUris) {
            try {
                DocumentFile root = DocumentFile.fromTreeUri(context, uri);
                if (root != null && root.exists() && root.canRead()) {
                    validSafCount++;
                    String rootName = root.getName() == null ? "Pasta SAF" : root.getName();
                    scanSafSubtree(root, rootName, items, safBytes, apkSkipped, 0);
                }
            } catch (Throwable ignored) {
            }
        }

        // 3. Varredura profunda de todo o armazenamento (All Files Access Android 11–16 ou legado Android 8–10)
        boolean fullAccess = hasFullStorageAccess(context);
        if (fullAccess) {
            File extRoot = Environment.getExternalStorageDirectory();
            if (extRoot != null && extRoot.isDirectory()) {
                // 3a. Miniaturas obsoletas (.thumbnails / .thumbdata*) — nunca toca nas fotos/vídeos
                for (String relPath : THUMBNAIL_CACHE_PATHS) {
                    File thumbDir = new File(extRoot, relPath);
                    if (thumbDir.isDirectory()) {
                        collectThumbnailCache(thumbDir, "Miniaturas (" + relPath + ")", items, thumbBytes, apkSkipped, seenPaths, 0);
                    }
                }

                // 3b. Caches externos acessíveis em /Android/data/*/cache
                scanAndroidDataCaches(new File(extRoot, "Android/data"), items, appCache, apkSkipped, seenPaths);

                // 3c. Varredura da raiz, pastas de anúncios/logs, temporários e pastas vazias residuais
                File[] topEntries = extRoot.listFiles();
                if (topEntries != null) {
                    for (File entry : topEntries) {
                        String name = entry.getName();
                        if (entry.isFile()) {
                            if (isApkFileName(name)) {
                                apkSkipped[0]++;
                            } else if (isCleanableTempFileName(name)) {
                                addUniqueFile(entry, name, "Raiz", items, tempBytes, seenPaths);
                            }
                            continue;
                        }
                        if (isProtectedTopLevelFolder(name) || "android".equalsIgnoreCase(name)) {
                            if ("download".equalsIgnoreCase(name) || "downloads".equalsIgnoreCase(name)) {
                                apkSkipped[0] += countApksShallow(entry);
                            }
                            continue;
                        }
                        scanNonProtectedSubtree(entry, items, emptyDirs, tempBytes, adLogBytes, apkSkipped, seenPaths, 0);
                    }
                }
            }
        }

        return new ScanReport(
                appCache[0],
                thumbBytes[0],
                adLogBytes[0],
                tempBytes[0],
                safBytes[0],
                emptyDirs.size(),
                apkSkipped[0],
                validSafCount,
                items,
                emptyDirs,
                fullAccess
        );
    }

    @NonNull
    public static CleanResult clean(@NonNull Context context, @NonNull ScanReport report) {
        long freeBefore = SamsungDeviceInspector.readFreeStorageBytesOnly();
        long freed = 0L;
        int filesDeleted = 0;
        int dirsDeleted = 0;

        for (PreviewItem item : report.previewItems) {
            if (item == null || item.displayName == null) {
                continue;
            }
            // Dupla verificação imutável do Escudo antes de qualquer remoção
            if (isApkFileName(item.displayName)) {
                continue;
            }
            boolean isThumbOrigin = item.originLabel != null && item.originLabel.startsWith("Miniaturas");
            if (!isThumbOrigin && isProtectedFileName(item.displayName)) {
                continue;
            }
            if (item.localFile != null && item.localFile.exists() && item.localFile.isFile()) {
                long len = item.localFile.length();
                if (item.localFile.delete()) {
                    freed += len;
                    filesDeleted++;
                }
            } else if (item.safDocumentUri != null) {
                try {
                    DocumentFile doc = DocumentFile.fromSingleUri(context, item.safDocumentUri);
                    if (doc != null && doc.exists() && doc.isFile() && doc.delete()) {
                        freed += item.sizeBytes;
                        filesDeleted++;
                    }
                } catch (Throwable ignored) {
                }
            }
        }

        // Remove pastas vazias de baixo para cima (subpastas antes das pastas pai)
        for (int i = report.cleanableEmptyDirs.size() - 1; i >= 0; i--) {
            File dir = report.cleanableEmptyDirs.get(i);
            if (dir != null && dir.isDirectory() && !isProtectedTopLevelFolder(dir.getName())) {
                String[] children = dir.list();
                if (children != null && children.length == 0 && dir.delete()) {
                    dirsDeleted++;
                }
            }
        }

        long freeAfter = SamsungDeviceInspector.readFreeStorageBytesOnly();
        return new CleanResult(
                freed,
                filesDeleted,
                dirsDeleted,
                report.protectedApkSkippedCount,
                freeBefore,
                freeAfter
        );
    }

    private static void addUniqueFile(
            File file,
            String displayName,
            String origin,
            List<PreviewItem> out,
            long[] bytesAcc,
            Set<String> seenPaths) {
        String path = file.getAbsolutePath();
        if (seenPaths.add(path)) {
            long len = Math.max(0L, file.length());
            out.add(new PreviewItem(displayName, origin, len, file, null));
            bytesAcc[0] += len;
        }
    }

    private static void collectThumbnailCache(
            File dir,
            String origin,
            List<PreviewItem> out,
            long[] bytesAcc,
            int[] apkSkipped,
            Set<String> seenPaths,
            int depth) {
        if (dir == null || !dir.isDirectory() || depth > 2) {
            return;
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                collectThumbnailCache(child, origin, out, bytesAcc, apkSkipped, seenPaths, depth + 1);
            } else if (child.isFile()) {
                String name = child.getName();
                if (isApkFileName(name)) {
                    apkSkipped[0]++;
                } else {
                    // Dentro de .thumbnails existem apenas miniaturas geradas pelo sistema (.thumbdata / thumbs)
                    addUniqueFile(child, name, origin, out, bytesAcc, seenPaths);
                }
            }
        }
    }

    private static void scanAndroidDataCaches(
            File androidDataDir,
            List<PreviewItem> out,
            long[] appCacheAcc,
            int[] apkSkipped,
            Set<String> seenPaths) {
        if (androidDataDir == null || !androidDataDir.isDirectory()) {
            return;
        }
        File[] pkgDirs = androidDataDir.listFiles();
        if (pkgDirs == null) {
            return;
        }
        for (File pkgDir : pkgDirs) {
            if (!pkgDir.isDirectory()) {
                continue;
            }
            File cacheDir = new File(pkgDir, "cache");
            if (cacheDir.isDirectory()) {
                collectDirectoryContents(cacheDir, "Cache app · " + pkgDir.getName(), out, appCacheAcc, apkSkipped, seenPaths, 0);
            }
            File filesCacheDir = new File(pkgDir, "files/cache");
            if (filesCacheDir.isDirectory()) {
                collectDirectoryContents(filesCacheDir, "Cache app · " + pkgDir.getName(), out, appCacheAcc, apkSkipped, seenPaths, 0);
            }
        }
    }

    private static void scanSafSubtree(
            DocumentFile dir,
            String originLabel,
            List<PreviewItem> out,
            long[] bytesAcc,
            int[] apkSkipped,
            int depth) {
        if (dir == null || !dir.isDirectory() || depth > 3) {
            return;
        }
        String dirName = dir.getName() == null ? "" : dir.getName();
        boolean insideCleanableDir = CLEANABLE_FOLDER_NAMES.contains(dirName.toLowerCase(Locale.ROOT));
        DocumentFile[] children = dir.listFiles();
        for (DocumentFile child : children) {
            String name = child.getName();
            if (name == null) {
                continue;
            }
            if (child.isDirectory()) {
                if (!isProtectedTopLevelFolder(name)) {
                    scanSafSubtree(child, originLabel + "/" + name, out, bytesAcc, apkSkipped, depth + 1);
                }
            } else if (child.isFile()) {
                if (isApkFileName(name)) {
                    apkSkipped[0]++;
                } else if (!isProtectedFileName(name)
                        && (isCleanableTempFileName(name) || insideCleanableDir)) {
                    long len = Math.max(0L, child.length());
                    out.add(new PreviewItem(name, "SAF · " + originLabel, len, null, child.getUri()));
                    bytesAcc[0] += len;
                }
            }
        }
    }

    private static void collectDirectoryContents(
            File dir,
            String origin,
            List<PreviewItem> out,
            long[] bytesAcc,
            int[] apkSkipped,
            Set<String> seenPaths,
            int depth) {
        if (dir == null || !dir.isDirectory() || depth > 4) {
            return;
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                collectDirectoryContents(child, origin, out, bytesAcc, apkSkipped, seenPaths, depth + 1);
            } else if (child.isFile()) {
                if (isApkFileName(child.getName())) {
                    apkSkipped[0]++;
                } else {
                    addUniqueFile(child, child.getName(), origin, out, bytesAcc, seenPaths);
                }
            }
        }
    }

    private static void scanNonProtectedSubtree(
            File dir,
            List<PreviewItem> outFiles,
            List<File> outEmptyDirs,
            long[] tempBytesAcc,
            long[] adLogBytesAcc,
            int[] apkSkipped,
            Set<String> seenPaths,
            int depth) {
        if (dir == null || !dir.isDirectory() || depth > 5) {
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
        String dirNameLower = dir.getName().toLowerCase(Locale.ROOT);
        boolean insideCleanableDir = CLEANABLE_FOLDER_NAMES.contains(dirNameLower);
        boolean insideAdOrLog = isAdOrLogFolderName(dirNameLower);

        for (File child : children) {
            if (child.isDirectory()) {
                scanNonProtectedSubtree(child, outFiles, outEmptyDirs, tempBytesAcc, adLogBytesAcc, apkSkipped, seenPaths, depth + 1);
            } else if (child.isFile()) {
                String name = child.getName();
                if (isApkFileName(name)) {
                    apkSkipped[0]++;
                } else if (!isProtectedFileName(name)
                        && (isCleanableTempFileName(name) || insideCleanableDir)) {
                    long[] targetAcc = insideAdOrLog ? adLogBytesAcc : tempBytesAcc;
                    String label = insideAdOrLog ? ("SDK/Log · " + dir.getName()) : dir.getName();
                    addUniqueFile(child, name, label, outFiles, targetAcc, seenPaths);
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
