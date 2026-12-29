package id.my.infiapp.semogamakmur

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    val capsuleBg = if (isDark) Color(0xFF0F1D3A) else Color.White
    val borderCol = if (isDark) Color(0xFF1F3157) else Color(0xFFE2E8F0)
    val activeCol = Color(0xFF1977F2)
    val inactiveCol = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = capsuleBg,
            shape = RoundedCornerShape(28.dp),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, borderCol, RoundedCornerShape(28.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val tint = if (tab.active) activeCol else inactiveCol
                    val icon = when {
                        tab.label.contains("home", true) || tab.href.contains("dashboard") -> Icons.Rounded.Home
                        tab.label.contains("absen", true) || tab.href.contains("attendance") -> Icons.Rounded.Schedule
                        tab.label.contains("penawaran", true) || tab.href.contains("quotation") -> Icons.Rounded.Description
                        tab.label.contains("pos", true) || tab.href.endsWith("/pos") -> Icons.Rounded.PointOfSale
                        tab.label.contains("dropship", true) || tab.href.contains("dropship") -> Icons.Rounded.PhotoCamera
                        tab.label.contains("scan", true) || tab.href.contains("scanout") || tab.href.contains("picking") -> Icons.Rounded.QrCodeScanner
                        tab.label.contains("barang", true) || tab.href.contains("item") -> Icons.Rounded.Inventory2
                        tab.label.contains("profil", true) || tab.href.contains("profile") -> Icons.Rounded.Person
                        else -> Icons.Rounded.Apps
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (tab.active) activeCol.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable { onTabClick(tab) }
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                    ) {
                        Icon(icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            color = tint,
                            fontSize = 10.5.sp,
                            fontWeight = if (tab.active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
