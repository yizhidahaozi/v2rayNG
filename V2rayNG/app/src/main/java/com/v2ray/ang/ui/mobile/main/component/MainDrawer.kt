package com.v2ray.ang.ui.mobile.main.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.remember
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.R
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.MmkvManager.rememberMmkvBool
import java.net.Inet4Address
import java.net.NetworkInterface
import com.v2ray.ang.ui.mobile.compose.BrandCyan
import com.v2ray.ang.ui.mobile.compose.BrandGlow
import com.v2ray.ang.ui.mobile.compose.BrandGradientBrush
import com.v2ray.ang.ui.mobile.compose.BrandHighlight
import com.v2ray.ang.ui.mobile.compose.BrandOrange
import com.v2ray.ang.ui.mobile.compose.MyShapes
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar

enum class MainDestination(@DrawableRes val iconRes: Int, @StringRes val labelRes: Int) {
    Subscriptions(R.drawable.ic_subscriptions_24dp, R.string.title_sub_setting),
    PerAppProxy(R.drawable.ic_per_apps_24dp, R.string.title_pref_per_app_proxy),
    Routing(R.drawable.ic_routing_24dp, R.string.routing_settings_title),
    UserAssets(R.drawable.ic_file_24dp, R.string.title_user_asset_setting),
    Settings(R.drawable.ic_settings_24dp, R.string.title_settings),
    Promotion(R.drawable.ic_promotion_24dp, R.string.title_pref_promotion),
    Logcat(R.drawable.ic_logcat_24dp, R.string.title_logcat),
    CheckUpdate(R.drawable.ic_check_update_24dp, R.string.update_check_for_update),
    BackupRestore(R.drawable.ic_restore_24dp, R.string.title_configuration_backup_restore),
    About(R.drawable.ic_about_24dp, R.string.title_about)
}

internal val primaryDrawerItems = listOf(
    MainDestination.Subscriptions,
    MainDestination.PerAppProxy,
    MainDestination.Routing,
    MainDestination.UserAssets,
    MainDestination.Settings
)

internal val secondaryDrawerItems = listOf(
    MainDestination.Promotion,
    MainDestination.Logcat,
    MainDestination.CheckUpdate,
    MainDestination.BackupRestore,
    MainDestination.About
)

internal val drawerItems = primaryDrawerItems + secondaryDrawerItems

@Composable
fun MainDrawerContent(drawerState: DrawerState, onNavigate: (MainDestination) -> Unit) {
    val drawerScrollState = rememberScrollState()
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    var lanSharing by rememberMmkvBool(AppConfig.PREF_PROXY_SHARING, false)

    ModalDrawerSheet(
        drawerState = drawerState,
        modifier = Modifier.fillMaxWidth(0.78f),
        drawerShape = MyShapes.ExtraLarge,
        drawerContainerColor = colors.surfaceContainerLow
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .verticalScroll(drawerScrollState)
                    .verticalScrollbar(drawerScrollState)
            ) {
                DrawerBrandHeader()
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(BrandGradientBrush)
                )

                Spacer(Modifier.height(12.dp))
                DrawerSectionLabel(R.string.drawer_section_main)
                primaryDrawerItems.forEach { item ->
                    DrawerNavItem(item, onClick = { onNavigate(item) })
                    if (item == MainDestination.PerAppProxy) {
                        DrawerLanSharingItem(
                            checked = lanSharing,
                            onCheckedChange = { newValue ->
                                lanSharing = newValue
                                if (newValue) {
                                    android.widget.Toast.makeText(
                                        context,
                                        context.getString(R.string.toast_warning_pref_proxysharing_short),
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        )
                    }
                }

                DrawerSectionDivider()
                DrawerSectionLabel(R.string.drawer_section_more)
                secondaryDrawerItems.forEach { item ->
                    DrawerNavItem(item, onClick = { onNavigate(item) })
                }

                DrawerFooter()
            }
            // Thin luminous edge along the drawer opening.
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .fillMaxHeight()
                    .width(2.dp)
                    .background(BrandGradientBrush)
            )
        }
    }
}

@Composable
private fun DrawerBrandHeader() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .background(BrandGradientBrush)
    ) {
        // Subtle radial highlight + diagonal grid for a refined tech texture.
        Canvas(Modifier.matchParentSize()) {
            val glowRadius = size.minDimension * 0.72f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        BrandHighlight.copy(alpha = 0.26f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.18f),
                    radius = glowRadius
                ),
                center = Offset(size.width * 0.82f, size.height * 0.18f),
                radius = glowRadius
            )
            val step = 44.dp.toPx()
            for (i in -2..8) {
                val x = i * step
                drawLine(
                    color = BrandHighlight.copy(alpha = 0.09f),
                    start = Offset(x, 0f),
                    end = Offset(x + size.height * 0.55f, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .shadow(
                        elevation = 6.dp,
                        shape = MyShapes.Large,
                        ambientColor = BrandGlow.copy(alpha = 0.35f),
                        spotColor = BrandGlow.copy(alpha = 0.25f)
                    )
                    .clip(MyShapes.Large)
                    .background(Color.White)
            ) {
                Image(
                    painter = painterResource(R.mipmap.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(88.dp).padding(10.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}

@Composable
private fun DrawerSectionLabel(@StringRes labelRes: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(BrandOrange)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
private fun DrawerSectionDivider() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            MaterialTheme.colorScheme.outlineVariant,
                            BrandOrange.copy(alpha = 0.45f)
                        )
                    )
                )
        )
    }
}

@Composable
private fun DrawerNavItem(item: MainDestination, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .clip(MyShapes.Medium)
            .background(colors.surfaceContainer)
            .border(
                BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.4f)),
                MyShapes.Medium
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(MyShapes.Small)
                .background(colors.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(item.iconRes),
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(item.labelRes),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            painter = painterResource(R.drawable.ic_arrow_back_24dp),
            contentDescription = null,
            tint = colors.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer { rotationZ = 180f }
        )
    }
}

private fun localLanAddress(): String? {
    return try {
        val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
        val candidates = mutableListOf<Pair<Int, String>>()
        for (nif in ifaces) {
            if (!nif.isUp || nif.isLoopback) continue
            val name = nif.name.lowercase()
            // Skip VPN/tunnel/cellular virtual interfaces so the drawer shows the real Wi-Fi/LAN IP.
            if (name.startsWith("tun") || name.startsWith("ppp") || name.startsWith("rmnet") ||
                name.startsWith("ccmni") || name.startsWith("clat") || name.startsWith("dummy") ||
                name.startsWith("ipsec") || name.startsWith("wg") || name.startsWith("tap") ||
                name.startsWith("v4-") || name.startsWith("sit") || name.startsWith("p2p")
            ) continue
            val priority = when {
                name.startsWith("wlan") || name.startsWith("wifi") || name.startsWith("swlan") -> 0
                name.startsWith("eth") || name.startsWith("ap") || name.startsWith("softap") ||
                    name.startsWith("br") || name == "rndis0" || name == "usb0" -> 1
                else -> 2
            }
            for (addr in nif.inetAddresses) {
                if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                    val host = addr.hostAddress
                    if (!host.isNullOrBlank()) candidates.add(priority to host)
                }
            }
        }
        candidates.sortedBy { it.first }.firstOrNull()?.second
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun DrawerLanSharingItem(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val port = remember(checked) {
        val configured = MmkvManager.decodeSettingsString(AppConfig.PREF_SOCKS_PORT, "")
        if (!configured.isNullOrBlank()) configured else AppConfig.PORT_SOCKS
    }
    val localAddress = remember(checked) {
        if (checked) localLanAddress()?.let { "$it:$port" } else null
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .clip(MyShapes.Medium)
            .background(colors.surfaceContainer)
            .border(
                BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.4f)),
                MyShapes.Medium
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(MyShapes.Small)
                    .background(colors.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_share_24dp),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.drawer_lan_sharing),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (localAddress == null) {
                    Text(
                        text = stringResource(R.string.title_pref_proxy_sharing_enabled),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
        if (localAddress != null) {
            Text(
                text = stringResource(R.string.drawer_lan_sharing_address, localAddress),
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary,
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("LAN address", localAddress))
                        android.widget.Toast.makeText(
                            context,
                            context.getString(R.string.drawer_lan_address_copied),
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                    .padding(start = 58.dp, end = 12.dp, top = 2.dp, bottom = 10.dp)
            )
        }
    }
}

@Composable
private fun DrawerFooter() {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 20.dp),
        shape = MyShapes.Medium,
        color = colors.surfaceContainer,
        border = BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.4f))
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(BrandCyan)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "v${BuildConfig.VERSION_NAME} · ${BuildConfig.APPLICATION_ID}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.upstream_credit_short),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
