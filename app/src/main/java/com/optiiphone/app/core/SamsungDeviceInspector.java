package com.optiiphone.app.core;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.PowerManager;
import android.os.StatFs;

import androidx.annotation.NonNull;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Coleta telemetria real de hardware, memória, armazenamento, bateria (mA / Watts),
 * temperatura, estado térmico e versão One UI em aparelhos Samsung Android.
 * Deve ser chamado fora da Main Thread.
 */
public final class SamsungDeviceInspector {

    public static final int THERMAL_LEVEL_OK = 0;
    public static final int THERMAL_LEVEL_WARN = 1;
    public static final int THERMAL_LEVEL_DANGER = 2;

    public static final class Snapshot {
        public final String manufacturer;
        public final String model;
        public final String deviceCode;
        public final String board;
        public final boolean isSamsung;
        public final String oneUiVersion;
        public final String androidVersion;
        public final int sdkInt;
        public final String securityPatch;
        public final int cpuCores;
        public final String cpuClockMhz;
        public final String primaryAbi;

        public final long totalRamBytes;
        public final long availableRamBytes;
        public final int ramUsedPercent;
        public final boolean lowMemory;

        public final long totalStorageBytes;
        public final long freeStorageBytes;
        public final int storageUsedPercent;
        public final boolean lowStorageWarning;

        public final int batteryPercent;
        public final float batteryTempC;
        public final int batteryVoltageMv;
        public final int batteryCurrentMa;
        public final float batteryPowerWatts;
        public final boolean isCharging;
        public final String batteryHealth;
        public final String thermalStatusLabel;
        public final int thermalLevel;
        public final boolean thermalWarning;

        public final int healthScore;

        public Snapshot(
                String manufacturer, String model, String deviceCode, String board,
                boolean isSamsung, String oneUiVersion, String androidVersion, int sdkInt,
                String securityPatch, int cpuCores, String cpuClockMhz, String primaryAbi,
                long totalRamBytes, long availableRamBytes, int ramUsedPercent, boolean lowMemory,
                long totalStorageBytes, long freeStorageBytes, int storageUsedPercent, boolean lowStorageWarning,
                int batteryPercent, float batteryTempC, int batteryVoltageMv, int batteryCurrentMa,
                float batteryPowerWatts, boolean isCharging, String batteryHealth,
                String thermalStatusLabel, int thermalLevel, boolean thermalWarning,
                int healthScore) {
            this.manufacturer = manufacturer;
            this.model = model;
            this.deviceCode = deviceCode;
            this.board = board;
            this.isSamsung = isSamsung;
            this.oneUiVersion = oneUiVersion;
            this.androidVersion = androidVersion;
            this.sdkInt = sdkInt;
            this.securityPatch = securityPatch;
            this.cpuCores = cpuCores;
            this.cpuClockMhz = cpuClockMhz;
            this.primaryAbi = primaryAbi;
            this.totalRamBytes = totalRamBytes;
            this.availableRamBytes = availableRamBytes;
            this.ramUsedPercent = ramUsedPercent;
            this.lowMemory = lowMemory;
            this.totalStorageBytes = totalStorageBytes;
            this.freeStorageBytes = freeStorageBytes;
            this.storageUsedPercent = storageUsedPercent;
            this.lowStorageWarning = lowStorageWarning;
            this.batteryPercent = batteryPercent;
            this.batteryTempC = batteryTempC;
            this.batteryVoltageMv = batteryVoltageMv;
            this.batteryCurrentMa = batteryCurrentMa;
            this.batteryPowerWatts = batteryPowerWatts;
            this.isCharging = isCharging;
            this.batteryHealth = batteryHealth;
            this.thermalStatusLabel = thermalStatusLabel;
            this.thermalLevel = thermalLevel;
            this.thermalWarning = thermalWarning;
            this.healthScore = healthScore;
        }

        public long getUsedRamBytes() {
            return Math.max(0L, totalRamBytes - availableRamBytes);
        }

        public long getUsedStorageBytes() {
            return Math.max(0L, totalStorageBytes - freeStorageBytes);
        }

        @NonNull
        public String getDeviceDisplayName() {
            if (model != null && manufacturer != null
                    && model.toLowerCase(Locale.ROOT).startsWith(manufacturer.toLowerCase(Locale.ROOT))) {
                return model;
            }
            String capMan = (manufacturer == null || manufacturer.isEmpty())
                    ? "Android"
                    : manufacturer.substring(0, 1).toUpperCase(Locale.ROOT) + manufacturer.substring(1);
            return capMan + " " + (model == null ? "" : model);
        }

        @NonNull
        public String formatPowerSummary() {
            if (batteryCurrentMa == 0 || batteryPowerWatts <= 0.01f) {
                return isCharging ? "Carregando" : "Saúde: " + batteryHealth;
            }
            String sign = isCharging ? "+" : "-";
            return String.format(Locale.getDefault(), "%s%.1f W · %d mA",
                    sign, batteryPowerWatts, Math.abs(batteryCurrentMa));
        }
    }

    private SamsungDeviceInspector() {
    }

    public static boolean isSamsungDevice() {
        String man = safeStr(Build.MANUFACTURER, "");
        String brand = safeStr(Build.BRAND, "");
        return man.toLowerCase(Locale.ROOT).contains("samsung")
                || brand.toLowerCase(Locale.ROOT).contains("samsung");
    }

    public static long readFreeStorageBytesOnly() {
        try {
            StatFs statFs = new StatFs(Environment.getDataDirectory().getPath());
            return Math.max(0L, statFs.getAvailableBytes());
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    @NonNull
    public static Snapshot inspect(@NonNull Context context, boolean bankingSafe) {
        String manufacturer = safeStr(Build.MANUFACTURER, "Desconhecido");
        String model = safeStr(Build.MODEL, "Dispositivo");
        String deviceCode = safeStr(Build.DEVICE, "-");
        String board = safeStr(Build.BOARD, "-");
        boolean isSamsung = isSamsungDevice();

        String oneUi = detectOneUiVersion(isSamsung);
        String androidVer = safeStr(Build.VERSION.RELEASE, String.valueOf(Build.VERSION.SDK_INT));
        String securityPatch = safeStr(Build.VERSION.SECURITY_PATCH, "Indisponível");
        int cpuCores = Math.max(1, Runtime.getRuntime().availableProcessors());
        String cpuClock = readCpuClockMhz();
        String abi = (Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0)
                ? Build.SUPPORTED_ABIS[0] : "arm64-v8a";

        // RAM
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo memInfo = new ActivityManager.MemoryInfo();
        long totalRam = 0L;
        long availRam = 0L;
        boolean lowMem = false;
        if (am != null) {
            am.getMemoryInfo(memInfo);
            totalRam = Math.max(1L, memInfo.totalMem);
            availRam = Math.max(0L, memInfo.availMem);
            lowMem = memInfo.lowMemory;
        }
        int ramUsedPct = totalRam > 0
                ? (int) Math.round(((double) (totalRam - availRam) / (double) totalRam) * 100.0)
                : 0;

        // Armazenamento interno
        StatFs statFs = new StatFs(Environment.getDataDirectory().getPath());
        long totalStorage = Math.max(1L, statFs.getTotalBytes());
        long freeStorage = Math.max(0L, statFs.getAvailableBytes());
        int storageUsedPct = (int) Math.round(((double) (totalStorage - freeStorage) / (double) totalStorage) * 100.0);
        boolean lowStorage = storageUsedPct >= 85;

        // Bateria, corrente (mA), tensão (mV) e potência (W)
        Intent batteryIntent = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int battPct = 0;
        float tempC = 0f;
        int voltageMv = 0;
        boolean charging = false;
        String health = "Boa";
        if (batteryIntent != null) {
            int level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level >= 0 && scale > 0) {
                battPct = Math.round((level * 100f) / scale);
            }
            int tempTenths = batteryIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
            tempC = tempTenths / 10f;
            voltageMv = batteryIntent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            int status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;
            health = mapBatteryHealth(batteryIntent.getIntExtra(
                    BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD));
        }

        int currentMa = readBatteryCurrentMa(context);
        float powerWatts = computePowerWatts(currentMa, voltageMv);

        // Estado térmico
        int rawThermalStatus = 0;
        String thermalLabel = "Normal";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                rawThermalStatus = pm.getCurrentThermalStatus();
                thermalLabel = mapThermalStatus(rawThermalStatus);
            }
        } else if (tempC >= 42.0f) {
            thermalLabel = "Elevada";
        } else if (tempC >= 38.0f) {
            thermalLabel = "Morna";
        }

        int thermalLevel = classifyThermalLevel(tempC, rawThermalStatus);
        boolean thermalWarning = thermalLevel >= THERMAL_LEVEL_WARN;

        int score = computeHealthScore(ramUsedPct, storageUsedPct, tempC, thermalLevel == THERMAL_LEVEL_DANGER, bankingSafe);

        return new Snapshot(
                manufacturer, model, deviceCode, board,
                isSamsung, oneUi, androidVer, Build.VERSION.SDK_INT,
                securityPatch, cpuCores, cpuClock, abi,
                totalRam, availRam, ramUsedPct, lowMem,
                totalStorage, freeStorage, storageUsedPct, lowStorage,
                battPct, tempC, voltageMv, currentMa, powerWatts,
                charging, health, thermalLabel, thermalLevel, thermalWarning, score
        );
    }

    /**
     * Normaliza leitura de corrente do BatteryManager entre aparelhos que reportam µA ou mA.
     */
    public static int normalizeCurrentToMa(int rawValue) {
        if (rawValue == Integer.MIN_VALUE || rawValue == 0) {
            return 0;
        }
        int abs = Math.abs(rawValue);
        // Samsung/AOSP geralmente reporta microamperes (> 10.000); alguns kernels reportam mA diretamente
        if (abs >= 10_000) {
            return Math.round(rawValue / 1000f);
        }
        return rawValue;
    }

    public static float computePowerWatts(int currentMa, int voltageMv) {
        if (currentMa == 0 || voltageMv <= 0) {
            return 0f;
        }
        return (Math.abs((long) currentMa) * (long) voltageMv) / 1_000_000f;
    }

    public static int classifyThermalLevel(float batteryTempC, int powerManagerThermalStatus) {
        if (batteryTempC >= 41.5f || powerManagerThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE) {
            return THERMAL_LEVEL_DANGER;
        }
        if (batteryTempC >= 38.5f || powerManagerThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE) {
            return THERMAL_LEVEL_WARN;
        }
        return THERMAL_LEVEL_OK;
    }

    public static int computeHealthScore(
            int ramUsedPercent,
            int storageUsedPercent,
            float batteryTempC,
            boolean thermalCritical,
            boolean bankingSafe) {
        int score = 100;
        if (ramUsedPercent > 85) {
            score -= 22;
        } else if (ramUsedPercent > 75) {
            score -= 12;
        } else if (ramUsedPercent > 65) {
            score -= 5;
        }

        if (storageUsedPercent > 90) {
            score -= 28;
        } else if (storageUsedPercent > 82) {
            score -= 16;
        } else if (storageUsedPercent > 72) {
            score -= 7;
        }

        if (thermalCritical || batteryTempC >= 41.5f) {
            score -= 18;
        } else if (batteryTempC >= 38.5f) {
            score -= 8;
        }

        if (!bankingSafe) {
            score -= 6;
        }

        return Math.max(15, Math.min(100, score));
    }

    @NonNull
    public static String formatBytes(long bytes) {
        if (bytes < 1024L) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024.0) {
            return String.format(Locale.getDefault(), "%.1f KB", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024.0) {
            return String.format(Locale.getDefault(), "%.1f MB", mb);
        }
        double gb = mb / 1024.0;
        return String.format(Locale.getDefault(), "%.2f GB", gb);
    }

    private static int readBatteryCurrentMa(@NonNull Context context) {
        try {
            BatteryManager bm = (BatteryManager) context.getSystemService(Context.BATTERY_SERVICE);
            if (bm == null) {
                return 0;
            }
            int raw = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            return normalizeCurrentToMa(raw);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    @NonNull
    private static String detectOneUiVersion(boolean isSamsung) {
        if (!isSamsung) {
            return "Android Padrão";
        }
        try {
            Field semField = Build.VERSION.class.getDeclaredField("SEM_PLATFORM_INT");
            int semInt = semField.getInt(null);
            if (semInt >= 90000) {
                int major = (semInt - 90000) / 10000;
                int minor = ((semInt - 90000) % 10000) / 100;
                return "One UI " + major + "." + minor;
            }
        } catch (Throwable ignored) {
        }
        String prop = getSystemProperty("ro.build.version.oneui");
        if (!prop.isEmpty()) {
            try {
                int val = Integer.parseInt(prop);
                int major = val / 10000;
                int minor = (val % 10000) / 100;
                return "One UI " + major + "." + minor;
            } catch (NumberFormatException ignored) {
            }
        }
        return "Samsung One UI";
    }

    @NonNull
    private static String getSystemProperty(@NonNull String key) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method get = sp.getMethod("get", String.class, String.class);
            Object result = get.invoke(null, key, "");
            return result == null ? "" : result.toString().trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    @NonNull
    private static String readCpuClockMhz() {
        long maxKhz = 0L;
        int cores = Math.min(8, Runtime.getRuntime().availableProcessors());
        for (int i = 0; i < cores; i++) {
            File f = new File("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_cur_freq");
            if (f.canRead()) {
                try (BufferedReader br = new BufferedReader(new FileReader(f))) {
                    String line = br.readLine();
                    if (line != null) {
                        long khz = Long.parseLong(line.trim());
                        if (khz > maxKhz) {
                            maxKhz = khz;
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        if (maxKhz > 0L) {
            return String.format(Locale.getDefault(), "%.2f GHz", maxKhz / 1_000_000.0);
        }
        return "Dinâmico";
    }

    @NonNull
    private static String mapBatteryHealth(int health) {
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_GOOD:
                return "Boa";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT:
                return "Superaquecida";
            case BatteryManager.BATTERY_HEALTH_DEAD:
                return "Degradada";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE:
                return "Sobretensão";
            case BatteryManager.BATTERY_HEALTH_COLD:
                return "Fria";
            default:
                return "Normal";
        }
    }

    @NonNull
    private static String mapThermalStatus(int status) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return "Normal";
        }
        switch (status) {
            case PowerManager.THERMAL_STATUS_NONE:
                return "Frio / Ideal";
            case PowerManager.THERMAL_STATUS_LIGHT:
                return "Normal";
            case PowerManager.THERMAL_STATUS_MODERATE:
                return "Aquecimento moderado";
            case PowerManager.THERMAL_STATUS_SEVERE:
                return "Quente (Throttling)";
            case PowerManager.THERMAL_STATUS_CRITICAL:
            case PowerManager.THERMAL_STATUS_EMERGENCY:
            case PowerManager.THERMAL_STATUS_SHUTDOWN:
                return "Crítico";
            default:
                return "Normal";
        }
    }

    @NonNull
    private static String safeStr(String value, @NonNull String fallback) {
        return (value == null || value.trim().isEmpty()) ? fallback : value.trim();
    }
}
