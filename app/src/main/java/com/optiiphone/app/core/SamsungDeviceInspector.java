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
 * Coleta telemetria real de hardware, memória, armazenamento, bateria,
 * temperatura e versão One UI em aparelhos Samsung Android.
 */
public final class SamsungDeviceInspector {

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
        public final boolean isCharging;
        public final String batteryHealth;
        public final String thermalStatusLabel;
        public final boolean thermalWarning;

        public final int healthScore;

        public Snapshot(
                String manufacturer, String model, String deviceCode, String board,
                boolean isSamsung, String oneUiVersion, String androidVersion, int sdkInt,
                String securityPatch, int cpuCores, String cpuClockMhz, String primaryAbi,
                long totalRamBytes, long availableRamBytes, int ramUsedPercent, boolean lowMemory,
                long totalStorageBytes, long freeStorageBytes, int storageUsedPercent, boolean lowStorageWarning,
                int batteryPercent, float batteryTempC, int batteryVoltageMv, boolean isCharging,
                String batteryHealth, String thermalStatusLabel, boolean thermalWarning,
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
            this.isCharging = isCharging;
            this.batteryHealth = batteryHealth;
            this.thermalStatusLabel = thermalStatusLabel;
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
    }

    private SamsungDeviceInspector() {
    }

    @NonNull
    public static Snapshot inspect(@NonNull Context context, boolean bankingSafe) {
        String manufacturer = safeStr(Build.MANUFACTURER, "Desconhecido");
        String model = safeStr(Build.MODEL, "Dispositivo");
        String deviceCode = safeStr(Build.DEVICE, "-");
        String board = safeStr(Build.BOARD, "-");
        boolean isSamsung = manufacturer.toLowerCase(Locale.ROOT).contains("samsung")
                || safeStr(Build.BRAND, "").toLowerCase(Locale.ROOT).contains("samsung");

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

        // Bateria e temperatura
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

        // Estado térmico
        String thermalLabel = "Normal";
        boolean thermalWarning = tempC >= 40.0f;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                int thermal = pm.getCurrentThermalStatus();
                thermalLabel = mapThermalStatus(thermal);
                if (thermal >= PowerManager.THERMAL_STATUS_MODERATE) {
                    thermalWarning = true;
                }
            }
        } else if (tempC >= 42.0f) {
            thermalLabel = "Elevada";
        } else if (tempC >= 38.0f) {
            thermalLabel = "Morna";
        }

        int score = computeHealthScore(ramUsedPct, storageUsedPct, tempC, thermalWarning, bankingSafe);

        return new Snapshot(
                manufacturer, model, deviceCode, board,
                isSamsung, oneUi, androidVer, Build.VERSION.SDK_INT,
                securityPatch, cpuCores, cpuClock, abi,
                totalRam, availRam, ramUsedPct, lowMem,
                totalStorage, freeStorage, storageUsedPct, lowStorage,
                battPct, tempC, voltageMv, charging, health,
                thermalLabel, thermalWarning, score
        );
    }

    /**
     * Cálculo determinístico do índice de saúde (0 a 100) baseado em RAM, espaço livre,
     * temperatura e prontidão bancária.
     */
    public static int computeHealthScore(
            int ramUsedPercent,
            int storageUsedPercent,
            float batteryTempC,
            boolean thermalWarning,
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

        if (thermalWarning || batteryTempC >= 42.0f) {
            score -= 18;
        } else if (batteryTempC >= 38.0f) {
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
