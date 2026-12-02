package com.optiiphone.app.shizuku;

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

    // Whitelist de apps essenciais que jamais devem sofrer force-stop automático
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
            "com.samsung.android.messaging"
    )));

    public static final class ShellResult {
        public final boolean success;
        public final String message;

        public ShellResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    private ShizukuBridge() {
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

    @NonNull
    public static ShellResult trimGlobalCaches(@NonNull Context context) {
        return executeShell(context, new String[]{"pm", "trim-caches", "999G"}, 20L);
    }

    @NonNull
    public static ShellResult runArtSpeedProfile(@NonNull Context context, @Nullable String packageName) {
        if (packageName != null && !packageName.trim().isEmpty()) {
            return executeShell(context, new String[]{"cmd", "package", "compile", "-m", "speed-profile", packageName.trim()}, 45L);
        }
        return executeShell(context, new String[]{"cmd", "package", "compile", "-m", "speed-profile", "-a"}, 90L);
    }

    @NonNull
    public static ShellResult forceStopIdleUserApps(@NonNull Context context) {
        if (!isReadyForPowerUser()) {
            return new ShellResult(false, "Shizuku não está ativo ou autorizado.");
        }
        List<ApplicationInfo> apps = BackgroundAppManager.collectVisibleApps(context);
        int stopped = 0;
        for (ApplicationInfo ai : apps) {
            boolean isSystem = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            boolean isPersistent = (ai.flags & ApplicationInfo.FLAG_PERSISTENT) != 0;
            if (isSystem || isPersistent || FORCE_STOP_WHITELIST.contains(ai.packageName)) {
                continue;
            }
            ShellResult r = executeShell(context, new String[]{"am", "force-stop", ai.packageName}, 8L);
            if (r.success) {
                stopped++;
            }
            if (stopped >= 18) {
                break;
            }
        }
        return new ShellResult(true, stopped + " apps de usuário encerrados com force-stop real.");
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
