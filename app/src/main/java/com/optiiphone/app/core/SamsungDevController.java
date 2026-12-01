package com.optiiphone.app.core;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.provider.Settings;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Controlador autônomo do Modo Desenvolvedor Samsung e configurações avançadas.
 *
 * Quando a permissão WRITE_SECURE_SETTINGS foi concedida uma única vez (via ADB ou Shizuku),
 * ela permanece ativa mesmo após reiniciar o celular ou desligar o Modo Desenvolvedor,
 * permitindo alternar entre "Modo Turbo Dev" e "Modo Banco Seguro" em 1 clique.
 */
public final class SamsungDevController {

    public static final String PREFS_NAME = "optiiphone_dev_prefs";

    public static final String KEY_ANIMATION_PROFILE = "pref_animation_profile";
    public static final String KEY_DISABLE_ADB_ON_BANKING = "pref_disable_adb_on_banking";
    public static final String KEY_RESTORE_ANIM_ON_BANKING = "pref_restore_anim_on_banking";
    public static final String KEY_ENABLE_FREEZER = "pref_enable_freezer";
    public static final String KEY_ENABLE_WIFI_THROTTLE = "pref_enable_wifi_throttle";
    public static final String KEY_DISABLE_MOBILE_ALWAYS_ON = "pref_disable_mobile_always_on";
    public static final String KEY_ENABLE_SAMSUNG_CPU = "pref_enable_samsung_cpu";
    public static final String KEY_PRIVATE_DNS_PRESET = "pref_private_dns_preset";
    public static final String KEY_HAS_BACKUP = "backup_saved";

    public static final String SETTING_ADB_WIFI = "adb_wifi_enabled";
    public static final String SETTING_CACHED_APPS_FREEZER = "cached_apps_freezer";
    public static final String SETTING_WIFI_SCAN_THROTTLE = "wifi_scan_throttle_enabled";
    public static final String SETTING_MOBILE_DATA_ALWAYS_ON = "mobile_data_always_on";
    public static final String SETTING_SAMSUNG_ENHANCED_CPU = "sem_enhanced_cpu_responsiveness";
    public static final String SETTING_PRIVATE_DNS_MODE = "private_dns_mode";
    public static final String SETTING_PRIVATE_DNS_SPECIFIER = "private_dns_specifier";

    public static final String DNS_AUTO = "opportunistic";
    public static final String DNS_CLOUDFLARE = "one.one.one.one";
    public static final String DNS_GOOGLE = "dns.google";
    public static final String DNS_ADGUARD = "dns.adguard-dns.com";

    public static final class DevState {
        public final boolean hasSecurePermission;
        public final boolean devOptionsEnabled;
        public final boolean usbDebugEnabled;
        public final boolean wirelessDebugEnabled;
        public final float windowAnimScale;
        public final float transitionAnimScale;
        public final float animatorDurationScale;
        public final boolean cachedAppsFreezerOn;
        public final boolean wifiScanThrottleOn;
        public final boolean mobileDataAlwaysOn;
        public final boolean samsungEnhancedCpuOn;
        public final String privateDnsMode;
        public final String privateDnsHost;

        public DevState(
                boolean hasSecurePermission,
                boolean devOptionsEnabled,
                boolean usbDebugEnabled,
                boolean wirelessDebugEnabled,
                float windowAnimScale,
                float transitionAnimScale,
                float animatorDurationScale,
                boolean cachedAppsFreezerOn,
                boolean wifiScanThrottleOn,
                boolean mobileDataAlwaysOn,
                boolean samsungEnhancedCpuOn,
                String privateDnsMode,
                String privateDnsHost) {
            this.hasSecurePermission = hasSecurePermission;
            this.devOptionsEnabled = devOptionsEnabled;
            this.usbDebugEnabled = usbDebugEnabled;
            this.wirelessDebugEnabled = wirelessDebugEnabled;
            this.windowAnimScale = windowAnimScale;
            this.transitionAnimScale = transitionAnimScale;
            this.animatorDurationScale = animatorDurationScale;
            this.cachedAppsFreezerOn = cachedAppsFreezerOn;
            this.wifiScanThrottleOn = wifiScanThrottleOn;
            this.mobileDataAlwaysOn = mobileDataAlwaysOn;
            this.samsungEnhancedCpuOn = samsungEnhancedCpuOn;
            this.privateDnsMode = privateDnsMode;
            this.privateDnsHost = privateDnsHost;
        }

        /**
         * Apps bancários e governamentais verificam principalmente se
         * Opções do Desenvolvedor, Depuração USB ou Depuração Wi-Fi estão ligadas.
         */
        public boolean isBankingSafe() {
            return isBankingSafeState(devOptionsEnabled, usbDebugEnabled, wirelessDebugEnabled);
        }

        public boolean areAnimationsTuned() {
            return windowAnimScale <= 0.51f && transitionAnimScale <= 0.51f && animatorDurationScale <= 0.51f;
        }
    }

    public static final class DevConfig {
        public final float targetAnimScale;
        public final boolean disableAdbOnBanking;
        public final boolean restoreAnimOnBanking;
        public final boolean enableCachedFreezer;
        public final boolean enableWifiThrottle;
        public final boolean disableMobileAlwaysOn;
        public final boolean enableSamsungCpuBoost;
        public final String privateDnsPreset;

        public DevConfig(
                float targetAnimScale,
                boolean disableAdbOnBanking,
                boolean restoreAnimOnBanking,
                boolean enableCachedFreezer,
                boolean enableWifiThrottle,
                boolean disableMobileAlwaysOn,
                boolean enableSamsungCpuBoost,
                String privateDnsPreset) {
            this.targetAnimScale = targetAnimScale;
            this.disableAdbOnBanking = disableAdbOnBanking;
            this.restoreAnimOnBanking = restoreAnimOnBanking;
            this.enableCachedFreezer = enableCachedFreezer;
            this.enableWifiThrottle = enableWifiThrottle;
            this.disableMobileAlwaysOn = disableMobileAlwaysOn;
            this.enableSamsungCpuBoost = enableSamsungCpuBoost;
            this.privateDnsPreset = privateDnsPreset;
        }
    }

    public static final class ToggleResult {
        public final boolean success;
        public final boolean needsPermission;
        public final String summary;
        public final List<String> appliedItems;

        public ToggleResult(boolean success, boolean needsPermission, String summary, List<String> appliedItems) {
            this.success = success;
            this.needsPermission = needsPermission;
            this.summary = summary;
            this.appliedItems = appliedItems;
        }
    }

    private SamsungDevController() {
    }

    public static boolean isBankingSafeState(boolean devEnabled, boolean adbEnabled, boolean wifiAdbEnabled) {
        return !devEnabled && !adbEnabled && !wifiAdbEnabled;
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
        return new DevConfig(
                sp.getFloat(KEY_ANIMATION_PROFILE, 0.5f),
                sp.getBoolean(KEY_DISABLE_ADB_ON_BANKING, true),
                sp.getBoolean(KEY_RESTORE_ANIM_ON_BANKING, false),
                sp.getBoolean(KEY_ENABLE_FREEZER, true),
                sp.getBoolean(KEY_ENABLE_WIFI_THROTTLE, true),
                sp.getBoolean(KEY_DISABLE_MOBILE_ALWAYS_ON, true),
                sp.getBoolean(KEY_ENABLE_SAMSUNG_CPU, true),
                sp.getString(KEY_PRIVATE_DNS_PRESET, DNS_AUTO)
        );
    }

    public static void saveConfig(@NonNull Context context, @NonNull DevConfig config) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putFloat(KEY_ANIMATION_PROFILE, config.targetAnimScale)
                .putBoolean(KEY_DISABLE_ADB_ON_BANKING, config.disableAdbOnBanking)
                .putBoolean(KEY_RESTORE_ANIM_ON_BANKING, config.restoreAnimOnBanking)
                .putBoolean(KEY_ENABLE_FREEZER, config.enableCachedFreezer)
                .putBoolean(KEY_ENABLE_WIFI_THROTTLE, config.enableWifiThrottle)
                .putBoolean(KEY_DISABLE_MOBILE_ALWAYS_ON, config.disableMobileAlwaysOn)
                .putBoolean(KEY_ENABLE_SAMSUNG_CPU, config.enableSamsungCpuBoost)
                .putString(KEY_PRIVATE_DNS_PRESET, config.privateDnsPreset)
                .apply();
    }

    @NonNull
    public static DevState readState(@NonNull Context context) {
        ContentResolver cr = context.getContentResolver();
        boolean perm = hasWriteSecureSettings(context);
        boolean dev = Settings.Global.getInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1;
        boolean adb = Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0) == 1;
        boolean wifiAdb = Settings.Global.getInt(cr, SETTING_ADB_WIFI, 0) == 1;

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

        return new DevState(
                perm, dev, adb, wifiAdb,
                winAnim, transAnim, durAnim,
                freezerOn, wifiThrottle, mobileAlwaysOn, semCpu,
                dnsMode, dnsHost
        );
    }

    /**
     * Salva um snapshot único dos valores originais do Samsung antes da primeira alteração.
     */
    public static void ensureOriginalBackup(@NonNull Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (sp.getBoolean(KEY_HAS_BACKUP, false)) {
            return;
        }
        DevState current = readState(context);
        sp.edit()
                .putBoolean(KEY_HAS_BACKUP, true)
                .putFloat("orig_win_anim", current.windowAnimScale)
                .putFloat("orig_trans_anim", current.transitionAnimScale)
                .putFloat("orig_dur_anim", current.animatorDurationScale)
                .putBoolean("orig_wifi_throttle", current.wifiScanThrottleOn)
                .putBoolean("orig_mobile_always", current.mobileDataAlwaysOn)
                .putBoolean("orig_sem_cpu", current.samsungEnhancedCpuOn)
                .putString("orig_dns_mode", current.privateDnsMode)
                .putString("orig_dns_host", current.privateDnsHost)
                .apply();
    }

    /**
     * 1-Clique: ATIVA Modo Desenvolvedor Samsung e aplica todo o perfil de otimização.
     */
    @NonNull
    public static ToggleResult enableTurboDevMode(@NonNull Context context) {
        List<String> applied = new ArrayList<>();
        if (!hasWriteSecureSettings(context)) {
            return new ToggleResult(false, true,
                    "Autorize WRITE_SECURE_SETTINGS ou o Assistente Samsung para alternar automaticamente.",
                    applied);
        }

        ensureOriginalBackup(context);
        DevConfig cfg = loadConfig(context);
        ContentResolver cr = context.getContentResolver();

        try {
            Settings.Global.putInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 1);
            applied.add("Opções do desenvolvedor: ATIVADO");

            Settings.Global.putFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, cfg.targetAnimScale);
            Settings.Global.putFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, cfg.targetAnimScale);
            Settings.Global.putFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, cfg.targetAnimScale);
            applied.add("Escalas de animação One UI: " + formatScale(cfg.targetAnimScale));

            if (cfg.enableCachedFreezer) {
                Settings.Global.putString(cr, SETTING_CACHED_APPS_FREEZER, "enabled");
                applied.add("Congelador de apps em cache: ATIVADO");
            }

            if (cfg.enableWifiThrottle) {
                Settings.Global.putInt(cr, SETTING_WIFI_SCAN_THROTTLE, 1);
                applied.add("Limitação de varredura Wi-Fi: ATIVADO");
            }

            if (cfg.disableMobileAlwaysOn) {
                Settings.Global.putInt(cr, SETTING_MOBILE_DATA_ALWAYS_ON, 0);
                applied.add("Dados móveis sempre ativos: DESLIGADO (economia de bateria/calor)");
            }

            if (cfg.enableSamsungCpuBoost) {
                Settings.Global.putInt(cr, SETTING_SAMSUNG_ENHANCED_CPU, 1);
                applied.add("Resposta aprimorada de CPU Samsung: ATIVADO");
            }

            applyPrivateDnsInternal(cr, cfg.privateDnsPreset, applied);

            return new ToggleResult(true, false,
                    "Modo Desenvolvedor Samsung ativado com " + applied.size() + " otimizações aplicadas.",
                    applied);
        } catch (SecurityException se) {
            return new ToggleResult(false, true,
                    "Permissão WRITE_SECURE_SETTINGS revogada ou não concedida.",
                    applied);
        } catch (Throwable t) {
            return new ToggleResult(false, false,
                    "Falha ao gravar ajustes: " + t.getMessage(),
                    applied);
        }
    }

    /**
     * 1-Clique: DESATIVA Modo Desenvolvedor e Depuração (Modo Banco / Seguro).
     */
    @NonNull
    public static ToggleResult disableForBankingMode(@NonNull Context context) {
        List<String> applied = new ArrayList<>();
        if (!hasWriteSecureSettings(context)) {
            return new ToggleResult(false, true,
                    "Autorize WRITE_SECURE_SETTINGS ou o Assistente Samsung para alternar automaticamente.",
                    applied);
        }

        DevConfig cfg = loadConfig(context);
        ContentResolver cr = context.getContentResolver();

        try {
            if (cfg.disableAdbOnBanking) {
                Settings.Global.putInt(cr, Settings.Global.ADB_ENABLED, 0);
                Settings.Global.putInt(cr, SETTING_ADB_WIFI, 0);
                applied.add("Depuração USB e Wi-Fi: DESATIVADAS");
            }

            if (cfg.restoreAnimOnBanking) {
                Settings.Global.putFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, 1.0f);
                Settings.Global.putFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, 1.0f);
                Settings.Global.putFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f);
                applied.add("Escalas de animação: restauradas para 1,0x");
            }

            Settings.Global.putInt(cr, SETTING_SAMSUNG_ENHANCED_CPU, 0);
            Settings.Global.putInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0);
            applied.add("Opções do desenvolvedor: DESATIVADO (pronto para apps de banco)");

            return new ToggleResult(true, false,
                    "Modo Banco ativo: Opções do desenvolvedor ocultadas com sucesso.",
                    applied);
        } catch (SecurityException se) {
            return new ToggleResult(false, true,
                    "Permissão WRITE_SECURE_SETTINGS não concedida.",
                    applied);
        } catch (Throwable t) {
            return new ToggleResult(false, false,
                    "Falha ao desativar modo desenvolvedor: " + t.getMessage(),
                    applied);
        }
    }

    /**
     * Restaura todos os valores originais salvos antes da primeira execução.
     */
    @NonNull
    public static ToggleResult restoreOriginalBackup(@NonNull Context context) {
        List<String> applied = new ArrayList<>();
        if (!hasWriteSecureSettings(context)) {
            return new ToggleResult(false, true,
                    "Permissão WRITE_SECURE_SETTINGS necessária para restaurar automaticamente.",
                    applied);
        }
        SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        ContentResolver cr = context.getContentResolver();
        try {
            float win = sp.getFloat("orig_win_anim", 1.0f);
            float trans = sp.getFloat("orig_trans_anim", 1.0f);
            float dur = sp.getFloat("orig_dur_anim", 1.0f);
            boolean wifiT = sp.getBoolean("orig_wifi_throttle", true);
            boolean mobOn = sp.getBoolean("orig_mobile_always", true);
            boolean semCpu = sp.getBoolean("orig_sem_cpu", false);
            String dnsMode = sp.getString("orig_dns_mode", DNS_AUTO);
            String dnsHost = sp.getString("orig_dns_host", "");

            Settings.Global.putFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, win);
            Settings.Global.putFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, trans);
            Settings.Global.putFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, dur);
            Settings.Global.putInt(cr, SETTING_WIFI_SCAN_THROTTLE, wifiT ? 1 : 0);
            Settings.Global.putInt(cr, SETTING_MOBILE_DATA_ALWAYS_ON, mobOn ? 1 : 0);
            Settings.Global.putInt(cr, SETTING_SAMSUNG_ENHANCED_CPU, semCpu ? 1 : 0);
            Settings.Global.putString(cr, SETTING_CACHED_APPS_FREEZER, "device_default");
            Settings.Global.putString(cr, SETTING_PRIVATE_DNS_MODE, dnsMode);
            if ("hostname".equals(dnsMode) && !dnsHost.isEmpty()) {
                Settings.Global.putString(cr, SETTING_PRIVATE_DNS_SPECIFIER, dnsHost);
            }
            Settings.Global.putInt(cr, Settings.Global.ADB_ENABLED, 0);
            Settings.Global.putInt(cr, SETTING_ADB_WIFI, 0);
            Settings.Global.putInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0);

            applied.add("Padrões originais do aparelho restaurados.");
            return new ToggleResult(true, false,
                    "Configurações originais do Samsung restauradas.",
                    applied);
        } catch (Throwable t) {
            return new ToggleResult(false, false, "Erro ao restaurar: " + t.getMessage(), applied);
        }
    }

    public static boolean applySingleAnimationScale(@NonNull Context context, float scale) {
        if (!hasWriteSecureSettings(context)) {
            return false;
        }
        ensureOriginalBackup(context);
        try {
            ContentResolver cr = context.getContentResolver();
            Settings.Global.putFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, scale);
            Settings.Global.putFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, scale);
            Settings.Global.putFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, scale);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean applyPrivateDnsPreset(@NonNull Context context, @NonNull String preset) {
        if (!hasWriteSecureSettings(context)) {
            return false;
        }
        ensureOriginalBackup(context);
        try {
            List<String> log = new ArrayList<>();
            applyPrivateDnsInternal(context.getContentResolver(), preset, log);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void applyPrivateDnsInternal(
            @NonNull ContentResolver cr,
            @NonNull String preset,
            @NonNull List<String> applied) {
        if (DNS_AUTO.equals(preset) || preset.isEmpty()) {
            Settings.Global.putString(cr, SETTING_PRIVATE_DNS_MODE, DNS_AUTO);
            applied.add("DNS Privado: Automático");
        } else {
            Settings.Global.putString(cr, SETTING_PRIVATE_DNS_MODE, "hostname");
            Settings.Global.putString(cr, SETTING_PRIVATE_DNS_SPECIFIER, preset);
            applied.add("DNS Privado: " + preset);
        }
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
