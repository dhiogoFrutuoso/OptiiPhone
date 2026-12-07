package com.optiiphone.app.shizuku;

import android.content.Context;

import androidx.annotation.Keep;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Serviço privilegiado executado dentro do processo do Shizuku (UID 2000 / shell)
 * via Shizuku.UserService (AIDL), compatível com SDK 13.x e R8.
 * Aceita apenas comandos da lista estritamente permitida (pm, cmd, am).
 */
@Keep
public class OptiiShellUserService extends IOptiiShellService.Stub {

    private static final Set<String> ALLOWED_BINARIES = new HashSet<>(Arrays.asList("pm", "cmd", "am", "sm"));

    @Keep
    public OptiiShellUserService() {
    }

    @Keep
    public OptiiShellUserService(Context context) {
    }

    @Override
    public String runShellCommand(String[] argv) {
        if (argv == null || argv.length == 0 || !ALLOWED_BINARIES.contains(argv[0])) {
            return "ERR:comando_nao_permitido";
        }
        StringBuilder out = new StringBuilder();
        try {
            ProcessBuilder pb = new ProcessBuilder(argv);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                int lines = 0;
                while ((line = br.readLine()) != null && lines < 60) {
                    if (out.length() > 0) {
                        out.append('\n');
                    }
                    out.append(line);
                    lines++;
                }
            }
            int code = p.waitFor();
            if (code == 0) {
                return out.length() == 0 ? "OK" : "OK:" + out;
            }
            return "ERR(" + code + "):" + out;
        } catch (Throwable t) {
            return "ERR:" + t.getMessage();
        }
    }

    @Override
    public void destroy() {
        System.exit(0);
    }
}
