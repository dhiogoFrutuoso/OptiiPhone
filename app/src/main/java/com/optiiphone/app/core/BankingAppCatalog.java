package com.optiiphone.app.core;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Detecta os aplicativos bancários e governamentais brasileiros instalados no Samsung
 * usando apenas a consulta legítima de LAUNCHER (<queries>) — zero permissão extra.
 */
public final class BankingAppCatalog {

    private static final Map<String, String> KNOWN_BR_BANKS = new LinkedHashMap<>();

    static {
        KNOWN_BR_BANKS.put("com.nu.production", "Nubank");
        KNOWN_BR_BANKS.put("com.itau", "Itaú");
        KNOWN_BR_BANKS.put("com.itau.pers", "Itaú Personnalité");
        KNOWN_BR_BANKS.put("com.itau.empresas", "Itaú Empresas");
        KNOWN_BR_BANKS.put("com.bradesco", "Bradesco");
        KNOWN_BR_BANKS.put("com.santander.app", "Santander");
        KNOWN_BR_BANKS.put("br.com.bb.android", "Banco do Brasil");
        KNOWN_BR_BANKS.put("br.com.gabba.Caixa", "Caixa");
        KNOWN_BR_BANKS.put("br.gov.caixa.tem", "Caixa Tem");
        KNOWN_BR_BANKS.put("br.com.intermedium", "Inter");
        KNOWN_BR_BANKS.put("com.c6bank.app", "C6 Bank");
        KNOWN_BR_BANKS.put("com.mercadopago.wallet", "Mercado Pago");
        KNOWN_BR_BANKS.put("com.picpay", "PicPay");
        KNOWN_BR_BANKS.put("br.gov.meugovbr", "Gov.br");
        KNOWN_BR_BANKS.put("br.gov.serpro.cnhe", "Carteira Digital");
        KNOWN_BR_BANKS.put("br.com.uol.ps.myaccount", "PagBank");
    }

    public static final class InstalledBankApp {
        public final String packageName;
        public final String displayName;

        public InstalledBankApp(String packageName, String displayName) {
            this.packageName = packageName;
            this.displayName = displayName;
        }
    }

    private BankingAppCatalog() {
    }

    public static boolean isKnownBankingPackage(@NonNull String packageName) {
        return KNOWN_BR_BANKS.containsKey(packageName);
    }

    @NonNull
    public static List<InstalledBankApp> findInstalled(@NonNull Context context) {
        PackageManager pm = context.getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved = pm.queryIntentActivities(mainIntent, 0);
        Map<String, InstalledBankApp> found = new LinkedHashMap<>();
        for (ResolveInfo ri : resolved) {
            if (ri.activityInfo == null) {
                continue;
            }
            String pkg = ri.activityInfo.packageName;
            String friendly = KNOWN_BR_BANKS.get(pkg);
            if (friendly != null && !found.containsKey(pkg)) {
                found.put(pkg, new InstalledBankApp(pkg, friendly));
            }
        }
        return new ArrayList<>(found.values());
    }
}
