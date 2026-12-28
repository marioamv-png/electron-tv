package com.mariomunoz.electrontv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mariomunoz.electrontv.data.TvTrack
import com.mariomunoz.electrontv.data.formatMs

data class TvThemePalette(
    val id: String,
    val name: String,
    val bg: Color,
    val surface: Color,
    val elevated: Color,
    val accent: Color,
    val accentSecondary: Color,
    val text: Color = Color(0xFFF5F7FB),
    val textSecondary: Color = Color(0xFFB4BCCB),
    val textMuted: Color = Color(0xFF7A8499),
    val border: Color = Color(0x22FFFFFF)
)

val TV_THEMES = listOf(
    TvThemePalette("dopamine", "Dopamine", Color(0xFF101217), Color(0xFF161922), Color(0xFF202534), Color(0xFFFF3E88), Color(0xFF3B82F6)),
    TvThemePalette("zune", "Zune", Color(0xFF131010), Color(0xFF1C1717), Color(0xFF292121), Color(0xFFF97316), Color(0xFFEC4899)),
    TvThemePalette("beats", "Beats", Color(0xFF0D0D0F), Color(0xFF151518), Color(0xFF222229), Color(0xFFEF4444), Color(0xFFF43F5E)),
    TvThemePalette("manjaro", "Manjaro", Color(0xFF0F1615), Color(0xFF15201E), Color(0xFF20302D), Color(0xFF10B981), Color(0xFF14B8A6)),
    TvThemePalette("nord", "Nord", Color(0xFF242933), Color(0xFF2E3440), Color(0xFF3B4252), Color(0xFF88C0D0), Color(0xFF81A1C1)),
    TvThemePalette("dracula", "Dracula", Color(0xFF1C1D28), Color(0xFF282A36), Color(0xFF36394A), Color(0xFFBD93F9), Color(0xFFFF79C6)),
    TvThemePalette("catppuccin", "Catppuccin", Color(0xFF181825), Color(0xFF1E1E2E), Color(0xFF2C2D42), Color(0xFFF5C2E7), Color(0xFFCBA6F7)),
    TvThemePalette("fluent", "Windows 11 Fluent", Color(0xFF171717), Color(0xFF202020), Color(0xFF2E2E2E), Color(0xFF0078D4), Color(0xFF60CDFF))
)

fun themeById(id: String): TvThemePalette = TV_THEMES.firstOrNull { it.id == id } ?: TV_THEMES.first()

@Composable
fun TvActionButton(
    text: String,
    palette: TvThemePalette,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "btnScale")
    val bgColor = when {
        focused && primary -> palette.accent
        focused -> palette.elevated
        primary -> palette.accent.copy(alpha = 0.88f)
        selected -> palette.accent.copy(alpha = 0.22f)
        else -> palette.elevated
    }
    val borderColor = if (focused) Color.White else if (selected) palette.accent else palette.border

    Row(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(BorderStroke(if (focused) 2.dp else 1.dp, borderColor), RoundedCornerShape(10.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (primary || focused) Color.White else if (selected) palette.accent else palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            if (text.isNotEmpty()) Spacer(Modifier.width(8.dp))
        }
        if (text.isNotEmpty()) {
            Text(
                text = text,
                color = if (primary || focused) Color.White else if (selected) palette.accent else palette.text,
                fontSize = 14.sp,
                fontWeight = if (primary || focused || selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TvAlbumArt(
    uri: String?,
    palette: TvThemePalette,
    size: Dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(listOf(palette.elevated, palette.surface))
            )
            .border(1.dp, palette.border, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Album,
            contentDescription = null,
            tint = palette.textMuted.copy(alpha = 0.5f),
            modifier = Modifier.size(size * 0.42f)
        )
        if (!uri.isNullOrBlank()) {
            AsyncImage(
                model = uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun TvTrackRow(
    track: TvTrack,
    index: Int,
    isCurrent: Boolean,
    isPlaying: Boolean,
    palette: TvThemePalette,
    onClick: () -> Unit,
    onLoveClick: (() -> Unit)? = null
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.015f else 1f, label = "rowScale")
    val bg = when {
        focused -> palette.accent.copy(alpha = 0.28f)
        isCurrent -> palette.accent.copy(alpha = 0.16f)
        else -> palette.surface.copy(alpha = 0.7f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) palette.accent else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.width(34.dp), contentAlignment = Alignment.Center) {
            if (isCurrent && isPlaying) {
                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
            } else {
                Text(
                    text = "${if (track.trackNumber > 0) track.trackNumber else index + 1}",
                    color = if (isCurrent) palette.accent else palette.textMuted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        TvAlbumArt(uri = track.albumArtUri, palette = palette, size = 44.dp, cornerRadius = 8.dp)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isCurrent || focused) Color.White else palette.text,
                fontSize = 16.sp,
                fontWeight = if (isCurrent || focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${track.artist} · ${track.album}",
                color = palette.textSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (track.rating > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 10.dp)) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(3.dp))
                Text("${track.rating}", color = palette.textSecondary, fontSize = 13.sp)
            }
        }
        if (onLoveClick != null) {
            Icon(
                imageVector = if (track.love == 1) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = "Favorita",
                tint = if (track.love == 1) palette.accent else palette.textMuted,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(onClick = onLoveClick)
            )
            Spacer(Modifier.width(14.dp))
        }
        Text(
            text = track.codec,
            color = palette.textMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(palette.elevated)
                .padding(horizontal = 7.dp, vertical = 3.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = formatMs(track.durationMs),
            color = palette.textSecondary,
            fontSize = 14.sp,
            modifier = Modifier.width(52.dp)
        )
    }
}
