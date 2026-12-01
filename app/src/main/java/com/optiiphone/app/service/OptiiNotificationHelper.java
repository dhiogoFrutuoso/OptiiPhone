package com.optiiphone.app.service;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;

import com.optiiphone.app.R;
import com.optiiphone.app.core.PermissionAuditor;
import com.optiiphone.app.core.SamsungDevController;
import com.optiiphone.app.ui.MainActivity;

/**
 * Notificação discreta quando o Modo Desenvolvedor está ligado, com botão 1-toque
 * "Ativar Modo Banco" direto na bandeja do Samsung para evitar bloqueios em apps bancários.
 */
public final class OptiiNotificationHelper {

    public static final String CHANNEL_DEV_STATUS = "optiiphone_dev_status";
    public static final String ACTION_DISABLE_DEV_NOW = "com.optiiphone.app.action.DISABLE_DEV_NOW";
    private static final int NOTIF_ID_DEV_ACTIVE = 2041;

    private OptiiNotificationHelper() {
    }

    public static void ensureChannels(@NonNull Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) {
                return;
            }
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_DEV_STATUS,
                    "Status do Modo Desenvolvedor",
                    NotificationManager.IMPORTANCE_LOW
            );
            ch.setDescription("Avisa quando o Modo Desenvolvedor está ativo e oferece atalho 1-clique para o Modo Banco.");
            nm.createNotificationChannel(ch);
        }
    }

    public static void showDevActiveReminder(@NonNull Context context) {
        if (!PermissionAuditor.hasNotificationPermission(context)) {
            return;
        }
        ensureChannels(context);
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }

        Intent openIntent = new Intent(context, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(
                context, 10, openIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent disableIntent = new Intent(context, QuickActionReceiver.class);
        disableIntent.setAction(ACTION_DISABLE_DEV_NOW);
        PendingIntent disablePi = PendingIntent.getBroadcast(
                context, 11, disableIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_DEV_STATUS)
                .setSmallIcon(R.drawable.ic_shield_bank)
                .setContentTitle("Modo Desenvolvedor Samsung ativo")
                .setContentText("Toque em Modo Banco para ocultar antes de abrir apps bancários.")
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(false)
                .setContentIntent(openPi)
                .addAction(R.drawable.ic_shield_bank, "Ativar Modo Banco", disablePi);

        nm.notify(NOTIF_ID_DEV_ACTIVE, builder.build());
    }

    public static void cancelDevActiveReminder(@NonNull Context context) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.cancel(NOTIF_ID_DEV_ACTIVE);
        }
    }

    public static class QuickActionReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !ACTION_DISABLE_DEV_NOW.equals(intent.getAction())) {
                return;
            }
            SamsungDevController.ToggleResult res = SamsungDevController.disableForBankingMode(context);
            cancelDevActiveReminder(context);
            Toast.makeText(context, res.summary, Toast.LENGTH_SHORT).show();
        }
    }
}
