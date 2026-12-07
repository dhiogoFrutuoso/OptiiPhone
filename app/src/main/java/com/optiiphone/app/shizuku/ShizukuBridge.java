package com.optiiphone.app.shizuku;

import android.app.ActivityManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.IBinder;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.optiiphone.app.BuildConfig;
import com.optiiphone.app.core.BackgroundAppManager;
import com.optiiphone.app.core.BloatwareCatalog;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import rikka.shizuku.Shizuku;

/**
 * Ponte opcional para o SDK oficial do Shizuku 13.x usando Shizuku.UserService (AIDL).
 * Degrada 100% graciosamente quando o Shizuku não está instalado, ativo ou autorizado.
 */
public final class ShizukuBridge {

    public static final int REQUEST_CODE_SHIZUKU = 4102;
    private static final String SHIZUKU_PKG = "moe.shizuku.privileged.api";

    // Whitelist de apps essenciais que jamais devem sofrer force-stop ou restrição de standby automática
    private static final Set<String> FORCE_STOP_WHITELIST = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "com.optiiphone.app",
            SHIZUKU_PKG,
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.telegram.messenger",
            "com.spotify.music",
            "com.freesic.app",
            "com.sec.android.app.launcher",
            "com.samsung.android.incallui",
            "com.samsung.android.messaging",
            "com.android.systemui",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.samsung.android.dialer"
    )));

    public static final class ShellResult {
        public final boolean success;
        public final String message;

        public ShellResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    public static final class BatchResult {
        public final boolean bound;
        public final int totalCommands;
        public final int succeededCommands;
        public final String summary;

        public BatchResult(boolean bound, int totalCommands, int succeededCommands, String summary) {
            this.bound = bound;
            this.totalCommands = totalCommands;
            this.succeededCommands = succeededCommands;
            this.summary = summary;
        }
    }

    private ShizukuBridge() {
    }

    public static boolean isProtectedFromForceStop(@NonNull String packageName) {
        return FORCE_STOP_WHITELIST.contains(packageName);
    }

    public static boolean isShizukuInstalled(@NonNull Context context) {
        try {
            context.getPackageManager().getPackageInfo(SHIZUKU_PKG, 0);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isBinderReady() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean hasPermission() {
        try {
            if (!Shizuku.pingBinder()) {
                return false;
            }
            return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isReadyForPowerUser() {
        return isBinderReady() && hasPermission();
    }

    public static boolean requestPermission() {
        try {
            if (!Shizuku.pingBinder()) {
                return false;
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                return true;
            }
            Shizuku.requestPermission(REQUEST_CODE_SHIZUKU);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @NonNull
    public static String getStatusText(@NonNull Context context) {
        if (isReadyForPowerUser()) {
            return "Shizuku conectado e autorizado (Power User ativo).";
        }
        if (isBinderReady()) {
            return "Shizuku em execução — toque em Autorizar Shizuku para liberar comandos avançados.";
        }
        if (isShizukuInstalled(context)) {
            return "Shizuku instalado, mas parado. Inicie-o via Depuração por Wi-Fi para usar Power User.";
        }
        return "Shizuku não instalado (opcional). O app funciona normalmente sem ele.";
    }

    @NonNull
    public static ShellResult executeShell(@NonNull Context context, @NonNull String[] argv, long timeoutSec) {
        if (!isReadyForPowerUser()) {
            return new ShellResult(false, "Shizuku não está ativo ou autorizado.");
        }
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<IOptiiShellService> serviceRef = new AtomicReference<>();

        Shizuku.UserServiceArgs args = new Shizuku.UserServiceArgs(
                new ComponentName(context.getPackageName(), OptiiShellUserService.class.getName()))
                .daemon(false)
                .processNameSuffix("optii_shell")
                .debuggable(BuildConfig.DEBUG)
                .version(BuildConfig.VERSION_CODE);

        ServiceConnection conn = new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName name, IBinder binder) {
                if (binder != null && binder.pingBinder()) {
                    serviceRef.set(IOptiiShellService.Stub.asInterface(binder));
                }
                latch.countDown();
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
                serviceRef.set(null);
            }
        };

        try {
            Shizuku.bindUserService(args, conn);
            boolean bound = latch.await(Math.max(5L, Math.min(timeoutSec, 15L)), TimeUnit.SECONDS);
            IOptiiShellService svc = serviceRef.get();
            if (!bound || svc == null) {
                return new ShellResult(false, "Tempo esgotado ao conectar ao UserService do Shizuku.");
            }
            String raw = svc.runShellCommand(argv);
            if (raw != null && raw.startsWith("OK")) {
                String clean = raw.length() > 3 ? raw.substring(3).trim() : "Concluído";
                return new ShellResult(true, clean.isEmpty() ? "Concluído com sucesso." : clean);
            }
            return new ShellResult(false, raw == null ? "Falha sem saída." : raw);
        } catch (Throwable t) {
            return new ShellResult(false, "Erro Shizuku: " + t.getMessage());
        } finally {
            try {
                Shizuku.unbindUserService(args, conn, true);
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * Executa um lote de comandos privilegiados reutilizando uma única conexão UserService.
     */
    @NonNull
    public static BatchResult executeShellBatch(@NonNull Context context, @NonNull List<String[]> commands) {
        if (!isReadyForPowerUser()) {
            return new BatchResult(false, commands.size(), 0, "Shizuku não está ativo ou autorizado.");
        }
        if (commands.isEmpty()) {
            return new BatchResult(true, 0, 0, "Nenhum comando pendente.");
        }

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<IOptiiShellService> serviceRef = new AtomicReference<>();

        Shizuku.UserServiceArgs args = new Shizuku.UserServiceArgs(
                new ComponentName(context.getPackageName(), OptiiShellUserService.class.getName()))
                .daemon(false)
                .processNameSuffix("optii_shell_batch")
                .debuggable(BuildConfig.DEBUG)
                .version(BuildConfig.VERSION_CODE);

        ServiceConnection conn = new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName name, IBinder binder) {
                if (binder != null && binder.pingBinder()) {
                    serviceRef.set(IOptiiShellService.Stub.asInterface(binder));
                }
                latch.countDown();
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
                serviceRef.set(null);
            }
        };

        int okCount = 0;
        try {
            Shizuku.bindUserService(args, conn);
            boolean bound = latch.await(12L, TimeUnit.SECONDS);
            IOptiiShellService svc = serviceRef.get();
            if (!bound || svc == null) {
                return new BatchResult(false, commands.size(), 0, "Tempo esgotado ao conectar ao Shizuku.");
            }
            for (String[] argv : commands) {
                try {
                    String raw = svc.runShellCommand(argv);
                    if (raw != null && raw.startsWith("OK")) {
                        okCount++;
                    }
                } catch (Throwable ignored) {
                }
            }
            return new BatchResult(true, commands.size(), okCount,
                    okCount + " de " + commands.size() + " comandos concluídos.");
        } catch (Throwable t) {
            return new BatchResult(false, commands.size(), okCount, "Erro Shizuku: " + t.getMessage());
        } finally {
            try {
                Shizuku.unbindUserService(args, conn, true);
            } catch (Throwable ignored) {
            }
        }
    }

    @NonNull
    public static ShellResult grantSelfWriteSecureSettings(@NonNull Context context) {
        return executeShell(context, new String[]{
                "pm", "grant", context.getPackageName(), "android.permission.WRITE_SECURE_SETTINGS"
        }, 10L);
    }

    @NonNull
    public static ShellResult trimGlobalCaches(@NonNull Context context) {
        return executeShell(context, new String[]{"pm", "trim-caches", "999G"}, 20L);
    }

    @NonNull
    public static ShellResult killAllCachedProcesses(@NonNull Context context) {
        return executeShell(context, new String[]{"am", "kill-all"}, 12L);
    }

    @NonNull
    public static ShellResult runFlashStorageTrim(@NonNull Context context) {
        return executeShell(context, new String[]{"sm", "fstrim"}, 20L);
    }

    @NonNull
    public static ShellResult runArtSpeedProfile(@NonNull Context context, @Nullable String packageName) {
        if (packageName != null && !packageName.trim().isEmpty()) {
            return executeShell(context, new String[]{"cmd", "package", "compile", "-m", "speed-profile", packageName.trim()}, 45L);
        }
        return executeShell(context, new String[]{"cmd", "package", "compile", "-m", "speed-profile", "-a"}, 90L);
    }

    @NonNull
    public static BatchResult compilePackagesArtProfile(@NonNull Context context, @NonNull List<String> packages) {
        List<String[]> cmds = new ArrayList<>();
        for (String pkg : packages) {
            if (pkg != null && !pkg.trim().isEmpty()) {
                cmds.add(new String[]{"cmd", "package", "compile", "-m", "speed-profile", pkg.trim()});
            }
        }
        return executeShellBatch(context, cmds);
    }

    @NonNull
    public static BatchResult optimizeStandbyBuckets(@NonNull Context context, @NonNull List<String> idlePackages) {
        List<String[]> cmds = new ArrayList<>();
        for (String pkg : idlePackages) {
            if (pkg != null && !pkg.trim().isEmpty() && !isProtectedFromForceStop(pkg)) {
                cmds.add(new String[]{"am", "set-standby-bucket", pkg.trim(), "rare"});
            }
        }
        return executeShellBatch(context, cmds);
    }

    @NonNull
    public static ShellResult forceStopIdleUserApps(@NonNull Context context) {
        if (!isReadyForPowerUser()) {
            return new ShellResult(false, "Shizuku não está ativo ou autorizado.");
        }
        List<ApplicationInfo> apps = BackgroundAppManager.collectVisibleApps(context);
        List<String[]> cmds = new ArrayList<>();
        for (ApplicationInfo ai : apps) {
            boolean isSystem = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            boolean isPersistent = (ai.flags & ApplicationInfo.FLAG_PERSISTENT) != 0;
            if (isSystem || isPersistent || FORCE_STOP_WHITELIST.contains(ai.packageName)) {
                continue;
            }
            cmds.add(new String[]{"am", "force-stop", ai.packageName});
            if (cmds.size() >= 40) {
                break;
            }
        }
        BatchResult batch = executeShellBatch(context, cmds);
        if (!batch.bound) {
            return new ShellResult(false, batch.summary);
        }
        return new ShellResult(true, batch.succeededCommands + " apps de usuário encerrados com force-stop real.");
    }

    public static long readAvailableRamBytes(@NonNull Context context) {
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) {
            return 0L;
        }
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return mi.availMem;
    }

    @NonNull
    public static ShellResult freezeSafeBloatware(@NonNull Context context, @NonNull String packageName) {
        if (!BloatwareCatalog.isAllowedToFreeze(packageName)) {
            return new ShellResult(false, "Bloqueado pela trava de segurança: pacote não permitido.");
        }
        ShellResult r = executeShell(context, new String[]{"pm", "disable-user", "--user", "0", packageName}, 10L);
        if (r.success) {
            BloatwareCatalog.recordFrozenByOptii(context, packageName);
        }
        return r;
    }

    @NonNull
    public static ShellResult unfreezePackage(@NonNull Context context, @NonNull String packageName) {
        ShellResult r = executeShell(context, new String[]{"pm", "enable", packageName}, 10L);
        if (r.success) {
            BloatwareCatalog.recordUnfrozenByOptii(context, packageName);
        }
        return r;
    }

    @NonNull
    public static ShellResult unfreezeAllFrozenByOptii(@NonNull Context context) {
        Set<String> frozen = BloatwareCatalog.getFrozenByOptii(context);
        if (frozen.isEmpty()) {
            return new ShellResult(true, "Nenhum pacote congelado pelo OptiiPhone para reativar.");
        }
        int restored = 0;
        for (String pkg : frozen) {
            ShellResult r = unfreezePackage(context, pkg);
            if (r.success) {
                restored++;
            }
        }
        return new ShellResult(true, restored + " de " + frozen.size() + " pacotes reativados.");
    }
}
