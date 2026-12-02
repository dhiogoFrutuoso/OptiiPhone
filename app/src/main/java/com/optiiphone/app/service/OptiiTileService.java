package com.optiiphone.app.service;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

import com.optiiphone.app.R;
import com.optiiphone.app.core.SamsungDevController;
import com.optiiphone.app.ui.MainActivity;
import com.optiiphone.app.widget.OptiiWidgetProvider;

/**
 * Bloco do Painel Rápido Samsung (Quick Settings Tile) sincronizado com Widget e Notificação.
 */
public class OptiiTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        syncTileVisual();
    }

    @Override
    public void onClick() {
        super.onClick();
        SamsungDevController.DevState state = SamsungDevController.readState(this);
        if (!state.hasSecurePermission) {
            Intent openApp = new Intent(this, MainActivity.class);
            openApp.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            openApp.putExtra(MainActivity.EXTRA_OPEN_SETUP, true);
            openActivityCompat(openApp);
            return;
        }

        SamsungDevController.ToggleResult result;
        if (state.devOptionsEnabled || !state.isBankingSafe()) {
            result = SamsungDevController.disableForBankingMode(this);
            OptiiNotificationHelper.cancelDevActiveReminder(this);
        } else {
            result = SamsungDevController.enableTurboDevMode(this);
            OptiiNotificationHelper.showDevActiveReminder(this);
        }

        Toast.makeText(this, result.summary, Toast.LENGTH_SHORT).show();
        syncTileVisual();
        OptiiWidgetProvider.updateAllWidgets(this);
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private void openActivityCompat(Intent openApp) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            PendingIntent pi = PendingIntent.getActivity(
                    this, 101, openApp, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            startActivityAndCollapse(pi);
        } else {
            //noinspection deprecation
            startActivityAndCollapse(openApp);
        }
    }

    private void syncTileVisual() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        SamsungDevController.DevState state = SamsungDevController.readState(this);
        if (!state.hasSecurePermission) {
            tile.setState(Tile.STATE_INACTIVE);
            tile.setLabel(getString(R.string.tile_label));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.setSubtitle("Configurar");
            }
        } else if (state.isBankingSafe()) {
            tile.setState(Tile.STATE_INACTIVE);
            tile.setLabel(getString(R.string.badge_bank_safe));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.setSubtitle("Dev desligado");
            }
        } else {
            tile.setState(Tile.STATE_ACTIVE);
            tile.setLabel(getString(R.string.shortcut_turbo_short));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.setSubtitle("Toque p/ Banco");
            }
        }
        tile.updateTile();
    }
}
