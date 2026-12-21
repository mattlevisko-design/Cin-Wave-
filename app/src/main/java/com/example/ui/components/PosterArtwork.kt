package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ui.theme.CineOrange
import com.example.ui.theme.CineOrangeDark
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.TextMuted

@Composable
fun resolveBundledPosterRes(posterUrl: String): Int? = when (posterUrl.trim()) {
    "drawable://img_hero_nebula" -> R.drawable.img_hero_nebula
    "drawable://img_poster_action" -> R.drawable.img_poster_action
    "drawable://img_poster_romance" -> R.drawable.img_poster_romance
    "drawable://img_poster_horror" -> R.drawable.img_poster_horror
    else -> null
}

@Composable
fun PosterArtwork(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val bundled = resolveBundledPosterRes(url)
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(ElevatedCard, Color(0xFF121212))
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        when {
            bundled != null -> {
                Image(
                    painter = painterResource(id = bundled),
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = contentScale
                )
            }
            url.isNotBlank() -> {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(url)
                        .crossfade(true)
                        .build(),
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = contentScale,
                    error = painterResource(id = R.drawable.img_hero_nebula),
                    placeholder = painterResource(id = R.drawable.img_hero_nebula)
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = contentDescription,
                    tint = TextMuted,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

/**
 * Exact CinéWave brand mark from reference design:
 * Orange rounded-square play emblem + bold white "Ciné" + bold orange "Wave".
 */
@Composable
fun CineWaveBrandLogo(
    modifier: Modifier = Modifier,
    iconSize: Dp = 30.dp,
    compact: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .clip(RoundedCornerShape((iconSize.value * 0.28f).dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFFFF8C1A), CineOrange, CineOrangeDark)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Logo CinéWave",
                tint = Color.White,
                modifier = Modifier.size(iconSize * 0.68f)
            )
        }
        if (!compact) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            fontSize = 20.sp,
                            letterSpacing = (-0.5).sp
                        )
                    ) { append("Ciné") }
                    withStyle(
                        SpanStyle(
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = CineOrange,
                            fontSize = 20.sp,
                            letterSpacing = (-0.5).sp
                        )
                    ) { append("Wave") }
                },
                style = MaterialTheme.typography.titleLarge
            )
        }
    }
}
