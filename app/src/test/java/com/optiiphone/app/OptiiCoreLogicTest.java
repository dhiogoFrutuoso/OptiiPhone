package com.optiiphone.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.optiiphone.app.core.BackgroundAppManager;
import com.optiiphone.app.core.SafeStorageCleaner;
import com.optiiphone.app.core.SamsungDevController;
import com.optiiphone.app.core.SamsungDeviceInspector;

import org.junit.Test;

public class OptiiCoreLogicTest {

    @Test
    public void apkAndPersonalFilesAreAlwaysProtected() {
        assertTrue(SafeStorageCleaner.isApkFileName("OptiiPhone-1.0.0.apk"));
        assertTrue(SafeStorageCleaner.isApkFileName("Freesic-1.4.0.APK"));
        assertTrue(SafeStorageCleaner.isApkFileName("bundle.apks"));
        assertTrue(SafeStorageCleaner.isProtectedFileName("app-release.apk"));
        assertTrue(SafeStorageCleaner.isProtectedFileName("foto_ferias.jpg"));
        assertTrue(SafeStorageCleaner.isProtectedFileName("comprovante.pdf"));
        assertTrue(SafeStorageCleaner.isProtectedFileName("chave.jks"));

        // Nenhum arquivo protegido pode ser marcado como limpável
        assertFalse(SafeStorageCleaner.isCleanableTempFileName("OptiiPhone-1.0.0.apk"));
        assertFalse(SafeStorageCleaner.isCleanableTempFileName("backup.zip"));
        assertFalse(SafeStorageCleaner.isCleanableTempFileName("nota.txt"));
    }

    @Test
    public void personalFoldersAreProtected() {
        assertTrue(SafeStorageCleaner.isProtectedTopLevelFolder("DCIM"));
        assertTrue(SafeStorageCleaner.isProtectedTopLevelFolder("Download"));
        assertTrue(SafeStorageCleaner.isProtectedTopLevelFolder("Downloads"));
        assertTrue(SafeStorageCleaner.isProtectedTopLevelFolder("Documents"));
        assertTrue(SafeStorageCleaner.isProtectedTopLevelFolder("WhatsApp"));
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
    public void animationScaleFormattingMatchesPresets() {
        assertEquals("0,0x (Instantâneo)", SamsungDevController.formatScale(0.0f));
        assertEquals("0,5x (Fluido)", SamsungDevController.formatScale(0.5f));
        assertEquals("1,0x (Padrão)", SamsungDevController.formatScale(1.0f));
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
    public void knownSamsungRedundantPackagesAreFlagged() {
        assertTrue(BackgroundAppManager.isKnownBloatwarePackage("com.facebook.appmanager"));
        assertTrue(BackgroundAppManager.isKnownBloatwarePackage("com.samsung.android.arzone"));
        assertTrue(BackgroundAppManager.isKnownBloatwarePackage("com.avast.android.mobilesecurity"));
        assertFalse(BackgroundAppManager.isKnownBloatwarePackage("com.optiiphone.app"));
    }

    @Test
    public void byteFormattingProducesHumanReadableUnits() {
        assertEquals("512 B", SamsungDeviceInspector.formatBytes(512L));
        assertTrue(SamsungDeviceInspector.formatBytes(2L * 1024L * 1024L).contains("MB"));
        assertTrue(SamsungDeviceInspector.formatBytes(4L * 1024L * 1024L * 1024L).contains("GB"));
    }
}
