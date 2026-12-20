# AURORA MUSIC — PROGRESSO (atualização Fase 3)

## Fase 3 — letras dinâmicas (feita, NÃO compilada ainda)
- Parser LRC (vários tempos por linha, [offset:], tempo por palavra <mm:ss.xx>, texto simples como fallback)
- LyricsEngine: linha/palavra ativa por busca binária; só "acorda" quando pode haver mudança (30–500 ms)
- Tela de letras (botão no canto da barra de progresso da tela Tocando agora):
  linha atual grande, vizinhas apagadas, palavra ativa colorida, toque na linha pula a música até ela,
  ajuste de sincronia ±100 ms por faixa, tamanho do texto A−/A+, respeita "remover animações" do Android
- Fontes (só do usuário): importar .lrc/.txt, colar/editar texto, pasta de letras
  (procura "Título.lrc" / "Artista - Título.lrc" só no nível principal da pasta)
- Cache em filesDir/lyrics/<id>.txt com origem e data em preferências; "Remover letra" não é desfeito pela pasta
- Teste unitário do parser: app/src/test/.../LrcParserTest.kt (não executado; CI só roda assembleDebug)

## Limites conhecidos
- Letras só para músicas da Biblioteca (arquivos avulsos do seletor não têm id)
- Sem busca online (exige provedor licenciado), sem letra embutida na tag do arquivo
- Modos karaokê/cinema/alto contraste ficam para depois

## Próximo: Fase 4 — Ambient Display
