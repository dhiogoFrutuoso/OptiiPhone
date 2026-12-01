package com.optiiphone.app.ui;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.TileService;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.optiiphone.app.R;
import com.optiiphone.app.core.BackgroundAppManager;
import com.optiiphone.app.core.OptimizationHistoryStore;
import com.optiiphone.app.core.PermissionAuditor;
import com.optiiphone.app.core.SafeStorageCleaner;
import com.optiiphone.app.core.SamsungDevController;
import com.optiiphone.app.core.SamsungDeviceInspector;
import com.optiiphone.app.service.OptiiAccessibilityService;
import com.optiiphone.app.service.OptiiNotificationHelper;
import com.optiiphone.app.service.OptiiTileService;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_OPEN_SETUP = "extra_open_setup";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private View tabOverview;
    private View tabDev;
    private View tabClean;
    private View tabReport;
    private BottomNavigationView bottomNav;

    // Cabeçalho
    private TextView tvHeaderDevice;
    private TextView tvHeaderBankBadge;

    // Aba Painel
    private HealthGaugeView healthGauge;
    private TextView tvHeroStatusTitle;
    private TextView tvHeroStatusSub;
    private TextView tvHeroThermalPill;
    private TextView tvMetricRam;
    private TextView tvMetricRamSub;
    private TextView tvMetricStorage;
    private TextView tvMetricStorageSub;
    private TextView tvMetricBattery;
    private TextView tvMetricBatterySub;
    private MaterialButton btnOneClickOptimize;
    private TextView tvOptimizeLog;
    private TextView tvOverviewDevTitle;
    private TextView tvOverviewDevDesc;
    private MaterialButton btnQuickToggleDev;
    private TextView tvOverviewPermSummary;

    // Aba Dev Samsung
    private TextView tvDevHeroState;
    private TextView tvDevHeroDetail;
    private TextView tvDevAuthBanner;
    private TextView tvCurrentAnimScale;
    private TextView tvCurrentDns;
    private MaterialSwitch swCachedFreezer;
    private MaterialSwitch swWifiThrottle;
    private MaterialSwitch swMobileAlwaysOff;
    private MaterialSwitch swSamsungCpuBoost;
    private MaterialSwitch swDisableAdbOnBanking;
    private MaterialSwitch swRestoreAnimOnBanking;

    // Aba Limpeza
    private TextView tvCleanScanTotal;
    private TextView tvCleanScanBreakdown;
    private TextView tvCleanRamDetail;
    private TextView tvAppAuditSubtitle;
    private LinearLayout containerAppAuditList;

    // Aba Relatório
    private LinearLayout containerPermissionsList;
    private TextView tvHardwareSpecs;
    private LinearLayout containerHistoryList;

    // Estado em memória
    private SafeStorageCleaner.ScanReport lastScanReport;
    private boolean bindingSwitches = false;
    private boolean optimizationRunning = false;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                refreshAllState();
                toast(granted ? "Notificações ativadas." : "Permissão de notificação negada.");
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        OptiiNotificationHelper.ensureChannels(this);

        applyWindowInsets();
        bindViews();
        bindActions();
        loadDevProfileSwitches();

        if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_OPEN_SETUP, false)) {
            bottomNav.setSelectedItemId(R.id.nav_dev);
            mainHandler.post(this::showAutonomousSetupSheet);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAllState();
        requestTileSync();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private void applyWindowInsets() {
        View root = findViewById(R.id.rootContainer);
        View topHeader = findViewById(R.id.topHeader);
        View nav = findViewById(R.id.bottomNav);
        final int headerTopBase = topHeader.getPaddingTop();
        final int navBottomBase = nav.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            topHeader.setPadding(
                    topHeader.getPaddingLeft(),
                    headerTopBase + bars.top,
                    topHeader.getPaddingRight(),
                    topHeader.getPaddingBottom()
            );
            nav.setPadding(
                    nav.getPaddingLeft(),
                    nav.getPaddingTop(),
                    nav.getPaddingRight(),
                    navBottomBase + bars.bottom
            );
            return insets;
        });
    }

    private void bindViews() {
        tabOverview = findViewById(R.id.tabOverview);
        tabDev = findViewById(R.id.tabDev);
        tabClean = findViewById(R.id.tabClean);
        tabReport = findViewById(R.id.tabReport);
        bottomNav = findViewById(R.id.bottomNav);

        tvHeaderDevice = findViewById(R.id.tvHeaderDevice);
        tvHeaderBankBadge = findViewById(R.id.tvHeaderBankBadge);

        healthGauge = findViewById(R.id.healthGauge);
        tvHeroStatusTitle = findViewById(R.id.tvHeroStatusTitle);
        tvHeroStatusSub = findViewById(R.id.tvHeroStatusSub);
        tvHeroThermalPill = findViewById(R.id.tvHeroThermalPill);
        tvMetricRam = findViewById(R.id.tvMetricRam);
        tvMetricRamSub = findViewById(R.id.tvMetricRamSub);
        tvMetricStorage = findViewById(R.id.tvMetricStorage);
        tvMetricStorageSub = findViewById(R.id.tvMetricStorageSub);
        tvMetricBattery = findViewById(R.id.tvMetricBattery);
        tvMetricBatterySub = findViewById(R.id.tvMetricBatterySub);
        btnOneClickOptimize = findViewById(R.id.btnOneClickOptimize);
        tvOptimizeLog = findViewById(R.id.tvOptimizeLog);
        tvOverviewDevTitle = findViewById(R.id.tvOverviewDevTitle);
        tvOverviewDevDesc = findViewById(R.id.tvOverviewDevDesc);
        btnQuickToggleDev = findViewById(R.id.btnQuickToggleDev);
        tvOverviewPermSummary = findViewById(R.id.tvOverviewPermSummary);

        tvDevHeroState = findViewById(R.id.tvDevHeroState);
        tvDevHeroDetail = findViewById(R.id.tvDevHeroDetail);
        tvDevAuthBanner = findViewById(R.id.tvDevAuthBanner);
        tvCurrentAnimScale = findViewById(R.id.tvCurrentAnimScale);
        tvCurrentDns = findViewById(R.id.tvCurrentDns);
        swCachedFreezer = findViewById(R.id.swCachedFreezer);
        swWifiThrottle = findViewById(R.id.swWifiThrottle);
        swMobileAlwaysOff = findViewById(R.id.swMobileAlwaysOff);
        swSamsungCpuBoost = findViewById(R.id.swSamsungCpuBoost);
        swDisableAdbOnBanking = findViewById(R.id.swDisableAdbOnBanking);
        swRestoreAnimOnBanking = findViewById(R.id.swRestoreAnimOnBanking);

        tvCleanScanTotal = findViewById(R.id.tvCleanScanTotal);
        tvCleanScanBreakdown = findViewById(R.id.tvCleanScanBreakdown);
        tvCleanRamDetail = findViewById(R.id.tvCleanRamDetail);
        tvAppAuditSubtitle = findViewById(R.id.tvAppAuditSubtitle);
        containerAppAuditList = findViewById(R.id.containerAppAuditList);

        containerPermissionsList = findViewById(R.id.containerPermissionsList);
        tvHardwareSpecs = findViewById(R.id.tvHardwareSpecs);
        containerHistoryList = findViewById(R.id.containerHistoryList);
    }

    private void bindActions() {
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            tabOverview.setVisibility(id == R.id.nav_overview ? View.VISIBLE : View.GONE);
            tabDev.setVisibility(id == R.id.nav_dev ? View.VISIBLE : View.GONE);
            tabClean.setVisibility(id == R.id.nav_clean ? View.VISIBLE : View.GONE);
            tabReport.setVisibility(id == R.id.nav_report ? View.VISIBLE : View.GONE);
            if (id == R.id.nav_clean && containerAppAuditList.getChildCount() == 0) {
                loadAppAuditAsync();
            }
            return true;
        });

        // Painel
        btnOneClickOptimize.setOnClickListener(v -> runFullOneClickOptimization());
        btnQuickToggleDev.setOnClickListener(v -> toggleSamsungDevModeSmart());
        findViewById(R.id.btnQuickOpenDevTab).setOnClickListener(v -> bottomNav.setSelectedItemId(R.id.nav_dev));
        findViewById(R.id.btnOverviewPermissions).setOnClickListener(v -> bottomNav.setSelectedItemId(R.id.nav_report));
        tvHeaderBankBadge.setOnClickListener(v -> toggleSamsungDevModeSmart());

        // Dev Samsung
        findViewById(R.id.btnEnableTurboDev).setOnClickListener(v -> executeEnableTurboDev());
        findViewById(R.id.btnDisableForBanking).setOnClickListener(v -> executeDisableForBanking());
        findViewById(R.id.btnSetupAutonomousDev).setOnClickListener(v -> showAutonomousSetupSheet());
        findViewById(R.id.btnAnim00).setOnClickListener(v -> selectAnimationScale(0.0f));
        findViewById(R.id.btnAnim05).setOnClickListener(v -> selectAnimationScale(0.5f));
        findViewById(R.id.btnAnim10).setOnClickListener(v -> selectAnimationScale(1.0f));
        findViewById(R.id.btnDnsAuto).setOnClickListener(v -> selectDnsPreset(SamsungDevController.DNS_AUTO));
        findViewById(R.id.btnDnsCloudflare).setOnClickListener(v -> selectDnsPreset(SamsungDevController.DNS_CLOUDFLARE));
        findViewById(R.id.btnDnsAdguard).setOnClickListener(v -> selectDnsPreset(SamsungDevController.DNS_ADGUARD));
        findViewById(R.id.btnRestoreDefaults).setOnClickListener(v -> executeRestoreDefaults());
        findViewById(R.id.btnUnlockDevSamsung).setOnClickListener(v -> launchSamsungDevUnlockAssistant());

        View.OnClickListener saveSwitchListener = v -> persistDevProfileSwitches();
        swCachedFreezer.setOnClickListener(saveSwitchListener);
        swWifiThrottle.setOnClickListener(saveSwitchListener);
        swMobileAlwaysOff.setOnClickListener(saveSwitchListener);
        swSamsungCpuBoost.setOnClickListener(saveSwitchListener);
        swDisableAdbOnBanking.setOnClickListener(saveSwitchListener);
        swRestoreAnimOnBanking.setOnClickListener(saveSwitchListener);

        // Limpeza
        findViewById(R.id.btnScanStorage).setOnClickListener(v -> runStorageScanAsync());
        findViewById(R.id.btnRunSafeClean).setOnClickListener(v -> runSafeCleanAsync());
        findViewById(R.id.btnTrimRam).setOnClickListener(v -> runRamTrimAsync());
        findViewById(R.id.btnOpenSamsungCare).setOnClickListener(v -> openSamsungDeviceCare());
        findViewById(R.id.btnRefreshApps).setOnClickListener(v -> loadAppAuditAsync());

        // Relatório
        findViewById(R.id.btnShareReport).setOnClickListener(v -> shareTechnicalReport());
        findViewById(R.id.btnCopyReport).setOnClickListener(v -> copyTechnicalReport());
    }

    private void loadDevProfileSwitches() {
        bindingSwitches = true;
        SamsungDevController.DevConfig cfg = SamsungDevController.loadConfig(this);
        swCachedFreezer.setChecked(cfg.enableCachedFreezer);
        swWifiThrottle.setChecked(cfg.enableWifiThrottle);
        swMobileAlwaysOff.setChecked(cfg.disableMobileAlwaysOn);
        swSamsungCpuBoost.setChecked(cfg.enableSamsungCpuBoost);
        swDisableAdbOnBanking.setChecked(cfg.disableAdbOnBanking);
        swRestoreAnimOnBanking.setChecked(cfg.restoreAnimOnBanking);
        bindingSwitches = false;
    }

    private void persistDevProfileSwitches() {
        if (bindingSwitches) {
            return;
        }
        SamsungDevController.DevConfig prev = SamsungDevController.loadConfig(this);
        SamsungDevController.DevConfig updated = new SamsungDevController.DevConfig(
                prev.targetAnimScale,
                swDisableAdbOnBanking.isChecked(),
                swRestoreAnimOnBanking.isChecked(),
                swCachedFreezer.isChecked(),
                swWifiThrottle.isChecked(),
                swMobileAlwaysOff.isChecked(),
                swSamsungCpuBoost.isChecked(),
                prev.privateDnsPreset
        );
        SamsungDevController.saveConfig(this, updated);
        toast("Perfil Samsung salvo.");
    }

    private void refreshAllState() {
        SamsungDevController.DevState dev = SamsungDevController.readState(this);
        SamsungDeviceInspector.Snapshot snap = SamsungDeviceInspector.inspect(this, dev.isBankingSafe());
        PermissionAuditor.Status perms = PermissionAuditor.audit(this);

        // Cabeçalho
        tvHeaderDevice.setText(snap.getDeviceDisplayName() + " · " + snap.oneUiVersion);
        if (dev.isBankingSafe()) {
            tvHeaderBankBadge.setText("Modo Banco");
            tvHeaderBankBadge.setBackgroundResource(R.drawable.bg_pill_ok);
            tvHeaderBankBadge.setTextColor(ContextCompat.getColor(this, R.color.status_ok));
        } else {
            tvHeaderBankBadge.setText("Dev Ativo");
            tvHeaderBankBadge.setBackgroundResource(R.drawable.bg_pill_amber);
            tvHeaderBankBadge.setTextColor(ContextCompat.getColor(this, R.color.status_amber));
        }

        // Hero Gauge e Telemetria
        healthGauge.setScore(snap.healthScore, "SAÚDE");
        if (snap.healthScore >= 85) {
            tvHeroStatusTitle.setText("Desempenho saudável");
        } else if (snap.healthScore >= 65) {
            tvHeroStatusTitle.setText("Otimização recomendada");
        } else {
            tvHeroStatusTitle.setText("Atenção em recursos");
        }
        StringBuilder heroSub = new StringBuilder();
        heroSub.append("Android ").append(snap.androidVersion)
                .append(" · ").append(snap.cpuCores).append(" núcleos · ").append(snap.cpuClockMhz);
        if (snap.lowStorageWarning) {
            heroSub.append("\nEspaço livre abaixo de 15% — recomenda-se limpeza segura.");
        }
        tvHeroStatusSub.setText(heroSub.toString());
        tvHeroThermalPill.setText(String.format(Locale.getDefault(),
                "%.1f °C · %s", snap.batteryTempC, snap.thermalStatusLabel));

        tvMetricRam.setText(SamsungDeviceInspector.formatBytes(snap.availableRamBytes));
        tvMetricRamSub.setText(snap.ramUsedPercent + "% em uso");
        tvMetricStorage.setText(SamsungDeviceInspector.formatBytes(snap.freeStorageBytes));
        tvMetricStorageSub.setText(snap.storageUsedPercent + "% ocupado");
        tvMetricBattery.setText(snap.batteryPercent + "%");
        tvMetricBatterySub.setText(snap.isCharging ? "Carregando" : "Saúde: " + snap.batteryHealth);

        // Card 1-Clique Dev no Painel
        if (dev.isBankingSafe()) {
            tvOverviewDevTitle.setText("Modo Banco Seguro (Dev desligado)");
            tvOverviewDevDesc.setText("Opções do desenvolvedor e depuração ocultas. Apps bancários e gov.br abrem sem bloqueios.");
            btnQuickToggleDev.setText("Ativar Dev Turbo");
        } else {
            tvOverviewDevTitle.setText("Modo Desenvolvedor Samsung ativo");
            tvOverviewDevDesc.setText("Animações em " + SamsungDevController.formatScale(dev.windowAnimScale)
                    + ". Toque ao lado para ocultar antes de abrir apps de banco.");
            btnQuickToggleDev.setText("Ativar Modo Banco");
        }
        tvOverviewPermSummary.setText("Permissões autônomas ativas: " + perms.grantedCount() + "/" + perms.totalCount());

        // Aba Dev Samsung
        if (dev.isBankingSafe()) {
            tvDevHeroState.setText("Modo Banco Seguro (Desligado)");
            tvDevHeroDetail.setText("Opções do desenvolvedor, Depuração USB e Wi-Fi desligadas. Toque em 'Ativar Dev Turbo' para aplicar o perfil Samsung.");
        } else {
            tvDevHeroState.setText("Modo Desenvolvedor Ativo");
            tvDevHeroDetail.setText("Opções do desenvolvedor ligadas (" + SamsungDevController.formatScale(dev.windowAnimScale)
                    + "). Toque em 'Modo Banco (OFF)' para ocultar em 1 clique.");
        }

        if (dev.hasSecurePermission) {
            tvDevAuthBanner.setText("Chave autônoma WRITE_SECURE_SETTINGS ativa. Alternância instantânea em 1 clique liberada (inclusive pelo Painel Rápido Samsung).");
        } else if (perms.accessibilityServiceActive) {
            tvDevAuthBanner.setText("Assistente Samsung ativo (sem PC). Para alternância instantânea silenciosa, você também pode conceder WRITE_SECURE_SETTINGS via ADB.");
        } else {
            tvDevAuthBanner.setText("Conceda WRITE_SECURE_SETTINGS (1 comando ADB) ou ative o Assistente Samsung para ligar/desligar o Modo Dev com 1 clique.");
        }

        tvCurrentAnimScale.setText("Atual no sistema: " + SamsungDevController.formatScale(dev.windowAnimScale));
        String dnsLabel = "hostname".equals(dev.privateDnsMode) && !dev.privateDnsHost.isEmpty()
                ? dev.privateDnsHost : "Automático";
        tvCurrentDns.setText("Atual: " + dnsLabel);

        // Aba Limpeza (RAM)
        tvCleanRamDetail.setText("Livre agora: " + SamsungDeviceInspector.formatBytes(snap.availableRamBytes)
                + " de " + SamsungDeviceInspector.formatBytes(snap.totalRamBytes)
                + " (" + snap.ramUsedPercent + "% em uso).");

        // Aba Relatório
        renderPermissionsList(perms);
        renderHardwareSpecs(snap, dev);
        renderHistoryList();
    }

    private void toggleSamsungDevModeSmart() {
        SamsungDevController.DevState state = SamsungDevController.readState(this);
        if (state.isBankingSafe()) {
            executeEnableTurboDev();
        } else {
            executeDisableForBanking();
        }
    }

    private void executeEnableTurboDev() {
        SamsungDevController.ToggleResult res = SamsungDevController.enableTurboDevMode(this);
        if (res.success) {
            OptiiNotificationHelper.showDevActiveReminder(this);
            toast(res.summary);
            refreshAllState();
            requestTileSync();
        } else if (res.needsPermission) {
            if (PermissionAuditor.isAccessibilityServiceEnabled(this)) {
                launchSamsungDevUnlockAssistant();
            } else {
                showAutonomousSetupSheet();
            }
        } else {
            toast(res.summary);
        }
    }

    private void executeDisableForBanking() {
        SamsungDevController.ToggleResult res = SamsungDevController.disableForBankingMode(this);
        if (res.success) {
            OptiiNotificationHelper.cancelDevActiveReminder(this);
            toast(res.summary);
            refreshAllState();
            requestTileSync();
        } else if (res.needsPermission) {
            if (PermissionAuditor.isAccessibilityServiceEnabled(this)) {
                OptiiAccessibilityService.armTask(OptiiAccessibilityService.Task.TOGGLE_DEV_SWITCH_OFF, 12000L);
                try {
                    startActivity(PermissionAuditor.buildDeveloperOptionsIntent());
                    toast("Assistente Samsung desligando Opções do desenvolvedor...");
                } catch (Throwable t) {
                    showAutonomousSetupSheet();
                }
            } else {
                showAutonomousSetupSheet();
            }
        } else {
            toast(res.summary);
        }
    }

    private void executeRestoreDefaults() {
        SamsungDevController.ToggleResult res = SamsungDevController.restoreOriginalBackup(this);
        if (res.needsPermission) {
            showAutonomousSetupSheet();
            return;
        }
        OptiiNotificationHelper.cancelDevActiveReminder(this);
        toast(res.summary);
        refreshAllState();
        requestTileSync();
    }

    private void selectAnimationScale(float scale) {
        SamsungDevController.DevConfig prev = SamsungDevController.loadConfig(this);
        SamsungDevController.saveConfig(this, new SamsungDevController.DevConfig(
                scale, prev.disableAdbOnBanking, prev.restoreAnimOnBanking,
                prev.enableCachedFreezer, prev.enableWifiThrottle,
                prev.disableMobileAlwaysOn, prev.enableSamsungCpuBoost, prev.privateDnsPreset
        ));
        if (SamsungDevController.hasWriteSecureSettings(this)) {
            SamsungDevController.applySingleAnimationScale(this, scale);
            toast("Escalas aplicadas: " + SamsungDevController.formatScale(scale));
        } else {
            toast("Escala " + SamsungDevController.formatScale(scale) + " salva no perfil.");
        }
        refreshAllState();
    }

    private void selectDnsPreset(@NonNull String preset) {
        SamsungDevController.DevConfig prev = SamsungDevController.loadConfig(this);
        SamsungDevController.saveConfig(this, new SamsungDevController.DevConfig(
                prev.targetAnimScale, prev.disableAdbOnBanking, prev.restoreAnimOnBanking,
                prev.enableCachedFreezer, prev.enableWifiThrottle,
                prev.disableMobileAlwaysOn, prev.enableSamsungCpuBoost, preset
        ));
        if (SamsungDevController.hasWriteSecureSettings(this)) {
            SamsungDevController.applyPrivateDnsPreset(this, preset);
            toast("DNS Privado atualizado.");
        } else {
            toast("DNS salvo no perfil (requer WRITE_SECURE_SETTINGS para aplicar).");
        }
        refreshAllState();
    }

    private void launchSamsungDevUnlockAssistant() {
        SamsungDevController.DevState state = SamsungDevController.readState(this);
        if (state.devOptionsEnabled) {
            try {
                startActivity(PermissionAuditor.buildDeveloperOptionsIntent());
            } catch (Throwable t) {
                toast("Não foi possível abrir Opções do desenvolvedor.");
            }
            return;
        }
        if (PermissionAuditor.isAccessibilityServiceEnabled(this)) {
            OptiiAccessibilityService.armTask(OptiiAccessibilityService.Task.ENABLE_DEV_VIA_BUILD_NUMBER, 15000L);
            toast("Abrindo Sobre o telefone para ativar o Modo Desenvolvedor automaticamente...");
        } else {
            toast("Em Sobre o telefone -> Informações do software, toque 7x em Número de compilação.");
        }
        try {
            startActivity(PermissionAuditor.buildAboutPhoneIntent());
        } catch (Throwable t) {
            toast("Abra Configurações -> Sobre o telefone.");
        }
    }

    private void runFullOneClickOptimization() {
        if (optimizationRunning) {
            return;
        }
        optimizationRunning = true;
        btnOneClickOptimize.setEnabled(false);
        btnOneClickOptimize.setText("Otimizando Samsung...");
        tvOptimizeLog.setVisibility(View.VISIBLE);
        tvOptimizeLog.setText("1/3 Varrendo temporários seguros (protegendo .apk e arquivos pessoais)...");

        executor.execute(() -> {
            SafeStorageCleaner.ScanReport scan = SafeStorageCleaner.scan(getApplicationContext());
            SafeStorageCleaner.CleanResult clean = SafeStorageCleaner.clean(getApplicationContext(), scan);

            mainHandler.post(() -> tvOptimizeLog.setText(
                    "2/3 Liberando memória RAM de processos ociosos em segundo plano..."));

            BackgroundAppManager.RamCleanResult ram = BackgroundAppManager.trimBackgroundRam(getApplicationContext());
            SamsungDevController.DevState devAfter = SamsungDevController.readState(getApplicationContext());

            OptimizationHistoryStore.append(getApplicationContext(), new OptimizationHistoryStore.SessionEntry(
                    System.currentTimeMillis(),
                    "Otimização Completa 1-Clique",
                    clean.bytesFreed,
                    ram.getNetRamFreedBytes(),
                    clean.filesDeleted + clean.emptyDirsDeleted,
                    devAfter.isBankingSafe()
            ));

            mainHandler.post(() -> {
                optimizationRunning = false;
                btnOneClickOptimize.setEnabled(true);
                btnOneClickOptimize.setText("Otimizar aparelho agora (1 clique)");
                tvOptimizeLog.setText(String.format(Locale.getDefault(),
                        "Concluído · Espaço limpo: %s (%d itens) · RAM liberada: +%s · %d arquivos .apk preservados.",
                        SamsungDeviceInspector.formatBytes(clean.bytesFreed),
                        clean.filesDeleted + clean.emptyDirsDeleted,
                        SamsungDeviceInspector.formatBytes(ram.getNetRamFreedBytes()),
                        clean.protectedApkPreserved));
                refreshAllState();
            });
        });
    }

    private void runStorageScanAsync() {
        tvCleanScanTotal.setText("Varrendo...");
        executor.execute(() -> {
            SafeStorageCleaner.ScanReport report = SafeStorageCleaner.scan(getApplicationContext());
            lastScanReport = report;
            mainHandler.post(() -> {
                tvCleanScanTotal.setText(SamsungDeviceInspector.formatBytes(report.getTotalReclaimableBytes())
                        + " recuperáveis");
                String accessNote = report.hadFullStorageAccess
                        ? "Acesso completo ativo."
                        : "Apenas cache interno (ative Acesso a Todos os Arquivos na aba Relatório para varredura completa).";
                tvCleanScanBreakdown.setText(String.format(Locale.getDefault(),
                        "Cache interno: %s · Temporários: %s · Miniaturas: %s · Pastas vazias: %d\n"
                                + "Escudo: %d arquivos .apk detectados e 100%% preservados. %s",
                        SamsungDeviceInspector.formatBytes(report.appCacheBytes),
                        SamsungDeviceInspector.formatBytes(report.tempFilesBytes),
                        SamsungDeviceInspector.formatBytes(report.thumbnailsBytes),
                        report.emptyDirsCount,
                        report.protectedApkSkippedCount,
                        accessNote));
            });
        });
    }

    private void runSafeCleanAsync() {
        tvCleanScanTotal.setText("Limpando com segurança...");
        executor.execute(() -> {
            SafeStorageCleaner.ScanReport scan = lastScanReport != null
                    ? lastScanReport
                    : SafeStorageCleaner.scan(getApplicationContext());
            SafeStorageCleaner.CleanResult res = SafeStorageCleaner.clean(getApplicationContext(), scan);
            lastScanReport = null;

            SamsungDevController.DevState dev = SamsungDevController.readState(getApplicationContext());
            OptimizationHistoryStore.append(getApplicationContext(), new OptimizationHistoryStore.SessionEntry(
                    System.currentTimeMillis(),
                    "Limpeza Segura de Armazenamento",
                    res.bytesFreed,
                    0L,
                    res.filesDeleted + res.emptyDirsDeleted,
                    dev.isBankingSafe()
            ));

            mainHandler.post(() -> {
                tvCleanScanTotal.setText("Liberado: " + SamsungDeviceInspector.formatBytes(res.bytesFreed));
                tvCleanScanBreakdown.setText(String.format(Locale.getDefault(),
                        "%d arquivos temporários e %d pastas vazias removidos. %d arquivos .apk e todos os dados pessoais preservados.",
                        res.filesDeleted, res.emptyDirsDeleted, res.protectedApkPreserved));
                refreshAllState();
            });
        });
    }

    private void runRamTrimAsync() {
        executor.execute(() -> {
            BackgroundAppManager.RamCleanResult res = BackgroundAppManager.trimBackgroundRam(getApplicationContext());
            SamsungDevController.DevState dev = SamsungDevController.readState(getApplicationContext());
            OptimizationHistoryStore.append(getApplicationContext(), new OptimizationHistoryStore.SessionEntry(
                    System.currentTimeMillis(),
                    "Liberação de RAM em 2º Plano",
                    0L,
                    res.getNetRamFreedBytes(),
                    res.packagesSignaled,
                    dev.isBankingSafe()
            ));
            mainHandler.post(() -> {
                toast("RAM liberada: +" + SamsungDeviceInspector.formatBytes(res.getNetRamFreedBytes())
                        + " (" + res.packagesSignaled + " apps sinalizados)");
                refreshAllState();
            });
        });
    }

    private void openSamsungDeviceCare() {
        String[] samsungCarePackages = {
                "com.samsung.android.lool",
                "com.samsung.android.sm"
        };
        for (String pkg : samsungCarePackages) {
            Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch != null) {
                startActivity(launch);
                return;
            }
        }
        startActivity(new Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS));
    }

    private void loadAppAuditAsync() {
        tvAppAuditSubtitle.setText("Analisando cache e apps instalados...");
        executor.execute(() -> {
            List<BackgroundAppManager.AppStorageEntry> apps =
                    BackgroundAppManager.auditApps(getApplicationContext(), 14);
            boolean hasUsage = PermissionAuditor.hasUsageStatsPermission(getApplicationContext());

            mainHandler.post(() -> {
                containerAppAuditList.removeAllViews();
                if (!hasUsage) {
                    tvAppAuditSubtitle.setText("Conceda 'Dados de Uso' na aba Relatório para medir o cache exato de cada app.");
                } else {
                    tvAppAuditSubtitle.setText("Ordenado por maior cache. Toque em 'Cache / Info' para limpar.");
                }

                LayoutInflater inflater = LayoutInflater.from(this);
                for (BackgroundAppManager.AppStorageEntry app : apps) {
                    View row = inflater.inflate(R.layout.item_app_audit_row, containerAppAuditList, false);
                    TextView tvName = row.findViewById(R.id.tvAppName);
                    TextView tvDetail = row.findViewById(R.id.tvAppDetail);
                    MaterialButton btnClean = row.findViewById(R.id.btnAppCleanCache);

                    String title = app.isBloatCandidate ? app.label + " · Redundante/Pré-instalado" : app.label;
                    tvName.setText(title);
                    if (hasUsage && app.totalBytes > 0) {
                        tvDetail.setText("Cache: " + SamsungDeviceInspector.formatBytes(app.cacheBytes)
                                + " · Total: " + SamsungDeviceInspector.formatBytes(app.totalBytes));
                    } else {
                        tvDetail.setText(app.packageName);
                    }

                    btnClean.setOnClickListener(v -> {
                        if (PermissionAuditor.isAccessibilityServiceEnabled(this)) {
                            OptiiAccessibilityService.armTask(OptiiAccessibilityService.Task.CLEAR_APP_CACHE, 10000L);
                            toast("Assistente Samsung limpando cache de " + app.label + "...");
                        }
                        try {
                            startActivity(PermissionAuditor.buildAppDetailsIntent(this, app.packageName));
                        } catch (Throwable t) {
                            toast("Não foi possível abrir detalhes do app.");
                        }
                    });
                    containerAppAuditList.addView(row);
                }
            });
        });
    }

    private void renderPermissionsList(@NonNull PermissionAuditor.Status perms) {
        containerPermissionsList.removeAllViews();
        addPermissionRow(
                "Chave Autônoma (WRITE_SECURE_SETTINGS)",
                "Liga/desliga o Modo Desenvolvedor Samsung e animações em 1 clique.",
                perms.writeSecureSettings,
                this::showAutonomousSetupSheet
        );
        addPermissionRow(
                "Acesso a Todos os Arquivos",
                "Permite varrer temporários e miniaturas (preservando .apk e fotos).",
                perms.allFilesAccess,
                () -> safeStartActivity(PermissionAuditor.buildAllFilesSettingsIntent(this))
        );
        addPermissionRow(
                "Acesso a Dados de Uso",
                "Mede o cache real e consumo de cada aplicativo instalado.",
                perms.usageStatsAccess,
                () -> safeStartActivity(PermissionAuditor.buildUsageStatsIntent())
        );
        addPermissionRow(
                "Assistente Samsung (Acessibilidade)",
                "Opcional: desbloqueia/oculta Modo Dev e limpa cache sem usar PC.",
                perms.accessibilityServiceActive,
                () -> safeStartActivity(PermissionAuditor.buildAccessibilitySettingsIntent())
        );
        addPermissionRow(
                "Escrita em Configurações do Sistema",
                "Autoriza ajustes de sistema compatíveis na One UI.",
                perms.writeSystemSettings,
                () -> safeStartActivity(PermissionAuditor.buildWriteSettingsIntent(this))
        );
        addPermissionRow(
                "Notificações (Lembrete Modo Banco)",
                "Mostra botão 1-toque na bandeja quando o Modo Dev estiver ligado.",
                perms.notificationsGranted,
                () -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                    }
                }
        );
    }

    private void addPermissionRow(
            @NonNull String title,
            @NonNull String desc,
            boolean granted,
            @NonNull Runnable onClick) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_permission_row, containerPermissionsList, false);
        TextView tvTitle = row.findViewById(R.id.tvPermTitle);
        TextView tvDesc = row.findViewById(R.id.tvPermDesc);
        MaterialButton btn = row.findViewById(R.id.btnPermAction);

        tvTitle.setText(title);
        tvDesc.setText(desc);
        if (granted) {
            btn.setText("Ativa");
            btn.setTextColor(ContextCompat.getColor(this, R.color.status_ok));
        } else {
            btn.setText("Permitir");
        }
        btn.setOnClickListener(v -> onClick.run());
        containerPermissionsList.addView(row);
    }

    private void renderHardwareSpecs(
            @NonNull SamsungDeviceInspector.Snapshot snap,
            @NonNull SamsungDevController.DevState dev) {
        String text = String.format(Locale.getDefault(),
                "Aparelho: %s (%s)\n"
                        + "Interface: %s · Android %s (API %d)\n"
                        + "Patch de segurança: %s\n"
                        + "CPU: %d núcleos · %s · %s\n"
                        + "RAM: %s livres / %s (%d%% uso)\n"
                        + "Armazenamento: %s livres / %s (%d%% uso)\n"
                        + "Bateria: %d%% · %.1f °C · %d mV · %s\n"
                        + "Térmico: %s\n"
                        + "Modo Dev: %s · USB Debug: %s · Banco: %s",
                snap.getDeviceDisplayName(), snap.deviceCode,
                snap.oneUiVersion, snap.androidVersion, snap.sdkInt,
                snap.securityPatch,
                snap.cpuCores, snap.cpuClockMhz, snap.primaryAbi,
                SamsungDeviceInspector.formatBytes(snap.availableRamBytes),
                SamsungDeviceInspector.formatBytes(snap.totalRamBytes),
                snap.ramUsedPercent,
                SamsungDeviceInspector.formatBytes(snap.freeStorageBytes),
                SamsungDeviceInspector.formatBytes(snap.totalStorageBytes),
                snap.storageUsedPercent,
                snap.batteryPercent, snap.batteryTempC, snap.batteryVoltageMv, snap.batteryHealth,
                snap.thermalStatusLabel,
                dev.devOptionsEnabled ? "ATIVO" : "DESLIGADO",
                dev.usbDebugEnabled ? "ATIVO" : "DESLIGADO",
                dev.isBankingSafe() ? "SEGURO" : "BLOQUEIO POSSÍVEL"
        );
        tvHardwareSpecs.setText(text);
    }

    private void renderHistoryList() {
        containerHistoryList.removeAllViews();
        List<OptimizationHistoryStore.SessionEntry> list = OptimizationHistoryStore.loadAll(this);
        if (list.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Nenhuma otimização executada ainda. Use o botão no Painel para gerar o primeiro registro.");
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            empty.setTextSize(12.5f);
            containerHistoryList.addView(empty);
            return;
        }
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());
        int limit = Math.min(8, list.size());
        for (int i = 0; i < limit; i++) {
            OptimizationHistoryStore.SessionEntry e = list.get(i);
            TextView tv = new TextView(this);
            tv.setPadding(0, 10, 0, 10);
            tv.setTextSize(12.5f);
            tv.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tv.setText(String.format(Locale.getDefault(),
                    "%s · %s\nEspaço: %s · RAM: +%s · %s",
                    sdf.format(new Date(e.timestampMs)),
                    e.actionTitle,
                    SamsungDeviceInspector.formatBytes(e.bytesFreed),
                    SamsungDeviceInspector.formatBytes(e.ramFreedBytes),
                    e.bankingSafeAfter ? "Modo Banco OK" : "Modo Dev Ativo"));
            containerHistoryList.addView(tv);
        }
    }

    private void showAutonomousSetupSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheet = LayoutInflater.from(this).inflate(R.layout.dialog_autonomous_setup, null);
        TextView tvCmd = sheet.findViewById(R.id.tvDialogAdbCmd);
        String adbCmd = SamsungDevController.getAdbGrantCommand(this);
        tvCmd.setText(adbCmd);

        sheet.findViewById(R.id.btnDialogCopyAdb).setOnClickListener(v -> {
            copyToClipboard("Comando ADB OptiiPhone", adbCmd);
            toast("Comando ADB copiado!");
        });
        sheet.findViewById(R.id.btnDialogOpenAccessibility).setOnClickListener(v -> {
            dialog.dismiss();
            safeStartActivity(PermissionAuditor.buildAccessibilitySettingsIntent());
        });
        sheet.findViewById(R.id.btnDialogOpenAbout).setOnClickListener(v -> {
            dialog.dismiss();
            launchSamsungDevUnlockAssistant();
        });

        dialog.setContentView(sheet);
        dialog.show();
    }

    private void shareTechnicalReport() {
        String report = buildCurrentReportString();
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_SUBJECT, "Relatório Técnico OptiiPhone");
        share.putExtra(Intent.EXTRA_TEXT, report);
        startActivity(Intent.createChooser(share, "Exportar relatório técnico"));
    }

    private void copyTechnicalReport() {
        copyToClipboard("Relatório Técnico OptiiPhone", buildCurrentReportString());
        toast("Relatório técnico copiado para a área de transferência.");
    }

    @NonNull
    private String buildCurrentReportString() {
        SamsungDevController.DevState dev = SamsungDevController.readState(this);
        SamsungDeviceInspector.Snapshot snap = SamsungDeviceInspector.inspect(this, dev.isBankingSafe());
        PermissionAuditor.Status perms = PermissionAuditor.audit(this);
        List<OptimizationHistoryStore.SessionEntry> history = OptimizationHistoryStore.loadAll(this);
        return OptimizationHistoryStore.buildTechnicalReport(snap, dev, perms, history);
    }

    private void copyToClipboard(@NonNull String label, @NonNull String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
        }
    }

    private void safeStartActivity(@NonNull Intent intent) {
        try {
            startActivity(intent);
        } catch (Throwable t) {
            toast("Tela de configuração indisponível neste aparelho.");
        }
    }

    private void requestTileSync() {
        try {
            TileService.requestListeningState(this, new ComponentName(this, OptiiTileService.class));
        } catch (Throwable ignored) {
        }
    }

    private void toast(@NonNull String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
