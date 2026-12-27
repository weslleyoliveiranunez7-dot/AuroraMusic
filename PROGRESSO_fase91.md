# Fase 91 — Modo Disputa

## Feito
- Menu > Com a galera > Modo Disputa (tela cheia, fundo preto, contagem 3-2-1).
- Duas músicas famosas sorteadas (lista em `FAMOSAS`, ui/Disputa.kt), trechos de 7 s alternados.
- 60 s de votação, botão branco em cada música, 1 clique = 1 voto = 1 bonequinho (desenha até 30 por time).
- Foguete: 1 por time por rodada; no fim derruba 1/4 do time rival (mínimo 1 boneco).
- Briga: vence quem tiver mais bonecos depois do foguete; empate vai no sorteio.
- Vencedora no centro com capa, votos e bonecos dançando por 10 s; depois enfrenta uma nova.

## Arquivos
- Novo: app/src/main/java/com/aurora/music/ui/Disputa.kt
- Alterado: app/src/main/java/com/aurora/music/ui/AuroraApp.kt

## Falta
- Compilar (GitHub Actions) e testar no aparelho: ainda não foi feito.
- Possíveis extras: sons de soco/explosão, placar de vitórias seguidas.
