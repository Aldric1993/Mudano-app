package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SocialAppEntity

@Composable
fun PlatformBadge(
    badgeLabel: String,
    accentColorHex: Long,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    isWarm: Boolean = false,
) {
    val baseColor = Color(accentColorHex)
    val lighterColor = Color(
        red = (baseColor.red + 0.14f).coerceAtMost(1f),
        green = (baseColor.green + 0.14f).coerceAtMost(1f),
        blue = (baseColor.blue + 0.14f).coerceAtMost(1f),
        alpha = 1f,
    )
    val corner = (size.value * 0.30f).dp
    val fontSize = (size.value * 0.34f).sp

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(corner))
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(lighterColor, baseColor),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = badgeLabel.take(2).uppercase(),
                color = Color.White,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
                maxLines = 1,
            )
        }
        if (isWarm) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiary),
            )
        }
    }
}

@Composable
fun OverlappingBadges(
    apps: List<SocialAppEntity>,
    modifier: Modifier = Modifier,
    badgeSize: Dp = 28.dp,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy((-8).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        apps.take(4).forEach { app ->
            Surface(
                shape = RoundedCornerShape((badgeSize.value * 0.32f).dp),
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface),
                color = Color.Transparent,
            ) {
                PlatformBadge(
                    badgeLabel = app.badgeLabel,
                    accentColorHex = app.accentColorHex,
                    size = badgeSize,
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
