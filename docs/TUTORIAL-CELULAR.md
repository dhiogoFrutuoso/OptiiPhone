# Tutorial: Como ativar a chave 1-clique e o Modo Power User no Samsung (sem PC)

Para que o **OptiiPhone** consiga ligar e desligar o **Modo Desenvolvedor Samsung**, aplicar **Perfis One UI** e alternar **DNS Privado** com **1 clique**, é necessário conceder a permissão `WRITE_SECURE_SETTINGS` **uma única vez**.

Depois disso, a permissão **permanece ativa mesmo após reiniciar o celular ou desligar o Modo Desenvolvedor** (Modo Banco).

---

## Opção A — Direto no celular Samsung (SEM computador)

Funciona em qualquer Samsung com **Android 11 ou superior** conectado a uma rede Wi-Fi.

### 1. Ative o Modo Desenvolvedor pela primeira vez
1. Abra **Configurações → Sobre o telefone → Informações do software**.
2. Toque **7 vezes seguidas** em **Número de compilação** e confirme seu PIN/senha.

### 2. Instale os aplicativos de pareamento local (Play Store)
- Instale o **Shizuku** (na Google Play Store) e o **aShell** (ou **aShell You** / **LADB**).

### 3. Inicie o Shizuku via Depuração por Wi-Fi
1. Conecte o celular em uma rede **Wi-Fi**.
2. Abra o **Shizuku** e toque em **Emparelhamento (Pairing)**.
3. Toque em **Opções do desenvolvedor** (o Shizuku abre direto a tela certa).
4. Ative **Depuração por Wi-Fi** e toque em cima do texto **Depuração por Wi-Fi**.
5. Toque em **Parear dispositivo com código de pareamento** — aparecerá um código de **6 dígitos**.
6. Desça a barra de notificações do Samsung, toque na notificação do **Shizuku**, digite o código de 6 dígitos e envie.
7. Volte ao **Shizuku** e toque em **Iniciar**. Em segundos ele mostrará *Shizuku está em execução*.

### 4. Execute o comando de 1 linha
1. Abra o **aShell** (autorize o Shizuku quando solicitado).
2. Cole exatamente o comando abaixo e toque em **Executar**:

```bash
pm grant com.optiiphone.app android.permission.WRITE_SECURE_SETTINGS
```

3. Sem mensagens de erro, **pronto!** Volte para o **OptiiPhone** — a chave 1-clique, os 4 Perfis One UI, o Painel Rápido e o Widget AMOLED já estarão liberados.

### 5. (Opcional) Modo Power User na v1.1.0
Se quiser usar também **Limpeza Global de Cache (`pm trim-caches`)**, **Otimização ART (`speed-profile`)**, **`am force-stop` real** e o **Congelador Seguro de Bloatware**:
- Com o Shizuku em execução, abra a aba **Limpeza → Modo Power User** no OptiiPhone e toque em **Autorizar Shizuku**.
- **Dica do Guardião Shizuku:** se o switch *"Desligar Depuração Wi-Fi no Modo Banco"* estiver ligado, o Modo Banco pausa o Shizuku para máxima compatibilidade bancária; para usar recursos Power User depois, basta tocar em *Iniciar* novamente no Shizuku.

---

## Opção B — Pelo computador (cabo USB)

1. Ative **Opções do desenvolvedor → Depuração USB** no Samsung e conecte ao PC via cabo USB (aceite *"Permitir depuração USB"* na tela do celular).
2. No terminal do computador (PowerShell/CMD com `adb`), execute:

```bash
adb shell pm grant com.optiiphone.app android.permission.WRITE_SECURE_SETTINGS
```

3. Desconecte o cabo e abra o **OptiiPhone**.

---

## Instalação fora da Play Store (Play Protect / Bloqueador Automático)

- O **OptiiPhone v1.1.0** tem **zero permissão `INTERNET`** e não declara `BIND_ACCESSIBILITY_SERVICE`, `MANAGE_EXTERNAL_STORAGE`, `QUERY_ALL_PACKAGES`, `WRITE_SETTINGS` nem `SCHEDULE_EXACT_ALARM`.
- Se o Play Protect exibir o aviso padrão de aplicativo desconhecido fora da Play Store, toque em **Mais detalhes → Instalar assim mesmo**.
- Se o Samsung estiver com **Bloqueador Automático (Auto Blocker)** ligado: vá em **Configurações → Segurança e privacidade → Bloqueador Automático**, desative momentaneamente para instalar o `.apk` e reative após a instalação.
