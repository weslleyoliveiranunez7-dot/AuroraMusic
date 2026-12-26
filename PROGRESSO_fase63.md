# Fase 63 — Importar playlists e equalizador de 15 bandas

## Feito
- "Importar playlist" (link público do YouTube, até ~100 faixas, ou linhas "Artista - Música").
- Equalizador de 15 bandas (Android 9+; antes disso usa o equalizador comum). Ajuste antigo de 5 bandas é convertido.
- NÃO compilado nem testado.

## Falta do OpenTune
- AutoEq por fone, reconhecer música, Last.fm/ListenBrainz, Subsonic, Android Auto, efeito Liquid Glass completo.

## Arquivos mudados
- ui/ImportarPlaylist.kt (novo)
- ui/AuroraApp.kt
- ui/EqualizerSheet.kt
- playback/AudioSettings.kt
- playback/AudioEffectsEngine.kt
