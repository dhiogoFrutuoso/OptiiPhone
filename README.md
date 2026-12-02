<div align="center">

# OptiiPhone

<img src="docs/assets/brand_logo_source.png" width="92" alt="Logo do OptiiPhone">

### Otimização real e chave 1-clique do Modo Desenvolvedor para Samsung.

Alterne entre desempenho ajustado na One UI e Modo Banco seguro sem efeito placebo, sem anúncios e sem permissão de internet.

**Android 8+ · Samsung One UI · Java 17 · 100% Offline · Shizuku Opcional**

[**Baixar o APK**](https://github.com/dhiogoFrutuoso/OptiiPhone/releases/latest) · [Tutorial no Celular](docs/TUTORIAL-CELULAR.md) · [Releases](https://github.com/dhiogoFrutuoso/OptiiPhone/releases) · [Reportar um problema](https://github.com/dhiogoFrutuoso/OptiiPhone/issues)

</div>

## Por que o OptiiPhone existe

Muitos aplicativos bancários e governamentais brasileiros bloqueiam o acesso quando **Opções do desenvolvedor**, **Depuração USB/Wi-Fi** ou filtros de **DNS Privado** estão ativos. Ao mesmo tempo, ajustes do Modo Desenvolvedor deixam a One UI visivelmente mais responsiva.

O **OptiiPhone** reúne tudo em uma **chave 1-clique** (no app, na notificação, no Painel Rápido Samsung, no Widget AMOLED e nos App Shortcuts) com verificação real pós-escrita por chave e **zero permissão `INTERNET`**.

| Módulo | O que faz |
| --- | --- |
| **Chave 1-Clique Dev ↔ Banco 2.0** | Ativa o Modo Desenvolvedor com verificação *read-back* por chave (escalas One UI, congelador de apps em cache, throttle Wi-Fi, dados móveis sempre ativos OFF, CPU Samsung One UI e DNS Privado). No **Modo Banco**, desliga Dev/ADB separando USB vs. Wi-Fi (Guardião do Shizuku) e reverte DNS restritivo para Automático. |
| **Prontidão Bancária (5 pontos) + Lançador Seguro** | Audita Opções do desenvolvedor, Depuração USB, Depuração Wi-Fi, Hora Automática e DNS Privado; detecta apps bancários/Gov.br instalados, ativa o Modo Banco e agenda lembrete inexato (5/10/15 min) para retornar ao Dev Turbo. |
| **Perfis One UI (4 Presets)** | *Equilibrado (0,5x)*, *Ultra Fluido (0,0x)*, *Bateria / Frio* e *Banco Blindado*, com backup raw fiel de chaves originais/nulas. |
| **Limpeza Transparente + SAF (com Preview)** | Varre cache interno e pastas autorizadas pelo seletor nativo SAF (`DocumentFile`), mostra a lista antes de apagar e preserva **100% dos `.apk/.apks/.xapk`, `DCIM`, `Pictures`, `Download`, `Documents`, WhatsApp e Telegram**. |
| **Power User com Shizuku Opcional** | Integração opcional via `Shizuku.UserService` (AIDL): `pm trim-caches` real, compilação ART (`speed-profile`, estilo *Galaxy App Booster*), `am force-stop` real com whitelist e congelador reversível de bloatware Samsung com trava contra pacotes críticos e botão **Reativar Tudo**. |
| **Telemetria Elétrica/Térmica + Resfriamento** | Leitura real de corrente (`mA`), potência (`W`), tensão (`mV`), temperatura e `PowerManager.getCurrentThermalStatus()`, com botão contextual **Resfriar agora**. |
| **Widget AMOLED + Tile + App Shortcuts** | Alterne Modo Banco ↔ Dev Turbo direto da tela inicial, da barra rápida Samsung ou segurando o ícone do aplicativo. |

## Instalação

1. Abra a [release mais recente](https://github.com/dhiogoFrutuoso/OptiiPhone/releases/latest) e baixe **OptiiPhone-1.1.0.apk**.
2. Instale em um aparelho **Samsung com Android 8.0 ou superior** (assinatura mantida desde a v1.0.0).
3. Confira a integridade opcionalmente com o arquivo **SHA256SUMS.txt** da release.

## Como habilitar a chave 1-clique (direto no celular ou pelo PC)

Siga o guia detalhado em [docs/TUTORIAL-CELULAR.md](docs/TUTORIAL-CELULAR.md):

- **Direto no celular Samsung (sem PC, usando Shizuku + aShell via Depuração por Wi-Fi):**
  ```bash
  pm grant com.optiiphone.app android.permission.WRITE_SECURE_SETTINGS
  ```
- **Pelo computador (cabo USB com ADB):**
  ```bash
  adb shell pm grant com.optiiphone.app android.permission.WRITE_SECURE_SETTINGS
  ```

## Privacidade, Play Protect e permissões enxutas

- **Zero permissão `INTERNET`:** o OptiiPhone funciona 100% offline. O botão de atualizações apenas abre a página oficial de Releases no navegador do aparelho.
- **Zero permissões bloqueadas pelo Play Protect:** não declara `BIND_ACCESSIBILITY_SERVICE`, `MANAGE_EXTERNAL_STORAGE`, `QUERY_ALL_PACKAGES`, `WRITE_SETTINGS` nem `SCHEDULE_EXACT_ALARM`.

## Compilação e testes

Aplicativo nativo em **Java 17**, **AndroidX / Material 3**, **Gradle 8.13** e **Android SDK 36** (`minSdk 26`).

```bash
./gradlew testReleaseUnitTest lintRelease assembleRelease
```

Para assinar builds localmente, copie `signing.properties.example` para `signing.properties` (ignorado pelo Git) e aponte para sua keystore `.jks`.
