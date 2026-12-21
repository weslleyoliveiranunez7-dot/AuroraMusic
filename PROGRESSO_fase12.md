# Fase 12 — Filmes, séries e TV ao vivo (IPTV)

## Feito
- Nova aba "Filmes" (índice 5) com 3 seções: Filmes, Séries, TV ao vivo.
- Login do provedor dentro do app (engrenagem): Xtream Codes (servidor, usuário, senha) ou link de lista M3U. Salvo em SharedPreferences "iptv". O app NÃO traz canais.
- iptv/IptvStore.kt: porte do iptv-uwp-vlc (xtream.js/m3u.js): get_vod_streams, get_series, get_series_info, get_live_streams + categorias; parser M3U (group-title, tvg-logo; /movie/ e /series/ viram filme/série, o resto TV).
- ui/iptv/IptvScreen.kt: busca, chips de categoria, grade de pôsteres 3 colunas, lista de canais, tela de episódios por temporada, player em tela cheia (ExoPlayer, paisagem, controles padrão). Canal .m3u8 que falha tenta .ts. Música é pausada ao abrir.
- Manifest: usesCleartextTraffic (provedores IPTV usam http) e configChanges na MainActivity (girar a tela não recria o app).
- Gradle: media3-exoplayer-hls (libs.versions.toml + app/build.gradle.kts).

## Falta / ideias
- NÃO compilado. Se o build falhar, mandar o log.
- Retomar de onde parou, próximo episódio automático, favoritos, guia de programação (EPG) e catch-up da TV, legendas/áudio extras, canais em modo picture-in-picture.
- ExoPlayer não decodifica alguns formatos de TV (AC3/MPEG-2 interlaçado); se precisar, trocar por LibVLC.

## Arquivos desta etapa (só estes mudaram)
- gradle/libs.versions.toml
- app/build.gradle.kts
- app/src/main/AndroidManifest.xml
- app/src/main/java/com/aurora/music/ui/AuroraApp.kt
- app/src/main/java/com/aurora/music/iptv/IptvStore.kt (novo)
- app/src/main/java/com/aurora/music/ui/iptv/IptvScreen.kt (novo)
- PROGRESSO_fase12.md (novo)
