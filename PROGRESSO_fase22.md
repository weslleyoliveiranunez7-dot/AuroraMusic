# Fase 22 — Nuvio etapa 8 (servidores e Real-Debrid)

## Feito
- Tela Servidores (ao lado de Baixados): Jellyfin (endereço, usuário e senha), Plex (endereço + código em plex.tv/link) e Real-Debrid (token + colar link direto de hospedagem).
- Navegar nas bibliotecas (pastas, temporadas, episódios) e tocar direto no player.
- Itens de servidor não entram em "continuar assistindo" nem no Trakt/Simkl.
- Perfis e backup incluem os servidores. Código novo todo em um arquivo: Servidores.kt.

## Falta
- Sem pôsteres, busca nem retomar do ponto nos servidores; toca o arquivo original (sem transcodificar), então codec não suportado não toca.
- Debrid: só desbloqueio de link; sem torrent/magnet (fora do plano). Addons com debrid (ex.: com a chave no próprio addon) já funcionam em Fontes.
- NÃO compilado nem testado. Endereços de Jellyfin, Plex e Real-Debrid de memória; se der erro, mandar o log.
- Plano ETAPAS_NUVIO.md concluído.
