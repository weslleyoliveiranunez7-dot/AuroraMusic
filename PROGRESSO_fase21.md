# Fase 21 — Nuvio etapa 7 (perfis, downloads e backup)

## Feito
- Perfis: cada um com seus addons, biblioteca, contas Trakt/Simkl, chaves e baixados. "Principal" usa os dados de antes.
- Downloads: botão Baixar em cada fonte; tela Baixados (progresso, Assistir offline, Apagar). Usa o gerenciador de downloads do Android.
- Backup: salvar e restaurar um arquivo JSON (addons, biblioteca, assistindo, perfis, contas, chaves).
- Código novo todo em um arquivo: PerfisDownloads.kt.

## Falta
- Não baixa transmissão HLS (.m3u8) nem legendas; episódio seguinte não toca sozinho offline.
- Depois de restaurar um backup é preciso fechar e abrir o app.
- Baixados não entram no backup (são do aparelho).
- NÃO compilado nem testado. Se der erro, mandar o log.
- Próximo: etapa 8 (debrid e servidores, pedem conta própria).
