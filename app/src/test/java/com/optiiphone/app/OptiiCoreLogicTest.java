package com.optiiphone.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.optiiphone.app.core.BackgroundAppManager;
import com.optiiphone.app.core.BankingAppCatalog;
import com.optiiphone.app.core.BloatwareCatalog;
import com.optiiphone.app.core.DeepOptimizer;
import com.optiiphone.app.core.PermissionAuditor;
import com.optiiphone.app.core.SafeStorageCleaner;
import com.optiiphone.app.core.SamsungDevController;
import com.optiiphone.app.core.SamsungDeviceInspector;
import com.optiiphone.app.shizuku.ShizukuBridge;

import java.util.Arrays;

import org.junit.Test;

public class OptiiCoreLogicTest {

    @Test
    public void apkAndPersonalFilesAreAlwaysProtected() {
        assertTrue(SafeStorageCleaner.isApkFileName("OptiiPhone-1.1.0.apk"));
        assertTrue(SafeStorageCleaner.isApkFileName("Freesic-1.4.0.APK"));
        assertTrue(SafeStorageCleaner.isApkFileName("bundle.apks"));
        assertTrue(SafeStorageCleaner.isApkFileName("split.xapk"));
        assertTrue(SafeStorageCleaner.isProtectedFileName("app-release.apk"));
        assertTrue(SafeStorageCleaner.isProtectedFileName("foto_ferias.jpg"));
        assertTrue(SafeStorageCleaner.isProtectedFileName("comprovante.pdf"));
        assertTrue(SafeStorageCleaner.isProtectedFileName("chave.jks"));

        assertFalse(SafeStorageCleaner.isCleanableTempFileName("OptiiPhone-1.1.0.apk"));
        assertFalse(SafeStorageCleaner.isCleanableTempFileName("backup.zip"));
        assertFalse(SafeStorageCleaner.isCleanableTempFileName("nota.txt"));
        assertFalse(SafeStorageCleaner.isCleanableTempFileName("app.db"));
    }

    @Test
    public void personalFoldersAreProtected() {
        assertTrue(SafeStorageCleaner.isProtectedTopLevelFolder("DCIM"));
        assertTrue(SafeStorageCleaner.isProtectedTopLevelFolder("Download"));
        assertTrue(SafeStorageCleaner.isProtectedTopLevelFolder("Downloads"));
        assertTrue(SafeStorageCleaner.isProtectedTopLevelFolder("Documents"));
        assertTrue(SafeStorageCleaner.isProtectedTopLevelFolder("WhatsApp"));
        assertTrue(SafeStorageCleaner.isProtectedTopLevelFolder("Telegram"));
        assertTrue(SafeStorageCleaner.isProtectedTopLevelFolder("Pictures"));
        assertFalse(SafeStorageCleaner.isProtectedTopLevelFolder("temp_residual"));
    }

    @Test
    public void temporaryFilesAreIdentifiedSafely() {
        assertTrue(SafeStorageCleaner.isCleanableTempFileName("crash.dmp"));
        assertTrue(SafeStorageCleaner.isCleanableTempFileName("debug.log"));
        assertTrue(SafeStorageCleaner.isCleanableTempFileName("cache_chunk.tmp"));
        assertTrue(SafeStorageCleaner.isCleanableTempFileName("old_state.bak"));
        assertTrue(SafeStorageCleaner.isCleanableTempFileName("Thumbs.db"));
        assertTrue(SafeStorageCleaner.isCleanableTempFileName(".thumbdata4-123"));
    }

    @Test
    public void bankingSafetyRequiresAllDevFlagsOff() {
        assertTrue(SamsungDevController.isBankingSafeState(false, false, false));
        assertFalse(SamsungDevController.isBankingSafeState(true, false, false));
        assertFalse(SamsungDevController.isBankingSafeState(false, true, false));
        assertFalse(SamsungDevController.isBankingSafeState(false, false, true));
        assertFalse(SamsungDevController.isBankingSafeState(true, true, true));
    }

    @Test
    public void fivePointBankingAuditDetectsAllTriggers() {
        SamsungDevController.BankingAuditReport clean = SamsungDevController.evaluateBankingAudit(
                false, false, false, true, "opportunistic", "");
        assertTrue(clean.fullyReady);
        assertFalse(clean.criticalBlocked);
        assertEquals(5, clean.passedCount);

        SamsungDevController.BankingAuditReport adguardOnly = SamsungDevController.evaluateBankingAudit(
                false, false, false, true, "hostname", "dns.adguard-dns.com");
        assertFalse(adguardOnly.fullyReady);
        assertFalse(adguardOnly.criticalBlocked);
        assertEquals(4, adguardOnly.passedCount);

        SamsungDevController.BankingAuditReport devOn = SamsungDevController.evaluateBankingAudit(
                true, true, false, false, "hostname", "dns.adguard-dns.com");
        assertFalse(devOn.fullyReady);
        assertTrue(devOn.criticalBlocked);
        assertEquals(1, devOn.passedCount);
    }

    @Test
    public void restrictivePrivateDnsIsDetectedProperly() {
        assertTrue(SamsungDevController.isRestrictivePrivateDns("hostname", "dns.adguard-dns.com"));
        assertTrue(SamsungDevController.isRestrictivePrivateDns("hostname", "abc.dns.nextdns.io"));
        assertFalse(SamsungDevController.isRestrictivePrivateDns("hostname", "one.one.one.one"));
        assertFalse(SamsungDevController.isRestrictivePrivateDns("opportunistic", "dns.adguard-dns.com"));
    }

    @Test
    public void animationScaleFormattingMatchesPresets() {
        assertEquals("0,0x (Instantâneo)", SamsungDevController.formatScale(0.0f));
        assertEquals("0,5x (Fluido)", SamsungDevController.formatScale(0.5f));
        assertEquals("1,0x (Padrão)", SamsungDevController.formatScale(1.0f));
    }

    @Test
    public void electricalPowerAndThermalClassificationWorkCorrectly() {
        assertEquals(1500, SamsungDeviceInspector.normalizeCurrentToMa(1_500_000));
        assertEquals(-420, SamsungDeviceInspector.normalizeCurrentToMa(-420_000));
        assertEquals(850, SamsungDeviceInspector.normalizeCurrentToMa(850));

        float watts = SamsungDeviceInspector.computePowerWatts(2000, 4000);
        assertEquals(8.0f, watts, 0.01f);

        assertEquals(SamsungDeviceInspector.THERMAL_LEVEL_OK,
                SamsungDeviceInspector.classifyThermalLevel(33.0f, 0));
        assertEquals(SamsungDeviceInspector.THERMAL_LEVEL_WARN,
                SamsungDeviceInspector.classifyThermalLevel(39.0f, 1));
        assertEquals(SamsungDeviceInspector.THERMAL_LEVEL_DANGER,
                SamsungDeviceInspector.classifyThermalLevel(42.5f, 1));
    }

    @Test
    public void healthScorePenalizesHighUsageAndThermalStress() {
        int healthy = SamsungDeviceInspector.computeHealthScore(45, 50, 32.0f, false, true);
        int stressed = SamsungDeviceInspector.computeHealthScore(90, 92, 44.0f, true, false);
        assertEquals(100, healthy);
        assertTrue(stressed < 40);
        assertTrue(stressed >= 15);
    }

    @Test
    public void bloatwareFreezerBlocksCriticalSamsungPackages() {
        assertTrue(BloatwareCatalog.isAllowedToFreeze("com.facebook.appmanager"));
        assertTrue(BloatwareCatalog.isAllowedToFreeze("com.samsung.android.arzone"));
        assertTrue(BackgroundAppManager.isKnownBloatwarePackage("com.avast.android.mobilesecurity"));

        // Trava de segurança: Knox, Samsung Account, Wallet/Pay, Launcher e SystemUI nunca podem ser congelados
        assertFalse(BloatwareCatalog.isAllowedToFreeze("com.samsung.android.knox.containercore"));
        assertFalse(BloatwareCatalog.isAllowedToFreeze("com.osp.app.signin"));
        assertFalse(BloatwareCatalog.isAllowedToFreeze("com.samsung.android.spay"));
        assertFalse(BloatwareCatalog.isAllowedToFreeze("com.samsung.android.samsungpass"));
        assertFalse(BloatwareCatalog.isAllowedToFreeze("com.sec.android.app.launcher"));
        assertFalse(BloatwareCatalog.isAllowedToFreeze("com.android.systemui"));
        assertFalse(BloatwareCatalog.isAllowedToFreeze("com.optiiphone.app"));
    }

    @Test
    public void bankingAppCatalogRecognizesBrazilianBanksAndGovBr() {
        assertTrue(BankingAppCatalog.isKnownBankingPackage("com.nu.production"));
        assertTrue(BankingAppCatalog.isKnownBankingPackage("com.itau"));
        assertTrue(BankingAppCatalog.isKnownBankingPackage("br.gov.meugovbr"));
        assertTrue(BankingAppCatalog.isKnownBankingPackage("br.gov.caixa.tem"));
        assertFalse(BankingAppCatalog.isKnownBankingPackage("com.optiiphone.app"));
    }

    @Test
    public void byteFormattingProducesHumanReadableUnits() {
        assertEquals("512 B", SamsungDeviceInspector.formatBytes(512L));
        assertTrue(SamsungDeviceInspector.formatBytes(2L * 1024L * 1024L).contains("MB"));
        assertTrue(SamsungDeviceInspector.formatBytes(4L * 1024L * 1024L * 1024L).contains("GB"));
    }

    @Test
    public void deepCleanerRecognizesExtendedTempAndAdFolders() {
        assertTrue(SafeStorageCleaner.isCleanableTempFileName("chunk.exo"));
        assertTrue(SafeStorageCleaner.isCleanableTempFileName("download.part"));
        assertTrue(SafeStorageCleaner.isCleanableTempFileName("partial.crdownload"));
        assertTrue(SafeStorageCleaner.isCleanableTempFileName("tombstone_01"));
        assertTrue(SafeStorageCleaner.isCleanableTempFileName("anr_2026.trace"));
        assertTrue(SafeStorageCleaner.isCleanableTempFileName("app.log.1"));
        assertTrue(SafeStorageCleaner.isAdOrLogFolderName("UnityAdsCache"));
        assertTrue(SafeStorageCleaner.isAdOrLogFolderName("crashdumps"));
        assertFalse(SafeStorageCleaner.isAdOrLogFolderName("DCIM"));
    }

    @Test
    public void permissionAuditorTracksAllSixPermissions() {
        PermissionAuditor.Status partial = new PermissionAuditor.Status(true, true, false, false, false, false);
        assertEquals(2, partial.grantedCount());
        assertEquals(6, partial.totalCount());
        assertFalse(partial.hasAllStandardPermissions());
        assertEquals(4, partial.missingItems().size());

        PermissionAuditor.Status full = new PermissionAuditor.Status(true, true, true, true, true, true);
        assertEquals(6, full.grantedCount());
        assertTrue(full.hasAllStandardPermissions());
        assertTrue(full.hasEverythingGranted());
        assertEquals(0, full.missingItems().size());
    }

    @Test
    public void deepOptimizationReportCountsAndFormatsMeasures() {
        DeepOptimizer.OptimizationReport report = new DeepOptimizer.OptimizationReport(
                Arrays.asList(
                        new DeepOptimizer.MeasureResult("Armazenamento", "Miniaturas", DeepOptimizer.MeasureStatus.APPLIED, "12 MB limpos"),
                        new DeepOptimizer.MeasureResult("RAM", "Force-stop", DeepOptimizer.MeasureStatus.NEEDS_PERMISSION, "Requer Shizuku"),
                        new DeepOptimizer.MeasureResult("Sistema", "Pastas vazias", DeepOptimizer.MeasureStatus.SKIPPED, "Nenhuma")
                ),
                12L * 1024L * 1024L,
                256L * 1024L * 1024L,
                14,
                3,
                5,
                72,
                91,
                37.5f,
                35.0f,
                true,
                1850L
        );
        assertEquals(1, report.countByStatus(DeepOptimizer.MeasureStatus.APPLIED));
        assertEquals(1, report.countByStatus(DeepOptimizer.MeasureStatus.NEEDS_PERMISSION));
        assertEquals(1, report.countByStatus(DeepOptimizer.MeasureStatus.SKIPPED));
        assertTrue(report.buildCompactSummary().contains("1/3"));
        assertTrue(report.buildDetailedReport().contains("[OK] Miniaturas"));
        assertTrue(report.buildDetailedReport().contains("[PERM] Force-stop"));
        assertTrue(ShizukuBridge.isProtectedFromForceStop("com.whatsapp"));
        assertTrue(ShizukuBridge.isProtectedFromForceStop("com.optiiphone.app"));
        assertFalse(ShizukuBridge.isProtectedFromForceStop("com.example.randomgame"));
    }
}
