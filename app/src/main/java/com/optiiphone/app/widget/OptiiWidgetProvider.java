package com.optiiphone.app.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.optiiphone.app.R;
import com.optiiphone.app.core.SamsungDevController;
import com.optiiphone.app.service.OptiiNotificationHelper;
import com.optiiphone.app.ui.MainActivity;

/**
 * Widget AMOLED 1-Toque na Tela Inicial Samsung para alternar Modo Banco <-> Dev Turbo.
 */
public class OptiiWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_WIDGET_TOGGLE = "com.optiiphone.app.action.WIDGET_TOGGLE_DEV";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, id);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent != null && ACTION_WIDGET_TOGGLE.equals(intent.getAction())) {
            SamsungDevController.DevState state = SamsungDevController.readState(context);
            if (!state.hasSecurePermission) {
                Intent open = new Intent(context, MainActivity.class);
                open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                open.putExtra(MainActivity.EXTRA_OPEN_SETUP, true);
                context.startActivity(open);
                return;
            }
            SamsungDevController.ToggleResult res;
            if (state.isBankingSafe()) {
                res = SamsungDevController.enableTurboDevMode(context);
                if (res.success) {
                    OptiiNotificationHelper.showDevActiveReminder(context);
                }
            } else {
                res = SamsungDevController.disableForBankingMode(context);
                OptiiNotificationHelper.cancelDevActiveReminder(context);
            }
            Toast.makeText(context, res.summary, Toast.LENGTH_SHORT).show();
            OptiiNotificationHelper.syncExternalSurfaces(context);
        }
    }

    public static void updateAllWidgets(@NonNull Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        if (mgr == null) {
            return;
        }
        int[] ids = mgr.getAppWidgetIds(new ComponentName(context, OptiiWidgetProvider.class));
        for (int id : ids) {
            updateSingleWidget(context, mgr, id);
        }
    }

    private static void updateSingleWidget(Context context, AppWidgetManager mgr, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_optii_toggle);
        SamsungDevController.DevState state = SamsungDevController.readState(context);

        if (!state.hasSecurePermission) {
            views.setTextViewText(R.id.tvWidgetStatus, "Configurar 1-clique");
            views.setTextViewText(R.id.tvWidgetSub, "Toque para ativar");
            views.setTextViewText(R.id.btnWidgetToggle, "Abrir");
        } else if (state.isBankingSafe()) {
            views.setTextViewText(R.id.tvWidgetStatus, "Modo Banco");
            views.setTextViewText(R.id.tvWidgetSub, "Dev desligado · Seguro");
            views.setTextViewText(R.id.btnWidgetToggle, "Ativar Turbo");
        } else {
            views.setTextViewText(R.id.tvWidgetStatus, "Dev Turbo Ativo");
            views.setTextViewText(R.id.tvWidgetSub, SamsungDevController.formatScale(state.windowAnimScale));
            views.setTextViewText(R.id.btnWidgetToggle, "Modo Banco");
        }

        Intent toggleIntent = new Intent(context, OptiiWidgetProvider.class);
        toggleIntent.setAction(ACTION_WIDGET_TOGGLE);
        PendingIntent togglePi = PendingIntent.getBroadcast(
                context, 201, toggleIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.btnWidgetToggle, togglePi);

        Intent openIntent = new Intent(context, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(
                context, 202, openIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widgetRoot, openPi);

        mgr.updateAppWidget(widgetId, views);
    }
}
