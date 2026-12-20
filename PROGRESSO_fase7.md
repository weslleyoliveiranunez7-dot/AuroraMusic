# Fase 7 — Playlists inteligentes

- smart/SmartPlaylists.kt: gera as listas na hora (nada novo salvo): Mix do dia (muda por dia; curtidas e mais ouvidas pesam mais),
  Mais tocadas, Redescobrir (curtidas/queridinhas sem tocar há 30+ dias), Nunca tocadas, Novidades (arquivos mais recentes),
  Até 3 minutos, 6 minutos ou mais, Mix dos 3 artistas mais ouvidos. Só aparece lista com 3+ músicas.
- Início: seção "Playlists inteligentes". Biblioteca: aba "Inteligentes". Dentro da lista: botão salvar vira playlist normal.
- Histórico agora guarda até 5000 reproduções (antes 500) para contar "mais tocadas"; HistoryDao.observeAll.
- Track.addedAt = data de modificação do arquivo (para "Novidades").
- NÃO compilado ainda. Se o build falhar, mandar o log.

## Fase 8 — Humor e gêneros (nas playlists inteligentes)
- UM arquivo novo: smart/SmartMoods.kt (regras de humor + gêneros + tabela ID3). Regra de trabalho: arquivos novos de cada entrega vêm juntos num só.
- Gêneros: lidos da tag do arquivo (Track.genre). Top 10 gêneros da pasta com 3+ músicas; "Rock/Pop" separa, "(13)" vira nome, "Hip-Hop"="hip hop".
- Humores (estimados pela tag de gênero + palavras do título/álbum, sem analisar o áudio): Para animar, Para relaxar, Para focar, Romântico, Festa, Saudade e nostalgia.
- Cache da biblioteca ganhou a coluna de gênero: na primeira abertura as tags são relidas uma vez (barra fina de progresso no topo).
- NÃO compilado ainda. Se o build falhar, mandar o log.

## Fase 9 — Playlists inteligentes ONLINE (YouTube)
- UM arquivo novo: online/OnlineSmart.kt (regras, cache, link de playlist e a tela). Aba nova em Online: "Inteligentes".
- Humor (8) e gêneros (19): o app procura playlists do YouTube para o tema (filtro "Playlists" da busca), abre as 3 melhores e junta as faixas; se vier pouco, completa com busca comum.
- "Baseado no que você ouviu": Mix automático do YouTube (RD) a partir das 3 últimas músicas online tocadas.
- "Suas playlists do YouTube": cole o link (…?list=PL…) e ela fica salva no app (só playlists públicas).
- YouTube.kt: novas chamadas searchPlaylists / playlist (browse) / mix (next). Se o YouTube mudar o formato, ajustar lá.
- As playlists inteligentes locais (Fase 7/8) continuam na Biblioteca.
- NÃO compilado nem testado contra o YouTube. Se algo falhar, mandar o log/descrição.

## Fase 10 — Meu Top 50 + post semanal com mini show
- UM arquivo novo: ui/MeuTop50.kt (ranking, post da semana, mini show, telas).
- Início: cartão "Meu Top 50" e, quando existe, o post "Seu top 5 da semana" (selo NOVO até assistir).
- Meu Top 50: as 50 mais tocadas (histórico, local + online), tocar/aleatório, lista dos minis shows anteriores.
- Post semanal: a semana vai de segunda a domingo; na primeira vez que o app abre na semana com 3+ músicas tocadas nos últimos 7 dias, o top 5 é congelado e vira o post (fica salvo para rever).
- Mini show: abertura → 5º → 4º → 3º → 2º → 1º → resumo. Cada parte aparece devagar (número, capa, nome, quantas vezes); o 1º fica mais tempo. Toque à direita pula, à esquerda volta.
- NÃO compilado ainda. Se o build falhar, mandar o log.
