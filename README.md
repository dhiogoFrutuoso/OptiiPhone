<div align="center">

# OptiiPhone

<img src="app/src/main/res/drawable-nodpi/brand_logo_source.png" width="92" alt="Logo do OptiiPhone">

### Otimização real e chave 1-clique do Modo Desenvolvedor para Samsung.

Alterne entre desempenho ajustado na One UI e Modo Banco seguro sem perder tempo nas configurações.

**Android 8+ · Focado em Samsung One UI · Java 17 · Sem anúncios · Sem telemetria**

[**Baixar o APK**](https://github.com/dhiogoFrutuoso/OptiiPhone/releases/latest) · [Releases](https://github.com/dhiogoFrutuoso/OptiiPhone/releases) · [Reportar um problema](https://github.com/dhiogoFrutuoso/OptiiPhone/issues)

</div>

## Por que o OptiiPhone existe

Muitos aplicativos bancários, governamentais e carteiras digitais bloqueiam o acesso quando as **Opções do desenvolvedor** ou a **Depuração USB/Wi-Fi** estão ativas no aparelho. Ao mesmo tempo, ajustes do Modo Desenvolvedor (escalas de animação em `0,5x`/`0,0x`, congelador de apps em cache, limitação de varredura Wi-Fi e resposta de CPU Samsung) deixam a One UI visivelmente mais ágil.

O **OptiiPhone** resolve esse dilema com uma **chave 1-clique** (no app, na notificação e no Painel Rápido do Samsung) que ativa o perfil otimizado e desativa completamente o Modo Desenvolvedor antes de abrir apps de banco.

| Módulo | O que faz |
| --- | --- |
| **Chave 1-Clique Dev ↔ Banco** | Liga o Modo Desenvolvedor aplicando escalas de animação One UI, congelador de apps em cache, limitação de varredura Wi-Fi, resposta aprimorada de CPU Samsung e DNS Privado; em 1 clique desliga Opções do Desenvolvedor e Depuração USB/Wi-Fi para liberar apps bancários. |
| **Painel Rápido Samsung (Tile)** | Adicione o bloco **Optii Dev** na barra de atalhos rápidos do Samsung para alternar Modo Banco ↔ Dev Turbo de qualquer tela. |
| **Limpeza Segura com Escudo** | Varre caches internos, temporários (`.tmp`, `.log`, `.bak`, `.dmp`), miniaturas obsoletas e pastas vazias. **Preserva 100% dos arquivos `.apk`, Fotos (`DCIM`), Downloads, Documentos, WhatsApp e sessões de navegador.** |
| **RAM e Apps Redundantes** | Libera processos ociosos em segundo plano, lista os apps com maior consumo de cache (via `StorageStatsManager`) e identifica pré-instalados/redundantes comuns em aparelhos Samsung. |
| **Diagnóstico e Relatório** | Leitura ao vivo de modelo, versão One UI, Android, patch de segurança, núcleos/clock da CPU, RAM, armazenamento, bateria, temperatura, estado térmico e exportação do relatório técnico completo em texto/Markdown. |
| **Backup e Restauração** | Salva automaticamente os valores originais do Samsung antes da primeira modificação e permite restaurar tudo ao padrão com 1 toque. |

## Instalação

1. Abra a [release mais recente](https://github.com/dhiogoFrutuoso/OptiiPhone/releases/latest) e baixe **OptiiPhone-1.0.0.apk**.
2. Instale em um aparelho **Samsung com Android 8.0 ou superior**, autorizando a origem quando solicitado.
3. Confira a integridade opcionalmente com o arquivo **SHA256SUMS.txt** da release.

## Como habilitar a chave instantânea 1-clique

O Android restringe a escrita direta em `Settings.Global` por segurança. O OptiiPhone oferece dois caminhos legítimos:

1. **Instantâneo e silencioso (Recomendado):** conceda `WRITE_SECURE_SETTINGS` uma única vez via cabo USB ou Depuração Wi-Fi:
   ```bash
   adb shell pm grant com.optiiphone.app android.permission.WRITE_SECURE_SETTINGS
   ```
   A permissão **permanece concedida** mesmo após reiniciar o celular ou desligar as Opções do Desenvolvedor — permitindo ligar e desligar o Modo Dev com 1 clique sempre que quiser.
2. **Sem computador (Assistente Samsung):** ative o serviço opcional de Acessibilidade **OptiiPhone · Assistente Samsung** para automatizar os 7 toques em *Número de compilação*, desligar o interruptor do Modo Desenvolvedor e limpar cache de apps na One UI.

## Privacidade e limites técnicos

- O aplicativo funciona 100% localmente, sem anúncios, sem conta e sem envio de dados externos.
- A alteração direta de chaves do sistema depende do suporte da versão One UI e da permissão `WRITE_SECURE_SETTINGS` (ou do Assistente Samsung).
- O OptiiPhone nunca contorna bloqueios de segurança de bancos: quando você ativa o **Modo Banco**, ele realmente desliga as Opções do Desenvolvedor e a Depuração USB/Wi-Fi no sistema.

## Desenvolvimento e compilação

Aplicativo nativo em **Java 17**, **AndroidX / Material 3**, **Gradle 8.13** e **Android SDK 36** (`minSdk 26`).

```bash
./gradlew testDebugUnitTest lintRelease assembleRelease
```

Para assinar builds de release localmente, copie `signing.properties.example` para `signing.properties` (ignorado pelo Git) e aponte para sua keystore `.jks`.
