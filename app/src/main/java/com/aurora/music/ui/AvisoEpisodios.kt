package com.aurora.music.ui

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aurora.music.MainActivity
import com.aurora.music.R
import com.aurora.music.ui.addons.AddonStore
import com.aurora.music.ui.addons.Ep
import com.aurora.music.ui.addons.LibraryStore
import com.aurora.music.ui.addons.Meta
import com.aurora.music.ui.addons.Profiles
import com.aurora.music.ui.addons.Progress
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Episódios novos das séries da Minha lista (guardado por perfil). */
object Novidade {
    /** Séries com episódio novo que ainda não foram abertas. */
    var series by mutableStateOf<Set<String>>(emptySet())
        private set

    /** Série pedida por um toque na notificação. */
    var abrir by mutableStateOf<Progress?>(null)

    private val trava = Mutex()
    private const val INTERVALO = 3 * 60 * 60 * 1000L

    private fun prefs(c: Context) = c.getSharedPreferences(Profiles.name("episodes"), 0)
    private fun ajustes(c: Context) = c.getSharedPreferences("aviso_episodios", 0)

    fun ligado(c: Context) = ajustes(c).getBoolean("ligado", true)
    fun ligar(c: Context, v: Boolean) = ajustes(c).edit().putBoolean("ligado", v).apply()

    fun carregar(c: Context) {
        Profiles.init(c)
        series = prefs(c).getStringSet("series", emptySet()).orEmpty().toSet()
    }

    /** Ids dos episódios novos de uma série. */
    fun episodios(c: Context, serie: String): Set<String> = prefs(c).getStringSet("novos_$serie", emptySet()).orEmpty().toSet()

    /** A pessoa abriu a série: some o selo e a notificação. */
    fun visto(c: Context, serie: String) {
        series = series - serie
        prefs(c).edit().putStringSet("series", series).remove("novos_$serie").apply()
        c.getSystemService(NotificationManager::class.java).cancel(serie.hashCode())
    }

    /** Só conta o que já estreou; episódio sem data conta como estreado. */
    private fun estreados(eps: List<Ep>): List<Ep> {
        val agora = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())
        return eps.filter { it.season > 0 && it.released.take(19) <= agora }
    }

    /** Marca como já conhecidos os episódios que apareceram na tela. */
    fun registrar(c: Context, serie: String, eps: List<Ep>) {
        val ids = estreados(eps).map { it.id }
        if (ids.isEmpty()) return
        val antigos = prefs(c).getStringSet("vistos_$serie", emptySet()).orEmpty()
        prefs(c).edit().putStringSet("vistos_$serie", antigos + ids).apply()
    }

    /** Confere as séries salvas. Sem [agora], respeita o intervalo. Devolve quantas foram conferidas. */
    suspend fun verificar(c: Context, agora: Boolean = false): Int = trava.withLock {
        Profiles.init(c); AddonStore.init(c); LibraryStore.init(c)
        carregar(c)
        val perfil = Profiles.current
        val p = prefs(c)
        if (!agora && System.currentTimeMillis() - p.getLong("ultima", 0) < INTERVALO) return@withLock 0
        val salvas = LibraryStore.saved.filter { it.type == "series" }
        var conferidas = 0
        for (m in salvas) {
            val info = AddonStore.info(m, fresco = true) ?: continue
            if (Profiles.current != perfil) return@withLock conferidas // trocou de perfil no meio
            val saiu = estreados(info.episodes)
            if (saiu.isEmpty()) continue
            conferidas++
            val vistos = p.getStringSet("vistos_${m.id}", null)
            // primeira vez: só guarda, sem avisar
            val novos = if (vistos == null) emptyList() else saiu.filter { it.id !in vistos }
            val edit = p.edit().putStringSet("vistos_${m.id}", vistos.orEmpty() + saiu.map { it.id })
            if (novos.isNotEmpty()) {
                series = series + m.id
                val todos = episodios(c, m.id) + novos.map { it.id }
                edit.putStringSet("series", series).putStringSet("novos_${m.id}", todos)
                if (ligado(c)) notificar(c, m, novos)
            }
            edit.apply()
        }
        // tirou da Minha lista: tira o selo
        series = series.filter { id -> salvas.any { it.id == id } }.toSet()
        val fim = p.edit().putStringSet("series", series)
        // sem internet não conta como conferido
        if (conferidas > 0) fim.putLong("ultima", System.currentTimeMillis())
        fim.apply()
        conferidas
    }

    private fun notificar(c: Context, m: Meta, novos: List<Ep>) {
        val manager = c.getSystemService(NotificationManager::class.java)
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel("episodios", "Episódios novos", NotificationManager.IMPORTANCE_DEFAULT))
            Notification.Builder(c, "episodios")
        } else @Suppress("DEPRECATION") Notification.Builder(c)
        val abrirApp = Intent(c, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("serie_id", m.id).putExtra("serie_nome", m.name).putExtra("serie_capa", m.poster)
        val ultimo = novos.last()
        val texto = if (novos.size == 1) "Episódio novo: T${ultimo.season}E${ultimo.number} ${ultimo.title}".trim()
        else "${novos.size} episódios novos"
        builder.setContentIntent(PendingIntent.getActivity(c, m.id.hashCode(), abrirApp, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        builder.setSmallIcon(R.drawable.ic_w_play).setContentTitle(m.name).setContentText(texto).setAutoCancel(true)
        runCatching { manager.notify(m.id.hashCode(), builder.build()) }
    }

    /** Lê o pedido que veio da notificação (uma vez só). */
    fun doIntent(intent: Intent?) {
        val id = intent?.getStringExtra("serie_id") ?: return
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val meta = Meta(id, "series", intent.getStringExtra("serie_nome").orEmpty(), intent.getStringExtra("serie_capa").orEmpty())
        intent.removeExtra("serie_id")
        abrir = Progress(meta, "", "", 0, 0)
    }
}

/** Duas vezes por dia, confere se as séries salvas ganharam episódio. */
class AvisoEpisodios : JobService() {
    private var job: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        job = CoroutineScope(Dispatchers.Main).launch {
            runCatching { Novidade.verificar(applicationContext, agora = true) }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        job?.cancel()
        return true
    }

    companion object {
        fun schedule(c: Context) {
            val scheduler = c.getSystemService(JobScheduler::class.java)
            scheduler.cancel(701) // agendamento antigo, que sumia ao reiniciar o aparelho
            if (scheduler.getPendingJob(702) != null) return
            scheduler.schedule(
                JobInfo.Builder(702, ComponentName(c, AvisoEpisodios::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .setPeriodic(12 * 60 * 60 * 1000L).build(),
            )
        }
    }
}
