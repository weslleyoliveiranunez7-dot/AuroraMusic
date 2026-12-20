# AURORA MUSIC — Fase 5 (polimento, visual estilo Spotify)

- Pasta única: na 1ª abertura o usuário escolhe a pasta (SAF, sem permissão de armazenamento). Áudios, .lrc e capas são lidos de dentro dela (subpastas inclusas).
- .lrc com o mesmo nome do áudio (ou "Título"/"Artista - Título") é lido ao vivo; letra editada/importada continua tendo prioridade.
- Índice em cache (library_v2.tsv): abre instantâneo; só arquivos novos/alterados são relidos (3 em paralelo). Capas viram JPEG 800 px locais.
- Visual: fundo #121212, verde #1DB954, abas Início/Buscar/Biblioteca, mini-player com cor da capa, Tocando agora em tela cheia (shuffle/repetir).
- Leveza: removido Haze (blur) e o fundo animado; busca por texto pré-calculado; posição só atualiza tocando.
- Descanso: brilho baixo e saída após 2 min pausado (opção "Economizar bateria"); polling mais leve.
- IDs de faixa agora vêm do documento (FNV-1a): favoritos/playlists antigos (ids do MediaStore) não carregam.
