# Fase 6 — Online (YouTube dentro do app) + Gotham

- Fonte Gotham (res/font) em todo o app via AuroraTheme; Haze 1.7.2.
- Aba "Online": busca, Som/Vídeo, "Só música", "Letra sincronizada" (LRCLIB), Baixadas, Cache.
- online/YouTube.kt: porte do youtube.lua do NewTube (VisionOS → Android VR → iOS). Se o YouTube mudar, ajustar aqui.
- Faixa online = Track com id negativo estável e uri aurora://yt/<id>?s=a|m (a=som, m=som+clipe).
- Cache em camadas: aurora_auto (limite, automático, música inteira ao começar) + aurora_dl (baixadas, nunca apaga sozinho).
- Clipe na tela de descanso: Ajustes da tela de descanso → "Clipe de fundo".
- NÃO compilado ainda. Se o build falhar, mandar o log.
