package app.podiumpodcasts.podium.ui.component.model.list

import app.podiumpodcasts.podium.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.podiumpodcasts.podium.api.db.model.ListModel
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.theme.LocalIsDarkTheme
import app.podiumpodcasts.podium.ui.theme.Typography
import coil3.compose.AsyncImage
import kotlin.math.abs

private data class FolderPocketPalette(
    val backBg: Color,
    val flapTop: Color,
    val flapBottom: Color,
    val flapBorder: Color,
    val iconTint: Color
)

@Composable
private fun rememberFolderPalette(seed: Int, isDark: Boolean): FolderPocketPalette {
    return remember(seed, isDark) {
        val index = abs(seed) % 5
        if (isDark) {
            when (index) {
                0 -> FolderPocketPalette(Color(0xFF3A2420), Color(0xCC5A3830), Color(0xE6482B24), Color(0x40FFB6A3), Color(0xFFFFB6A3))
                1 -> FolderPocketPalette(Color(0xFF382231), Color(0xCC59354D), Color(0xE646283B), Color(0x40F8B4D9), Color(0xFFF8B4D9))
                2 -> FolderPocketPalette(Color(0xFF28253E), Color(0xCC413C64), Color(0xE6332F50), Color(0x40C6BFFF), Color(0xFFC6BFFF))
                3 -> FolderPocketPalette(Color(0xFF1F2F3D), Color(0xCC334D64), Color(0xE6263C50), Color(0x40A7D8FF), Color(0xFFA7D8FF))
                else -> FolderPocketPalette(Color(0xFF1E332B), Color(0xCC305346), Color(0xE6254237), Color(0x40A5E6C9), Color(0xFFA5E6C9))
            }
        } else {
            // Curated translucent candy-pastel folder pockets matching screenshot (peach, blush, lilac, sky, mint)
            when (index) {
                0 -> FolderPocketPalette(Color(0xFFFDE6DE), Color(0xBDFAC9BC), Color(0xEBF7B8A8), Color(0x99FFFFFF), Color(0xFF9C422B))
                1 -> FolderPocketPalette(Color(0xFFFBE2EF), Color(0xBDF8C2DE), Color(0xEBF3AFCF), Color(0x99FFFFFF), Color(0xFF8F3360))
                2 -> FolderPocketPalette(Color(0xFFECE6FD), Color(0xBDD7CAFA), Color(0xEBC9B8F7), Color(0x99FFFFFF), Color(0xFF4F3A9A))
                3 -> FolderPocketPalette(Color(0xFFE0EEFD), Color(0xBDC0DDFA), Color(0xEBACCEF7), Color(0x99FFFFFF), Color(0xFF25568E))
                else -> FolderPocketPalette(Color(0xFFDEF4EA), Color(0xBDB9E8D3), Color(0xEBA4DFC4), Color(0x99FFFFFF), Color(0xFF1D6649))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ListLibraryItem(
    modifier: Modifier = Modifier,
    list: ListModel,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val systemList = list.systemList()
    val title = systemList?.label?.let { stringResource(it) } ?: list.name
    val images = remember(list.imageUrls) {
        list.getImageUrls().filter { it.isNotBlank() }.take(3)
    }
    val palette = rememberFolderPalette(seed = list.id + list.name.hashCode(), isDark = isDark)
    val outerShape = RoundedCornerShape(24.dp)
    val flapShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = 26.dp,
        bottomEnd = 26.dp
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .bouncyClickable(pressedScale = 0.95f, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Frosted Translucent Folder Pocket
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.06f)
                .clip(outerShape)
                .background(palette.backBg)
        ) {
            // Back layer: up to 3 tilted show covers peeking out from inside the folder
            if (images.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.46f)
                        .align(Alignment.TopCenter),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = systemList?.icon ?: Icons.Rounded.FolderOpen,
                        contentDescription = title,
                        tint = palette.iconTint.copy(alpha = 0.72f),
                        modifier = Modifier.size(36.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 12.dp, start = 14.dp, end = 14.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    if (images.size >= 2) {
                        PeekingCover(
                            url = images[1],
                            rotation = -9f,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = 2.dp, y = 8.dp)
                                .size(68.dp)
                        )
                    }
                    if (images.size >= 3) {
                        PeekingCover(
                            url = images[2],
                            rotation = 9f,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-2).dp, y = 10.dp)
                                .size(68.dp)
                        )
                    }
                    PeekingCover(
                        url = images[0],
                        rotation = if (images.size == 1) -2f else 1.5f,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = 2.dp)
                            .size(76.dp)
                    )
                }
            }

            // Front translucent frosted glass pocket flap covering lower 54%
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.54f)
                    .align(Alignment.BottomCenter)
                    .clip(flapShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.flapTop,
                                palette.flapBottom
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = palette.flapBorder,
                        shape = flapShape
                    )
            )
        }

        // Left-aligned Folder Title + Subtitle count (matching screenshot)
        Column(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = Typography.titleMediumEmphasized.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val subtitle = when (list.itemCount) {
                0 -> "Empty folder"
                else -> pluralStringResource(R.plurals.item_count, list.itemCount, list.itemCount)
            }
            Text(
                text = subtitle,
                style = Typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PeekingCover(
    url: String,
    rotation: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .rotate(rotation)
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(16.dp),
                clip = false
            ),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        AsyncImage(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp)),
            model = url,
            contentScale = ContentScale.Crop,
            contentDescription = null
        )
    }
}