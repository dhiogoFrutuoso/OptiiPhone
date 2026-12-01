# Tutorial: Como ativar a chave 1-clique direto no celular Samsung (sem PC)

Para que o **OptiiPhone** consiga ligar e desligar o **Modo Desenvolvedor Samsung** e aplicar os ajustes de fluidez da One UI com **1 clique**, é necessário conceder a permissão `WRITE_SECURE_SETTINGS` **uma única vez**.

Depois disso, a permissão **permanece ativa mesmo após reiniciar o celular ou desligar o Modo Desenvolvedor** (Modo Banco).

---

## Opção A — Direto no celular Samsung (SEM computador)

Funciona em qualquer Samsung com **Android 11 ou superior** conectado a uma rede Wi-Fi.

### 1. Ative o Modo Desenvolvedor pela primeira vez
1. Abra **Configurações → Sobre o telefone → Informações do software**.
2. Toque **7 vezes seguidas** em **Número de compilação** e confirme seu PIN/senha.

### 2. Instale os aplicativos de pareamento local (Play Store)
- Instale o **Shizuku** (na Google Play Store) e um terminal compatível com Shizuku, como o **aShell** (ou **aShell You** / **LADB**).

### 3. Inicie o Shizuku via Depuração por Wi-Fi
1. Conecte o celular em uma rede **Wi-Fi**.
2. Abra o **Shizuku** e toque em **Emparelhamento (Pairing)**.
3. Toque em **Opções do desenvolvedor** (o Shizuku abre direto a tela certa).
4. Ative **Depuração por Wi-Fi** e toque em cima do texto **Depuração por Wi-Fi** para abrir as opções.
5. Toque em **Parear dispositivo com código de pareamento** — vai aparecer um código de **6 dígitos**.
6. Desça a barra de notificações do Samsung, toque na notificação do **Shizuku**, digite o código de 6 dígitos e envie.
7. Volte para o app **Shizuku** e toque em **Iniciar**. Em segundos ele mostrará *Shizuku está em execução*.

### 4. Execute o comando de 1 linha
1. Abra o **aShell** (aceite a permissão do Shizuku quando aparecer).
2. Cole exatamente o comando abaixo e toque em **Executar**:

```bash
pm grant com.optiiphone.app android.permission.WRITE_SECURE_SETTINGS
```

3. Se não aparecer nenhuma mensagem de erro, **pronto!** Volte para o **OptiiPhone** — a chave 1-clique já estará liberada.
4. Agora você já pode inclusive desinstalar o Shizuku/aShell e desligar o Modo Desenvolvedor pelo botão **Modo Banco** do OptiiPhone: a permissão continua gravada no aparelho!

---

## Opção B — Pelo computador (cabo USB)

1. Ative **Opções do desenvolvedor → Depuração USB** no Samsung e conecte ao PC via cabo USB (aceite o aviso *"Permitir depuração USB"* na tela do celular).
2. No terminal do computador (PowerShell/CMD com `adb` instalado), execute:

```bash
adb shell pm grant com.optiiphone.app android.permission.WRITE_SECURE_SETTINGS
```

3. Desconecte o cabo e abra o **OptiiPhone**.

---

## Se o Samsung / Google Play Protect mostrar aviso ao instalar o APK

Como o **OptiiPhone** é um aplicativo independente distribuído diretamente via GitHub (fora da Play Store):

1. Na versão **1.0.1**, removemos o serviço de Acessibilidade (`BIND_ACCESSIBILITY_SERVICE`), `MANAGE_EXTERNAL_STORAGE` e `QUERY_ALL_PACKAGES` justamente para eliminar o bloqueio rígido de proteção contra fraudes do Google Play Protect.
2. Caso apareça o aviso padrão de aplicativo desconhecido do Play Protect, toque em **Mais detalhes → Instalar assim mesmo**.
3. Em celulares Samsung com **Bloqueador Automático (Auto Blocker)** ativado: vá em **Configurações → Segurança e privacidade → Bloqueador Automático**, desative temporariamente para instalar o `.apk` e pode reativar em seguida.
