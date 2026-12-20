# AURORA MUSIC — PROGRESSO (atualização 1B)

## Correção de crash
- MediaStore: removido "COLLATE LOCALIZED" (Android 10+ rejeitava e derrubava o app); ordenação agora em Kotlin; consulta protegida por try/catch
- CrashLogger + CrashScreen: se o app fechar, a próxima abertura mostra o erro com botão "Copiar erro"

## Fase 1B (feita, NÃO compilada ainda)
- Room: favoritos, histórico, playlists, fila persistente e posição (retoma pausado ao reabrir)
- Serviço salva fila/posição e registra histórico
- Temporizador de sono (15/30/45/60 min), roda no serviço
- Abas: Início, Biblioteca, Favoritos, Playlists, Histórico (Buscar/Perfil trocadas)
- Busca nas abas de lista; toque longo: adicionar à playlist / remover da playlist

## Próximo
- Fase 2: Tela Tocando agora premium (capa grande dominante), equalizador, gapless/crossfade
