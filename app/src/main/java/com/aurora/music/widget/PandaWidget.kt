package com.aurora.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.aurora.music.MainActivity
import com.aurora.music.R
import com.aurora.music.playback.PlaybackService

/** Widget da tela inicial: título, artista e anterior / play-pause / próxima. */
class PandaWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = build(context)
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val p = PlaybackService.current ?: return
        when (intent.action) {
            ACT_TOGGLE -> if (p.mediaItemCount > 0) { if (p.isPlaying) p.pause() else p.play() }
            ACT_NEXT -> p.seekToNextMediaItem()
            ACT_PREV -> p.seekToPrevious()
        }
    }

    companion object {
        const val ACT_TOGGLE = "com.aurora.music.widget.TOGGLE"
        const val ACT_NEXT = "com.aurora.music.widget.NEXT"
        const val ACT_PREV = "com.aurora.music.widget.PREV"

        @Volatile var title: String = "Panda Music"
        @Volatile var artist: String = ""
        @Volatile var playing: Boolean = false

        fun refresh(context: Context) {
            val m = AppWidgetManager.getInstance(context)
            val ids = m.getAppWidgetIds(ComponentName(context, PandaWidget::class.java))
            if (ids.isEmpty()) return
            val v = build(context)
            ids.forEach { m.updateAppWidget(it, v) }
        }

        private fun action(context: Context, act: String, code: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context, code,
                Intent(context, PandaWidget::class.java).setAction(act),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        private fun build(context: Context): RemoteViews {
            val v = RemoteViews(context.packageName, R.layout.panda_widget)
            v.setTextViewText(R.id.w_title, title)
            v.setTextViewText(R.id.w_artist, artist.ifEmpty { "Toque para abrir" })
            v.setImageViewResource(R.id.w_play, if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play)
            v.setOnClickPendingIntent(R.id.w_play, action(context, ACT_TOGGLE, 1))
            v.setOnClickPendingIntent(R.id.w_next, action(context, ACT_NEXT, 2))
            v.setOnClickPendingIntent(R.id.w_prev, action(context, ACT_PREV, 3))
            v.setOnClickPendingIntent(
                R.id.w_root,
                PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            return v
        }
    }
}
