package com.optiiphone.app.service;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;

/**
 * Lembrete inexato (AlarmManager.set — sem exigir SCHEDULE_EXACT_ALARM)
 * para lembrar o usuário de voltar ao Dev Turbo após usar apps de banco.
 */
public class BankingReminderReceiver extends BroadcastReceiver {

    public static final String ACTION_BANK_RETURN_REMINDER = "com.optiiphone.app.action.BANK_RETURN_REMINDER";
    private static final int REQ_CODE_REMINDER = 3091;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION_BANK_RETURN_REMINDER.equals(intent.getAction())) {
            return;
        }
        OptiiNotificationHelper.showReturnToTurboReminder(context);
    }

    public static void scheduleInexact(@NonNull Context context, int minutes) {
        cancel(context);
        if (minutes <= 0) {
            return;
        }
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        long triggerAt = System.currentTimeMillis() + (minutes * 60_000L);
        am.set(AlarmManager.RTC_WAKEUP, triggerAt, buildPendingIntent(context));
    }

    public static void cancel(@NonNull Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            am.cancel(buildPendingIntent(context));
        }
    }

    private static PendingIntent buildPendingIntent(@NonNull Context context) {
        Intent intent = new Intent(context, BankingReminderReceiver.class);
        intent.setAction(ACTION_BANK_RETURN_REMINDER);
        return PendingIntent.getBroadcast(
                context,
                REQ_CODE_REMINDER,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }
}
