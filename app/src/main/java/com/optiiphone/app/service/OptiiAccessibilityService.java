package com.optiiphone.app.service;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Locale;

/**
 * Assistente opcional de Acessibilidade para Samsung One UI.
 * Executa apenas tarefas explicitamente iniciadas pelo usuário (com timeout automático de 12s):
 * - Desbloquear Modo Desenvolvedor tocando 7x em "Número de compilação" / "Build number"
 * - Alternar o interruptor "Opções do desenvolvedor" quando WRITE_SECURE_SETTINGS não está ativo
 * - Tocar em "Armazenamento" -> "Limpar cache" na tela de detalhes de um aplicativo
 */
public class OptiiAccessibilityService extends AccessibilityService {

    public enum Task {
        NONE,
        ENABLE_DEV_VIA_BUILD_NUMBER,
        TOGGLE_DEV_SWITCH_OFF,
        CLEAR_APP_CACHE
    }

    private static volatile Task pendingTask = Task.NONE;
    private static volatile long taskExpiresAtMs = 0L;
    private static volatile int buildNumberTaps = 0;

    private final Handler handler = new Handler(Looper.getMainLooper());

    public static void armTask(@NonNull Task task, long timeoutMs) {
        pendingTask = task;
        taskExpiresAtMs = System.currentTimeMillis() + timeoutMs;
        buildNumberTaps = 0;
    }

    public static void clearTask() {
        pendingTask = Task.NONE;
        taskExpiresAtMs = 0L;
        buildNumberTaps = 0;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (pendingTask == Task.NONE) {
            return;
        }
        if (System.currentTimeMillis() > taskExpiresAtMs) {
            clearTask();
            return;
        }
        if (event == null) {
            return;
        }
        CharSequence pkgCs = event.getPackageName();
        String pkg = pkgCs == null ? "" : pkgCs.toString();
        if (!pkg.contains("settings") && !pkg.contains("samsung")) {
            return;
        }

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) {
            return;
        }

        try {
            switch (pendingTask) {
                case ENABLE_DEV_VIA_BUILD_NUMBER:
                    handleEnableDevViaBuildNumber(root);
                    break;
                case TOGGLE_DEV_SWITCH_OFF:
                    handleToggleDevSwitchOff(root);
                    break;
                case CLEAR_APP_CACHE:
                    handleClearAppCache(root);
                    break;
                case NONE:
                default:
                    break;
            }
        } finally {
            root.recycle();
        }
    }

    private void handleEnableDevViaBuildNumber(@NonNull AccessibilityNodeInfo root) {
        // Passo 1: em "Sobre o telefone", abrir "Informações do software" / "Software information"
        AccessibilityNodeInfo swInfo = findNodeByText(root,
                "informações do software", "informacoes do software", "software information");
        if (swInfo != null) {
            clickNodeOrParent(swInfo);
            return;
        }
        // Passo 2: tocar 7x em "Número de compilação" / "Build number"
        AccessibilityNodeInfo buildNum = findNodeByText(root,
                "número de compilação", "numero de compilacao", "build number");
        if (buildNum != null && buildNumberTaps < 7) {
            for (int i = buildNumberTaps; i < 7; i++) {
                clickNodeOrParent(buildNum);
                buildNumberTaps++;
            }
            if (buildNumberTaps >= 7) {
                clearTask();
            }
        }
    }

    private void handleToggleDevSwitchOff(@NonNull AccessibilityNodeInfo root) {
        AccessibilityNodeInfo switchNode = findCheckedSwitch(root);
        if (switchNode != null) {
            clickNodeOrParent(switchNode);
            clearTask();
            handler.postDelayed(() -> performGlobalAction(GLOBAL_ACTION_BACK), 380L);
        }
    }

    private void handleClearAppCache(@NonNull AccessibilityNodeInfo root) {
        AccessibilityNodeInfo clearCache = findNodeByText(root,
                "limpar cache", "clear cache");
        if (clearCache != null && clearCache.isEnabled()) {
            clickNodeOrParent(clearCache);
            clearTask();
            handler.postDelayed(() -> performGlobalAction(GLOBAL_ACTION_BACK), 420L);
            return;
        }
        AccessibilityNodeInfo storage = findNodeByText(root,
                "armazenamento", "storage");
        if (storage != null) {
            clickNodeOrParent(storage);
        }
    }

    private AccessibilityNodeInfo findNodeByText(@NonNull AccessibilityNodeInfo root, String... targets) {
        for (String target : targets) {
            List<AccessibilityNodeInfo> found = root.findAccessibilityNodeInfosByText(target);
            if (found != null) {
                for (AccessibilityNodeInfo node : found) {
                    if (node != null && node.getText() != null) {
                        String text = node.getText().toString().toLowerCase(Locale.ROOT).trim();
                        if (text.contains(target)) {
                            return node;
                        }
                    }
                }
            }
        }
        return null;
    }

    private AccessibilityNodeInfo findCheckedSwitch(@NonNull AccessibilityNodeInfo node) {
        if (node == null) {
            return null;
        }
        CharSequence cls = node.getClassName();
        if (cls != null && cls.toString().toLowerCase(Locale.ROOT).contains("switch")
                && node.isCheckable() && node.isChecked()) {
            return node;
        }
        int count = node.getChildCount();
        for (int i = 0; i < count; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            AccessibilityNodeInfo match = findCheckedSwitch(child);
            if (match != null) {
                return match;
            }
        }
        return null;
    }

    private void clickNodeOrParent(@NonNull AccessibilityNodeInfo node) {
        AccessibilityNodeInfo cur = node;
        int depth = 0;
        while (cur != null && depth < 5) {
            if (cur.isClickable() && cur.isEnabled()) {
                cur.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                return;
            }
            cur = cur.getParent();
            depth++;
        }
    }

    @Override
    public void onInterrupt() {
        clearTask();
    }
}
