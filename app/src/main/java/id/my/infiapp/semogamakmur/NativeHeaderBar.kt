package id.my.infiapp.semogamakmur

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class NativeHeaderState(
    val visible: Boolean = true,
    val title: String = "Semoga Makmur",
    val showBack: Boolean = false,
    val isDark: Boolean = false
)

data class NativeTabItem(
    val label: String,
    val href: String,
    val active: Boolean = false
)

@Composable
fun NativeHeaderBar(
    state: NativeHeaderState,
    onBackClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    if (!state.visible) return
    val bg = if (state.isDark) Color(0xFF0F1D3A) else Color.White
    val fg = if (state.isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val borderCol = if (state.isDark) Color(0xFF1F3157) else Color(0xFFE2E8F0)

    Surface(
        color = bg,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .border(width = 0.5.dp, color = borderCol)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.showBack) {
                IconButton(onClick = onBackClick, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = fg)
                }
            }
            Text(
                text = state.title,
                color = fg,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
            IconButton(onClick = onRefreshClick, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Muat Ulang", tint = fg)
            }
            IconButton(onClick = onSettingsClick, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Rounded.Settings, contentDescription = "Pengaturan", tint = fg)
            }
        }
    }
}

@Composable
fun NativeBottomBar(
    tabs: List<NativeTabItem>,
    isDark: Boolean,
    onTabClick: (NativeTabItem) -> Unit
) {
    if (tabs.isEmpty()) return
    val capsuleBg = if (isDark) Color(0xFF0F1D3A).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.96f)
    val borderCol = if (isDark) Color(0xFF263B6A) else Color(0xFFE2E8F0)
    val activeTextCol = if (isDark) Color(0xFF60A5FA) else Color(0xFF0D52C9)
    val inactiveTextCol = if (isDark) Color.White.copy(alpha = 0.68f) else Color(0xFF5F6F85)
    val activePillBg = if (isDark) Color(0xFF1E3A8A).copy(alpha = 0.55f) else Color(0xFFE0EEFF)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = capsuleBg,
            shape = RoundedCornerShape(32.dp),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, borderCol, RoundedCornerShape(32.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) { onTabClick(tab) }
                            .padding(vertical = 2.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .width(52.dp)
                                .height(30.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (tab.active) activePillBg else Color.Transparent)
                        ) {
                            WebMatchedNavIcon(
                                item = tab,
                                isActive = tab.active,
                                isDark = isDark
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            color = if (tab.active) activeTextCol else inactiveTextCol,
                            fontSize = 10.5.sp,
                            fontWeight = if (tab.active) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WebMatchedNavIcon(
    item: NativeTabItem,
    isActive: Boolean,
    isDark: Boolean
) {
    val primary = when {
        isActive && isDark -> Color(0xFF60A5FA)
        isActive -> Color(0xFF0D52C9)
        isDark -> Color.White.copy(alpha = 0.68f)
        else -> Color(0xFF5F6F85)
    }
    val accent = when {
        isActive && isDark -> Color(0xFF93C5FD)
        isActive -> Color(0xFF8EC5FF)
        isDark -> Color.White.copy(alpha = 0.28f)
        else -> Color(0xFFA8B5C7)
    }
    val cut = if (isDark) Color(0xFF0F1D3A) else Color.White

    val label = item.label.lowercase()
    val href = item.href.lowercase()
    val kind = when {
        label.contains("home") || label.contains("beranda") || href.contains("dashboard") -> "home"
        label.contains("absen") || href.contains("attendance") -> "absen"
        label.contains("dropship") || label.contains("foto") || href.contains("dropship") -> "camera"
        label.contains("scan") || href.contains("scanout") || href.contains("picking") -> "scan"
        label.contains("penawaran") || href.contains("quotation") -> "quotation"
        label == "pos" || label.contains("kasir") || href.endsWith("/pos") || href.contains("/pos?") -> "pos"
        label.contains("barang") || label.contains("item") || href.contains("customer_item_check") -> "items"
        label.contains("profil") || label.contains("akun") || href.contains("profile") -> "profile"
        label.contains("resi") || href.contains("shopee_resi") -> "resi"
        label.contains("penjualan") || href.endsWith("/sales") -> "sales"
        else -> "home"
    }

    Canvas(modifier = Modifier.size(22.dp)) {
        val s = minOf(size.width, size.height) / 24f
        when (kind) {
            "home" -> {
                val house = Path().apply {
                    moveTo(12f * s, 3f * s)
                    lineTo(3f * s, 10.2f * s)
                    lineTo(3f * s, 19.5f * s)
                    quadraticBezierTo(3f * s, 21f * s, 4.5f * s, 21f * s)
                    lineTo(19.5f * s, 21f * s)
                    quadraticBezierTo(21f * s, 21f * s, 21f * s, 19.5f * s)
                    lineTo(21f * s, 10.2f * s)
                    close()
                }
                val door = Path().apply {
                    moveTo(9.5f * s, 21f * s)
                    lineTo(9.5f * s, 14.5f * s)
                    quadraticBezierTo(9.5f * s, 13f * s, 11f * s, 13f * s)
                    lineTo(13f * s, 13f * s)
                    quadraticBezierTo(14.5f * s, 13f * s, 14.5f * s, 14.5f * s)
                    lineTo(14.5f * s, 21f * s)
                    close()
                }
                drawPath(house, primary)
                drawPath(door, accent)
            }

            "absen" -> {
                drawCircle(color = accent, radius = 9f * s, center = Offset(12f * s, 12f * s))
                drawArc(
                    color = primary,
                    startAngle = -90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(3f * s, 3f * s),
                    size = Size(18f * s, 18f * s)
                )
                drawCircle(color = primary, radius = 6f * s, center = Offset(12f * s, 12f * s))
                val hand = Path().apply {
                    moveTo(12f * s, 8f * s)
                    lineTo(12f * s, 12f * s)
                    lineTo(15f * s, 13.8f * s)
                }
                drawPath(hand, cut, style = Stroke(width = 2.0f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            "scan" -> {
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(6.5f * s, 6.5f * s),
                    size = Size(11f * s, 11f * s),
                    cornerRadius = CornerRadius(2.5f * s, 2.5f * s)
                )
                val corners = Path().apply {
                    moveTo(3.5f * s, 8.5f * s); lineTo(3.5f * s, 6f * s)
                    quadraticBezierTo(3.5f * s, 3.5f * s, 6f * s, 3.5f * s); lineTo(8.5f * s, 3.5f * s)

                    moveTo(15.5f * s, 3.5f * s); lineTo(18f * s, 3.5f * s)
                    quadraticBezierTo(20.5f * s, 3.5f * s, 20.5f * s, 6f * s); lineTo(20.5f * s, 8.5f * s)

                    moveTo(20.5f * s, 15.5f * s); lineTo(20.5f * s, 18f * s)
                    quadraticBezierTo(20.5f * s, 20.5f * s, 18f * s, 20.5f * s); lineTo(15.5f * s, 20.5f * s)

                    moveTo(8.5f * s, 20.5f * s); lineTo(6f * s, 20.5f * s)
                    quadraticBezierTo(3.5f * s, 20.5f * s, 3.5f * s, 18f * s); lineTo(3.5f * s, 15.5f * s)
                }
                drawPath(corners, primary, style = Stroke(width = 2.3f * s, cap = StrokeCap.Round))
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(5.5f * s, 11f * s),
                    size = Size(13f * s, 2f * s),
                    cornerRadius = CornerRadius(1f * s, 1f * s)
                )
            }

            "camera" -> {
                val body = Path().apply {
                    moveTo(4f * s, 8.5f * s)
                    quadraticBezierTo(4f * s, 6f * s, 6.5f * s, 6f * s)
                    lineTo(8.2f * s, 6f * s); lineTo(9.6f * s, 4f * s)
                    lineTo(14.4f * s, 4f * s); lineTo(15.8f * s, 6f * s)
                    lineTo(17.5f * s, 6f * s)
                    quadraticBezierTo(20f * s, 6f * s, 20f * s, 8.5f * s)
                    lineTo(20f * s, 17.5f * s)
                    quadraticBezierTo(20f * s, 20f * s, 17.5f * s, 20f * s)
                    lineTo(6.5f * s, 20f * s)
                    quadraticBezierTo(4f * s, 20f * s, 4f * s, 17.5f * s)
                    close()
                }
                drawPath(body, primary)
                drawCircle(color = accent, radius = 4f * s, center = Offset(12f * s, 13f * s))
                drawCircle(color = primary, radius = 1.8f * s, center = Offset(12f * s, 13f * s))
                drawCircle(color = accent, radius = 1f * s, center = Offset(17f * s, 9f * s))
            }

            "quotation" -> {
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(5f * s, 3.5f * s),
                    size = Size(14f * s, 17f * s),
                    cornerRadius = CornerRadius(2.5f * s, 2.5f * s)
                )
                drawRoundRect(color = accent, topLeft = Offset(8.5f * s, 7.5f * s), size = Size(7f * s, 2f * s), cornerRadius = CornerRadius(1f * s, 1f * s))
                drawRoundRect(color = cut, topLeft = Offset(8.5f * s, 11.5f * s), size = Size(7f * s, 2f * s), cornerRadius = CornerRadius(1f * s, 1f * s))
                drawRoundRect(color = accent, topLeft = Offset(8.5f * s, 15.5f * s), size = Size(4.5f * s, 2f * s), cornerRadius = CornerRadius(1f * s, 1f * s))
            }

            "items" -> {
                val topFace = Path().apply {
                    moveTo(12f * s, 3f * s); lineTo(20.2f * s, 7.5f * s)
                    lineTo(12f * s, 12f * s); lineTo(3.8f * s, 7.5f * s); close()
                }
                val leftFace = Path().apply {
                    moveTo(3.8f * s, 7.5f * s); lineTo(12f * s, 12f * s)
                    lineTo(12f * s, 21f * s); lineTo(3.8f * s, 16.5f * s); close()
                }
                val rightFace = Path().apply {
                    moveTo(20.2f * s, 7.5f * s); lineTo(12f * s, 12f * s)
                    lineTo(12f * s, 21f * s); lineTo(20.2f * s, 16.5f * s); close()
                }
                drawPath(topFace, accent)
                drawPath(leftFace, primary)
                drawPath(rightFace, primary.copy(alpha = 0.78f))
            }

            "profile" -> {
                drawCircle(color = accent, radius = 9.5f * s, center = Offset(12f * s, 12f * s))
                drawCircle(color = primary, radius = 3.3f * s, center = Offset(12f * s, 9.4f * s))
                val shoulders = Path().apply {
                    moveTo(6.4f * s, 18.2f * s)
                    cubicTo(7.4f * s, 15.3f * s, 9.5f * s, 14f * s, 12f * s, 14f * s)
                    cubicTo(14.5f * s, 14f * s, 16.6f * s, 15.3f * s, 17.6f * s, 18.2f * s)
                    cubicTo(16.1f * s, 19.6f * s, 14.2f * s, 20.4f * s, 12f * s, 20.4f * s)
                    cubicTo(9.8f * s, 20.4f * s, 7.9f * s, 19.6f * s, 6.4f * s, 18.2f * s)
                    close()
                }
                drawPath(shoulders, primary)
            }

            else -> {
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(5f * s, 3.5f * s),
                    size = Size(14f * s, 17f * s),
                    cornerRadius = CornerRadius(2.5f * s, 2.5f * s)
                )
                drawRoundRect(color = accent, topLeft = Offset(8.5f * s, 8f * s), size = Size(7f * s, 2f * s), cornerRadius = CornerRadius(1f * s, 1f * s))
                drawRoundRect(color = cut, topLeft = Offset(8.5f * s, 12f * s), size = Size(5f * s, 2f * s), cornerRadius = CornerRadius(1f * s, 1f * s))
            }
        }
    }
}
