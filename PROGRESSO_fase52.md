# Fases 52 e 53 — Visual estilo Netflix

## Feito
- 52 (filmes e séries): tela de detalhes com capa maior e título sobre a imagem; abas Episódios / Semelhantes / Trailers; episódios com miniatura, sinopse e barra de progresso.
- 53 (TV IPTV): destaque no topo (filmes e séries), uma fileira por categoria com "Ver tudo", cartões 16:9 para canais, foco para controle remoto, grade que se ajusta à tela.
- NÃO compilado nem testado em aparelho. Se o build falhar, mandar o log do GitHub Actions.

## Arquivos mudados
- app/src/main/java/com/aurora/music/ui/addons/AddonStore.kt
- app/src/main/java/com/aurora/music/ui/addons/AddonsScreen.kt
- app/src/main/java/com/aurora/music/ui/iptv/IptvScreen.kt
- PROGRESSO_fase52.md (novo)

## O que falta (roteiro)
- [ ] 54. Aba "Meu Panda": continuar, minha lista, curtidos e baixados num lugar só
- [ ] 55. Busca estilo Netflix: mais buscados antes de digitar, resultados juntando filmes, séries, vídeos e músicas
- [ ] 56. Player: botões "Pular abertura" e "Próximo episódio" com contagem, lista de episódios dentro do player
- [ ] 57. Aba Vídeos em fileiras com destaque (mesmo padrão da TV)
- [ ] 58. Avisos de episódio novo das séries da Minha lista
- [ ] 59. Acabamento: carregamento com esqueletos, animações de abrir a capa, ajuste de TV

Pendências antigas (fase 47): capas nos jogos rápidos, mapear botões, músicas locais para a TV, fila na TV, legendas, modo offline.
