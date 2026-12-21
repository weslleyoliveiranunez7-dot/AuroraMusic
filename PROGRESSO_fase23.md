# Fase 23 — Modo TV box (horizontal, leve)

## Feito
- Mesmo APK para celular e TV box (o workflow do GitHub continua igual). Em TV/box sem toque o app entra sozinho no modo TV.
- Modo TV: trava na horizontal, menu lateral fixo (sem animação), foco do controle remoto com borda branca, pôsteres maiores por padrão.
- Ajustes → "Modo TV": Automático, Ligado ou Desligado (para box que se diz celular).
- Manifesto: ícone no launcher de Android TV (banner), toque e leanback não exigidos.

## Falta
- Telas antigas (Início, Biblioteca, Tela cheia, Jogos) não foram refeitas para controle remoto; só têm o foco padrão do Android.
- Sem otimização nas partes do projeto que não estavam no zip (efeitos/blur, tela de descanso).
- NÃO compilado nem testado em box real. Se der erro, mandar o log.

## Dois APKs no GitHub (fase 23b)
- build.gradle.kts: versões "phone" e "tv" (a TV tem id com final .tv, abre já no modo TV). Release assinada com a chave de debug (instala direto).
- .github/workflows/build-apks.yml: gera os dois e publica em Actions → Artifacts: Panda-Music-celular e Panda-Music-TV.
- Se já existir outro workflow no repositório, apague-o ou renomeie para não rodar em dobro. Precisa do gradlew no repositório.

## Addons padrão (fase 23c)
- Já vêm instalados: Cinemeta e o TMDB (catálogos e informações). Instalados uma vez por perfil; se remover, não voltam.
- Outros addons de vídeo: instale em Filmes → Addons → Instalar addon, colando o link do manifest.json.

## Home dos Filmes (fase 23d)
- Destaque no topo (imagem de fundo, nota, gêneros, sinopse); borda de foco nos pôsteres para o controle remoto.
- Addons sempre à mão: botão verde "+ Addons" no topo e "Adicionar ou remover addons" no fim da tela.
