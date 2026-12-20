# AURORA MUSIC — PROGRESSO (atualização Fase 2)

## Fase 2 (feita, NÃO compilada ainda — sem Android SDK no ambiente de desenvolvimento)
- Tocando agora premium: capa grande real (MediaStore), fundo derivado da capa, cor de destaque
  extraída da capa, capa encolhe ao pausar, crossfade ao trocar de faixa, nome do álbum
- Equalizador: botão na barra do topo; 5 bandas + curva, 10 presets, pré-amp (-12..+12 dB),
  liga/desliga; convertido para as bandas reais do aparelho por frequência
- Fade entre faixas (0–10 s) — descida/subida de volume, NÃO é sobreposição
- Pular silêncio (opção)
- Gapless: já é o comportamento padrão do ExoPlayer; nenhum código novo

## Arquivos
Novos: playback/AudioSettings.kt, playback/AudioEffectsEngine.kt, ui/Cover.kt, ui/EqualizerSheet.kt
Alterados: AuroraApplication.kt, playback/PlaybackService.kt, ui/AuroraApp.kt, ui/NowPlayingScreen.kt,
app/build.gradle.kts (versão 0.3.0-fase2)

## Fica para depois
- Crossfade com sobreposição real (precisa de dois players)
- Perfil de equalizador por fone/saída, ReplayGain
- Shuffle/repetir na tela Tocando agora, fila visível
