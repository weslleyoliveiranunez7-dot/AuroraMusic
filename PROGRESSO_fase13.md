# Fase 13 — Jogos na nuvem (Xbox Cloud Gaming + Better xCloud)

## Feito
- Nova aba "Jogos" (índice 6): tela bonita com botão "Jogar agora", escolha de qualidade (Automática/720p/1080p), controles na tela (Sempre/Automático/Desligado) e dicas (Game Pass, controle Bluetooth, Wi‑Fi 5 GHz).
- ui/cloud/CloudGamesScreen.kt: CloudSettings (prefs "cloud"), CloudGamesScreen e CloudPlayer.
- CloudPlayer: WebView em tela cheia, paisagem, barras do sistema escondidas, tela sempre ligada, música pausada. Abre https://www.xbox.com/play (login Microsoft dentro do WebView, cookies salvos).
- Better xCloud (dist/better-xcloud.user.js, MIT) fica em app/src/main/assets e é injetado antes da página carregar (androidx.webkit DOCUMENT_START_SCRIPT; plano B: onPageStarted). Antes dele roda um prefixo que só ativa em /play e /auth/msa e grava as escolhas (stream.video.resolution, touchController.mode) em localStorage "BetterXcloud".
- Controles: toque (controles nativos do xCloud liberados pelo Better xCloud) e controle físico/Bluetooth (Gamepad API do WebView). Botão "⋯" no canto e tecla Voltar abrem menu: Continuar / Recarregar / Sair.
- Otimização: script lido uma vez (cache), WebView com aceleração por hardware, WebView destruído ao sair, tratamento de crash do renderizador.
- Gradle: androidx.webkit 1.11.0. Barra inferior ficou com 7 abas (ícones 22dp).

## Falta / ideias
- NÃO compilado nem testado em aparelho. Se o build falhar ou o xCloud não abrir, mandar o log/descrição.
- Microfone (chat de voz) está negado; precisa pedir permissão RECORD_AUDIO.
- Vibração do celular e atalho de tela inicial por jogo do Better xCloud Android não foram portados (precisam de ponte AppInterface).
- Pode ser que o botão B do controle acione "Voltar" no Android; se acontecer, interceptar KeyEvent.

## Arquivos desta etapa (só estes mudaram)
- gradle/libs.versions.toml
- app/build.gradle.kts
- app/src/main/java/com/aurora/music/ui/AuroraApp.kt
- app/src/main/java/com/aurora/music/ui/cloud/CloudGamesScreen.kt (novo)
- app/src/main/assets/better-xcloud.user.js (novo)
- app/src/main/assets/LICENSE-better-xcloud.txt (novo)
- PROGRESSO_fase13.md (novo)
