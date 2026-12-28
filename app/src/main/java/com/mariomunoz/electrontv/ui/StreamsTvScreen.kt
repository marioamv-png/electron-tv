package com.mariomunoz.electrontv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mariomunoz.electrontv.ElectronTvViewModel

/**
 * VLC-style Network Stream / Online Radio opener for Smart TV.
 */
@Composable
fun StreamsTvScreen(vm: ElectronTvViewModel, palette: TvThemePalette) {
    val settings by vm.settings.collectAsState()
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }

    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Red / Flujo de Audio (estilo VLC)", color = palette.text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "Reproduce emisoras de radio online o flujos de red (MP3, AAC, M3U8, Icecast) directamente en tu Smart TV.",
            color = palette.textSecondary,
            fontSize = 14.sp
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val tfColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.border,
                focusedTextColor = palette.text,
                unfocusedTextColor = palette.text
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre de la emisora / flujo") },
                    singleLine = true,
                    colors = tfColors,
                    modifier = Modifier.weight(0.4f)
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL del flujo (http:// o https://)") },
                    singleLine = true,
                    colors = tfColors,
                    modifier = Modifier.weight(0.6f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvActionButton("Reproducir flujo ahora", palette, Icons.Filled.PlayArrow, primary = true) {
                    vm.playNetworkStream(name, url)
                }
                TvActionButton("Guardar emisora", palette, Icons.Filled.Add) {
                    vm.saveNetworkStream(name, url)
                    name = ""
                }
            }
        }

        Text("Emisoras y flujos guardados (${settings.savedStreams.size})", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
            items(settings.savedStreams, key = { it.id }) { stream ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surface)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stream.name, color = palette.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(2.dp))
                        Text(stream.url, color = palette.textMuted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TvActionButton("Escuchar", palette, Icons.Filled.Radio, primary = true) {
                        vm.playNetworkStream(stream.name, stream.url)
                    }
                    TvActionButton("", palette, Icons.Filled.Delete) {
                        vm.deleteNetworkStream(stream.id)
                    }
                }
            }
        }
    }
}
