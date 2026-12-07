package com.optiiphone.app.core;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.optiiphone.app.shizuku.ShizukuBridge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Motor completo de Otimização Profunda 1-Clique do OptiiPhone.
 * Soma todas as medidas originais (limpeza segura + SAF + RAM + cache global/force-stop)
 * a uma lista extensa de medidas reais de armazenamento, memória, sistema, bateria,
 * proteção térmica, TRIM de memória flash e compilação ART.
 */
public final class DeepOptimizer {

    public enum MeasureStatus {
        APPLIED,
        SKIPPED,
        NEEDS_PERMISSION
    }

    public static final class MeasureResult {
        public final String category;
        public final String title;
        public final MeasureStatus status;
        public final String detail;

        public MeasureResult(
                @NonNull String category,
                @NonNull String title,
                @NonNull MeasureStatus status,
                @NonNull String detail) {
            this.category = category;
            this.title = title;
            this.status = status;
            this.detail = detail;
        }
    }

    public static final class OptimizationReport {
        public final List<MeasureResult> measures;
        public final long totalStorageFreedBytes;
        public final long ramFreedBytes;
        public final int filesDeleted;
        public final int emptyDirsDeleted;
        public final int protectedApkPreserved;
        public final int healthBefore;
        public final int healthAfter;
        public final float tempBeforeC;
        public final float tempAfterC;
        public final boolean bankingSafeAfter;
        public final long durationMs;

        public OptimizationReport(
                @NonNull List<MeasureResult> measures,
                long totalStorageFreedBytes,
                long ramFreedBytes,
                int filesDeleted,
                int emptyDirsDeleted,
                int protectedApkPreserved,
                int healthBefore,
                int healthAfter,
                float tempBeforeC,
                float tempAfterC,
                boolean bankingSafeAfter,
                long durationMs) {
            this.measures = Collections.unmodifiableList(measures);
            this.totalStorageFreedBytes = totalStorageFreedBytes;
            this.ramFreedBytes = ramFreedBytes;
            this.filesDeleted = filesDeleted;
            this.emptyDirsDeleted = emptyDirsDeleted;
            this.protectedApkPreserved = protectedApkPreserved;
            this.healthBefore = healthBefore;
            this.healthAfter = healthAfter;
            this.tempBeforeC = tempBeforeC;
            this.tempAfterC = tempAfterC;
            this.bankingSafeAfter = bankingSafeAfter;
            this.durationMs = durationMs;
        }

        public int countByStatus(@NonNull MeasureStatus target) {
            int c = 0;
            for (MeasureResult m : measures) {
                if (m.status == target) {
                    c++;
                }
            }
            return c;
        }

        @NonNull
        public String buildCompactSummary() {
            int applied = countByStatus(MeasureStatus.APPLIED);
            int needPerm = countByStatus(MeasureStatus.NEEDS_PERMISSION);
            StringBuilder sb = new StringBuilder();
            sb.append(String.format(Locale.getDefault(),
                    "Limpeza Profunda concluída (%d/%d medidas aplicadas · %.1fs)\n"
                            + "Espaço: +%s (%d itens) · RAM: +%s · Saúde: %d → %d · %d .apk protegidos",
                    applied,
                    measures.size(),
                    durationMs / 1000.0f,
                    SamsungDeviceInspector.formatBytes(totalStorageFreedBytes),
                    filesDeleted + emptyDirsDeleted,
                    SamsungDeviceInspector.formatBytes(ramFreedBytes),
                    healthBefore,
                    healthAfter,
                    protectedApkPreserved));
            if (needPerm > 0) {
                sb.append(String.format(Locale.getDefault(),
                        "\n%d medidas extras aguardam permissão (toque em Conceder permissões).",
                        needPerm));
            }
            return sb.toString();
        }

        @NonNull
        public String buildDetailedReport() {
            int applied = countByStatus(MeasureStatus.APPLIED);
            int skipped = countByStatus(MeasureStatus.SKIPPED);
            int needPerm = countByStatus(MeasureStatus.NEEDS_PERMISSION);

            StringBuilder sb = new StringBuilder();
            sb.append(String.format(Locale.getDefault(),
                    "Resumo: %d aplicadas · %d já otimizadas · %d aguardam permissão\n"
                            + "Espaço recuperado: %s (%d arquivos, %d pastas vazias)\n"
                            + "RAM liberada: +%s · Saúde: %d/100 → %d/100\n"
                            + "Temperatura: %.1f °C → %.1f °C · Escudo: %d .apk preservados\n"
                            + "Modo Banco: %s\n\n",
                    applied, skipped, needPerm,
                    SamsungDeviceInspector.formatBytes(totalStorageFreedBytes),
                    filesDeleted, emptyDirsDeleted,
                    SamsungDeviceInspector.formatBytes(ramFreedBytes),
                    healthBefore, healthAfter,
                    tempBeforeC, tempAfterC,
                    protectedApkPreserved,
                    bankingSafeAfter ? "100% Preservado (Seguro)" : "Dev Ativo (inalterado)"));

            String lastCategory = "";
            for (MeasureResult m : measures) {
                if (!m.category.equals(lastCategory)) {
                    if (!lastCategory.isEmpty()) {
                        sb.append('\n');
                    }
                    sb.append("— ").append(m.category.toUpperCase(Locale.ROOT)).append(" —\n");
                    lastCategory = m.category;
                }
                String tag;
                if (m.status == MeasureStatus.APPLIED) {
                    tag = "[OK] ";
                } else if (m.status == MeasureStatus.NEEDS_PERMISSION) {
                    tag = "[PERM] ";
                } else {
                    tag = "[--] ";
                }
                sb.append(tag).append(m.title).append(": ").append(m.detail).append('\n');
            }
            return sb.toString().trim();
        }
    }

    public interface ProgressListener {
        void onProgress(int stepIndex, int totalSteps, @NonNull String message);
    }

    private DeepOptimizer() {
    }

    /**
     * Executa toda a suíte de otimização profunda fora da Main Thread.
     */
    @NonNull
    public static OptimizationReport runFullOptimization(
            @NonNull Context context,
            @Nullable ProgressListener listener) {
        long startedAt = System.currentTimeMillis();
        final int totalStages = 7;
        List<MeasureResult> measures = new ArrayList<>();

        SamsungDevController.DevState devBefore = SamsungDevController.readState(context);
        SamsungDeviceInspector.Snapshot snapBefore = SamsungDeviceInspector.inspect(context, devBefore.isBankingSafe());
        long ramBefore = ShizukuBridge.readAvailableRamBytes(context);
        long storageFreedTotal = 0L;

        // ETAPA 1: Preparação e auto-concessão via Shizuku
        notifyProgress(listener, 1, totalStages, "1/7 Verificando permissões e preparando limpeza profunda...");
        boolean shizukuReady = ShizukuBridge.isReadyForPowerUser();
        boolean hasSecure = SamsungDevController.hasWriteSecureSettings(context);
        if (shizukuReady && !hasSecure) {
            ShizukuBridge.ShellResult grantRes = ShizukuBridge.grantSelfWriteSecureSettings(context);
            hasSecure = SamsungDevController.hasWriteSecureSettings(context);
            measures.add(new MeasureResult(
                    "Permissões & Autonomia",
                    "Auto-concessão WRITE_SECURE_SETTINGS",
                    hasSecure ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                    hasSecure ? "Concedida automaticamente via Shizuku" : grantRes.message));
        }

        // ETAPA 2: Varredura e Limpeza Profunda de Armazenamento (Escudo .apk e mídia pessoal)
        notifyProgress(listener, 2, totalStages, "2/7 Limpeza profunda de temporários, miniaturas, SDKs e pastas vazias...");
        SafeStorageCleaner.ScanReport scan = SafeStorageCleaner.scan(context);
        SafeStorageCleaner.CleanResult clean = SafeStorageCleaner.clean(context, scan);
        storageFreedTotal += clean.bytesFreed;

        measures.add(new MeasureResult(
                "Armazenamento Profundo",
                "Cache interno, CodeCache e /Android/data/*/cache",
                scan.appCacheBytes > 0 ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                scan.appCacheBytes > 0
                        ? SamsungDeviceInspector.formatBytes(scan.appCacheBytes) + " limpos"
                        : "Já limpo"));

        if (scan.hadLegacyStorageAccess) {
            measures.add(new MeasureResult(
                    "Armazenamento Profundo",
                    "Miniaturas obsoletas (.thumbnails / .thumbdata)",
                    scan.thumbnailCacheBytes > 0 ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                    scan.thumbnailCacheBytes > 0
                            ? SamsungDeviceInspector.formatBytes(scan.thumbnailCacheBytes) + " removidos (fotos preservadas)"
                            : "Nenhuma miniatura obsoleta"));

            measures.add(new MeasureResult(
                    "Armazenamento Profundo",
                    "Caches de SDKs de anúncios & crash logs",
                    scan.adAndLogCacheBytes > 0 ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                    scan.adAndLogCacheBytes > 0
                            ? SamsungDeviceInspector.formatBytes(scan.adAndLogCacheBytes) + " removidos"
                            : "Nenhum resíduo de SDK/log encontrado"));

            measures.add(new MeasureResult(
                    "Armazenamento Profundo",
                    "Arquivos temporários e órfãos (.tmp/.bak/.exo/.part)",
                    scan.tempFilesBytes > 0 ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                    scan.tempFilesBytes > 0
                            ? SamsungDeviceInspector.formatBytes(scan.tempFilesBytes) + " removidos"
                            : "Nenhum arquivo temporário pendente"));

            measures.add(new MeasureResult(
                    "Armazenamento Profundo",
                    "Pastas vazias residuais",
                    clean.emptyDirsDeleted > 0 ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                    clean.emptyDirsDeleted > 0
                            ? clean.emptyDirsDeleted + " pastas vazias removidas"
                            : "Nenhuma pasta vazia encontrada"));
        } else {
            measures.add(new MeasureResult(
                    "Armazenamento Profundo",
                    "Varredura total de armazenamento (Miniaturas, Logs, SDKs, Pastas vazias)",
                    MeasureStatus.NEEDS_PERMISSION,
                    "Conceda 'Acesso a Todos os Arquivos' para limpar todo o armazenamento"));
        }

        if (scan.safFoldersAuthorized > 0) {
            measures.add(new MeasureResult(
                    "Armazenamento Profundo",
                    "Pastas SAF autorizadas (" + scan.safFoldersAuthorized + ")",
                    scan.safBytes > 0 ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                    scan.safBytes > 0
                            ? SamsungDeviceInspector.formatBytes(scan.safBytes) + " limpos via SAF"
                            : "Pastas SAF já limpas"));
        }

        measures.add(new MeasureResult(
                "Armazenamento Profundo",
                "Escudo imutável de .apk e mídia pessoal",
                MeasureStatus.APPLIED,
                clean.protectedApkPreserved + " .apk preservados; fotos, Downloads e WhatsApp intocados"));

        // ETAPA 3: Cache global de todos os apps via Shizuku (pm trim-caches)
        notifyProgress(listener, 3, totalStages, "3/7 Limpando cache global do sistema (pm trim-caches)...");
        if (shizukuReady) {
            long freeBeforeTrim = SamsungDeviceInspector.readFreeStorageBytesOnly();
            ShizukuBridge.ShellResult trimRes = ShizukuBridge.trimGlobalCaches(context);
            long freeAfterTrim = SamsungDeviceInspector.readFreeStorageBytesOnly();
            long gainedTrim = Math.max(0L, freeAfterTrim - freeBeforeTrim);
            storageFreedTotal += gainedTrim;
            measures.add(new MeasureResult(
                    "Armazenamento Profundo",
                    "Cache global de todos os apps (pm trim-caches)",
                    trimRes.success ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                    trimRes.success
                            ? (gainedTrim > 0
                            ? "+" + SamsungDeviceInspector.formatBytes(gainedTrim) + " liberados"
                            : "Executado (caches já compactados)")
                            : trimRes.message));
        } else {
            measures.add(new MeasureResult(
                    "Armazenamento Profundo",
                    "Cache global de todos os apps (pm trim-caches)",
                    MeasureStatus.NEEDS_PERMISSION,
                    "Ative o Shizuku para limpar caches internos de todos os apps em 1 clique"));
        }

        // ETAPA 4: Memória RAM, processos em cache, force-stop real e Standby Buckets
        notifyProgress(listener, 4, totalStages, "4/7 Otimizando memória RAM, processos ociosos e Standby Buckets...");
        if (shizukuReady) {
            ShizukuBridge.ShellResult killAll = ShizukuBridge.killAllCachedProcesses(context);
            measures.add(new MeasureResult(
                    "Memória RAM & Processos",
                    "Descarte de processos em cache (am kill-all)",
                    killAll.success ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                    killAll.success ? "Processos ociosos em cache descartados" : killAll.message));

            ShizukuBridge.ShellResult stopRes = ShizukuBridge.forceStopIdleUserApps(context);
            measures.add(new MeasureResult(
                    "Memória RAM & Processos",
                    "Encerramento real de apps ociosos (am force-stop)",
                    stopRes.success ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                    stopRes.message));

            if (PermissionAuditor.hasUsageStatsPermission(context)) {
                List<String> rareApps = BackgroundAppManager.findRarelyUsedUserPackages(context, 7, 25);
                if (!rareApps.isEmpty()) {
                    ShizukuBridge.BatchResult standbyRes = ShizukuBridge.optimizeStandbyBuckets(context, rareApps);
                    measures.add(new MeasureResult(
                            "Memória RAM & Processos",
                            "Hibernação de apps sem uso >7 dias (Standby Bucket)",
                            standbyRes.succeededCommands > 0 ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                            standbyRes.succeededCommands + " apps movidos para modo 'rare'"));
                } else {
                    measures.add(new MeasureResult(
                            "Memória RAM & Processos",
                            "Hibernação de apps sem uso >7 dias (Standby Bucket)",
                            MeasureStatus.SKIPPED,
                            "Nenhum app ocioso elegível"));
                }
            } else {
                measures.add(new MeasureResult(
                        "Memória RAM & Processos",
                        "Hibernação de apps sem uso >7 dias (Standby Bucket)",
                        MeasureStatus.NEEDS_PERMISSION,
                        "Conceda 'Dados de Uso' para detectar apps pouco usados"));
            }
        } else {
            BackgroundAppManager.RamCleanResult ram = BackgroundAppManager.trimBackgroundRam(context);
            if (ram.restrictedByAndroid14Plus) {
                measures.add(new MeasureResult(
                        "Memória RAM & Processos",
                        "Encerramento de processos em 2º plano",
                        MeasureStatus.NEEDS_PERMISSION,
                        "Android 14+ exige Shizuku para force-stop/kill-all real de outros apps"));
            } else {
                measures.add(new MeasureResult(
                        "Memória RAM & Processos",
                        "Encerramento de processos em 2º plano",
                        ram.packagesSignaled > 0 ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                        ram.packagesSignaled + " apps encerrados (+" + SamsungDeviceInspector.formatBytes(ram.getNetRamFreedBytes()) + ")"));
            }
        }

        // ETAPA 5: Sistema, Bateria, Rede e Proteção Térmica (100% compatível com Modo Banco)
        notifyProgress(listener, 5, totalStages, "5/7 Aplicando ajustes de sistema, bateria, rede e proteção térmica...");
        boolean thermalAlert = snapBefore.thermalLevel >= SamsungDeviceInspector.THERMAL_LEVEL_WARN;
        if (hasSecure) {
            SamsungDevController.ToggleResult sysRes = SamsungDevController.applySafeSystemOptimizations(context, thermalAlert);
            for (SamsungDevController.KeyVerification kv : sysRes.verifications) {
                measures.add(new MeasureResult(
                        "Sistema, Bateria & Térmica",
                        kv.label,
                        kv.verified ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                        kv.detail));
            }
            if (!thermalAlert) {
                measures.add(new MeasureResult(
                        "Sistema, Bateria & Térmica",
                        "Monitoramento térmico anti-throttling",
                        MeasureStatus.APPLIED,
                        String.format(Locale.getDefault(), "Temperatura saudável (%.1f °C · %s)",
                                snapBefore.batteryTempC, snapBefore.thermalStatusLabel)));
            }
        } else {
            measures.add(new MeasureResult(
                    "Sistema, Bateria & Térmica",
                    "Congelador de apps, Wi-Fi Throttle, Bateria Adaptável & Térmica",
                    MeasureStatus.NEEDS_PERMISSION,
                    "Conceda WRITE_SECURE_SETTINGS (1x) para aplicar ajustes de sistema"));
        }

        // ETAPA 6: Manutenção de Storage Flash (TRIM) e Compilação ART dos top apps
        notifyProgress(listener, 6, totalStages, "6/7 Otimizando memória Flash (fstrim) e acelerando apps mais usados (ART)...");
        if (shizukuReady) {
            ShizukuBridge.ShellResult fstrimRes = ShizukuBridge.runFlashStorageTrim(context);
            measures.add(new MeasureResult(
                    "Desempenho & Storage Flash",
                    "Otimização de blocos livres UFS/eMMC (sm fstrim)",
                    fstrimRes.success ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                    fstrimRes.success ? "TRIM de armazenamento flash concluído" : fstrimRes.message));

            if (PermissionAuditor.hasUsageStatsPermission(context)) {
                List<String> topApps = BackgroundAppManager.findTopRecentlyUsedPackages(context, 5);
                if (!topApps.isEmpty()) {
                    ShizukuBridge.BatchResult artRes = ShizukuBridge.compilePackagesArtProfile(context, topApps);
                    measures.add(new MeasureResult(
                            "Desempenho & Storage Flash",
                            "Aceleração ART (speed-profile nos top " + topApps.size() + " apps)",
                            artRes.succeededCommands > 0 ? MeasureStatus.APPLIED : MeasureStatus.SKIPPED,
                            artRes.succeededCommands + "/" + topApps.size() + " apps mais usados otimizados"));
                } else {
                    measures.add(new MeasureResult(
                            "Desempenho & Storage Flash",
                            "Aceleração ART dos apps mais usados",
                            MeasureStatus.SKIPPED,
                            "Sem histórico recente suficiente para seleção rápida"));
                }
            } else {
                measures.add(new MeasureResult(
                        "Desempenho & Storage Flash",
                        "Aceleração ART dos apps mais usados",
                        MeasureStatus.NEEDS_PERMISSION,
                        "Conceda 'Dados de Uso' para otimizar seus apps mais abertos"));
            }
        } else {
            measures.add(new MeasureResult(
                    "Desempenho & Storage Flash",
                    "TRIM de memória Flash (sm fstrim) & ART Booster",
                    MeasureStatus.NEEDS_PERMISSION,
                    "Ative o Shizuku para desbloquear TRIM e compilação ART"));
        }

        // ETAPA 7: Auditoria final de cache residual, coleta local e telemetria pós-otimização
        notifyProgress(listener, 7, totalStages, "7/7 Auditando cache residual e consolidando relatório...");
        BackgroundAppManager.ThirdPartyCacheAudit cacheAudit = BackgroundAppManager.measureThirdPartyCacheAudit(context);
        if (cacheAudit.hasPermission) {
            measures.add(new MeasureResult(
                    "Diagnóstico Pós-Limpeza",
                    "Auditoria de cache residual (" + cacheAudit.appsScanned + " apps)",
                    MeasureStatus.APPLIED,
                    SamsungDeviceInspector.formatBytes(cacheAudit.totalCacheBytes)
                            + " restantes (" + cacheAudit.heavyCacheAppsCount + " apps > 50 MB)"));
        } else {
            measures.add(new MeasureResult(
                    "Diagnóstico Pós-Limpeza",
                    "Auditoria de cache residual por app",
                    MeasureStatus.NEEDS_PERMISSION,
                    "Conceda 'Dados de Uso' para medir o cache exato de cada app"));
        }

        // Dica de coleta de lixo na VM local após varredura profunda
        Runtime.getRuntime().gc();

        long ramAfter = ShizukuBridge.readAvailableRamBytes(context);
        long ramFreed = Math.max(0L, ramAfter - ramBefore);

        SamsungDevController.DevState devAfter = SamsungDevController.readState(context);
        SamsungDeviceInspector.Snapshot snapAfter = SamsungDeviceInspector.inspect(context, devAfter.isBankingSafe());

        OptimizationHistoryStore.append(context, new OptimizationHistoryStore.SessionEntry(
                System.currentTimeMillis(),
                "Limpeza Profunda 1-Clique",
                storageFreedTotal,
                ramFreed,
                clean.filesDeleted + clean.emptyDirsDeleted,
                devAfter.isBankingSafe()
        ));

        long durationMs = Math.max(1L, System.currentTimeMillis() - startedAt);
        return new OptimizationReport(
                measures,
                storageFreedTotal,
                ramFreed,
                clean.filesDeleted,
                clean.emptyDirsDeleted,
                clean.protectedApkPreserved,
                snapBefore.healthScore,
                snapAfter.healthScore,
                snapBefore.batteryTempC,
                snapAfter.batteryTempC,
                devAfter.isBankingSafe(),
                durationMs
        );
    }

    private static void notifyProgress(
            @Nullable ProgressListener listener,
            int step,
            int total,
            @NonNull String message) {
        if (listener != null) {
            listener.onProgress(step, total, message);
        }
    }
}
