/*
 * Malian Launcher — dựa trên ZalithLauncher2 (GPL-3.0)
 * Bộ tiện ích Malian Hub: Kho Mods, Thư viện ảnh, Quản lý Thế giới (sao lưu/khôi phục).
 */

package com.movtery.zalithlauncher.ui.screens.content.malian

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.github.steveice10.opennbt.NBTIO
import com.github.steveice10.opennbt.tag.builtin.CompoundTag
import com.github.steveice10.opennbt.tag.builtin.StringTag
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.viewmodel.ScreenBackStackViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ═══════════════════════════ Kho Mods ═══════════════════════════

private data class ModEntry(
    val file: File,
    val name: String,
    val enabled: Boolean,
    val sizeMb: Float
)

private fun loadMods(version: Version?): List<ModEntry>? {
    version ?: return null
    val dir = File(version.getGameDir(), "mods")
    if (!dir.isDirectory) return emptyList()
    return dir.listFiles()
        ?.filter { it.isFile && (it.name.endsWith(".jar") || it.name.endsWith(".jar.disabled")) }
        ?.sortedBy { it.name.lowercase() }
        ?.map {
            ModEntry(
                file = it,
                name = it.name.removeSuffix(".disabled").removeSuffix(".jar"),
                enabled = it.name.endsWith(".jar"),
                sizeMb = it.length() / 1048576f
            )
        }
}

@Composable
fun MalianModsScreen(backStackViewModel: ScreenBackStackViewModel) {
    BaseScreen(
        screenKey = NormalNavKey.MalianMods,
        currentKey = backStackViewModel.mainScreen.currentKey
    ) { isVisible ->
        AnimatedVisibility(visible = isVisible, enter = fadeIn(), exit = fadeOut()) {
            ModsContent()
        }
    }
}

@Composable
private fun ModsContent() {
    val currentVersion by VersionsManager.currentVersion.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    var mods by remember { mutableStateOf<List<ModEntry>?>(null) }
    var pendingDelete by remember { mutableStateOf<ModEntry?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(currentVersion, refresh) {
        mods = withContext(Dispatchers.IO) { loadMods(currentVersion) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.malian_mods_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                mods?.let { list ->
                    Text(
                        text = stringResource(
                            R.string.malian_mods_enabled,
                            list.count { it.enabled }, list.size
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(onClick = { refresh++ }) {
                Icon(painterResource(R.drawable.ic_refresh), contentDescription = null)
            }
        }

        Spacer(Modifier.height(8.dp))

        when {
            mods == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            mods!!.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.malian_mods_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(mods!!) { mod ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_extension_outlined),
                                contentDescription = null,
                                tint = if (mod.enabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = mod.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "%.1f MB".format(mod.sizeMb),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = mod.enabled,
                                onCheckedChange = {
                                    scope.launch(Dispatchers.IO) {
                                        val target = if (mod.enabled) {
                                            File(mod.file.parentFile, mod.file.name + ".disabled")
                                        } else {
                                            File(mod.file.parentFile, mod.file.name.removeSuffix(".disabled"))
                                        }
                                        mod.file.renameTo(target)
                                        refresh++
                                    }
                                }
                            )
                            IconButton(onClick = { pendingDelete = mod }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_delete_outlined),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { mod ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.malian_delete)) },
            text = { Text(mod.name) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    scope.launch(Dispatchers.IO) {
                        mod.file.delete()
                        refresh++
                    }
                }) { Text(stringResource(R.string.malian_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.malian_cancel))
                }
            }
        )
    }
}

// ═══════════════════════════ Thư viện ảnh ═══════════════════════════

@Composable
fun MalianScreenshotsScreen(backStackViewModel: ScreenBackStackViewModel) {
    BaseScreen(
        screenKey = NormalNavKey.MalianScreenshots,
        currentKey = backStackViewModel.mainScreen.currentKey
    ) { isVisible ->
        AnimatedVisibility(visible = isVisible, enter = fadeIn(), exit = fadeOut()) {
            ScreenshotsContent()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScreenshotsContent() {
    val context = LocalContext.current
    val currentVersion by VersionsManager.currentVersion.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    var shots by remember { mutableStateOf<List<File>?>(null) }
    var preview by remember { mutableStateOf<File?>(null) }
    var pendingDelete by remember { mutableStateOf<File?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(currentVersion, refresh) {
        shots = withContext(Dispatchers.IO) {
            val dir = currentVersion?.getGameDir()?.let { File(it, "screenshots") }
            dir?.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".png", true) }
                ?.sortedByDescending { it.lastModified() }
        }
    }

    when {
        shots == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        shots!!.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.malian_shots_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        else -> LazyVerticalGrid(
            columns = GridCells.Adaptive(140.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(shots!!) { file ->
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(file)
                        .crossfade(true)
                        .build(),
                    contentDescription = file.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = { preview = file },
                            onLongClick = { pendingDelete = file }
                        )
                )
            }
        }
    }

    // Xem ảnh toàn màn hình
    preview?.let { file ->
        Dialog(onDismissRequest = { preview = null }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(file).crossfade(true).build(),
                    contentDescription = file.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                )
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }

    pendingDelete?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.malian_delete)) },
            text = { Text(file.name) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    scope.launch(Dispatchers.IO) {
                        file.delete()
                        refresh++
                    }
                }) { Text(stringResource(R.string.malian_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.malian_cancel))
                }
            }
        )
    }
}

// ═══════════════════════════ Thế giới (sao lưu / khôi phục) ═══════════════════════════

private data class WorldEntry(
    val dir: File,
    val name: String,
    val sizeMb: Float,
    val lastModified: Long,
    val icon: File?
)

private fun readWorldName(levelDat: File): String? = runCatching {
    val root = NBTIO.readFile(levelDat)
    val data = root.value["Data"] as? CompoundTag
    (data?.value?.get("LevelName") as? StringTag)?.value
}.getOrNull()

private fun loadWorlds(version: Version?): List<WorldEntry>? {
    version ?: return null
    val saves = File(version.getGameDir(), "saves")
    if (!saves.isDirectory) return emptyList()
    return saves.listFiles()
        ?.filter { it.isDirectory && File(it, "level.dat").isFile }
        ?.sortedByDescending { it.lastModified() }
        ?.map { dir ->
            val icon = File(dir, "icon.png").takeIf { it.isFile }
            val size = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            WorldEntry(
                dir = dir,
                name = readWorldName(File(dir, "level.dat")) ?: dir.name,
                sizeMb = size / 1048576f,
                lastModified = dir.lastModified(),
                icon = icon
            )
        }
}

@Composable
fun MalianWorldsScreen(backStackViewModel: ScreenBackStackViewModel) {
    BaseScreen(
        screenKey = NormalNavKey.MalianWorlds,
        currentKey = backStackViewModel.mainScreen.currentKey
    ) { isVisible ->
        AnimatedVisibility(visible = isVisible, enter = fadeIn(), exit = fadeOut()) {
            WorldsContent()
        }
    }
}

@Composable
private fun WorldsContent() {
    val context = LocalContext.current
    val currentVersion by VersionsManager.currentVersion.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    var worlds by remember { mutableStateOf<List<WorldEntry>?>(null) }
    var backups by remember { mutableStateOf<List<File>>(emptyList()) }
    var busy by remember { mutableStateOf<String?>(null) }
    var pendingDeleteWorld by remember { mutableStateOf<WorldEntry?>(null) }
    var pendingDeleteBackup by remember { mutableStateOf<File?>(null) }
    var pendingRestore by remember { mutableStateOf<File?>(null) }
    val scope = rememberCoroutineScope()
    val timeFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    val backupsDir = remember(currentVersion) {
        currentVersion?.getGameDir()?.let { File(it, "backups") }
    }

    LaunchedEffect(currentVersion, refresh) {
        withContext(Dispatchers.IO) {
            worlds = loadWorlds(currentVersion)
            backups = backupsDir?.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".zip") }
                ?.sortedByDescending { it.lastModified() }
                ?: emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        if (busy != null) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
                text = busy!!,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text(
                    text = stringResource(R.string.malian_worlds_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
            if (worlds != null && worlds!!.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.malian_worlds_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(worlds ?: emptyList()) { world ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (world.icon != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(context).data(world.icon).build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.ic_box),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = world.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "%.1f MB • %s".format(
                                    world.sizeMb, timeFormat.format(Date(world.lastModified))
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            enabled = busy == null,
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    busy = "Đang sao lưu ${world.name}..."
                                    runCatching {
                                        val outDir = backupsDir!!.apply { mkdirs() }
                                        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
                                            .format(Date())
                                        ZipFile(File(outDir, "${world.dir.name}-$stamp.zip"))
                                            .addFolder(world.dir)
                                    }
                                    busy = null
                                    refresh++
                                }
                            }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_folder_zip_filled),
                                contentDescription = stringResource(R.string.malian_worlds_backup),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            enabled = busy == null,
                            onClick = { pendingDeleteWorld = world }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete_outlined),
                                contentDescription = stringResource(R.string.malian_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // ── Bản sao lưu ──
            if (backups.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.malian_worlds_backups),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                    )
                }
                items(backups) { zip ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_folder_zip_outlined),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = zip.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "%.1f MB".format(zip.length() / 1048576f),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                enabled = busy == null,
                                onClick = { pendingRestore = zip }
                            ) { Text(stringResource(R.string.malian_worlds_restore)) }
                            IconButton(
                                enabled = busy == null,
                                onClick = { pendingDeleteBackup = zip }
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_delete_outlined),
                                    contentDescription = stringResource(R.string.malian_delete),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteWorld?.let { world ->
        AlertDialog(
            onDismissRequest = { pendingDeleteWorld = null },
            title = { Text(stringResource(R.string.malian_delete)) },
            text = { Text(world.name) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteWorld = null
                    scope.launch(Dispatchers.IO) {
                        busy = "Đang xóa ${world.name}..."
                        world.dir.deleteRecursively()
                        busy = null
                        refresh++
                    }
                }) { Text(stringResource(R.string.malian_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteWorld = null }) {
                    Text(stringResource(R.string.malian_cancel))
                }
            }
        )
    }

    pendingDeleteBackup?.let { zip ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBackup = null },
            title = { Text(stringResource(R.string.malian_delete)) },
            text = { Text(zip.name) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteBackup = null
                    scope.launch(Dispatchers.IO) {
                        zip.delete()
                        refresh++
                    }
                }) { Text(stringResource(R.string.malian_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBackup = null }) {
                    Text(stringResource(R.string.malian_cancel))
                }
            }
        )
    }

    pendingRestore?.let { zip ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(stringResource(R.string.malian_worlds_restore)) },
            text = { Text(zip.name) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    scope.launch(Dispatchers.IO) {
                        busy = "Đang khôi phục ${zip.name}..."
                        runCatching {
                            val saves = File(currentVersion!!.getGameDir(), "saves")
                            ZipFile(zip).extractAll(saves.absolutePath)
                        }
                        busy = null
                        refresh++
                    }
                }) { Text(stringResource(R.string.malian_worlds_restore)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) {
                    Text(stringResource(R.string.malian_cancel))
                }
            }
        )
    }
}
