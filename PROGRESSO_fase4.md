# AURORA MUSIC — PROGRESSO (atualização Fase 4)

## Fase 4 — Tela de descanso / Ambient Display (feita, NÃO compilada ainda)
- Liga sozinha quando o celular é deitado (tela para cima) tocando música; sai ao pegar o celular
  (ou no botão X / voltar — aí só volta a ligar depois de pegar o celular de novo)
- Capa em tela cheia (movimento lento), luzes coloridas girando pela borda, relógio e data
- Animações de letra (todas na fonte Baby Doll): Constelação, Mensagem, Revista, Uma por vez,
  Pôster (nova), Aura (nova) e "Misturar tudo" (troca a cada 2 linhas)
- Toque na tela: controles (play/pause/anterior/próxima, estilo, relógio, luzes, sair); somem sozinhos em 6 s
- Botão ✨ na barra de "Tocando agora": ativar/desativar, relógio, luzes, estilo e "Testar agora"
- Usa as letras da Fase 3 (LRC). Sem tempo por palavra, as palavras são distribuídas dentro da linha.
  Sem letra sincronizada: mostra título e artista grandes (capa e luzes continuam)
- Respeita "remover animações" do Android; conteúdo anda alguns px por minuto (proteção OLED)

## Arquivos
Novos: ambient/AmbientSettings.kt, ambient/AmbientTimeline.kt, ambient/FlatDetector.kt,
ui/ambient/AmbientScreen.kt, ui/ambient/AmbientStyles.kt, ui/ambient/AmbientSettingsDialog.kt,
res/font/baby_doll.ttf, test: ambient/AmbientTimelineTest.kt
Alterados: AuroraApplication.kt, MainActivity.kt, ui/AuroraApp.kt, app/build.gradle.kts (0.5.0-fase4)
Este zip já inclui as Fases 2 e 3 (não compiladas) por cima do que está no GitHub.

## Limites conhecidos
- Só ativa com o app aberto na tela (sensor roda só em primeiro plano, para não gastar bateria)
- Barras da "Aura" são animadas, NÃO reagem ao áudio real (exigiria Visualizer + permissão de microfone)
- Fonte Baby Doll (Denise Bentulan): grátis só para uso pessoal; para publicar o app, pedir licença comercial
- Letras só para músicas da Biblioteca (limite da Fase 3)
