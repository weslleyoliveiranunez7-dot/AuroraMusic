package com.aurora.music.ui.online

import android.view.LayoutInflater
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.aurora.music.R

/** Imagem do clipe. Só um PlayerView por vez é dono da imagem: o que está inativo solta o player. */
@OptIn(UnstableApi::class)
@Composable
fun VideoSurface(player: Player?, active: Boolean, zoom: Boolean, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx -> LayoutInflater.from(ctx).inflate(R.layout.aurora_player_view, null, false) as PlayerView },
        update = { v ->
            v.resizeMode = if (zoom) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
            v.player = if (active) player else null
        },
        onRelease = { v -> v.player = null },
    )
}
