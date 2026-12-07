package com.optiiphone.app.ui;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.optiiphone.app.BuildConfig;
import com.optiiphone.app.R;
import com.optiiphone.app.core.BackgroundAppManager;
import com.optiiphone.app.core.BankingAppCatalog;
import com.optiiphone.app.core.DeepOptimizer;
import com.optiiphone.app.core.OptimizationHistoryStore;
import com.optiiphone.app.core.PermissionAuditor;
import com.optiiphone.app.core.SafeStorageCleaner;
import com.optiiphone.app.core.SamsungDevController;
import com.optiiphone.app.core.SamsungDeviceInspector;
import com.optiiphone.app.service.BankingReminderReceiver;
import com.optiiphone.app.service.OptiiNotificationHelper;
import com.optiiphone.app.shizuku.ShizukuBridge;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rikka.shizuku.Shizuku;

public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_OPEN_SETUP = "extra_open_setup";
    private static final String STATE_SELECTED_TAB = "state_selected_tab";
    private static final String ACTION_SHORTCUT_BANK = "com.optiiphone.app.shortcut.BANK_MODE";
    private static final String ACTION_SHORTCUT_TURBO = "com.optiiphone.app.shortcut.TURBO_MODE";
    private static final String ACTION_SHORTCUT_OPTIMIZE = "com.optiiphone.app.shortcut.OPTIMIZE_NOW";
    private static final String GITHUB_RELEASES_URL = "https://github.com/dhiogoFrutuoso/OptiiPhone/releases";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private SwipeRefreshLayout swipeRefresh;
    private NestedScrollView tabOverview;
    private NestedScrollView tabDev;
    private NestedScrollView tabClean;
    private NestedScrollView tabReport;
    private BottomNavigationView bottomNav;

    // Cabeçalho
    private TextView tvHeaderDevice;
    private TextView tvHeaderBankBadge;

    // Aba Painel
    private HealthGaugeView healthGauge;
    private TextView tvHeroStatusTitle;
    private TextView tvHeroStatusSub;
    private TextView tvHeroThermalPill;
    private MaterialButton btnQuickCoolDown;
    private TextView tvMetricRam;
    private TextView tvMetricRamSub;
    private TextView tvMetricStorage;
    private TextView tvMetricStorageSub;
    private TextView tvMetricBattery;
    private TextView tvMetricBatterySub;
    private MaterialButton btnOneClickOptimize;
    private TextView tvOptimizeLog;
    private MaterialButton btnViewDeepReport;
    private TextView tvOverviewDevTitle;
    private TextView tvOverviewDevDesc;
    private MaterialButton btnQuickToggleDev;
    private TextView tvOverviewPermSummary;
    private LinearLayout containerBankApps;
    private TextView tvBankAppsEmpty;
    private MaterialButton btnTimerOff;
    private MaterialButton btnTimer5;
    private MaterialButton btnTimer10;
    private MaterialButton btnTimer15;

    // Aba Dev Samsung
    private TextView tvDevHeroState;
    private TextView tvDevHeroDetail;
    private TextView tvDevAuthBanner;
    private TextView tvBankAuditHeader;
    private TextView tvBankAuditItems;
    private TextView tvCurrentAnimScale;
    private TextView tvCurrentDns;
    private TextView tvCompatReadback;
    private MaterialButton btnProfileBalanced;
    private MaterialButton btnProfileUltra;
    private MaterialButton btnProfileBattery;
    private MaterialButton btnProfileBanking;
    private MaterialButton btnAnim00;
    private MaterialButton btnAnim05;
    private MaterialButton btnAnim10;
    private MaterialButton btnDnsAuto;
    private MaterialButton btnDnsCloudflare;
    private MaterialButton btnDnsAdguard;
    private MaterialSwitch swCachedFreezer;
    private MaterialSwitch swWifiThrottle;
    private MaterialSwitch swMobileAlwaysOff;
    private MaterialSwitch swSamsungCpuBoost;
    private MaterialSwitch swDisableUsbAdbOnBanking;
    private MaterialSwitch swDisableWifiAdbOnBanking;
    private MaterialSwitch swRevertDnsOnBanking;
    private MaterialSwitch swRestoreAnimOnBanking;

    // Aba Limpeza
    private TextView tvCleanScanTotal;
    private TextView tvCleanScanBreakdown;
    private TextView tvCleanRamDetail;
    private TextView tvShizukuStatus;
    private TextView tvShizukuOutput;
    private TextView tvAppAuditSubtitle;
    private AppAuditAdapter appAuditAdapter;

    // Aba Relatório
    private LinearLayout containerPermissionsList;
    private TextView tvHardwareSpecs;
    private TextView tvVersionUpdateInfo;
    private TextView tvHistoryEmpty;
    private HistoryAdapter historyAdapter;

    // Estado em memória
    private SafeStorageCleaner.ScanReport lastScanReport;
    private DeepOptimizer.OptimizationReport lastDeepReport;
    private boolean bindingSwitches = false;
    private boolean optimizationRunning = false;
    private boolean shizukuTaskRunning = false;
    private boolean shizukuListenerRegistered = false;
    private boolean awaitingPermissionReturn = false;
    private boolean awaitingShizukuStart = false;
    private boolean permissionWizardFromOptimize = false;

    private final Shizuku.OnBinderReceivedListener shizukuBinderReceivedListener = () -> mainHandler.post(() -> {
        if (!isUiAlive()) return;
        refreshAllStateAsync();
        if (awaitingShizukuStart && !ShizukuBridge.hasPermission()) {
            awaitingShizukuStart = false;
            ShizukuBridge.requestPermission();
        }
    });

    private final Shizuku.OnBinderDeadListener shizukuBinderDeadListener = () -> mainHandler.post(() -> {
        if (!isUiAlive()) return;
        refreshAllStateAsync();
    });

    private final Shizuku.OnRequestPermissionResultListener shizukuPermListener = (requestCode, grantResult) -> {
        if (requestCode == ShizukuBridge.REQUEST_CODE_SHIZUKU && isUiAlive()) {
            boolean granted = grantResult == PackageManager.PERMISSION_GRANTED;
            awaitingShizukuStart = false;
            if (granted) {
                toast("Shizuku autorizado! Recursos Power User liberados.");
                if (!SamsungDevController.hasWriteSecureSettings(this) && !executor.isShutdown()) {
                    executor.execute(() -> {
                        ShizukuBridge.grantSelfWriteSecureSettings(getApplicationContext());
                        mainHandler.post(this::refreshAllStateAsync);
                    });
                }
            } else {
                toast("Permissão do Shizuku negada.");
            }
            refreshAllStateAsync();
            continuePermissionWizardIfActive();
        }
    };

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!isUiAlive()) return;
                refreshAllStateAsync();
                toast(granted ? "Notificações ativadas." : "Permissão de notificação negada.");
                continuePermissionWizardIfActive();
            });

    private final ActivityResultLauncher<String[]> legacyStoragePermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (!isUiAlive()) return;
                refreshAllStateAsync();
                boolean granted = PermissionAuditor.hasAllFilesAccess(this);
                toast(granted ? "Armazenamento autorizado para limpeza profunda." : "Permissão de armazenamento negada.");
                continuePermissionWizardIfActive();
            });

    private final ActivityResultLauncher<Uri> safFolderPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), uri -> {
                if (!isUiAlive() || uri == null) return;
                try {
                    int flags = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
                    getContentResolver().takePersistableUriPermission(uri, flags);
                } catch (Throwable ignored) {
                }
                SafeStorageCleaner.addAuthorizedSafUri(this, uri);
                toast("Pasta SAF autorizada com proteção de .apk ativa.");
                runStorageScanAsync(true);
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        OptiiNotificationHelper.ensureChannels(this);

        applyWindowInsets();
        bindViews();
        setupRecyclerViews();
        bindActions();
        loadDevProfileSwitches();
        registerShizukuListener();

        if (savedInstanceState != null) {
            int tabId = savedInstanceState.getInt(STATE_SELECTED_TAB, R.id.nav_overview);
            bottomNav.setSelectedItemId(tabId);
        }

        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (bottomNav != null) {
            outState.putInt(STATE_SELECTED_TAB, bottomNav.getSelectedItemId());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAllStateAsync();
        OptiiNotificationHelper.syncExternalSurfaces(this);
        if (awaitingShizukuStart && ShizukuBridge.isBinderReady() && !ShizukuBridge.hasPermission()) {
            awaitingShizukuStart = false;
            mainHandler.postDelayed(ShizukuBridge::requestPermission, 200L);
            return;
        }
        if (awaitingPermissionReturn) {
            awaitingPermissionReturn = false;
            mainHandler.postDelayed(this::continuePermissionWizardIfActive, 250L);
        }
    }

    @Override
    protected void onDestroy() {
        unregisterShizukuListener();
        mainHandler.removeCallbacksAndMessages(null);
        executor.shutdownNow();
        super.onDestroy();
    }

    private boolean isUiAlive() {
        return !isFinishing() && !isDestroyed();
    }

    private void registerShizukuListener() {
        try {
            Shizuku.addBinderReceivedListenerSticky(shizukuBinderReceivedListener);
            Shizuku.addBinderDeadListener(shizukuBinderDeadListener);
            Shizuku.addRequestPermissionResultListener(shizukuPermListener);
            shizukuListenerRegistered = true;
        } catch (Throwable ignored) {
        }
    }

    private void unregisterShizukuListener() {
        if (shizukuListenerRegistered) {
            try {
                Shizuku.removeBinderReceivedListener(shizukuBinderReceivedListener);
                Shizuku.removeBinderDeadListener(shizukuBinderDeadListener);
                Shizuku.removeRequestPermissionResultListener(shizukuPermListener);
            } catch (Throwable ignored) {
            }
            shizukuListenerRegistered = false;
        }
    }

    private void handleIncomingIntent(@Nullable Intent intent) {
        if (intent == null) {
            return;
        }
        String action = intent.getAction();
        if (ACTION_SHORTCUT_BANK.equals(action)) {
            bottomNav.setSelectedItemId(R.id.nav_dev);
            mainHandler.post(this::executeDisableForBanking);
            return;
        }
        if (ACTION_SHORTCUT_TURBO.equals(action)) {
            bottomNav.setSelectedItemId(R.id.nav_dev);
            mainHandler.post(this::executeEnableTurboDev);
            return;
        }
        if (ACTION_SHORTCUT_OPTIMIZE.equals(action)) {
            bottomNav.setSelectedItemId(R.id.nav_overview);
            mainHandler.post(this::runFullOneClickOptimization);
            return;
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_SETUP, false)) {
            bottomNav.setSelectedItemId(R.id.nav_dev);
            mainHandler.post(this::openAutonomousSetupSheet);
        }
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
        swipeRefresh = findViewById(R.id.swipeRefresh);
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
        btnQuickCoolDown = findViewById(R.id.btnQuickCoolDown);
        tvMetricRam = findViewById(R.id.tvMetricRam);
        tvMetricRamSub = findViewById(R.id.tvMetricRamSub);
        tvMetricStorage = findViewById(R.id.tvMetricStorage);
        tvMetricStorageSub = findViewById(R.id.tvMetricStorageSub);
        tvMetricBattery = findViewById(R.id.tvMetricBattery);
        tvMetricBatterySub = findViewById(R.id.tvMetricBatterySub);
        btnOneClickOptimize = findViewById(R.id.btnOneClickOptimize);
        tvOptimizeLog = findViewById(R.id.tvOptimizeLog);
        btnViewDeepReport = findViewById(R.id.btnViewDeepReport);
        tvOverviewDevTitle = findViewById(R.id.tvOverviewDevTitle);
        tvOverviewDevDesc = findViewById(R.id.tvOverviewDevDesc);
        btnQuickToggleDev = findViewById(R.id.btnQuickToggleDev);
        tvOverviewPermSummary = findViewById(R.id.tvOverviewPermSummary);
        containerBankApps = findViewById(R.id.containerBankApps);
        tvBankAppsEmpty = findViewById(R.id.tvBankAppsEmpty);
        btnTimerOff = findViewById(R.id.btnTimerOff);
        btnTimer5 = findViewById(R.id.btnTimer5);
        btnTimer10 = findViewById(R.id.btnTimer10);
        btnTimer15 = findViewById(R.id.btnTimer15);

        tvDevHeroState = findViewById(R.id.tvDevHeroState);
        tvDevHeroDetail = findViewById(R.id.tvDevHeroDetail);
        tvDevAuthBanner = findViewById(R.id.tvDevAuthBanner);
        tvBankAuditHeader = findViewById(R.id.tvBankAuditHeader);
        tvBankAuditItems = findViewById(R.id.tvBankAuditItems);
        tvCurrentAnimScale = findViewById(R.id.tvCurrentAnimScale);
        tvCurrentDns = findViewById(R.id.tvCurrentDns);
        tvCompatReadback = findViewById(R.id.tvCompatReadback);
        btnProfileBalanced = findViewById(R.id.btnProfileBalanced);
        btnProfileUltra = findViewById(R.id.btnProfileUltra);
        btnProfileBattery = findViewById(R.id.btnProfileBattery);
        btnProfileBanking = findViewById(R.id.btnProfileBanking);
        btnAnim00 = findViewById(R.id.btnAnim00);
        btnAnim05 = findViewById(R.id.btnAnim05);
        btnAnim10 = findViewById(R.id.btnAnim10);
        btnDnsAuto = findViewById(R.id.btnDnsAuto);
        btnDnsCloudflare = findViewById(R.id.btnDnsCloudflare);
        btnDnsAdguard = findViewById(R.id.btnDnsAdguard);
        swCachedFreezer = findViewById(R.id.swCachedFreezer);
        swWifiThrottle = findViewById(R.id.swWifiThrottle);
        swMobileAlwaysOff = findViewById(R.id.swMobileAlwaysOff);
        swSamsungCpuBoost = findViewById(R.id.swSamsungCpuBoost);
        swDisableUsbAdbOnBanking = findViewById(R.id.swDisableUsbAdbOnBanking);
        swDisableWifiAdbOnBanking = findViewById(R.id.swDisableWifiAdbOnBanking);
        swRevertDnsOnBanking = findViewById(R.id.swRevertDnsOnBanking);
        swRestoreAnimOnBanking = findViewById(R.id.swRestoreAnimOnBanking);

        tvCleanScanTotal = findViewById(R.id.tvCleanScanTotal);
        tvCleanScanBreakdown = findViewById(R.id.tvCleanScanBreakdown);
        tvCleanRamDetail = findViewById(R.id.tvCleanRamDetail);
        tvShizukuStatus = findViewById(R.id.tvShizukuStatus);
        tvShizukuOutput = findViewById(R.id.tvShizukuOutput);
        tvAppAuditSubtitle = findViewById(R.id.tvAppAuditSubtitle);

        containerPermissionsList = findViewById(R.id.containerPermissionsList);
        tvHardwareSpecs = findViewById(R.id.tvHardwareSpecs);
        tvVersionUpdateInfo = findViewById(R.id.tvVersionUpdateInfo);
        tvHistoryEmpty = findViewById(R.id.tvHistoryEmpty);
    }

    private void setupRecyclerViews() {
        RecyclerView rvApps = findViewById(R.id.rvAppAudit);
        rvApps.setLayoutManager(new LinearLayoutManager(this));
        appAuditAdapter = new AppAuditAdapter(entry ->
                safeStartActivity(PermissionAuditor.buildAppDetailsIntent(this, entry.packageName)));
        rvApps.setAdapter(appAuditAdapter);

        RecyclerView rvHistory = findViewById(R.id.rvHistory);
        rvHistory.setLayoutManager(new LinearLayoutManager(this));
        historyAdapter = new HistoryAdapter();
        rvHistory.setAdapter(historyAdapter);
    }

    private void bindActions() {
        swipeRefresh.setColorSchemeColors(ContextCompat.getColor(this, R.color.brand_primary));
        swipeRefresh.setOnRefreshListener(() -> {
            refreshAllStateAsync();
            if (bottomNav.getSelectedItemId() == R.id.nav_clean) {
                loadAppAuditAsync();
            }
        });

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            tabOverview.setVisibility(id == R.id.nav_overview ? View.VISIBLE : View.GONE);
            tabDev.setVisibility(id == R.id.nav_dev ? View.VISIBLE : View.GONE);
            tabClean.setVisibility(id == R.id.nav_clean ? View.VISIBLE : View.GONE);
            tabReport.setVisibility(id == R.id.nav_report ? View.VISIBLE : View.GONE);
            if (id == R.id.nav_clean && appAuditAdapter.getItemCount() == 0) {
                loadAppAuditAsync();
            }
            return true;
        });

        bottomNav.setOnItemReselectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_overview) tabOverview.smoothScrollTo(0, 0);
            else if (id == R.id.nav_dev) tabDev.smoothScrollTo(0, 0);
            else if (id == R.id.nav_clean) tabClean.smoothScrollTo(0, 0);
            else if (id == R.id.nav_report) tabReport.smoothScrollTo(0, 0);
        });

        // Painel
        btnOneClickOptimize.setOnClickListener(v -> runFullOneClickOptimization());
        btnViewDeepReport.setOnClickListener(v -> {
            if (lastDeepReport != null) {
                OptiiDialogs.showDeepOptimizationReportDialog(this, lastDeepReport, () -> openPermissionsWizard(false));
            }
        });
        btnQuickCoolDown.setOnClickListener(v -> executeCoolingMode());
        btnQuickToggleDev.setOnClickListener(v -> toggleSamsungDevModeSmart());
        findViewById(R.id.btnQuickOpenDevTab).setOnClickListener(v -> bottomNav.setSelectedItemId(R.id.nav_dev));
        findViewById(R.id.btnOverviewGrantAll).setOnClickListener(v -> openPermissionsWizard(false));
        findViewById(R.id.btnOverviewPermissions).setOnClickListener(v -> bottomNav.setSelectedItemId(R.id.nav_report));
        tvHeaderBankBadge.setOnClickListener(v -> toggleSamsungDevModeSmart());

        btnTimerOff.setOnClickListener(v -> selectBankReturnTimer(0));
        btnTimer5.setOnClickListener(v -> selectBankReturnTimer(5));
        btnTimer10.setOnClickListener(v -> selectBankReturnTimer(10));
        btnTimer15.setOnClickListener(v -> selectBankReturnTimer(15));

        // Dev Samsung
        findViewById(R.id.btnEnableTurboDev).setOnClickListener(v -> executeEnableTurboDev());
        findViewById(R.id.btnDisableForBanking).setOnClickListener(v -> executeDisableForBanking());
        findViewById(R.id.btnFixBankingAll).setOnClickListener(v -> executeDisableForBanking());
        findViewById(R.id.btnSetupAutonomousDev).setOnClickListener(v -> openAutonomousSetupSheet());

        btnProfileBalanced.setOnClickListener(v -> applyOneUiProfile(SamsungDevController.OneUiProfile.BALANCED));
        btnProfileUltra.setOnClickListener(v -> applyOneUiProfile(SamsungDevController.OneUiProfile.ULTRA_FLUID));
        btnProfileBattery.setOnClickListener(v -> applyOneUiProfile(SamsungDevController.OneUiProfile.BATTERY_COOL));
        btnProfileBanking.setOnClickListener(v -> applyOneUiProfile(SamsungDevController.OneUiProfile.BANKING_SHIELD));

        btnAnim00.setOnClickListener(v -> selectAnimationScale(0.0f));
        btnAnim05.setOnClickListener(v -> selectAnimationScale(0.5f));
        btnAnim10.setOnClickListener(v -> selectAnimationScale(1.0f));
        btnDnsAuto.setOnClickListener(v -> selectDnsPreset(SamsungDevController.DNS_AUTO));
        btnDnsCloudflare.setOnClickListener(v -> selectDnsPreset(SamsungDevController.DNS_CLOUDFLARE));
        btnDnsAdguard.setOnClickListener(v -> selectDnsPreset(SamsungDevController.DNS_ADGUARD));
        findViewById(R.id.btnRestoreDefaults).setOnClickListener(v -> executeRestoreDefaults());
        findViewById(R.id.btnUnlockDevSamsung).setOnClickListener(v -> launchSamsungDevUnlockAssistant());

        View.OnClickListener saveSwitchListener = v -> persistDevProfileSwitches();
        swCachedFreezer.setOnClickListener(saveSwitchListener);
        swWifiThrottle.setOnClickListener(saveSwitchListener);
        swMobileAlwaysOff.setOnClickListener(saveSwitchListener);
        swSamsungCpuBoost.setOnClickListener(saveSwitchListener);
        swDisableUsbAdbOnBanking.setOnClickListener(saveSwitchListener);
        swDisableWifiAdbOnBanking.setOnClickListener(saveSwitchListener);
        swRevertDnsOnBanking.setOnClickListener(saveSwitchListener);
        swRestoreAnimOnBanking.setOnClickListener(saveSwitchListener);

        // Limpeza + SAF + Shizuku Power User
        findViewById(R.id.btnPickSafFolder).setOnClickListener(v -> safFolderPickerLauncher.launch(null));
        findViewById(R.id.btnScanStorage).setOnClickListener(v -> runStorageScanAsync(true));
        findViewById(R.id.btnRunSafeClean).setOnClickListener(v -> runSafeCleanWithPreview());
        findViewById(R.id.btnTrimRam).setOnClickListener(v -> runRamTrimAsync());
        findViewById(R.id.btnOpenSamsungCare).setOnClickListener(v -> openSamsungDeviceCare());
        findViewById(R.id.btnRefreshApps).setOnClickListener(v -> loadAppAuditAsync());

        findViewById(R.id.btnShizukuConnect).setOnClickListener(v -> connectShizuku());
        findViewById(R.id.btnShizukuTrimCaches).setOnClickListener(v -> runShizukuTrimCaches());
        findViewById(R.id.btnShizukuArtBoost).setOnClickListener(v -> runShizukuArtBoost());
        findViewById(R.id.btnShizukuForceStop).setOnClickListener(v -> runShizukuForceStop());
        findViewById(R.id.btnShizukuBloatware).setOnClickListener(v -> openBloatwareFreezerDialog());

        // Relatório + Updates Offline (Opção A)
        findViewById(R.id.btnReportGrantAllPerms).setOnClickListener(v -> openPermissionsWizard(false));
        findViewById(R.id.btnShareReport).setOnClickListener(v -> exportTechnicalReportAsync(true));
        findViewById(R.id.btnCopyReport).setOnClickListener(v -> exportTechnicalReportAsync(false));
        findViewById(R.id.btnCheckUpdatesGithub).setOnClickListener(v -> openGithubReleasesPage());
    }

    private void loadDevProfileSwitches() {
        bindingSwitches = true;
        SamsungDevController.DevConfig cfg = SamsungDevController.loadConfig(this);
        swCachedFreezer.setChecked(cfg.enableCachedFreezer);
        swWifiThrottle.setChecked(cfg.enableWifiThrottle);
        swMobileAlwaysOff.setChecked(cfg.disableMobileAlwaysOn);
        swSamsungCpuBoost.setChecked(cfg.enableSamsungCpuBoost);
        swDisableUsbAdbOnBanking.setChecked(cfg.disableUsbAdbOnBanking);
        swDisableWifiAdbOnBanking.setChecked(cfg.disableWifiAdbOnBanking);
        swRevertDnsOnBanking.setChecked(cfg.revertDnsOnBanking);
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
                swDisableUsbAdbOnBanking.isChecked(),
                swDisableWifiAdbOnBanking.isChecked(),
                swRevertDnsOnBanking.isChecked(),
                swRestoreAnimOnBanking.isChecked(),
                swCachedFreezer.isChecked(),
                swWifiThrottle.isChecked(),
                swMobileAlwaysOff.isChecked(),
                swSamsungCpuBoost.isChecked(),
                prev.privateDnsPreset,
                prev.activeProfile,
                prev.bankTimerMinutes
        );
        SamsungDevController.saveConfig(this, updated);
        toast(getString(R.string.toast_profile_saved));
    }

    /**
     * Executa toda a telemetria, auditoria e leitura de histórico fora da Main Thread.
     */
    private void refreshAllStateAsync() {
        if (executor.isShutdown()) {
            return;
        }
        executor.execute(() -> {
            Context appCtx = getApplicationContext();
            SamsungDevController.DevState dev = SamsungDevController.readState(appCtx);
            SamsungDevController.DevConfig cfg = SamsungDevController.loadConfig(appCtx);
            SamsungDeviceInspector.Snapshot snap = SamsungDeviceInspector.inspect(appCtx, dev.isBankingSafe());
            PermissionAuditor.Status perms = PermissionAuditor.audit(appCtx);
            List<OptimizationHistoryStore.SessionEntry> history = OptimizationHistoryStore.loadAll(appCtx);
            List<BankingAppCatalog.InstalledBankApp> banks = BankingAppCatalog.findInstalled(appCtx);
            String shizukuStatus = ShizukuBridge.getStatusText(appCtx);
            String compatSummary = SamsungDevController.loadLastCompatSummary(appCtx);

            mainHandler.post(() -> {
                if (!isUiAlive()) {
                    return;
                }
                swipeRefresh.setRefreshing(false);
                bindDashboardState(snap, dev, cfg, perms, history, banks, shizukuStatus, compatSummary);
            });
        });
    }

    private void bindDashboardState(
            @NonNull SamsungDeviceInspector.Snapshot snap,
            @NonNull SamsungDevController.DevState dev,
            @NonNull SamsungDevController.DevConfig cfg,
            @NonNull PermissionAuditor.Status perms,
            @NonNull List<OptimizationHistoryStore.SessionEntry> history,
            @NonNull List<BankingAppCatalog.InstalledBankApp> banks,
            @NonNull String shizukuStatus,
            @NonNull String compatSummary) {
        // Cabeçalho + selo semântico 3 estados (ok / amber / danger)
        tvHeaderDevice.setText(snap.getDeviceDisplayName() + " · " + snap.oneUiVersion);
        if (dev.bankingAudit.fullyReady) {
            tvHeaderBankBadge.setText(R.string.badge_bank_safe);
            tvHeaderBankBadge.setBackgroundResource(R.drawable.bg_pill_ok);
            tvHeaderBankBadge.setTextColor(ContextCompat.getColor(this, R.color.status_ok));
        } else if (dev.bankingAudit.criticalBlocked) {
            tvHeaderBankBadge.setText(R.string.badge_dev_active);
            tvHeaderBankBadge.setBackgroundResource(R.drawable.bg_pill_danger);
            tvHeaderBankBadge.setTextColor(ContextCompat.getColor(this, R.color.status_danger));
        } else {
            tvHeaderBankBadge.setText(R.string.badge_bank_blocked);
            tvHeaderBankBadge.setBackgroundResource(R.drawable.bg_pill_amber);
            tvHeaderBankBadge.setTextColor(ContextCompat.getColor(this, R.color.status_amber));
        }

        // Hero Gauge, Térmica e Energia (mA / Watts)
        healthGauge.setScore(snap.healthScore, getString(R.string.gauge_label_health));
        if (snap.healthScore >= 85) {
            tvHeroStatusTitle.setText(R.string.hero_status_healthy);
        } else if (snap.healthScore >= 65) {
            tvHeroStatusTitle.setText(R.string.hero_status_recommended);
        } else {
            tvHeroStatusTitle.setText(R.string.hero_status_attention);
        }
        StringBuilder heroSub = new StringBuilder();
        heroSub.append("Android ").append(snap.androidVersion)
                .append(" · ").append(snap.cpuCores).append(" núcleos · ").append(snap.cpuClockMhz);
        if (snap.lowStorageWarning) {
            heroSub.append("\n").append(getString(R.string.hero_low_storage_warning));
        }
        tvHeroStatusSub.setText(heroSub.toString());

        tvHeroThermalPill.setText(String.format(Locale.getDefault(),
                "%.1f °C · %s", snap.batteryTempC, snap.thermalStatusLabel));
        if (snap.thermalLevel == SamsungDeviceInspector.THERMAL_LEVEL_DANGER) {
            tvHeroThermalPill.setBackgroundResource(R.drawable.bg_pill_danger);
            tvHeroThermalPill.setTextColor(ContextCompat.getColor(this, R.color.status_danger));
            btnQuickCoolDown.setVisibility(View.VISIBLE);
        } else if (snap.thermalLevel == SamsungDeviceInspector.THERMAL_LEVEL_WARN) {
            tvHeroThermalPill.setBackgroundResource(R.drawable.bg_pill_amber);
            tvHeroThermalPill.setTextColor(ContextCompat.getColor(this, R.color.status_amber));
            btnQuickCoolDown.setVisibility(View.VISIBLE);
        } else {
            tvHeroThermalPill.setBackgroundResource(R.drawable.bg_hero_metric);
            tvHeroThermalPill.setTextColor(ContextCompat.getColor(this, R.color.text_on_hero));
            btnQuickCoolDown.setVisibility(View.GONE);
        }

        tvMetricRam.setText(SamsungDeviceInspector.formatBytes(snap.availableRamBytes));
        tvMetricRamSub.setText(snap.ramUsedPercent + "% em uso");
        tvMetricStorage.setText(SamsungDeviceInspector.formatBytes(snap.freeStorageBytes));
        tvMetricStorageSub.setText(snap.storageUsedPercent + "% ocupado");
        tvMetricBattery.setText(snap.batteryPercent + "%");
        tvMetricBatterySub.setText(snap.formatPowerSummary());

        // Chave 1-Clique no Painel
        if (dev.isBankingSafe()) {
            tvOverviewDevTitle.setText(R.string.card_dev_bank_title);
            tvOverviewDevDesc.setText(R.string.card_dev_bank_desc);
            btnQuickToggleDev.setText(R.string.btn_activate_turbo);
        } else {
            tvOverviewDevTitle.setText(R.string.card_dev_active_title);
            tvOverviewDevDesc.setText(getString(R.string.card_dev_active_desc,
                    SamsungDevController.formatScale(dev.windowAnimScale)));
            btnQuickToggleDev.setText(R.string.btn_activate_bank);
        }
        tvOverviewPermSummary.setText(getString(R.string.perm_summary_format,
                perms.grantedCount(), perms.totalCount()));

        // Timer e Lançador de Bancos
        highlightBankTimer(cfg.bankTimerMinutes);
        renderBankLauncherChips(banks);

        // Aba Dev Samsung
        if (dev.isBankingSafe()) {
            tvDevHeroState.setText(R.string.dev_hero_bank_title);
            tvDevHeroDetail.setText(R.string.dev_hero_bank_desc);
        } else {
            tvDevHeroState.setText(R.string.dev_hero_active_title);
            tvDevHeroDetail.setText(getString(R.string.dev_hero_active_desc,
                    SamsungDevController.formatScale(dev.windowAnimScale)));
        }
        tvDevAuthBanner.setText(dev.hasSecurePermission
                ? R.string.dev_auth_granted
                : R.string.dev_auth_pending);

        // Auditoria Bancária 5 Pontos
        tvBankAuditHeader.setText(String.format(Locale.getDefault(),
                "Prontidão Bancária (%d/%d pontos)",
                dev.bankingAudit.passedCount, dev.bankingAudit.items.size()));
        StringBuilder auditSb = new StringBuilder();
        for (int i = 0; i < dev.bankingAudit.items.size(); i++) {
            SamsungDevController.BankingCheckItem item = dev.bankingAudit.items.get(i);
            if (i > 0) auditSb.append('\n');
            auditSb.append(item.passed ? "[OK] " : "[!!] ")
                    .append(item.title).append(" — ").append(item.detail);
        }
        tvBankAuditItems.setText(auditSb.toString());

        // Destaques visuais ativos (Perfis, Animações, DNS)
        highlightProfileButtons(cfg.activeProfile);
        highlightAnimationButtons(dev.windowAnimScale);
        highlightDnsButtons(dev.privateDnsMode, dev.privateDnsHost);

        tvCurrentAnimScale.setText(getString(R.string.anim_current_format,
                SamsungDevController.formatScale(dev.windowAnimScale)));
        String dnsLabel = "hostname".equals(dev.privateDnsMode) && !dev.privateDnsHost.isEmpty()
                ? dev.privateDnsHost : getString(R.string.dns_auto);
        tvCurrentDns.setText(getString(R.string.dns_current_format, dnsLabel));
        tvCompatReadback.setText(compatSummary.isEmpty()
                ? getString(R.string.compat_empty)
                : compatSummary);

        // Aba Limpeza
        String ramNote = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                ? " (No Android 14+, use Shizuku ou Assistência Samsung para encerrar apps externos)"
                : "";
        tvCleanRamDetail.setText("Livre agora: " + SamsungDeviceInspector.formatBytes(snap.availableRamBytes)
                + " de " + SamsungDeviceInspector.formatBytes(snap.totalRamBytes)
                + " (" + snap.ramUsedPercent + "% em uso)." + ramNote);
        tvShizukuStatus.setText(shizukuStatus);

        // Aba Relatório
        renderPermissionsList(perms);
        renderHardwareSpecs(snap, dev);
        tvVersionUpdateInfo.setText(getString(R.string.update_desc_format,
                BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE));

        tvHistoryEmpty.setVisibility(history.isEmpty() ? View.VISIBLE : View.GONE);
        historyAdapter.submit(history);
    }

    private void renderBankLauncherChips(@NonNull List<BankingAppCatalog.InstalledBankApp> banks) {
        containerBankApps.removeAllViews();
        if (banks.isEmpty()) {
            tvBankAppsEmpty.setVisibility(View.VISIBLE);
            return;
        }
        tvBankAppsEmpty.setVisibility(View.GONE);
        int marginEndPx = Math.round(8 * getResources().getDisplayMetrics().density);
        for (BankingAppCatalog.InstalledBankApp bank : banks) {
            MaterialButton chip = new MaterialButton(this);
            chip.setText(bank.displayName);
            chip.setAllCaps(false);
            chip.setTextSize(12.5f);
            chip.setCornerRadius(Math.round(14 * getResources().getDisplayMetrics().density));
            chip.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.bg_surface_tinted)));
            chip.setTextColor(ContextCompat.getColor(this, R.color.brand_primary));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(marginEndPx);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> launchBankSafely(bank));
            containerBankApps.addView(chip);
        }
    }

    private void launchBankSafely(@NonNull BankingAppCatalog.InstalledBankApp bank) {
        SamsungDevController.DevConfig cfg = SamsungDevController.loadConfig(this);
        if (SamsungDevController.hasWriteSecureSettings(this)) {
            SamsungDevController.ToggleResult res = SamsungDevController.disableForBankingMode(this);
            OptiiNotificationHelper.cancelDevActiveReminder(this);
            OptiiNotificationHelper.syncExternalSurfaces(this);
            if (res.success && cfg.bankTimerMinutes > 0) {
                BankingReminderReceiver.scheduleInexact(this, cfg.bankTimerMinutes);
            }
        }
        Intent launch = getPackageManager().getLaunchIntentForPackage(bank.packageName);
        if (launch != null) {
            toast("Modo Banco ativado · Abrindo " + bank.displayName + "...");
            safeStartActivity(launch);
        } else {
            toast("Não foi possível abrir " + bank.displayName + ".");
        }
        refreshAllStateAsync();
    }

    private void selectBankReturnTimer(int minutes) {
        SamsungDevController.DevConfig prev = SamsungDevController.loadConfig(this);
        SamsungDevController.saveConfig(this, new SamsungDevController.DevConfig(
                prev.targetAnimScale, prev.disableUsbAdbOnBanking, prev.disableWifiAdbOnBanking,
                prev.revertDnsOnBanking, prev.restoreAnimOnBanking,
                prev.enableCachedFreezer, prev.enableWifiThrottle, prev.disableMobileAlwaysOn,
                prev.enableSamsungCpuBoost, prev.privateDnsPreset, prev.activeProfile, minutes
        ));
        highlightBankTimer(minutes);
        toast(minutes == 0
                ? "Lembrete de retorno desligado."
                : "Lembrete agendado para " + minutes + " min após abrir banco.");
    }

    private void highlightBankTimer(int minutes) {
        styleSelectedButton(btnTimerOff, minutes == 0);
        styleSelectedButton(btnTimer5, minutes == 5);
        styleSelectedButton(btnTimer10, minutes == 10);
        styleSelectedButton(btnTimer15, minutes == 15);
    }

    private void highlightProfileButtons(@NonNull SamsungDevController.OneUiProfile active) {
        styleSelectedButton(btnProfileBalanced, active == SamsungDevController.OneUiProfile.BALANCED);
        styleSelectedButton(btnProfileUltra, active == SamsungDevController.OneUiProfile.ULTRA_FLUID);
        styleSelectedButton(btnProfileBattery, active == SamsungDevController.OneUiProfile.BATTERY_COOL);
        styleSelectedButton(btnProfileBanking, active == SamsungDevController.OneUiProfile.BANKING_SHIELD);
    }

    private void highlightAnimationButtons(float scale) {
        styleSelectedButton(btnAnim00, scale <= 0.05f);
        styleSelectedButton(btnAnim05, scale > 0.05f && scale <= 0.6f);
        styleSelectedButton(btnAnim10, scale > 0.6f);
    }

    private void highlightDnsButtons(@NonNull String mode, @NonNull String host) {
        boolean isHost = "hostname".equalsIgnoreCase(mode);
        styleSelectedButton(btnDnsAuto, !isHost);
        styleSelectedButton(btnDnsCloudflare, isHost && SamsungDevController.DNS_CLOUDFLARE.equalsIgnoreCase(host));
        styleSelectedButton(btnDnsAdguard, isHost && SamsungDevController.DNS_ADGUARD.equalsIgnoreCase(host));
    }

    private void styleSelectedButton(@NonNull MaterialButton btn, boolean selected) {
        if (selected) {
            btn.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.brand_pill_bg)));
            btn.setTextColor(ContextCompat.getColor(this, R.color.brand_primary));
            btn.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.brand_primary)));
        } else {
            btn.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, android.R.color.transparent)));
            btn.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            btn.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.border_hairline)));
        }
    }

    private void toggleSamsungDevModeSmart() {
        SamsungDevController.DevState state = SamsungDevController.readState(this);
        if (state.isBankingSafe()) {
            executeEnableTurboDev();
        } else {
            executeDisableForBanking();
        }
    }

    private void applyOneUiProfile(@NonNull SamsungDevController.OneUiProfile profile) {
        SamsungDevController.ToggleResult res = SamsungDevController.applyProfile(this, profile);
        if (res.needsPermission) {
            openAutonomousSetupSheet();
            return;
        }
        loadDevProfileSwitches();
        if (profile == SamsungDevController.OneUiProfile.BANKING_SHIELD) {
            OptiiNotificationHelper.cancelDevActiveReminder(this);
        } else if (res.success) {
            OptiiNotificationHelper.showDevActiveReminder(this);
        }
        toast(res.summary);
        refreshAllStateAsync();
        OptiiNotificationHelper.syncExternalSurfaces(this);
    }

    private void executeEnableTurboDev() {
        SamsungDevController.ToggleResult res = SamsungDevController.enableTurboDevMode(this);
        if (res.needsPermission) {
            openAutonomousSetupSheet();
            return;
        }
        if (res.success) {
            BankingReminderReceiver.cancel(this);
            OptiiNotificationHelper.showDevActiveReminder(this);
        }
        toast(res.summary);
        refreshAllStateAsync();
        OptiiNotificationHelper.syncExternalSurfaces(this);
    }

    private void executeDisableForBanking() {
        boolean shizukuWasAlive = ShizukuBridge.isBinderReady();
        SamsungDevController.DevConfig cfg = SamsungDevController.loadConfig(this);
        SamsungDevController.ToggleResult res = SamsungDevController.disableForBankingMode(this);
        if (res.needsPermission) {
            openAutonomousSetupSheet();
            return;
        }
        OptiiNotificationHelper.cancelDevActiveReminder(this);
        if (shizukuWasAlive && cfg.disableWifiAdbOnBanking) {
            toast("Modo Banco ativo (Depuração Wi-Fi desligada; Shizuku pausado).");
        } else {
            toast(res.summary);
        }
        refreshAllStateAsync();
        OptiiNotificationHelper.syncExternalSurfaces(this);
    }

    private void executeCoolingMode() {
        SamsungDevController.ToggleResult res = SamsungDevController.applyCoolingMode(this);
        if (res.needsPermission) {
            openAutonomousSetupSheet();
            return;
        }
        toast(res.summary);
        refreshAllStateAsync();
    }

    private void executeRestoreDefaults() {
        SamsungDevController.ToggleResult res = SamsungDevController.restoreOriginalBackup(this);
        if (res.needsPermission) {
            openAutonomousSetupSheet();
            return;
        }
        OptiiNotificationHelper.cancelDevActiveReminder(this);
        BankingReminderReceiver.cancel(this);
        toast(res.summary);
        refreshAllStateAsync();
        OptiiNotificationHelper.syncExternalSurfaces(this);
    }

    private void selectAnimationScale(float scale) {
        SamsungDevController.DevConfig prev = SamsungDevController.loadConfig(this);
        SamsungDevController.saveConfig(this, new SamsungDevController.DevConfig(
                scale, prev.disableUsbAdbOnBanking, prev.disableWifiAdbOnBanking,
                prev.revertDnsOnBanking, prev.restoreAnimOnBanking,
                prev.enableCachedFreezer, prev.enableWifiThrottle,
                prev.disableMobileAlwaysOn, prev.enableSamsungCpuBoost,
                prev.privateDnsPreset, prev.activeProfile, prev.bankTimerMinutes
        ));
        if (SamsungDevController.hasWriteSecureSettings(this)) {
            SamsungDevController.applySingleAnimationScale(this, scale);
            toast("Escalas aplicadas: " + SamsungDevController.formatScale(scale));
        } else {
            toast("Escala " + SamsungDevController.formatScale(scale) + " salva no perfil.");
        }
        refreshAllStateAsync();
    }

    private void selectDnsPreset(@NonNull String preset) {
        SamsungDevController.DevConfig prev = SamsungDevController.loadConfig(this);
        SamsungDevController.saveConfig(this, new SamsungDevController.DevConfig(
                prev.targetAnimScale, prev.disableUsbAdbOnBanking, prev.disableWifiAdbOnBanking,
                prev.revertDnsOnBanking, prev.restoreAnimOnBanking,
                prev.enableCachedFreezer, prev.enableWifiThrottle,
                prev.disableMobileAlwaysOn, prev.enableSamsungCpuBoost,
                preset, prev.activeProfile, prev.bankTimerMinutes
        ));
        if (SamsungDevController.hasWriteSecureSettings(this)) {
            SamsungDevController.applyPrivateDnsPreset(this, preset);
            toast("DNS Privado atualizado.");
        } else {
            toast("DNS salvo no perfil (requer WRITE_SECURE_SETTINGS para aplicar).");
        }
        refreshAllStateAsync();
    }

    private void launchSamsungDevUnlockAssistant() {
        SamsungDevController.DevState state = SamsungDevController.readState(this);
        if (state.devOptionsEnabled) {
            safeStartActivity(PermissionAuditor.buildDeveloperOptionsIntent());
            return;
        }
        toast("Em Sobre o telefone -> Informações do software, toque 7x em Número de compilação.");
        safeStartActivity(PermissionAuditor.buildAboutPhoneIntent());
    }

    private void runFullOneClickOptimization() {
        if (optimizationRunning || executor.isShutdown()) {
            return;
        }
        PermissionAuditor.Status perms = PermissionAuditor.audit(this);
        if (!perms.hasAllStandardPermissions()) {
            openPermissionsWizard(true);
            return;
        }
        executeDeepOptimizationNow();
    }

    private void executeDeepOptimizationNow() {
        if (optimizationRunning || executor.isShutdown()) {
            return;
        }
        optimizationRunning = true;
        permissionWizardFromOptimize = false;
        btnOneClickOptimize.setEnabled(false);
        btnOneClickOptimize.setText(R.string.btn_optimizing);
        btnViewDeepReport.setVisibility(View.GONE);
        tvOptimizeLog.setVisibility(View.VISIBLE);
        tvOptimizeLog.setText("1/7 Preparando limpeza profunda completa...");

        executor.execute(() -> {
            Context appCtx = getApplicationContext();
            DeepOptimizer.OptimizationReport report = DeepOptimizer.runFullOptimization(
                    appCtx,
                    (step, total, msg) -> mainHandler.post(() -> {
                        if (isUiAlive()) {
                            tvOptimizeLog.setText(msg);
                        }
                    }));

            mainHandler.post(() -> {
                if (!isUiAlive()) return;
                lastDeepReport = report;
                optimizationRunning = false;
                btnOneClickOptimize.setEnabled(true);
                btnOneClickOptimize.setText(R.string.btn_optimize_now);
                tvOptimizeLog.setText(report.buildCompactSummary());
                btnViewDeepReport.setVisibility(View.VISIBLE);
                refreshAllStateAsync();
                OptiiDialogs.showDeepOptimizationReportDialog(
                        this,
                        report,
                        () -> openPermissionsWizard(false));
            });
        });
    }

    private void openPermissionsWizard(boolean fromOptimize) {
        PermissionAuditor.Status status = PermissionAuditor.audit(this);
        List<PermissionAuditor.PermissionItem> missing = status.missingItems();
        if (missing.isEmpty()) {
            toast("Todas as 6 permissões já estão ativas!");
            if (fromOptimize) {
                executeDeepOptimizationNow();
            }
            return;
        }
        permissionWizardFromOptimize = fromOptimize;
        OptiiDialogs.showPermissionsWizardDialog(
                this,
                status,
                () -> requestPermissionByType(missing.get(0).type, true),
                fromOptimize ? this::executeDeepOptimizationNow : null
        );
    }

    private void continuePermissionWizardIfActive() {
        if (!isUiAlive()) {
            return;
        }
        PermissionAuditor.Status status = PermissionAuditor.audit(this);
        if (permissionWizardFromOptimize && status.hasAllStandardPermissions()) {
            permissionWizardFromOptimize = false;
            toast("Permissões essenciais concedidas! Iniciando limpeza profunda...");
            executeDeepOptimizationNow();
            return;
        }
        if (permissionWizardFromOptimize) {
            openPermissionsWizard(true);
        }
    }

    private void requestPermissionByType(@NonNull PermissionAuditor.PermissionType type, boolean trackReturn) {
        switch (type) {
            case ALL_FILES_ACCESS:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    awaitingPermissionReturn = trackReturn;
                    try {
                        startActivity(PermissionAuditor.buildAllFilesAccessIntent(this));
                    } catch (Throwable t) {
                        safeStartActivity(PermissionAuditor.buildAllFilesAccessFallbackIntent());
                    }
                } else {
                    legacyStoragePermissionLauncher.launch(new String[]{
                            Manifest.permission.READ_EXTERNAL_STORAGE,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE
                    });
                }
                break;
            case USAGE_STATS:
                awaitingPermissionReturn = trackReturn;
                toast("Ative o acesso a Dados de Uso para o OptiiPhone.");
                safeStartActivity(PermissionAuditor.buildUsageStatsIntent());
                break;
            case NOTIFICATIONS:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                } else {
                    toast("Notificações já liberadas nesta versão do Android.");
                }
                break;
            case BATTERY_UNRESTRICTED:
                awaitingPermissionReturn = trackReturn;
                safeStartActivity(PermissionAuditor.buildIgnoreBatteryOptimizationsIntent(this));
                break;
            case WRITE_SECURE_SETTINGS:
                if (ShizukuBridge.isReadyForPowerUser()) {
                    executor.execute(() -> {
                        ShizukuBridge.ShellResult r = ShizukuBridge.grantSelfWriteSecureSettings(getApplicationContext());
                        mainHandler.post(() -> {
                            if (!isUiAlive()) return;
                            toast(r.success ? "WRITE_SECURE_SETTINGS concedida via Shizuku!" : r.message);
                            refreshAllStateAsync();
                        });
                    });
                } else {
                    openAutonomousSetupSheet();
                }
                break;
            case SHIZUKU_POWER_USER:
                awaitingPermissionReturn = trackReturn;
                connectShizuku();
                break;
        }
    }

    private void runStorageScanAsync(boolean openPreviewAfter) {
        if (executor.isShutdown()) return;
        tvCleanScanTotal.setText("Varrendo...");
        executor.execute(() -> {
            SafeStorageCleaner.ScanReport report = SafeStorageCleaner.scan(getApplicationContext());
            lastScanReport = report;
            mainHandler.post(() -> {
                if (!isUiAlive()) return;
                tvCleanScanTotal.setText(SamsungDeviceInspector.formatBytes(report.getTotalReclaimableBytes())
                        + " recuperáveis");
                tvCleanScanBreakdown.setText(String.format(Locale.getDefault(),
                        "Caches: %s · Miniaturas: %s · SDK/Logs: %s · Temporários: %s · SAF (%d): %s · Pastas vazias: %d\n"
                                + "Escudo: %d arquivos .apk detectados e 100%% preservados.",
                        SamsungDeviceInspector.formatBytes(report.appCacheBytes),
                        SamsungDeviceInspector.formatBytes(report.thumbnailCacheBytes),
                        SamsungDeviceInspector.formatBytes(report.adAndLogCacheBytes),
                        SamsungDeviceInspector.formatBytes(report.tempFilesBytes),
                        report.safFoldersAuthorized,
                        SamsungDeviceInspector.formatBytes(report.safBytes),
                        report.emptyDirsCount,
                        report.protectedApkSkippedCount));
                if (openPreviewAfter) {
                    OptiiDialogs.showCleanPreviewDialog(this, report, () -> executeSafeCleanAsync(report));
                }
            });
        });
    }

    private void runSafeCleanWithPreview() {
        if (lastScanReport != null) {
            OptiiDialogs.showCleanPreviewDialog(this, lastScanReport, () -> executeSafeCleanAsync(lastScanReport));
        } else {
            runStorageScanAsync(true);
        }
    }

    private void executeSafeCleanAsync(@NonNull SafeStorageCleaner.ScanReport report) {
        if (executor.isShutdown()) return;
        tvCleanScanTotal.setText("Limpando com segurança...");
        executor.execute(() -> {
            Context appCtx = getApplicationContext();
            SafeStorageCleaner.CleanResult res = SafeStorageCleaner.clean(appCtx, report);
            lastScanReport = null;
            SamsungDevController.DevState dev = SamsungDevController.readState(appCtx);
            OptimizationHistoryStore.append(appCtx, new OptimizationHistoryStore.SessionEntry(
                    System.currentTimeMillis(),
                    "Limpeza Segura + SAF",
                    res.bytesFreed,
                    0L,
                    res.filesDeleted + res.emptyDirsDeleted,
                    dev.isBankingSafe()
            ));
            mainHandler.post(() -> {
                if (!isUiAlive()) return;
                tvCleanScanTotal.setText("Liberado: " + SamsungDeviceInspector.formatBytes(res.bytesFreed));
                tvCleanScanBreakdown.setText(String.format(Locale.getDefault(),
                        "%d arquivos temporários e %d pastas vazias removidos. %d arquivos .apk e todos os dados pessoais preservados.",
                        res.filesDeleted, res.emptyDirsDeleted, res.protectedApkPreserved));
                refreshAllStateAsync();
            });
        });
    }

    private void runRamTrimAsync() {
        if (executor.isShutdown()) return;
        executor.execute(() -> {
            Context appCtx = getApplicationContext();
            if (ShizukuBridge.isReadyForPowerUser()) {
                ShizukuBridge.ShellResult res = ShizukuBridge.forceStopIdleUserApps(appCtx);
                mainHandler.post(() -> {
                    if (!isUiAlive()) return;
                    toast(res.message);
                    refreshAllStateAsync();
                });
                return;
            }
            BackgroundAppManager.RamCleanResult res = BackgroundAppManager.trimBackgroundRam(appCtx);
            mainHandler.post(() -> {
                if (!isUiAlive()) return;
                if (res.restrictedByAndroid14Plus) {
                    toast("Android 14+ bloqueia encerrar outros apps sem Shizuku. Abrindo Assistência Samsung...");
                    openSamsungDeviceCare();
                } else {
                    toast("RAM liberada: +" + SamsungDeviceInspector.formatBytes(res.getNetRamFreedBytes())
                            + " (" + res.packagesSignaled + " apps encerrados)");
                    refreshAllStateAsync();
                }
            });
        });
    }

    private void connectShizuku() {
        if (ShizukuBridge.isReadyForPowerUser()) {
            toast("Shizuku já está conectado e autorizado.");
            return;
        }
        if (ShizukuBridge.isBinderReady()) {
            ShizukuBridge.requestPermission();
            return;
        }
        if (ShizukuBridge.isShizukuInstalled(this)) {
            Intent launch = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if (launch != null) {
                awaitingShizukuStart = true;
                toast("Inicie o Shizuku via Depuração por Wi-Fi e volte para o OptiiPhone.");
                safeStartActivity(launch);
                return;
            }
        }
        openAutonomousSetupSheet();
    }

    private void runShizukuTrimCaches() {
        runShizukuAction("Limpando cache global (pm trim-caches)...", () -> {
            long before = SamsungDeviceInspector.readFreeStorageBytesOnly();
            ShizukuBridge.ShellResult r = ShizukuBridge.trimGlobalCaches(getApplicationContext());
            long after = SamsungDeviceInspector.readFreeStorageBytesOnly();
            long gained = Math.max(0L, after - before);
            if (r.success) {
                SamsungDevController.DevState dev = SamsungDevController.readState(getApplicationContext());
                OptimizationHistoryStore.append(getApplicationContext(), new OptimizationHistoryStore.SessionEntry(
                        System.currentTimeMillis(), "Shizuku · Cache Global", gained, 0L, 1, dev.isBankingSafe()));
                return "Cache global limpo! Espaço recuperado: +" + SamsungDeviceInspector.formatBytes(gained);
            }
            return r.message;
        });
    }

    private void runShizukuArtBoost() {
        runShizukuAction("Compilando perfis ART (estilo Galaxy App Booster)... pode levar ~1 min.", () -> {
            ShizukuBridge.ShellResult r = ShizukuBridge.runArtSpeedProfile(getApplicationContext(), null);
            return r.success ? "Otimização ART (speed-profile) concluída!" : r.message;
        });
    }

    private void runShizukuForceStop() {
        runShizukuAction("Executando am force-stop seguro em apps ociosos...", () -> {
            ShizukuBridge.ShellResult r = ShizukuBridge.forceStopIdleUserApps(getApplicationContext());
            return r.message;
        });
    }

    private void openBloatwareFreezerDialog() {
        if (!ShizukuBridge.isReadyForPowerUser()) {
            toast("Autorize o Shizuku primeiro para congelar/reativar bloatware Samsung.");
            connectShizuku();
            return;
        }
        OptiiDialogs.showBloatwareFreezerDialog(this, new OptiiDialogs.BloatwareCallbacks() {
            @Override
            public void onFreezePackage(@NonNull com.optiiphone.app.core.BloatwareCatalog.Entry entry) {
                runShizukuAction("Congelando " + entry.title + "...", () -> {
                    ShizukuBridge.ShellResult r = ShizukuBridge.freezeSafeBloatware(
                            getApplicationContext(), entry.packageName);
                    return r.success ? entry.title + " congelado (100% reversível)." : r.message;
                });
            }

            @Override
            public void onUnfreezeAll() {
                runShizukuAction("Reativando todos os pacotes congelados pelo OptiiPhone...", () ->
                        ShizukuBridge.unfreezeAllFrozenByOptii(getApplicationContext()).message);
            }
        });
    }

    private interface ShizukuSupplier {
        String run();
    }

    private void runShizukuAction(@NonNull String progressText, @NonNull ShizukuSupplier task) {
        if (!ShizukuBridge.isReadyForPowerUser()) {
            toast("Autorize o Shizuku antes de executar comandos Power User.");
            connectShizuku();
            return;
        }
        if (shizukuTaskRunning || executor.isShutdown()) {
            toast("Aguarde a tarefa atual do Shizuku terminar.");
            return;
        }
        shizukuTaskRunning = true;
        tvShizukuOutput.setVisibility(View.VISIBLE);
        tvShizukuOutput.setText(progressText);
        executor.execute(() -> {
            String out = task.run();
            mainHandler.post(() -> {
                shizukuTaskRunning = false;
                if (!isUiAlive()) return;
                tvShizukuOutput.setText(out);
                toast(out);
                refreshAllStateAsync();
            });
        });
    }

    private void openSamsungDeviceCare() {
        String[] samsungCarePackages = {"com.samsung.android.lool", "com.samsung.android.sm"};
        for (String pkg : samsungCarePackages) {
            Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch != null) {
                safeStartActivity(launch);
                return;
            }
        }
        safeStartActivity(new Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS));
    }

    private void loadAppAuditAsync() {
        if (executor.isShutdown()) return;
        tvAppAuditSubtitle.setText("Analisando cache e apps instalados...");
        executor.execute(() -> {
            Context appCtx = getApplicationContext();
            List<BackgroundAppManager.AppStorageEntry> apps = BackgroundAppManager.auditApps(appCtx, 20);
            boolean hasUsage = PermissionAuditor.hasUsageStatsPermission(appCtx);
            mainHandler.post(() -> {
                if (!isUiAlive()) return;
                tvAppAuditSubtitle.setText(hasUsage
                        ? R.string.apps_subtitle_usage
                        : R.string.apps_subtitle_no_usage);
                appAuditAdapter.submit(apps, hasUsage);
            });
        });
    }

    private void renderPermissionsList(@NonNull PermissionAuditor.Status perms) {
        containerPermissionsList.removeAllViews();
        for (PermissionAuditor.PermissionItem item : perms.toItems()) {
            addPermissionRow(
                    item.title,
                    item.description,
                    item.granted,
                    () -> requestPermissionByType(item.type, false)
            );
        }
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
            btn.setText(R.string.btn_perm_active);
            btn.setTextColor(ContextCompat.getColor(this, R.color.status_ok));
        } else {
            btn.setText(R.string.btn_perm_grant);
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
                        + "Térmico: %s · Prontidão Banco: %d/%d",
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
                snap.batteryPercent, snap.batteryTempC, snap.batteryVoltageMv, snap.formatPowerSummary(),
                snap.thermalStatusLabel,
                dev.bankingAudit.passedCount, dev.bankingAudit.items.size()
        );
        tvHardwareSpecs.setText(text);
    }

    private void openAutonomousSetupSheet() {
        OptiiDialogs.showAutonomousSetupSheet(this, new OptiiDialogs.SetupCallbacks() {
            @Override
            public void onCopyShortCommand(@NonNull String cmd) {
                copyToClipboard("Comando Celular OptiiPhone", cmd);
                toast("Comando curto copiado (cole no aShell / LADB)!");
            }

            @Override
            public void onCopyAdbCommand(@NonNull String cmd) {
                copyToClipboard("Comando ADB OptiiPhone", cmd);
                toast("Comando ADB copiado!");
            }

            @Override
            public void onOpenAboutDev() {
                launchSamsungDevUnlockAssistant();
            }
        });
    }

    private void exportTechnicalReportAsync(boolean share) {
        if (executor.isShutdown()) return;
        executor.execute(() -> {
            Context appCtx = getApplicationContext();
            SamsungDevController.DevState dev = SamsungDevController.readState(appCtx);
            SamsungDeviceInspector.Snapshot snap = SamsungDeviceInspector.inspect(appCtx, dev.isBankingSafe());
            PermissionAuditor.Status perms = PermissionAuditor.audit(appCtx);
            List<OptimizationHistoryStore.SessionEntry> history = OptimizationHistoryStore.loadAll(appCtx);
            String report = OptimizationHistoryStore.buildTechnicalReport(
                    snap, dev, perms, history, ShizukuBridge.isReadyForPowerUser());

            mainHandler.post(() -> {
                if (!isUiAlive()) return;
                if (share) {
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(Intent.EXTRA_SUBJECT, "Relatório Técnico OptiiPhone");
                    send.putExtra(Intent.EXTRA_TEXT, report);
                    startActivity(Intent.createChooser(send, "Exportar relatório técnico"));
                } else {
                    copyToClipboard("Relatório Técnico OptiiPhone", report);
                    toast("Relatório técnico copiado para a área de transferência.");
                }
            });
        });
    }

    private void openGithubReleasesPage() {
        Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_RELEASES_URL));
        safeStartActivity(view);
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
            toast(getString(R.string.toast_screen_unavailable));
        }
    }

    private void toast(@NonNull String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
