# AURORA MUSIC — diferença main → spotify

## Novos (3 + este arquivo)
- library/LibraryRepository.kt
- ui/FolderSetup.kt
- ui/Screens.kt
- PROGRESSO_fase5.md

## Modificados (17)
build.gradle.kts, AndroidManifest.xml, AuroraApplication.kt, MainActivity.kt,
AmbientSettings.kt, Track.kt, LyricsStore.kt, PlaybackController.kt, AuroraApp.kt,
Cover.kt, LibraryScreen.kt, NowPlayingScreen.kt, AmbientScreen.kt,
AmbientSettingsDialog.kt, AuroraTheme.kt, themes.xml, libs.versions.toml

## APAGAR no GitHub (não vão no zip)
- app/src/main/java/com/aurora/music/library/MediaStoreRepository.kt
- app/src/main/java/com/aurora/music/ui/glass/Glass.kt (pasta glass inteira)

## O que já foi feito
Fase 5 completa (ver PROGRESSO_fase5.md): pasta única via SAF, visual Spotify,
índice em cache, mini-player, Tocando agora, economia de bateria.

## O que falta
Nada pendente listado no PROGRESSO_fase5.md além de testar no aparelho.
Obs.: favoritos/playlists antigos não carregam (IDs novos).
