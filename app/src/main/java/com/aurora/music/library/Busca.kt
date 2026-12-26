package com.aurora.music.library

/** Busca tolerante: ignora acento, pontuação e um erro de digitação por palavra. */
fun limpar(s: String): String = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

/** [chave] já deve vir de [limpar]. */
fun combina(chave: String, busca: String): Boolean {
    val q = limpar(busca)
    if (q.isEmpty()) return false
    val palavras = chave.split(' ')
    return q.split(' ').all { p -> chave.contains(p) || (p.length >= 4 && palavras.any { quase(it, p) }) }
}

// compara com o começo da palavra: 1 letra trocada, sobrando, faltando ou invertida
private fun quase(palavra: String, p: String): Boolean = (p.length - 1..p.length + 1).any { n ->
    if (n > palavra.length) return@any false
    val a = palavra.take(n)
    var i = 0
    while (i < a.length && i < p.length && a[i] == p[i]) i++
    a.drop(i + 1) == p.drop(i + 1) || a.drop(i) == p.drop(i + 1) || a.drop(i + 1) == p.drop(i) ||
        (i + 1 < a.length && i + 1 < p.length && a[i] == p[i + 1] && a[i + 1] == p[i] && a.drop(i + 2) == p.drop(i + 2))
}
