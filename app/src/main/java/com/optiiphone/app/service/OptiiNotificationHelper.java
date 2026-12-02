package com.optiiphone.app.service;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.TileService;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;

import com.optiiphone.app.R;
import com.optiiphone.app.core.PermissionAuditor;
import com.optiiphone.app.core.SamsungDevController;
import com.optiiphone.app.ui.MainActivity;
import com.optiiphone.app.widget.OptiiWidgetProvider;

/**
 * Gerencia notificações discretas do OptiiPhone e sincroniza Tile + Widget
 * quando o usuário alterna Dev Turbo <-> Modo Banco pela bandeja.
 */
public final class OptiiNotificationHelper {

    public static final String CHANNEL_DEV_STATUS = "optiiphone_dev_status";
    public static final String ACTION_DISABLE_DEV_NOW = "com.optiiphone.app.action.DISABLE_DEV_NOW";
    public static final String ACTION_ENABLE_DEV_NOW = "com.optiiphone.app.action.ENABLE_DEV_NOW";
    private static final int NOTIF_ID_DEV_ACTIVE = 2041;
    private static final int NOTIF_ID_BANK_RETURN = 2042;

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
                    context.getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_LOW
            );
            ch.setDescription(context.getString(R.string.notif_channel_desc));
            nm.createNotificationChannel(ch);
        }
    }

    public static void showDevActiveReminder(@NonNull Context context) {
        cancelReturnReminder(context);
        if (!PermissionAuditor.hasNotificationPermission(context)) {
            return;
        }
        ensureChannels(context);
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }

        PendingIntent openPi = PendingIntent.getActivity(
                context, 10, new Intent(context, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent disableIntent = new Intent(context, QuickActionReceiver.class);
        disableIntent.setAction(ACTION_DISABLE_DEV_NOW);
        PendingIntent disablePi = PendingIntent.getBroadcast(
                context, 11, disableIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_DEV_STATUS)
                .setSmallIcon(R.drawable.ic_shield_bank)
                .setContentTitle(context.getString(R.string.notif_dev_title))
                .setContentText(context.getString(R.string.notif_dev_text))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(false)
                .setContentIntent(openPi)
                .addAction(R.drawable.ic_shield_bank, context.getString(R.string.btn_activate_bank), disablePi);

        nm.notify(NOTIF_ID_DEV_ACTIVE, builder.build());
    }

    public static void showReturnToTurboReminder(@NonNull Context context) {
        if (!PermissionAuditor.hasNotificationPermission(context)) {
            return;
        }
        ensureChannels(context);
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }

        PendingIntent openPi = PendingIntent.getActivity(
                context, 12, new Intent(context, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent enableIntent = new Intent(context, QuickActionReceiver.class);
        enableIntent.setAction(ACTION_ENABLE_DEV_NOW);
        PendingIntent enablePi = PendingIntent.getBroadcast(
                context, 13, enableIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_DEV_STATUS)
                .setSmallIcon(R.drawable.ic_dev_switch)
                .setContentTitle(context.getString(R.string.notif_return_title))
                .setContentText(context.getString(R.string.notif_return_text))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setAutoCancel(true)
                .setContentIntent(openPi)
                .addAction(R.drawable.ic_dev_switch, context.getString(R.string.btn_activate_turbo), enablePi);

        nm.notify(NOTIF_ID_BANK_RETURN, builder.build());
    }

    public static void cancelDevActiveReminder(@NonNull Context context) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.cancel(NOTIF_ID_DEV_ACTIVE);
        }
    }

    public static void cancelReturnReminder(@NonNull Context context) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.cancel(NOTIF_ID_BANK_RETURN);
        }
    }

    public static void syncExternalSurfaces(@NonNull Context context) {
        try {
            TileService.requestListeningState(context, new ComponentName(context, OptiiTileService.class));
        } catch (Throwable ignored) {
        }
        OptiiWidgetProvider.updateAllWidgets(context);
    }

    public static class QuickActionReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) {
                return;
            }
            if (ACTION_DISABLE_DEV_NOW.equals(intent.getAction())) {
                SamsungDevController.ToggleResult res = SamsungDevController.disableForBankingMode(context);
                cancelDevActiveReminder(context);
                syncExternalSurfaces(context);
                Toast.makeText(context, res.summary, Toast.LENGTH_SHORT).show();
            } else if (ACTION_ENABLE_DEV_NOW.equals(intent.getAction())) {
                SamsungDevController.ToggleResult res = SamsungDevController.enableTurboDevMode(context);
                cancelReturnReminder(context);
                if (res.success) {
                    showDevActiveReminder(context);
                }
                syncExternalSurfaces(context);
                Toast.makeText(context, res.summary, Toast.LENGTH_SHORT).show();
            }
        }
    }
}
