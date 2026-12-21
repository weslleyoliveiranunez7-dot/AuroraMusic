# Fase 11 — Visual novo + Área de Vídeos

## Feito
- Tema (AuroraTheme.kt): fundo azulado mais profundo, cartões/chips novos, `Sp.Line` (contorno fino de luz).
- Barra inferior (AuroraApp.kt): flutuante arredondada, aba selecionada expande com o nome (animação de mola). Nova aba "Vídeos" (índice 4).
- Início (Screens.kt): saudação maior, brilho de fundo maior, atalhos com contorno, títulos de seção com barra em degradê, banner "Área de Vídeos".
- Buscar / Online: campo de busca escuro em pílula (antes branco), chips com contorno, títulos maiores.
- NOVO ui/videos/VideosScreen.kt: busca de vídeos no YouTube (sem filtro "só música"), categorias de todo tipo (Em alta, Música, Games, Filmes e séries, Esportes, Humor, Notícias, Tecnologia, Culinária, Aprender, Podcasts, Relaxar); YouTube.searchVideos mantém o título original, cartão de destaque 16:9, grade em 2 colunas, miniaturas HQ, esqueleto animado ao carregar, cache por categoria. Tocar liga o modo vídeo e abre "Tocando agora".

## Falta / ideias
- NÃO compilado. Se o build falhar, mandar o log.
- Polir NowPlayingScreen e MiniPlayer (mesmo estilo), vídeo em tela cheia/paisagem, histórico de vídeos assistidos, mais categorias.

## Arquivos desta etapa (só estes mudaram)
- app/src/main/java/com/aurora/music/ui/AuroraApp.kt
- app/src/main/java/com/aurora/music/ui/Screens.kt
- app/src/main/java/com/aurora/music/ui/online/OnlineScreen.kt
- app/src/main/java/com/aurora/music/ui/theme/AuroraTheme.kt
- app/src/main/java/com/aurora/music/ui/videos/VideosScreen.kt (novo)
- app/src/main/java/com/aurora/music/online/YouTube.kt (searchVideos)
- PROGRESSO_fase11.md (novo)
