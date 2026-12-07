package com.optiiphone.app.core;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Persiste o histórico real de sessões de otimização com sincronização thread-safe
 * e gera o Relatório Técnico completo em Markdown/Texto.
 */
public final class OptimizationHistoryStore {

    private static final String PREFS_HISTORY = "optiiphone_history_prefs";
    private static final String KEY_ENTRIES = "history_entries_json";
    private static final int MAX_ENTRIES = 25;
    private static final Object LOCK = new Object();

    public static final class SessionEntry {
        public final long timestampMs;
        public final String actionTitle;
        public final long bytesFreed;
        public final long ramFreedBytes;
        public final int itemsCleaned;
        public final boolean bankingSafeAfter;

        public SessionEntry(
                long timestampMs,
                String actionTitle,
                long bytesFreed,
                long ramFreedBytes,
                int itemsCleaned,
                boolean bankingSafeAfter) {
            this.timestampMs = timestampMs;
            this.actionTitle = actionTitle;
            this.bytesFreed = bytesFreed;
            this.ramFreedBytes = ramFreedBytes;
            this.itemsCleaned = itemsCleaned;
            this.bankingSafeAfter = bankingSafeAfter;
        }
    }

    private OptimizationHistoryStore() {
    }

    public static void append(@NonNull Context context, @NonNull SessionEntry entry) {
        synchronized (LOCK) {
            List<SessionEntry> list = loadAll(context);
            list.add(0, entry);
            while (list.size() > MAX_ENTRIES) {
                list.remove(list.size() - 1);
            }
            JSONArray arr = new JSONArray();
            for (SessionEntry e : list) {
                try {
                    JSONObject obj = new JSONObject();
                    obj.put("ts", e.timestampMs);
                    obj.put("title", e.actionTitle);
                    obj.put("bytes", e.bytesFreed);
                    obj.put("ram", e.ramFreedBytes);
                    obj.put("items", e.itemsCleaned);
                    obj.put("bank", e.bankingSafeAfter);
                    arr.put(obj);
                } catch (Throwable ignored) {
                }
            }
            SharedPreferences sp = context.getSharedPreferences(PREFS_HISTORY, Context.MODE_PRIVATE);
            sp.edit().putString(KEY_ENTRIES, arr.toString()).apply();
        }
    }

    @NonNull
    public static List<SessionEntry> loadAll(@NonNull Context context) {
        synchronized (LOCK) {
            SharedPreferences sp = context.getSharedPreferences(PREFS_HISTORY, Context.MODE_PRIVATE);
            String raw = sp.getString(KEY_ENTRIES, "[]");
            List<SessionEntry> list = new ArrayList<>();
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    list.add(new SessionEntry(
                            obj.optLong("ts", 0L),
                            obj.optString("title", "Otimização"),
                            obj.optLong("bytes", 0L),
                            obj.optLong("ram", 0L),
                            obj.optInt("items", 0),
                            obj.optBoolean("bank", true)
                    ));
                }
            } catch (Throwable ignored) {
            }
            return list;
        }
    }

    @NonNull
    public static String buildTechnicalReport(
            @NonNull SamsungDeviceInspector.Snapshot snap,
            @NonNull SamsungDevController.DevState dev,
            @NonNull PermissionAuditor.Status perms,
            @NonNull List<SessionEntry> history,
            boolean shizukuReady) {
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
        String now = sdf.format(new Date());

        StringBuilder sb = new StringBuilder();
        sb.append("# Relatório Técnico de Otimização e Diagnóstico — OptiiPhone\n");
        sb.append("Gerado em: ").append(now).append("\n\n");

        sb.append("## 1. Visão Geral do Aparelho\n");
        sb.append("- Aparelho: ").append(snap.getDeviceDisplayName()).append(" (").append(snap.deviceCode).append(")\n");
        sb.append("- Sistema: Android ").append(snap.androidVersion)
                .append(" (API ").append(snap.sdkInt).append(") · ").append(snap.oneUiVersion).append("\n");
        sb.append("- Patch de segurança: ").append(snap.securityPatch).append("\n");
        sb.append("- Processador: ").append(snap.cpuCores).append(" núcleos · ")
                .append(snap.cpuClockMhz).append(" · ").append(snap.primaryAbi).append("\n");
        sb.append("- Memória RAM: ").append(SamsungDeviceInspector.formatBytes(snap.totalRamBytes))
                .append(" totais (").append(SamsungDeviceInspector.formatBytes(snap.availableRamBytes))
                .append(" livres · ").append(snap.ramUsedPercent).append("% em uso)\n");
        sb.append("- Armazenamento interno: ").append(SamsungDeviceInspector.formatBytes(snap.totalStorageBytes))
                .append(" totais (").append(SamsungDeviceInspector.formatBytes(snap.freeStorageBytes))
                .append(" livres · ").append(snap.storageUsedPercent).append("% em uso)\n");
        sb.append("- Bateria, energia e térmica: ").append(snap.batteryPercent).append("% · ")
                .append(String.format(Locale.getDefault(), "%.1f °C", snap.batteryTempC))
                .append(" · ").append(snap.batteryVoltageMv).append(" mV · ")
                .append(snap.formatPowerSummary())
                .append(" · Térmico: ").append(snap.thermalStatusLabel).append("\n");
        sb.append("- Índice de Saúde: ").append(snap.healthScore).append("/100\n\n");

        sb.append("## 2. Prontidão Bancária (").append(dev.bankingAudit.passedCount)
                .append("/").append(dev.bankingAudit.items.size()).append(") e Modo Dev\n");
        for (SamsungDevController.BankingCheckItem item : dev.bankingAudit.items) {
            sb.append("- ").append(item.passed ? "[OK] " : "[ATENÇÃO] ")
                    .append(item.title).append(": ").append(item.detail).append("\n");
        }
        sb.append("- Escalas de animação: ").append(SamsungDevController.formatScale(dev.windowAnimScale)).append("\n");
        sb.append("- Congelador de apps em cache: ").append(dev.cachedAppsFreezerOn ? "Ativo" : "Padrão").append("\n");
        sb.append("- Limitação de varredura Wi-Fi: ").append(dev.wifiScanThrottleOn ? "Ativo" : "Desligado").append("\n");
        sb.append("- Dados móveis sempre ativos: ").append(dev.mobileDataAlwaysOn ? "Ativo" : "Desligado").append("\n");
        sb.append("- CPU Samsung One UI: ").append(dev.samsungEnhancedCpuOn ? "Ativo" : "Padrão").append("\n\n");

        sb.append("## 3. Permissões e Shizuku\n");
        sb.append("- Acesso a Todos os Arquivos: ").append(perms.allFilesAccess ? "Concedida" : "Pendente").append("\n");
        sb.append("- Dados de Uso: ").append(perms.usageStatsAccess ? "Concedida" : "Pendente").append("\n");
        sb.append("- Notificações: ").append(perms.notificationsGranted ? "Concedida" : "Pendente").append("\n");
        sb.append("- Bateria sem restrições: ").append(perms.batteryOptimizationIgnored ? "Concedida" : "Pendente").append("\n");
        sb.append("- WRITE_SECURE_SETTINGS: ").append(perms.writeSecureSettings ? "Concedida" : "Pendente").append("\n");
        sb.append("- Shizuku Power User: ").append(shizukuReady ? "Ativo e autorizado" : "Opcional / Inativo").append("\n\n");

        sb.append("## 4. Regras de Proteção Aplicadas\n");
        sb.append("- Arquivos .apk/.apks/.xapk, DCIM/Fotos, Downloads, Documentos, WhatsApp e Telegram são 100% preservados.\n\n");

        sb.append("## 5. Histórico Recente de Execuções\n");
        if (history.isEmpty()) {
            sb.append("- Nenhuma otimização registrada ainda.\n");
        } else {
            int limit = Math.min(10, history.size());
            for (int i = 0; i < limit; i++) {
                SessionEntry e = history.get(i);
                sb.append("- [").append(sdf.format(new Date(e.timestampMs))).append("] ")
                        .append(e.actionTitle)
                        .append(" · Espaço: ").append(SamsungDeviceInspector.formatBytes(e.bytesFreed))
                        .append(" · RAM: +").append(SamsungDeviceInspector.formatBytes(e.ramFreedBytes))
                        .append(" · Modo Banco: ").append(e.bankingSafeAfter ? "Seguro" : "Dev Ativo")
                        .append("\n");
            }
        }
        return sb.toString();
    }
}
