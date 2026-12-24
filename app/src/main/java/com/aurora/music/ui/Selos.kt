package com.aurora.music.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.aurora.music.R

/** Fita no canto de cima da capa. */
@Composable
fun Selo(id: Int, descricao: String, modifier: Modifier = Modifier) =
    Image(painterResource(id), descricao, modifier.size(24.dp, 32.dp))
