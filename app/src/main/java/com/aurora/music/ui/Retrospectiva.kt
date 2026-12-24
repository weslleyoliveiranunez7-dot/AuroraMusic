package com.aurora.music.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.aurora.music.library.Track
import java.util.Calendar

/** Resumo do mês numa imagem 9:16 para os Stories. [plays] = faixa e horário. */
@Composable
fun Retrospectiva(plays: List<Pair<Long, Long>>, tracks: Map<Long, Track>, onClose: () -> Unit) {
    val context = LocalContext.current
    val start = remember {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
        }.timeInMillis
    }
    val month = plays.filter { it.second >= start }.mapNotNull { tracks[it.first] }
    val songs = month.groupingBy { it.title }.eachCount().entries.sortedByDescending { it.value }.take(5)
    val artists = month.mapNotNull { it.artist }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(5)
    val lines = listOf("Músicas" to songs, "Artistas" to artists)
    AlertDialog(
        onDismissRequest = onClose,
        title = { com.aurora.music.ui.Escurecer(); Text("Seu mês no Panda") },
        text = {
            Text(if (month.isEmpty()) "Ainda não há músicas ouvidas neste mês." else "${month.size} músicas tocadas\n" +
                lines.joinToString("") { (name, list) -> "\n$name\n" + list.joinToString("") { "• ${it.key} (${it.value}x)\n" } })
        },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocus(), enabled = month.isNotEmpty(), onClick = {
                share(context, month.size, lines.map { (n, l) -> n to l.map { it.key } })
            }) { Text("Compartilhar") }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocus(), onClick = onClose) { Text("Fechar") } },
    )
}

private fun share(context: Context, total: Int, lists: List<Pair<String, List<String>>>) {
    if (Build.VERSION.SDK_INT < 29) {
        Toast.makeText(context, "Neste Android, tire um print desta tela", Toast.LENGTH_LONG).show()
        return
    }
    runCatching {
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { drawColor(0xFF14081F.toInt()) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var y = 200f
        fun write(text: String, size: Float, color: Int = -1) {
            paint.textSize = size
            paint.color = color
            paint.typeface = if (size > 50) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            val fit = paint.breakText(text, true, 920f, null)
            canvas.drawText(text.take(fit), 80f, y, paint)
            y += size * 1.6f
        }
        write("Meu mês no Panda", 84f)
        write("$total músicas tocadas", 46f, 0xFFB794F6.toInt())
        lists.forEach { (name, items) ->
            y += 60f
            write(name, 60f, 0xFFB794F6.toInt())
            items.forEachIndexed { i, item -> write("${i + 1}. $item", 46f) }
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "panda-retrospectiva-${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
        context.contentResolver.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Compartilhar"))
    }.onFailure { Toast.makeText(context, "Não consegui criar a imagem", Toast.LENGTH_SHORT).show() }
}
