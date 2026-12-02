package com.optiiphone.app.core;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Catálogo estritamente seguro de bloatware/redundantes Samsung para congelamento reversível
 * via Shizuku (pm disable-user --user 0 / pm enable).
 *
 * REGRA DE SEGURANÇA: Jamais incluir Knox, Samsung Account, Samsung Wallet/Pay,
 * One UI Home, SystemUI, Biometria, Telefonia ou componentes críticos do sistema.
 */
public final class BloatwareCatalog {

    private static final String PREFS_FROZEN = "optiiphone_frozen_bloat_prefs";
    private static final String KEY_FROZEN_SET = "frozen_by_optii_set";

    public enum RiskLevel {
        SAFE("Seguro"),
        MODERATE("Moderado"),
        ADVANCED("Avançado");

        public final String label;

        RiskLevel(String label) {
            this.label = label;
        }
    }

    public static final class Entry {
        public final String packageName;
        public final String title;
        public final String reason;
        public final RiskLevel risk;

        public Entry(String packageName, String title, String reason, RiskLevel risk) {
            this.packageName = packageName;
            this.title = title;
            this.reason = reason;
            this.risk = risk;
        }
    }

    private static final List<Entry> ENTRIES;

    static {
        List<Entry> list = new ArrayList<>();
        // Nível SEGURO (recomendadores, propagandas e stubs de terceiros)
        list.add(new Entry("com.aura.oobe.samsung", "AppCloud / Recomendador", "Sugestões de apps pré-instalados", RiskLevel.SAFE));
        list.add(new Entry("com.ironsrc.aura.tmo", "AppCloud (Operadora)", "Instalador promocional em 2º plano", RiskLevel.SAFE));
        list.add(new Entry("com.dti.samsung", "Digital Turbine", "Recomendador promocional de apps", RiskLevel.SAFE));
        list.add(new Entry("com.facebook.appmanager", "Meta App Manager", "Serviço de atualização em 2º plano", RiskLevel.SAFE));
        list.add(new Entry("com.facebook.services", "Meta Services", "Serviço auxiliar em 2º plano", RiskLevel.SAFE));
        list.add(new Entry("com.facebook.system", "Meta App Installer", "Instalador auxiliar de apps Meta", RiskLevel.SAFE));
        list.add(new Entry("com.samsung.sree", "Samsung Global Goals", "App promocional pré-instalado", RiskLevel.SAFE));
        list.add(new Entry("com.samsung.android.app.spage", "Samsung Free / O", "Feed de notícias na tela lateral", RiskLevel.SAFE));
        list.add(new Entry("com.avast.android.mobilesecurity", "Avast Mobile Security", "Antivírus redundante em 2º plano", RiskLevel.SAFE));
        list.add(new Entry("com.mcafee.vsm_android_sbm", "McAfee Security", "Antivírus redundante em 2º plano", RiskLevel.SAFE));

        // Nível MODERADO (apps opcionais Samsung / Microsoft)
        list.add(new Entry("com.samsung.android.arzone", "AR Zone", "Recursos de realidade aumentada da câmera", RiskLevel.MODERATE));
        list.add(new Entry("com.samsung.android.game.gamehome", "Gaming Hub", "Central de jogos (pode ser reativada)", RiskLevel.MODERATE));
        list.add(new Entry("com.microsoft.skydrive", "Microsoft OneDrive", "Sincronização em nuvem (só congele se não usar)", RiskLevel.MODERATE));
        list.add(new Entry("com.linkedin.android", "LinkedIn", "Rede social pré-instalada", RiskLevel.MODERATE));

        // Nível AVANÇADO (assistente de voz opcional)
        list.add(new Entry("com.samsung.android.bixby.agent", "Bixby Voice", "Assistente de voz Samsung (se não usar)", RiskLevel.ADVANCED));

        ENTRIES = Collections.unmodifiableList(list);
    }

    private BloatwareCatalog() {
    }

    @NonNull
    public static List<Entry> allEntries() {
        return ENTRIES;
    }

    @Nullable
    public static Entry findByPackage(@NonNull String pkg) {
        for (Entry e : ENTRIES) {
            if (e.packageName.equals(pkg)) {
                return e;
            }
        }
        return null;
    }

    /**
     * Trava de segurança: garante que pacotes críticos Samsung jamais possam ser congelados.
     */
    public static boolean isAllowedToFreeze(@NonNull String pkg) {
        if (pkg.contains("knox") || pkg.contains("samsungpass") || pkg.contains("spay")
                || pkg.contains("wallet") || pkg.contains("osp.app.signin")
                || pkg.contains("systemui") || pkg.contains("launcher")
                || pkg.equals("com.optiiphone.app")) {
            return false;
        }
        return findByPackage(pkg) != null;
    }

    public static synchronized void recordFrozenByOptii(@NonNull Context context, @NonNull String pkg) {
        SharedPreferences sp = context.getSharedPreferences(PREFS_FROZEN, Context.MODE_PRIVATE);
        Set<String> set = new HashSet<>(sp.getStringSet(KEY_FROZEN_SET, Collections.emptySet()));
        set.add(pkg);
        sp.edit().putStringSet(KEY_FROZEN_SET, set).apply();
    }

    public static synchronized void recordUnfrozenByOptii(@NonNull Context context, @NonNull String pkg) {
        SharedPreferences sp = context.getSharedPreferences(PREFS_FROZEN, Context.MODE_PRIVATE);
        Set<String> set = new HashSet<>(sp.getStringSet(KEY_FROZEN_SET, Collections.emptySet()));
        set.remove(pkg);
        sp.edit().putStringSet(KEY_FROZEN_SET, set).apply();
    }

    @NonNull
    public static synchronized Set<String> getFrozenByOptii(@NonNull Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS_FROZEN, Context.MODE_PRIVATE);
        return new HashSet<>(sp.getStringSet(KEY_FROZEN_SET, Collections.emptySet()));
    }
}
