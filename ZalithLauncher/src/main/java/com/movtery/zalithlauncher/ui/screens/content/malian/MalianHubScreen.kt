/*
 * Malian Launcher — dựa trên ZalithLauncher2 (GPL-3.0)
 * Trung tâm điều khiển "Malian Hub": hero play card aurora + lưới tiện ích nhanh.
 */

package com.movtery.zalithlauncher.ui.screens.content.malian

import android.app.ActivityManager
import android.content.Context
import android.os.StatFs
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.content.elements.VersionIconImage
import com.movtery.zalithlauncher.viewmodel.ScreenBackStackViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Màu aurora đặc trưng của Malian Hub */
private val AuroraGreen = Color(0xFF46E6B0)
private val AuroraCyan = Color(0xFF7BD5F5)
private val AuroraViolet = Color(0xFFC7B9FF)

private data class HubTile(
    val icon: Int,
    val labelRes: Int,
    val tint: Color,
    val onClick: () -> Unit
)

@Composable
fun MalianHubScreen(
    backStackViewModel: ScreenBackStackViewModel,
    onLaunchGame: (Version?) -> Unit,
    onOpenMods: () -> Unit,
    onOpenScreenshots: () -> Unit,
    onOpenWorlds: () -> Unit,
    onOpenVersions: () -> Unit,
    onOpenDownload: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccounts: () -> Unit
) {
    BaseScreen(
        screenKey = NormalNavKey.MalianHub,
        currentKey = backStackViewModel.mainScreen.currentKey
    ) {
        HubContent(
            onLaunchGame = onLaunchGame,
            onOpenMods = onOpenMods,
            onOpenScreenshots = onOpenScreenshots,
            onOpenWorlds = onOpenWorlds,
            onOpenVersions = onOpenVersions,
            onOpenDownload = onOpenDownload,
            onOpenSettings = onOpenSettings,
            onOpenAccounts = onOpenAccounts
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HubContent(
    onLaunchGame: (Version?) -> Unit,
    onOpenMods: () -> Unit,
    onOpenScreenshots: () -> Unit,
    onOpenWorlds: () -> Unit,
    onOpenVersions: () -> Unit,
    onOpenDownload: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccounts: () -> Unit
) {
    val context = LocalContext.current
    val currentVersion by VersionsManager.currentVersion.collectAsStateWithLifecycle()
    val allVersions by VersionsManager.versions.collectAsStateWithLifecycle()
    val currentAccount by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()

    var runtimeCount by remember { mutableStateOf(0) }
    var freeGb by remember { mutableStateOf(0f) }
    var totalRamMb by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            runtimeCount = PathManager.DIR_MULTIRT.listFiles()?.count { it.isDirectory } ?: 0
            freeGb = runCatching {
                StatFs(PathManager.DIR_GAME.path).availableBytes / 1073741824f
            }.getOrDefault(0f)
            totalRamMb = runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val info = ActivityManager.MemoryInfo()
                am.getMemoryInfo(info)
                info.totalMem / 1048576L
            }.getOrDefault(0L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // ── Hero card aurora ─────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF0E3B2E), Color(0xFF123B4A), Color(0xFF2E2172))
                    ),
                    shape = RoundedCornerShape(28.dp)
                )
                .padding(24.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VersionIconImage(
                        version = currentVersion,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            text = "MALIAN HUB",
                            color = AuroraGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 3.sp
                        )
                        Text(
                            text = currentVersion?.getVersionName()
                                ?: stringResource(R.string.malian_hub_select_version),
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = currentAccount?.username
                                ?: stringResource(R.string.malian_hub_account_none),
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { onLaunchGame(currentVersion) },
                        enabled = currentVersion != null && currentVersion!!.isValid(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AuroraGreen,
                            contentColor = Color(0xFF003828)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_play_arrow_filled),
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.malian_hub_play),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                    Button(
                        onClick = onOpenAccounts,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.12f),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text(stringResource(R.string.page_title_account_list))
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // ── Lưới tiện ích ────────────────────────────────────────────────
        Text(
            text = stringResource(R.string.malian_hub_utilities),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(12.dp))

        val tiles = listOf(
            HubTile(R.drawable.ic_extension_outlined, R.string.malian_mods_title, AuroraGreen, onOpenMods),
            HubTile(R.drawable.ic_photo_library_outlined, R.string.malian_shots_title, AuroraCyan, onOpenScreenshots),
            HubTile(R.drawable.ic_box, R.string.malian_worlds_title, AuroraViolet, onOpenWorlds),
            HubTile(R.drawable.ic_videogame_asset_outlined, R.string.page_title_version_list, AuroraGreen, onOpenVersions),
            HubTile(R.drawable.ic_download, R.string.generic_download, AuroraCyan, onOpenDownload),
            HubTile(R.drawable.ic_settings_filled, R.string.generic_setting, AuroraViolet, onOpenSettings)
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            maxItemsInEachRow = 3
        ) {
            tiles.forEach { tile ->
                HubTileCard(tile = tile, modifier = Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(24.dp))

        // ── Trạng thái hệ thống ──────────────────────────────────────────
        Text(
            text = stringResource(R.string.malian_hub_status),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatusChip(
                text = stringResource(R.string.malian_hub_versions_count, allVersions.size),
                modifier = Modifier.weight(1f)
            )
            StatusChip(
                text = stringResource(R.string.malian_hub_runtimes, runtimeCount),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatusChip(
                text = stringResource(R.string.malian_hub_free_space, freeGb),
                modifier = Modifier.weight(1f)
            )
            StatusChip(
                text = "RAM %.1f GB".format(totalRamMb / 1024f),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(28.dp))
        Text(
            text = stringResource(R.string.malian_hub_footer),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun HubTileCard(tile: HubTile, modifier: Modifier = Modifier) {
    Card(
        onClick = tile.onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(tile.tint.copy(alpha = 0.15f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(tile.icon),
                    contentDescription = null,
                    tint = tile.tint,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(tile.labelRes),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun StatusChip(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
    }
}
