# Fase 20 — Nuvio etapa 6 (Trakt e Simkl)

## Feito
- Ajustes de Addons: Trakt (Client ID + Secret) e Simkl (Client ID), ligação por código (sem navegador embutido).
- Ao passar de 92% de um filme ou episódio, envia "visto" ao Trakt e ao Simkl (segundo plano, sem repetir).
- Trakt: lê o que já foi visto e mostra ✓ nos episódios e "✓ visto" nos filmes. Simkl: só envia.
- Código novo todo em um arquivo: Sync.kt.

## Falta
- Se estiver sem internet ao terminar, o envio daquele item não é refeito depois.
- Simkl não lê o histórico; sem scrobble ao vivo (só ao concluir).
- NÃO compilado nem testado. Endereços/campos de Trakt e Simkl conferidos de memória; se der erro, mandar o log.
- Próximo: etapa 7 (perfis, downloads e backup).
