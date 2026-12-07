package com.optiiphone.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.optiiphone.app.R;
import com.optiiphone.app.core.BloatwareCatalog;
import com.optiiphone.app.core.DeepOptimizer;
import com.optiiphone.app.core.PermissionAuditor;
import com.optiiphone.app.core.SafeStorageCleaner;
import com.optiiphone.app.core.SamsungDevController;
import com.optiiphone.app.core.SamsungDeviceInspector;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Centraliza diálogos e BottomSheets do OptiiPhone com tratamento de Edge-to-Edge insets,
 * preview transparente de limpeza e congelador seguro/reversível de bloatware.
 */
public final class OptiiDialogs {

    public interface SetupCallbacks {
        void onCopyShortCommand(@NonNull String cmd);
        void onCopyAdbCommand(@NonNull String cmd);
        void onOpenAboutDev();
    }

    public interface BloatwareCallbacks {
        void onFreezePackage(@NonNull BloatwareCatalog.Entry entry);
        void onUnfreezeAll();
    }

    private OptiiDialogs() {
    }

    public static void showAutonomousSetupSheet(
            @NonNull Context context,
            @NonNull SetupCallbacks callbacks) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View sheet = LayoutInflater.from(context).inflate(R.layout.dialog_autonomous_setup, null);
        View content = sheet.findViewById(R.id.setupSheetContent);
        final int baseBottom = content.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(sheet, (v, insets) -> {
            Insets nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
            content.setPadding(
                    content.getPaddingLeft(),
                    content.getPaddingTop(),
                    content.getPaddingRight(),
                    baseBottom + nav.bottom
            );
            return insets;
        });

        TextView tvShort = sheet.findViewById(R.id.tvDialogShortCmd);
        TextView tvCmd = sheet.findViewById(R.id.tvDialogAdbCmd);
        String shortCmd = SamsungDevController.getShortPmGrantCommand(context);
        String adbCmd = SamsungDevController.getAdbGrantCommand(context);
        tvShort.setText(shortCmd);
        tvCmd.setText(adbCmd);

        sheet.findViewById(R.id.btnDialogCopyShort).setOnClickListener(v -> callbacks.onCopyShortCommand(shortCmd));
        sheet.findViewById(R.id.btnDialogCopyAdb).setOnClickListener(v -> callbacks.onCopyAdbCommand(adbCmd));
        sheet.findViewById(R.id.btnDialogOpenAbout).setOnClickListener(v -> {
            dialog.dismiss();
            callbacks.onOpenAboutDev();
        });

        dialog.setContentView(sheet);
        dialog.show();
    }

    public static void showCleanPreviewDialog(
            @NonNull Context context,
            @NonNull SafeStorageCleaner.ScanReport report,
            @NonNull Runnable onConfirmClean) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.getDefault(),
                "Total recuperável: %s (%d itens)\nPastas SAF autorizadas: %d\nEscudo: %d arquivos .apk detectados e 100%% preservados.\n\n",
                SamsungDeviceInspector.formatBytes(report.getTotalReclaimableBytes()),
                report.getTotalCleanableItems(),
                report.safFoldersAuthorized,
                report.protectedApkSkippedCount));

        if (report.previewItems.isEmpty() && report.cleanableEmptyDirs.isEmpty()) {
            sb.append("Nenhum arquivo temporário pendente nos escopos autorizados.\n"
                    + "Dica: toque em 'Autorizar pasta (SAF)' para inspecionar pastas específicas com segurança.");
        } else {
            sb.append("Amostra dos itens a remover:\n");
            int limit = Math.min(18, report.previewItems.size());
            for (int i = 0; i < limit; i++) {
                SafeStorageCleaner.PreviewItem item = report.previewItems.get(i);
                sb.append("• ").append(item.displayName)
                        .append(" (").append(SamsungDeviceInspector.formatBytes(item.sizeBytes))
                        .append(" · ").append(item.originLabel).append(")\n");
            }
            if (report.previewItems.size() > limit) {
                sb.append("... e mais ").append(report.previewItems.size() - limit).append(" arquivos temporários.\n");
            }
            if (report.emptyDirsCount > 0) {
                sb.append("• ").append(report.emptyDirsCount).append(" pastas vazias residuais.\n");
            }
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
                .setTitle("Pré-visualização da Limpeza Segura")
                .setMessage(sb.toString())
                .setNegativeButton("Cancelar", null);

        if (report.getTotalCleanableItems() > 0) {
            builder.setPositiveButton("Confirmar limpeza", (d, w) -> onConfirmClean.run());
        }
        builder.show();
    }

    public static void showBloatwareFreezerDialog(
            @NonNull Context context,
            @NonNull BloatwareCallbacks callbacks) {
        List<BloatwareCatalog.Entry> entries = BloatwareCatalog.allEntries();
        Set<String> frozen = BloatwareCatalog.getFrozenByOptii(context);

        String[] labels = new String[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            BloatwareCatalog.Entry e = entries.get(i);
            String state = frozen.contains(e.packageName) ? " [CONGELADO]" : "";
            labels[i] = "[" + e.risk.label + "] " + e.title + state + "\n" + e.reason;
        }

        new MaterialAlertDialogBuilder(context)
                .setTitle("Congelador Seguro Samsung (" + frozen.size() + " congelados)")
                .setItems(labels, (d, which) -> callbacks.onFreezePackage(entries.get(which)))
                .setNeutralButton("Reativar Tudo (" + frozen.size() + ")", (d, w) -> callbacks.onUnfreezeAll())
                .setNegativeButton("Fechar", null)
                .show();
    }

    public static void showPermissionsWizardDialog(
            @NonNull Context context,
            @NonNull PermissionAuditor.Status status,
            @NonNull Runnable onGrantNext,
            @androidx.annotation.Nullable Runnable onRunAnyway) {
        List<PermissionAuditor.PermissionItem> items = status.toItems();
        List<PermissionAuditor.PermissionItem> missing = status.missingItems();

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.getDefault(),
                "Permissões ativas: %d de %d\n"
                        + "Para limpeza profunda real (temporários, miniaturas, cache global, RAM, sistema, TRIM e ART), conceda as permissões abaixo:\n\n",
                status.grantedCount(), status.totalCount()));

        for (PermissionAuditor.PermissionItem item : items) {
            sb.append(item.granted ? "[OK] " : "[PENDENTE] ")
                    .append(item.title).append('\n')
                    .append("   ").append(item.description).append("\n\n");
        }

        String nextTitle = missing.isEmpty() ? "Tudo pronto" : "Conceder: " + shortPermLabel(missing.get(0).type);

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
                .setTitle("Permissões para Limpeza Profunda")
                .setMessage(sb.toString().trim())
                .setNegativeButton("Fechar", null);

        if (!missing.isEmpty()) {
            builder.setPositiveButton(nextTitle, (d, w) -> onGrantNext.run());
        }
        if (onRunAnyway != null) {
            builder.setNeutralButton("Otimizar agora", (d, w) -> onRunAnyway.run());
        }
        builder.show();
    }

    public static void showDeepOptimizationReportDialog(
            @NonNull Context context,
            @NonNull DeepOptimizer.OptimizationReport report,
            @androidx.annotation.Nullable Runnable onGrantPending) {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
                .setTitle("Relatório da Limpeza Profunda")
                .setMessage(report.buildDetailedReport())
                .setPositiveButton("Fechar", null);

        if (onGrantPending != null && report.countByStatus(DeepOptimizer.MeasureStatus.NEEDS_PERMISSION) > 0) {
            builder.setNeutralButton("Liberar permissões extras", (d, w) -> onGrantPending.run());
        }
        builder.show();
    }

    @NonNull
    private static String shortPermLabel(@NonNull PermissionAuditor.PermissionType type) {
        switch (type) {
            case ALL_FILES_ACCESS:
                return "Todos os Arquivos";
            case USAGE_STATS:
                return "Dados de Uso";
            case NOTIFICATIONS:
                return "Notificações";
            case BATTERY_UNRESTRICTED:
                return "Bateria Livre";
            case WRITE_SECURE_SETTINGS:
                return "Chave Autônoma";
            case SHIZUKU_POWER_USER:
            default:
                return "Shizuku";
        }
    }
}
