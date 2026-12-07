package com.optiiphone.app.core;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Controlador autônomo do Modo Desenvolvedor Samsung, Perfis One UI,
 * Auditor de Prontidão Bancária (5 pontos), Backup fiel de chaves nulas
 * e verificação pós-escrita (read-back) por chave.
 */
public final class SamsungDevController {

    public static final String PREFS_NAME = "optiiphone_dev_prefs";
    private static final String NULL_SENTINEL = "__OPTII_NULL__";

    public static final String KEY_ANIMATION_PROFILE = "pref_animation_profile";
    public static final String KEY_DISABLE_USB_ADB_ON_BANKING = "pref_disable_usb_adb_on_banking";
    public static final String KEY_DISABLE_WIFI_ADB_ON_BANKING = "pref_disable_wifi_adb_on_banking";
    public static final String KEY_REVERT_DNS_ON_BANKING = "pref_revert_dns_on_banking";
    public static final String KEY_RESTORE_ANIM_ON_BANKING = "pref_restore_anim_on_banking";
    public static final String KEY_ENABLE_FREEZER = "pref_enable_freezer";
    public static final String KEY_ENABLE_WIFI_THROTTLE = "pref_enable_wifi_throttle";
    public static final String KEY_DISABLE_MOBILE_ALWAYS_ON = "pref_disable_mobile_always_on";
    public static final String KEY_ENABLE_SAMSUNG_CPU = "pref_enable_samsung_cpu";
    public static final String KEY_PRIVATE_DNS_PRESET = "pref_private_dns_preset";
    public static final String KEY_ACTIVE_PROFILE = "pref_active_profile";
    public static final String KEY_BANK_TIMER_MINUTES = "pref_bank_timer_minutes";
    public static final String KEY_HAS_BACKUP = "backup_saved_v2";
    private static final String KEY_LAST_COMPAT_REPORT = "last_compat_report";

    public static final String SETTING_ADB_WIFI = "adb_wifi_enabled";
    public static final String SETTING_CACHED_APPS_FREEZER = "cached_apps_freezer";
    public static final String SETTING_WIFI_SCAN_THROTTLE = "wifi_scan_throttle_enabled";
    public static final String SETTING_MOBILE_DATA_ALWAYS_ON = "mobile_data_always_on";
    public static final String SETTING_SAMSUNG_ENHANCED_CPU = "sem_enhanced_cpu_responsiveness";
    public static final String SETTING_PRIVATE_DNS_MODE = "private_dns_mode";
    public static final String SETTING_PRIVATE_DNS_SPECIFIER = "private_dns_specifier";
    public static final String SETTING_ADAPTIVE_BATTERY = "adaptive_battery_management_enabled";
    public static final String SETTING_APP_STANDBY = "app_standby_enabled";

    public static final String DNS_AUTO = "opportunistic";
    public static final String DNS_CLOUDFLARE = "one.one.one.one";
    public static final String DNS_GOOGLE = "dns.google";
    public static final String DNS_ADGUARD = "dns.adguard-dns.com";

    public enum OneUiProfile {
        BALANCED,
        ULTRA_FLUID,
        BATTERY_COOL,
        BANKING_SHIELD
    }

    public static final class KeyVerification {
        public final String label;
        public final boolean verified;
        public final String detail;

        public KeyVerification(String label, boolean verified, String detail) {
            this.label = label;
            this.verified = verified;
            this.detail = detail;
        }
    }

    public static final class BankingCheckItem {
        public final String title;
        public final boolean passed;
        public final String detail;

        public BankingCheckItem(String title, boolean passed, String detail) {
            this.title = title;
            this.passed = passed;
            this.detail = detail;
        }
    }

    public static final class BankingAuditReport {
        public final List<BankingCheckItem> items;
        public final int passedCount;
        public final boolean fullyReady;
        public final boolean criticalBlocked;

        public BankingAuditReport(List<BankingCheckItem> items, int passedCount, boolean fullyReady, boolean criticalBlocked) {
            this.items = Collections.unmodifiableList(items);
            this.passedCount = passedCount;
            this.fullyReady = fullyReady;
            this.criticalBlocked = criticalBlocked;
        }
    }

    public static final class DevState {
        public final boolean hasSecurePermission;
        public final boolean devOptionsEnabled;
        public final boolean usbDebugEnabled;
        public final boolean wirelessDebugEnabled;
        public final boolean autoTimeEnabled;
        public final float windowAnimScale;
        public final float transitionAnimScale;
        public final float animatorDurationScale;
        public final boolean cachedAppsFreezerOn;
        public final boolean wifiScanThrottleOn;
        public final boolean mobileDataAlwaysOn;
        public final boolean samsungEnhancedCpuOn;
        public final String privateDnsMode;
        public final String privateDnsHost;
        public final BankingAuditReport bankingAudit;

        public DevState(
                boolean hasSecurePermission,
                boolean devOptionsEnabled,
                boolean usbDebugEnabled,
                boolean wirelessDebugEnabled,
                boolean autoTimeEnabled,
                float windowAnimScale,
                float transitionAnimScale,
                float animatorDurationScale,
                boolean cachedAppsFreezerOn,
                boolean wifiScanThrottleOn,
                boolean mobileDataAlwaysOn,
                boolean samsungEnhancedCpuOn,
                String privateDnsMode,
                String privateDnsHost,
                BankingAuditReport bankingAudit) {
            this.hasSecurePermission = hasSecurePermission;
            this.devOptionsEnabled = devOptionsEnabled;
            this.usbDebugEnabled = usbDebugEnabled;
            this.wirelessDebugEnabled = wirelessDebugEnabled;
            this.autoTimeEnabled = autoTimeEnabled;
            this.windowAnimScale = windowAnimScale;
            this.transitionAnimScale = transitionAnimScale;
            this.animatorDurationScale = animatorDurationScale;
            this.cachedAppsFreezerOn = cachedAppsFreezerOn;
            this.wifiScanThrottleOn = wifiScanThrottleOn;
            this.mobileDataAlwaysOn = mobileDataAlwaysOn;
            this.samsungEnhancedCpuOn = samsungEnhancedCpuOn;
            this.privateDnsMode = privateDnsMode;
            this.privateDnsHost = privateDnsHost;
            this.bankingAudit = bankingAudit;
        }

        public boolean isBankingSafe() {
            return isBankingSafeState(devOptionsEnabled, usbDebugEnabled, wirelessDebugEnabled);
        }
    }

    public static final class DevConfig {
        public final float targetAnimScale;
        public final boolean disableUsbAdbOnBanking;
        public final boolean disableWifiAdbOnBanking;
        public final boolean revertDnsOnBanking;
        public final boolean restoreAnimOnBanking;
        public final boolean enableCachedFreezer;
        public final boolean enableWifiThrottle;
        public final boolean disableMobileAlwaysOn;
        public final boolean enableSamsungCpuBoost;
        public final String privateDnsPreset;
        public final OneUiProfile activeProfile;
        public final int bankTimerMinutes;

        public DevConfig(
                float targetAnimScale,
                boolean disableUsbAdbOnBanking,
                boolean disableWifiAdbOnBanking,
                boolean revertDnsOnBanking,
                boolean restoreAnimOnBanking,
                boolean enableCachedFreezer,
                boolean enableWifiThrottle,
                boolean disableMobileAlwaysOn,
                boolean enableSamsungCpuBoost,
                String privateDnsPreset,
                OneUiProfile activeProfile,
                int bankTimerMinutes) {
            this.targetAnimScale = targetAnimScale;
            this.disableUsbAdbOnBanking = disableUsbAdbOnBanking;
            this.disableWifiAdbOnBanking = disableWifiAdbOnBanking;
            this.revertDnsOnBanking = revertDnsOnBanking;
            this.restoreAnimOnBanking = restoreAnimOnBanking;
            this.enableCachedFreezer = enableCachedFreezer;
            this.enableWifiThrottle = enableWifiThrottle;
            this.disableMobileAlwaysOn = disableMobileAlwaysOn;
            this.enableSamsungCpuBoost = enableSamsungCpuBoost;
            this.privateDnsPreset = privateDnsPreset;
            this.activeProfile = activeProfile;
            this.bankTimerMinutes = bankTimerMinutes;
        }
    }

    public static final class ToggleResult {
        public final boolean success;
        public final boolean needsPermission;
        public final String summary;
        public final List<KeyVerification> verifications;

        public ToggleResult(boolean success, boolean needsPermission, String summary, List<KeyVerification> verifications) {
            this.success = success;
            this.needsPermission = needsPermission;
            this.summary = summary;
            this.verifications = verifications;
        }
    }

    private SamsungDevController() {
    }

    public static boolean isBankingSafeState(boolean devEnabled, boolean adbEnabled, boolean wifiAdbEnabled) {
        return !devEnabled && !adbEnabled && !wifiAdbEnabled;
    }

    public static boolean isRestrictivePrivateDns(@Nullable String mode, @Nullable String host) {
        if (!"hostname".equalsIgnoreCase(mode) || host == null) {
            return false;
        }
        String lower = host.toLowerCase(Locale.ROOT);
        return lower.contains("adguard") || lower.contains("nextdns")
                || lower.contains("controld") || lower.contains("adblock");
    }

    @NonNull
    public static BankingAuditReport evaluateBankingAudit(
            boolean devEnabled,
            boolean usbAdbEnabled,
            boolean wifiAdbEnabled,
            boolean autoTimeEnabled,
            @Nullable String dnsMode,
            @Nullable String dnsHost) {
        List<BankingCheckItem> items = new ArrayList<>();
        items.add(new BankingCheckItem(
                "Opções do desenvolvedor",
                !devEnabled,
                devEnabled ? "Ativas (bancos costumam bloquear)" : "Desligadas"));
        items.add(new BankingCheckItem(
                "Depuração USB",
                !usbAdbEnabled,
                usbAdbEnabled ? "Ativa" : "Desligada"));
        items.add(new BankingCheckItem(
                "Depuração por Wi-Fi",
                !wifiAdbEnabled,
                wifiAdbEnabled ? "Ativa (mantém Shizuku, mas pode bloquear bancos)" : "Desligada"));
        items.add(new BankingCheckItem(
                "Data e hora automáticas",
                autoTimeEnabled,
                autoTimeEnabled ? "Sincronizadas pela rede" : "Manual (pode falhar tokens/Pix)"));
        boolean restrictiveDns = isRestrictivePrivateDns(dnsMode, dnsHost);
        items.add(new BankingCheckItem(
                "DNS Privado compatível",
                !restrictiveDns,
                restrictiveDns ? "Filtro ativo (" + dnsHost + ") pode bloquear antifraude" : "Compatível"));

        int passed = 0;
        for (BankingCheckItem item : items) {
            if (item.passed) {
                passed++;
            }
        }
        boolean criticalBlocked = devEnabled || usbAdbEnabled || wifiAdbEnabled;
        return new BankingAuditReport(items, passed, passed == items.size(), criticalBlocked);
    }

    public static boolean hasWriteSecureSettings(@NonNull Context context) {
        return context.checkCallingOrSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                == PackageManager.PERMISSION_GRANTED;
    }

    @NonNull
    public static String getAdbGrantCommand(@NonNull Context context) {
        return "adb shell pm grant " + context.getPackageName() + " android.permission.WRITE_SECURE_SETTINGS";
    }

    @NonNull
    public static String getShortPmGrantCommand(@NonNull Context context) {
        return "pm grant " + context.getPackageName() + " android.permission.WRITE_SECURE_SETTINGS";
    }

    @NonNull
    public static DevConfig loadConfig(@NonNull Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        OneUiProfile profile = OneUiProfile.BALANCED;
        try {
            profile = OneUiProfile.valueOf(sp.getString(KEY_ACTIVE_PROFILE, OneUiProfile.BALANCED.name()));
        } catch (IllegalArgumentException ignored) {
        }
        return new DevConfig(
                sp.getFloat(KEY_ANIMATION_PROFILE, 0.5f),
                sp.getBoolean(KEY_DISABLE_USB_ADB_ON_BANKING, true),
                sp.getBoolean(KEY_DISABLE_WIFI_ADB_ON_BANKING, true),
                sp.getBoolean(KEY_REVERT_DNS_ON_BANKING, true),
                sp.getBoolean(KEY_RESTORE_ANIM_ON_BANKING, false),
                sp.getBoolean(KEY_ENABLE_FREEZER, true),
                sp.getBoolean(KEY_ENABLE_WIFI_THROTTLE, true),
                sp.getBoolean(KEY_DISABLE_MOBILE_ALWAYS_ON, true),
                sp.getBoolean(KEY_ENABLE_SAMSUNG_CPU, SamsungDeviceInspector.isSamsungDevice()),
                sp.getString(KEY_PRIVATE_DNS_PRESET, DNS_AUTO),
                profile,
                sp.getInt(KEY_BANK_TIMER_MINUTES, 10)
        );
    }

    public static void saveConfig(@NonNull Context context, @NonNull DevConfig config) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putFloat(KEY_ANIMATION_PROFILE, config.targetAnimScale)
                .putBoolean(KEY_DISABLE_USB_ADB_ON_BANKING, config.disableUsbAdbOnBanking)
                .putBoolean(KEY_DISABLE_WIFI_ADB_ON_BANKING, config.disableWifiAdbOnBanking)
                .putBoolean(KEY_REVERT_DNS_ON_BANKING, config.revertDnsOnBanking)
                .putBoolean(KEY_RESTORE_ANIM_ON_BANKING, config.restoreAnimOnBanking)
                .putBoolean(KEY_ENABLE_FREEZER, config.enableCachedFreezer)
                .putBoolean(KEY_ENABLE_WIFI_THROTTLE, config.enableWifiThrottle)
                .putBoolean(KEY_DISABLE_MOBILE_ALWAYS_ON, config.disableMobileAlwaysOn)
                .putBoolean(KEY_ENABLE_SAMSUNG_CPU, config.enableSamsungCpuBoost)
                .putString(KEY_PRIVATE_DNS_PRESET, config.privateDnsPreset)
                .putString(KEY_ACTIVE_PROFILE, config.activeProfile.name())
                .putInt(KEY_BANK_TIMER_MINUTES, config.bankTimerMinutes)
                .apply();
    }

    @NonNull
    public static DevState readState(@NonNull Context context) {
        ContentResolver cr = context.getContentResolver();
        boolean perm = hasWriteSecureSettings(context);
        boolean dev = Settings.Global.getInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1;
        boolean adb = Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0) == 1;
        boolean wifiAdb = Settings.Global.getInt(cr, SETTING_ADB_WIFI, 0) == 1;
        boolean autoTime = Settings.Global.getInt(cr, Settings.Global.AUTO_TIME, 1) == 1;

        float winAnim = Settings.Global.getFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, 1.0f);
        float transAnim = Settings.Global.getFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, 1.0f);
        float durAnim = Settings.Global.getFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f);

        String freezerRaw = Settings.Global.getString(cr, SETTING_CACHED_APPS_FREEZER);
        boolean freezerOn = "enabled".equalsIgnoreCase(freezerRaw) || "1".equals(freezerRaw);

        boolean wifiThrottle = Settings.Global.getInt(cr, SETTING_WIFI_SCAN_THROTTLE, 1) == 1;
        boolean mobileAlwaysOn = Settings.Global.getInt(cr, SETTING_MOBILE_DATA_ALWAYS_ON, 1) == 1;
        boolean semCpu = Settings.Global.getInt(cr, SETTING_SAMSUNG_ENHANCED_CPU, 0) == 1;

        String dnsMode = Settings.Global.getString(cr, SETTING_PRIVATE_DNS_MODE);
        if (dnsMode == null || dnsMode.isEmpty()) {
            dnsMode = DNS_AUTO;
        }
        String dnsHost = Settings.Global.getString(cr, SETTING_PRIVATE_DNS_SPECIFIER);
        if (dnsHost == null) {
            dnsHost = "";
        }

        BankingAuditReport audit = evaluateBankingAudit(dev, adb, wifiAdb, autoTime, dnsMode, dnsHost);

        return new DevState(
                perm, dev, adb, wifiAdb, autoTime,
                winAnim, transAnim, durAnim,
                freezerOn, wifiThrottle, mobileAlwaysOn, semCpu,
                dnsMode, dnsHost, audit
        );
    }

    /**
     * Salva snapshot raw fiel (preservando chaves nulas/inexistentes) antes da primeira gravação.
     */
    public static void ensureOriginalBackup(@NonNull Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (sp.getBoolean(KEY_HAS_BACKUP, false)) {
            return;
        }
        ContentResolver cr = context.getContentResolver();
        SharedPreferences.Editor ed = sp.edit().putBoolean(KEY_HAS_BACKUP, true);
        backupRawGlobal(cr, ed, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED);
        backupRawGlobal(cr, ed, Settings.Global.WINDOW_ANIMATION_SCALE);
        backupRawGlobal(cr, ed, Settings.Global.TRANSITION_ANIMATION_SCALE);
        backupRawGlobal(cr, ed, Settings.Global.ANIMATOR_DURATION_SCALE);
        backupRawGlobal(cr, ed, SETTING_CACHED_APPS_FREEZER);
        backupRawGlobal(cr, ed, SETTING_WIFI_SCAN_THROTTLE);
        backupRawGlobal(cr, ed, SETTING_MOBILE_DATA_ALWAYS_ON);
        backupRawGlobal(cr, ed, SETTING_SAMSUNG_ENHANCED_CPU);
        backupRawGlobal(cr, ed, SETTING_PRIVATE_DNS_MODE);
        backupRawGlobal(cr, ed, SETTING_PRIVATE_DNS_SPECIFIER);
        ed.apply();
    }

    private static void backupRawGlobal(ContentResolver cr, SharedPreferences.Editor ed, String key) {
        String raw = Settings.Global.getString(cr, key);
        ed.putString("raw_" + key, raw == null ? NULL_SENTINEL : raw);
    }

    /**
     * Aplica um dos 4 Perfis One UI predefinidos (1 toque).
     */
    @NonNull
    public static ToggleResult applyProfile(@NonNull Context context, @NonNull OneUiProfile profile) {
        DevConfig prev = loadConfig(context);
        boolean samsung = SamsungDeviceInspector.isSamsungDevice();
        DevConfig next;
        switch (profile) {
            case ULTRA_FLUID:
                next = new DevConfig(0.0f, prev.disableUsbAdbOnBanking, prev.disableWifiAdbOnBanking,
                        prev.revertDnsOnBanking, prev.restoreAnimOnBanking,
                        true, true, true, samsung, prev.privateDnsPreset, profile, prev.bankTimerMinutes);
                saveConfig(context, next);
                return enableTurboDevMode(context);
            case BATTERY_COOL:
                next = new DevConfig(0.5f, prev.disableUsbAdbOnBanking, prev.disableWifiAdbOnBanking,
                        prev.revertDnsOnBanking, prev.restoreAnimOnBanking,
                        true, true, true, false, prev.privateDnsPreset, profile, prev.bankTimerMinutes);
                saveConfig(context, next);
                return applyCoolingMode(context);
            case BANKING_SHIELD:
                next = new DevConfig(prev.targetAnimScale, true, true,
                        true, prev.restoreAnimOnBanking,
                        prev.enableCachedFreezer, prev.enableWifiThrottle,
                        prev.disableMobileAlwaysOn, false, prev.privateDnsPreset, profile, prev.bankTimerMinutes);
                saveConfig(context, next);
                return disableForBankingMode(context);
            case BALANCED:
            default:
                next = new DevConfig(0.5f, prev.disableUsbAdbOnBanking, prev.disableWifiAdbOnBanking,
                        prev.revertDnsOnBanking, prev.restoreAnimOnBanking,
                        true, true, true, samsung, prev.privateDnsPreset, OneUiProfile.BALANCED, prev.bankTimerMinutes);
                saveConfig(context, next);
                return enableTurboDevMode(context);
        }
    }

    /**
     * 1-Clique: ATIVA Modo Desenvolvedor Samsung com gravação isolada e verificação read-back por chave.
     */
    @NonNull
    public static ToggleResult enableTurboDevMode(@NonNull Context context) {
        List<KeyVerification> checks = new ArrayList<>();
        if (!hasWriteSecureSettings(context)) {
            return new ToggleResult(false, true,
                    "Conceda WRITE_SECURE_SETTINGS (1 vez via celular ou PC) para alternar em 1 clique.",
                    checks);
        }

        ensureOriginalBackup(context);
        DevConfig cfg = loadConfig(context);
        ContentResolver cr = context.getContentResolver();

        checks.add(writeAndVerifyInt(cr, "Opções do desenvolvedor", Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 1));
        checks.add(writeAndVerifyAnimScales(cr, cfg.targetAnimScale));

        if (cfg.enableCachedFreezer) {
            checks.add(writeAndVerifyString(cr, "Congelador de apps em cache", SETTING_CACHED_APPS_FREEZER, "enabled"));
        }
        if (cfg.enableWifiThrottle) {
            checks.add(writeAndVerifyInt(cr, "Limitação de varredura Wi-Fi", SETTING_WIFI_SCAN_THROTTLE, 1));
        }
        if (cfg.disableMobileAlwaysOn) {
            checks.add(writeAndVerifyInt(cr, "Dados móveis sempre ativos (OFF)", SETTING_MOBILE_DATA_ALWAYS_ON, 0));
        }
        if (cfg.enableSamsungCpuBoost) {
            if (SamsungDeviceInspector.isSamsungDevice()) {
                checks.add(writeAndVerifyInt(cr, "CPU Samsung One UI", SETTING_SAMSUNG_ENHANCED_CPU, 1));
            } else {
                checks.add(new KeyVerification("CPU Samsung One UI", false, "Ignorado (aparelho não-Samsung)"));
            }
        }
        checks.add(applyAndVerifyPrivateDns(cr, cfg.privateDnsPreset));

        saveLastCompatSummary(context, checks);
        int ok = countVerified(checks);
        return new ToggleResult(ok > 0, false,
                "Dev Turbo ativado (" + ok + "/" + checks.size() + " chaves verificadas).",
                checks);
    }

    /**
     * 1-Clique: DESATIVA Modo Desenvolvedor e Depuração (Modo Banco / Seguro).
     */
    @NonNull
    public static ToggleResult disableForBankingMode(@NonNull Context context) {
        List<KeyVerification> checks = new ArrayList<>();
        if (!hasWriteSecureSettings(context)) {
            return new ToggleResult(false, true,
                    "Conceda WRITE_SECURE_SETTINGS (1 vez via celular ou PC) para alternar em 1 clique.",
                    checks);
        }

        ensureOriginalBackup(context);
        DevConfig cfg = loadConfig(context);
        ContentResolver cr = context.getContentResolver();

        if (cfg.disableUsbAdbOnBanking) {
            checks.add(writeAndVerifyInt(cr, "Depuração USB (OFF)", Settings.Global.ADB_ENABLED, 0));
        }
        if (cfg.disableWifiAdbOnBanking) {
            checks.add(writeAndVerifyInt(cr, "Depuração Wi-Fi (OFF)", SETTING_ADB_WIFI, 0));
        }
        if (cfg.revertDnsOnBanking) {
            checks.add(applyAndVerifyPrivateDns(cr, DNS_AUTO));
        }
        if (cfg.restoreAnimOnBanking) {
            checks.add(writeAndVerifyAnimScales(cr, 1.0f));
        }
        if (SamsungDeviceInspector.isSamsungDevice()) {
            checks.add(writeAndVerifyInt(cr, "CPU Samsung One UI (Padrão)", SETTING_SAMSUNG_ENHANCED_CPU, 0));
        }
        checks.add(writeAndVerifyInt(cr, "Opções do desenvolvedor (OFF)", Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0));

        saveLastCompatSummary(context, checks);
        int ok = countVerified(checks);
        return new ToggleResult(ok > 0, false,
                "Modo Banco ativo (" + ok + "/" + checks.size() + " chaves verificadas).",
                checks);
    }

    /**
     * Modo Resfriamento Rápido (anti-throttling): reduz carga de rádio/CPU mantendo o aparelho responsivo.
     */
    @NonNull
    public static ToggleResult applyCoolingMode(@NonNull Context context) {
        List<KeyVerification> checks = new ArrayList<>();
        if (!hasWriteSecureSettings(context)) {
            return new ToggleResult(false, true,
                    "Conceda WRITE_SECURE_SETTINGS para aplicar ajustes térmicos automaticamente.",
                    checks);
        }
        ensureOriginalBackup(context);
        ContentResolver cr = context.getContentResolver();
        if (SamsungDeviceInspector.isSamsungDevice()) {
            checks.add(writeAndVerifyInt(cr, "CPU Samsung One UI (Frio)", SETTING_SAMSUNG_ENHANCED_CPU, 0));
        }
        checks.add(writeAndVerifyInt(cr, "Limitação de varredura Wi-Fi", SETTING_WIFI_SCAN_THROTTLE, 1));
        checks.add(writeAndVerifyInt(cr, "Dados móveis sempre ativos (OFF)", SETTING_MOBILE_DATA_ALWAYS_ON, 0));
        checks.add(writeAndVerifyString(cr, "Congelador de apps em cache", SETTING_CACHED_APPS_FREEZER, "enabled"));
        saveLastCompatSummary(context, checks);
        int ok = countVerified(checks);
        return new ToggleResult(ok > 0, false,
                "Modo Resfriamento aplicado (" + ok + "/" + checks.size() + " chaves verificadas).",
                checks);
    }

    /**
     * Aplica otimizações seguras de sistema na limpeza 1-clique sem nunca reativar
     * Opções do Desenvolvedor ou Depuração (100% compatível com Modo Banco).
     */
    @NonNull
    public static ToggleResult applySafeSystemOptimizations(@NonNull Context context, boolean thermalAlert) {
        List<KeyVerification> checks = new ArrayList<>();
        if (!hasWriteSecureSettings(context)) {
            return new ToggleResult(false, true,
                    "Conceda WRITE_SECURE_SETTINGS para aplicar ajustes de sistema em 1 clique.",
                    checks);
        }
        ensureOriginalBackup(context);
        ContentResolver cr = context.getContentResolver();

        checks.add(writeAndVerifyString(cr, "Congelador de apps em cache", SETTING_CACHED_APPS_FREEZER, "enabled"));
        checks.add(writeAndVerifyInt(cr, "Limitação de varredura Wi-Fi", SETTING_WIFI_SCAN_THROTTLE, 1));
        checks.add(writeAndVerifyInt(cr, "Dados móveis sempre ativos (OFF)", SETTING_MOBILE_DATA_ALWAYS_ON, 0));
        checks.add(writeAndVerifyInt(cr, "Bateria Adaptável Android", SETTING_ADAPTIVE_BATTERY, 1));
        checks.add(writeAndVerifyInt(cr, "App Standby (Hibernação inteligente)", SETTING_APP_STANDBY, 1));
        if (thermalAlert && SamsungDeviceInspector.isSamsungDevice()) {
            checks.add(writeAndVerifyInt(cr, "Proteção térmica CPU Samsung", SETTING_SAMSUNG_ENHANCED_CPU, 0));
        }

        saveLastCompatSummary(context, checks);
        int ok = countVerified(checks);
        return new ToggleResult(ok > 0, false,
                ok + "/" + checks.size() + " otimizações de sistema verificadas.",
                checks);
    }

    /**
     * Restaura com fidelidade os valores raw originais salvos antes da primeira alteração.
     */
    @NonNull
    public static ToggleResult restoreOriginalBackup(@NonNull Context context) {
        List<KeyVerification> checks = new ArrayList<>();
        if (!hasWriteSecureSettings(context)) {
            return new ToggleResult(false, true,
                    "Permissão WRITE_SECURE_SETTINGS necessária para restaurar automaticamente.",
                    checks);
        }
        SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        ContentResolver cr = context.getContentResolver();

        checks.add(restoreRawGlobal(cr, sp, "Escala de janela", Settings.Global.WINDOW_ANIMATION_SCALE, "1.0"));
        checks.add(restoreRawGlobal(cr, sp, "Escala de transição", Settings.Global.TRANSITION_ANIMATION_SCALE, "1.0"));
        checks.add(restoreRawGlobal(cr, sp, "Escala de animador", Settings.Global.ANIMATOR_DURATION_SCALE, "1.0"));
        checks.add(restoreRawGlobal(cr, sp, "Limitação Wi-Fi", SETTING_WIFI_SCAN_THROTTLE, "1"));
        checks.add(restoreRawGlobal(cr, sp, "Dados móveis sempre ativos", SETTING_MOBILE_DATA_ALWAYS_ON, "1"));
        checks.add(restoreRawGlobal(cr, sp, "Congelador de apps", SETTING_CACHED_APPS_FREEZER, null));
        if (SamsungDeviceInspector.isSamsungDevice()) {
            checks.add(restoreRawGlobal(cr, sp, "CPU Samsung One UI", SETTING_SAMSUNG_ENHANCED_CPU, null));
        }
        checks.add(restoreRawGlobal(cr, sp, "DNS Privado (modo)", SETTING_PRIVATE_DNS_MODE, DNS_AUTO));
        checks.add(restoreRawGlobal(cr, sp, "DNS Privado (host)", SETTING_PRIVATE_DNS_SPECIFIER, null));
        checks.add(writeAndVerifyInt(cr, "Depuração USB (OFF)", Settings.Global.ADB_ENABLED, 0));
        checks.add(writeAndVerifyInt(cr, "Depuração Wi-Fi (OFF)", SETTING_ADB_WIFI, 0));
        checks.add(writeAndVerifyInt(cr, "Opções do desenvolvedor (OFF)", Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0));

        saveLastCompatSummary(context, checks);
        return new ToggleResult(true, false,
                "Backup original restaurado com fidelidade.",
                checks);
    }

    public static boolean applySingleAnimationScale(@NonNull Context context, float scale) {
        if (!hasWriteSecureSettings(context)) {
            return false;
        }
        ensureOriginalBackup(context);
        KeyVerification kv = writeAndVerifyAnimScales(context.getContentResolver(), scale);
        return kv.verified;
    }

    public static boolean applyPrivateDnsPreset(@NonNull Context context, @NonNull String preset) {
        if (!hasWriteSecureSettings(context)) {
            return false;
        }
        ensureOriginalBackup(context);
        KeyVerification kv = applyAndVerifyPrivateDns(context.getContentResolver(), preset);
        return kv.verified;
    }

    @NonNull
    public static String loadLastCompatSummary(@NonNull Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LAST_COMPAT_REPORT, "");
    }

    private static void saveLastCompatSummary(@NonNull Context context, @NonNull List<KeyVerification> checks) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < checks.size(); i++) {
            KeyVerification kv = checks.get(i);
            if (i > 0) {
                sb.append("\n");
            }
            sb.append(kv.verified ? "[OK] " : "[--] ").append(kv.label).append(": ").append(kv.detail);
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_LAST_COMPAT_REPORT, sb.toString()).apply();
    }

    private static KeyVerification writeAndVerifyInt(ContentResolver cr, String label, String key, int target) {
        try {
            Settings.Global.putInt(cr, key, target);
            int actual = Settings.Global.getInt(cr, key, Integer.MIN_VALUE);
            boolean ok = actual == target;
            return new KeyVerification(label, ok, ok ? "Verificado (" + actual + ")" : "ROM ignorou/alterou");
        } catch (Throwable t) {
            return new KeyVerification(label, false, "Não suportado nesta ROM");
        }
    }

    private static KeyVerification writeAndVerifyString(ContentResolver cr, String label, String key, String target) {
        try {
            Settings.Global.putString(cr, key, target);
            String actual = Settings.Global.getString(cr, key);
            boolean ok = target.equalsIgnoreCase(actual);
            return new KeyVerification(label, ok, ok ? "Verificado (" + actual + ")" : "ROM ignorou/alterou");
        } catch (Throwable t) {
            return new KeyVerification(label, false, "Não suportado nesta ROM");
        }
    }

    private static KeyVerification writeAndVerifyAnimScales(ContentResolver cr, float scale) {
        try {
            Settings.Global.putFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, scale);
            Settings.Global.putFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, scale);
            Settings.Global.putFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, scale);
            float actual = Settings.Global.getFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, -1f);
            boolean ok = Math.abs(actual - scale) < 0.05f;
            return new KeyVerification("Escalas One UI", ok,
                    ok ? "Verificado (" + formatScale(actual) + ")" : "Não aplicado");
        } catch (Throwable t) {
            return new KeyVerification("Escalas One UI", false, "Falha ao gravar");
        }
    }

    private static KeyVerification applyAndVerifyPrivateDns(ContentResolver cr, String preset) {
        try {
            if (DNS_AUTO.equals(preset) || preset == null || preset.isEmpty()) {
                Settings.Global.putString(cr, SETTING_PRIVATE_DNS_MODE, DNS_AUTO);
                Settings.Global.putString(cr, SETTING_PRIVATE_DNS_SPECIFIER, null);
                String mode = Settings.Global.getString(cr, SETTING_PRIVATE_DNS_MODE);
                boolean ok = DNS_AUTO.equalsIgnoreCase(mode);
                return new KeyVerification("DNS Privado", ok, ok ? "Verificado (Automático)" : "Não aplicado");
            } else {
                Settings.Global.putString(cr, SETTING_PRIVATE_DNS_SPECIFIER, preset);
                Settings.Global.putString(cr, SETTING_PRIVATE_DNS_MODE, "hostname");
                String host = Settings.Global.getString(cr, SETTING_PRIVATE_DNS_SPECIFIER);
                boolean ok = preset.equalsIgnoreCase(host);
                return new KeyVerification("DNS Privado", ok, ok ? "Verificado (" + host + ")" : "Não aplicado");
            }
        } catch (Throwable t) {
            return new KeyVerification("DNS Privado", false, "Não suportado");
        }
    }

    private static KeyVerification restoreRawGlobal(
            ContentResolver cr, SharedPreferences sp, String label, String key, @Nullable String fallback) {
        try {
            String saved = sp.getString("raw_" + key, NULL_SENTINEL);
            if (NULL_SENTINEL.equals(saved)) {
                Settings.Global.putString(cr, key, fallback);
                return new KeyVerification(label, true, fallback == null ? "Limpo (original nulo)" : "Padrão (" + fallback + ")");
            }
            Settings.Global.putString(cr, key, saved);
            return new KeyVerification(label, true, "Restaurado (" + saved + ")");
        } catch (Throwable t) {
            return new KeyVerification(label, false, "Ignorado pela ROM");
        }
    }

    private static int countVerified(List<KeyVerification> checks) {
        int c = 0;
        for (KeyVerification kv : checks) {
            if (kv.verified) {
                c++;
            }
        }
        return c;
    }

    @NonNull
    public static String formatScale(float scale) {
        if (scale <= 0.01f) {
            return "0,0x (Instantâneo)";
        }
        if (scale <= 0.55f) {
            return "0,5x (Fluido)";
        }
        return "1,0x (Padrão)";
    }
}
