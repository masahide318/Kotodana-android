package dev.kotodana.android.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.kotodana.android.KotodanaApp
import dev.kotodana.android.data.ClipItem
import dev.kotodana.android.data.SearchMatcher
import dev.kotodana.android.data.Snippet
import dev.kotodana.android.data.SnippetFolder
import dev.kotodana.android.service.ClipboardMonitorService
import dev.kotodana.android.service.PermissionHelper
import dev.kotodana.android.ui.theme.FolderPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MainTab(val label: String) {
    Snippets("スニペット"),
    History("履歴"),
    Settings("設定")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val app = KotodanaApp.instance
    val repository = app.repository
    val prefs = app.prefs

    val history by repository.history.collectAsState()
    val folders by repository.folders.collectAsState()
    val snippets by repository.snippets.collectAsState()
    val settings by prefs.settings.collectAsState()

    var currentTab by remember { mutableStateOf(MainTab.Snippets) }
    var selectedFolderId by remember(folders) {
        mutableStateOf(folders.firstOrNull()?.id.orEmpty())
    }
    if (folders.none { it.id == selectedFolderId } && folders.isNotEmpty()) {
        selectedFolderId = folders.first().id
    }

    var editingSnippet by remember { mutableStateOf<Snippet?>(null) }
    var creatingSnippet by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<SnippetFolder?>(null) }
    var creatingFolder by remember { mutableStateOf(false) }
    var deletingSnippet by remember { mutableStateOf<Snippet?>(null) }
    var deletingFolder by remember { mutableStateOf<SnippetFolder?>(null) }
    var confirmingClearHistory by remember { mutableStateOf(false) }

    // 権限状態の再取得トリガー
    var permissionTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permissionTick++
        if (settings.monitorEnabled) {
            ClipboardMonitorService.start(context)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Kotodana",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    TextButton(
                        onClick = {
                            if (PermissionHelper.canDrawOverlays(context)) {
                                ClipboardMonitorService.start(
                                    context,
                                    ClipboardMonitorService.ACTION_OPEN_SHELF
                                )
                            } else {
                                Toast.makeText(
                                    context,
                                    "設定タブから「他のアプリの上に表示」を許可してください",
                                    Toast.LENGTH_SHORT
                                ).show()
                                currentTab = MainTab.Settings
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Layers,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("シェルフを開く")
                    }
                }
            )
        },
        floatingActionButton = {
            if (currentTab == MainTab.Snippets) {
                FloatingActionButton(
                    onClick = { creatingSnippet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "スニペットを追加")
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = currentTab == MainTab.Snippets,
                    onClick = { currentTab = MainTab.Snippets },
                    icon = { Icon(Icons.Outlined.Bookmarks, contentDescription = null) },
                    label = { Text(MainTab.Snippets.label) }
                )
                NavigationBarItem(
                    selected = currentTab == MainTab.History,
                    onClick = { currentTab = MainTab.History },
                    icon = { Icon(Icons.Outlined.History, contentDescription = null) },
                    label = { Text(MainTab.History.label) }
                )
                NavigationBarItem(
                    selected = currentTab == MainTab.Settings,
                    onClick = { currentTab = MainTab.Settings },
                    icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                    label = { Text(MainTab.Settings.label) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                MainTab.Snippets -> SnippetsTabContent(
                    folders = folders,
                    snippets = snippets,
                    selectedFolderId = selectedFolderId,
                    onSelectFolder = { selectedFolderId = it },
                    onCreateFolder = { creatingFolder = true },
                    onEditFolder = { editingFolder = it },
                    onDeleteFolder = { deletingFolder = it },
                    onEditSnippet = { editingSnippet = it },
                    onDeleteSnippet = { deletingSnippet = it },
                    onCopySnippet = { snippet ->
                        app.clipboard.writeText(snippet.content, snippet.title)
                        Toast.makeText(context, "コピーしました", Toast.LENGTH_SHORT).show()
                    }
                )

                MainTab.History -> HistoryTabContent(
                    history = history,
                    onCaptureNow = {
                        val added = app.clipboard.captureCurrentClipboard()
                        val msg = if (added != null) "クリップボードを取り込みました" else "新しいテキストはありません"
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    },
                    onClearAll = { confirmingClearHistory = true },
                    onCopy = { clip ->
                        repository.touchHistory(clip.id)
                        app.clipboard.writeText(clip.text)
                        Toast.makeText(context, "コピーしました", Toast.LENGTH_SHORT).show()
                    },
                    onPromote = { clip ->
                        val targetFolder = folders.firstOrNull { it.id == selectedFolderId } ?: folders.first()
                        repository.promoteHistoryToSnippet(clip.id, targetFolder.id)
                        Toast.makeText(context, "「${targetFolder.name}」に保存しました", Toast.LENGTH_SHORT).show()
                    },
                    onDelete = { clip -> repository.deleteHistory(clip.id) }
                )

                MainTab.Settings -> SettingsTabContent(
                    permissionTick = permissionTick,
                    monitorEnabled = settings.monitorEnabled,
                    edgeHandleEnabled = settings.edgeHandleEnabled,
                    edgeHandleOnlyWithKeyboard = settings.edgeHandleOnlyWithKeyboard,
                    edgeHandleOnRight = settings.edgeHandleOnRight,
                    onRequestNotification = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onToggleMonitor = { enabled ->
                        prefs.update { it.copy(monitorEnabled = enabled) }
                        if (enabled) {
                            ClipboardMonitorService.start(context)
                        } else {
                            ClipboardMonitorService.stop(context)
                        }
                    },
                    onToggleEdgeHandle = { enabled ->
                        prefs.update { it.copy(edgeHandleEnabled = enabled) }
                        if (settings.monitorEnabled) {
                            ClipboardMonitorService.start(
                                context,
                                ClipboardMonitorService.ACTION_SYNC_SETTINGS
                            )
                        }
                    },
                    onToggleOnlyWithKeyboard = { onlyWithKeyboard ->
                        prefs.update { it.copy(edgeHandleOnlyWithKeyboard = onlyWithKeyboard) }
                        if (settings.monitorEnabled) {
                            ClipboardMonitorService.start(
                                context,
                                ClipboardMonitorService.ACTION_SYNC_SETTINGS
                            )
                        }
                    },
                    onChangeEdgeSide = { onRight ->
                        prefs.update { it.copy(edgeHandleOnRight = onRight) }
                        if (settings.monitorEnabled) {
                            ClipboardMonitorService.start(
                                context,
                                ClipboardMonitorService.ACTION_SYNC_SETTINGS
                            )
                        }
                    },
                    onCopyAdbCommand = { cmd ->
                        app.clipboard.writeText(cmd, "ADB command")
                        Toast.makeText(context, "コマンドをコピーしました", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }

    // スニペット新規作成・編集ダイアログ
    if (creatingSnippet || editingSnippet != null) {
        SnippetEditorDialog(
            initial = editingSnippet,
            folders = folders,
            defaultFolderId = selectedFolderId,
            onDismiss = {
                creatingSnippet = false
                editingSnippet = null
            },
            onSave = { folderId, title, content ->
                val current = editingSnippet
                if (current == null) {
                    repository.createSnippet(folderId, title, content)
                    selectedFolderId = folderId
                } else {
                    repository.updateSnippet(current.id, folderId, title, content)
                }
                creatingSnippet = false
                editingSnippet = null
            }
        )
    }

    // フォルダ新規作成・編集ダイアログ
    if (creatingFolder || editingFolder != null) {
        FolderEditorDialog(
            initial = editingFolder,
            onDismiss = {
                creatingFolder = false
                editingFolder = null
            },
            onSave = { name, colorIndex ->
                val current = editingFolder
                if (current == null) {
                    val created = repository.createFolder(name, colorIndex)
                    selectedFolderId = created.id
                } else {
                    repository.updateFolder(current.id, name, colorIndex)
                }
                creatingFolder = false
                editingFolder = null
            }
        )
    }

    // スニペット削除確認
    deletingSnippet?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingSnippet = null },
            title = { Text("スニペットを削除") },
            text = { Text("「${target.title}」を削除しますか？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        repository.deleteSnippet(target.id)
                        deletingSnippet = null
                    }
                ) {
                    Text("削除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSnippet = null }) { Text("キャンセル") }
            }
        )
    }

    // フォルダ削除確認
    deletingFolder?.let { target ->
        val count = snippets.count { it.folderId == target.id }
        AlertDialog(
            onDismissRequest = { deletingFolder = null },
            title = { Text("フォルダを削除") },
            text = {
                Text(
                    if (count > 0) {
                        "「${target.name}」と中のスニペット ${count} 件を削除しますか？"
                    } else {
                        "「${target.name}」を削除しますか？"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        repository.deleteFolder(target.id)
                        deletingFolder = null
                    }
                ) {
                    Text("削除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingFolder = null }) { Text("キャンセル") }
            }
        )
    }

    // 履歴全削除確認
    if (confirmingClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmingClearHistory = false },
            title = { Text("履歴をすべて削除") },
            text = { Text("保存されているクリップボード履歴をすべて削除しますか？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        repository.clearHistory()
                        confirmingClearHistory = false
                    }
                ) {
                    Text("すべて削除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingClearHistory = false }) { Text("キャンセル") }
            }
        )
    }
}

@Composable
private fun SnippetsTabContent(
    folders: List<SnippetFolder>,
    snippets: List<Snippet>,
    selectedFolderId: String,
    onSelectFolder: (String) -> Unit,
    onCreateFolder: () -> Unit,
    onEditFolder: (SnippetFolder) -> Unit,
    onDeleteFolder: (SnippetFolder) -> Unit,
    onEditSnippet: (Snippet) -> Unit,
    onDeleteSnippet: (Snippet) -> Unit,
    onCopySnippet: (Snippet) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val selectedFolder = folders.firstOrNull { it.id == selectedFolderId }

    val visibleSnippets = remember(query, selectedFolderId, snippets, folders) {
        val folderMap = folders.associateBy { it.id }
        if (query.isNotBlank()) {
            snippets.filter {
                SearchMatcher.matches(
                    query,
                    it.title,
                    it.content,
                    folderMap[it.folderId]?.name.orEmpty()
                )
            }
        } else {
            snippets.filter { it.folderId == selectedFolderId }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("スニペットを検索") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(folders, key = { it.id }) { folder ->
                val selected = query.isBlank() && folder.id == selectedFolderId
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            query = ""
                            onSelectFolder(folder.id)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(FolderPalette.color(folder.colorIndex))
                        )
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
            item(key = "add-folder") {
                OutlinedButton(
                    onClick = onCreateFolder,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CreateNewFolder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("フォルダ追加", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (selectedFolder != null && query.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${selectedFolder.name}（${visibleSnippets.size}件）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    IconButton(onClick = { onEditFolder(selectedFolder) }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "フォルダを編集",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (folders.size > 1) {
                        IconButton(onClick = { onDeleteFolder(selectedFolder) }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "フォルダを削除",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (visibleSnippets.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (query.isNotBlank()) "一致するスニペットがありません" else "右下の＋からスニペットを追加できます",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleSnippets, key = { it.id }) { snippet ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onEditSnippet(snippet) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = snippet.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onCopySnippet(snippet) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = "コピー",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteSnippet(snippet) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "削除",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = snippet.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTabContent(
    history: List<ClipItem>,
    onCaptureNow: () -> Unit,
    onClearAll: () -> Unit,
    onCopy: (ClipItem) -> Unit,
    onPromote: (ClipItem) -> Unit,
    onDelete: (ClipItem) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, history) {
        if (query.isBlank()) {
            history
        } else {
            history.filter { SearchMatcher.matches(query, it.text, it.sourceName.orEmpty()) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("履歴を検索") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onCaptureNow) {
                Icon(Icons.Outlined.Refresh, contentDescription = "今のクリップボードを取り込む")
            }
            if (history.isNotEmpty()) {
                IconButton(onClick = onClearAll) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = "すべて削除")
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (query.isNotBlank()) "一致する履歴がありません" else "コピーした履歴がここに残ります",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { clip ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onCopy(clip) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = clip.sourceName ?: "クリップボード",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatDateTime(clip.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = clip.text,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(onClick = { onPromote(clip) }, modifier = Modifier.size(32.dp)) {
                                    Icon(
                                        imageVector = Icons.Outlined.BookmarkAdd,
                                        contentDescription = "スニペットに保存",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = { onCopy(clip) }, modifier = Modifier.size(32.dp)) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = "コピー",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = { onDelete(clip) }, modifier = Modifier.size(32.dp)) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "削除",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTabContent(
    permissionTick: Int,
    monitorEnabled: Boolean,
    edgeHandleEnabled: Boolean,
    edgeHandleOnlyWithKeyboard: Boolean,
    edgeHandleOnRight: Boolean,
    onRequestNotification: () -> Unit,
    onToggleMonitor: (Boolean) -> Unit,
    onToggleEdgeHandle: (Boolean) -> Unit,
    onToggleOnlyWithKeyboard: (Boolean) -> Unit,
    onChangeEdgeSide: (Boolean) -> Unit,
    onCopyAdbCommand: (String) -> Unit
) {
    val context = LocalContext.current
    val canOverlay = remember(permissionTick) { PermissionHelper.canDrawOverlays(context) }
    val hasAccessibility = remember(permissionTick) { PermissionHelper.isAccessibilityEnabled(context) }
    val hasKeyboard = remember(permissionTick) { PermissionHelper.isKeyboardEnabled(context) }
    val hasNotification = remember(permissionTick) { PermissionHelper.hasNotificationPermission(context) }
    val ignoringBattery = remember(permissionTick) { PermissionHelper.isIgnoringBatteryOptimizations(context) }
    val hasReadLogs = remember(permissionTick) { PermissionHelper.hasReadLogsPermission(context) }
    val adbCommand = "adb shell pm grant ${context.packageName} android.permission.READ_LOGS"

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "権限セットアップ",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    PermissionRow(
                        title = "他のアプリの上に表示",
                        granted = canOverlay,
                        actionLabel = "設定を開く",
                        onClick = { context.startActivity(PermissionHelper.overlaySettingsIntent(context)) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    PermissionRow(
                        title = "キーボード（タップで入力）",
                        granted = hasKeyboard,
                        actionLabel = "設定を開く",
                        onClick = { context.startActivity(PermissionHelper.keyboardSettingsIntent()) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    PermissionRow(
                        title = "ユーザー補助（任意）",
                        note = "ONの間は、PayPay など一部の決済・金融アプリが使えないことがあります",
                        optional = true,
                        granted = hasAccessibility,
                        actionLabel = "設定を開く",
                        onClick = { context.startActivity(PermissionHelper.accessibilitySettingsIntent()) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    PermissionRow(
                        title = "通知（常駐サービス）",
                        granted = hasNotification,
                        actionLabel = "許可する",
                        onClick = onRequestNotification
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    PermissionRow(
                        title = "バッテリー最適化を除外",
                        granted = ignoringBattery,
                        actionLabel = "設定を開く",
                        onClick = { context.startActivity(PermissionHelper.batteryOptimizationIntent(context)) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    PermissionRow(
                        title = "履歴の自動監視（ADB権限）",
                        granted = hasReadLogs,
                        actionLabel = "コマンドコピー",
                        onClick = { onCopyAdbCommand(adbCommand) }
                    )
                }
            }
        }

        item {
            Text(
                text = "動作設定",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("常駐サービス", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "クリップボード監視とシェルフ待機",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = monitorEnabled, onCheckedChange = onToggleMonitor)
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("画面端ハンドル", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "上下ドラッグで位置調整・タップでシェルフ表示",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = edgeHandleEnabled, onCheckedChange = onToggleEdgeHandle)
                    }

                    if (edgeHandleEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("キーボード表示時のみ表示", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    if (edgeHandleOnlyWithKeyboard && !hasAccessibility) {
                                        "ユーザー補助がOFFの間は表示されません"
                                    } else {
                                        "文字入力中だけ画面端ハンドルを出します"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = edgeHandleOnlyWithKeyboard,
                                onCheckedChange = onToggleOnlyWithKeyboard
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = !edgeHandleOnRight,
                                onClick = { onChangeEdgeSide(false) },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                            ) {
                                Text("左端")
                            }
                            SegmentedButton(
                                selected = edgeHandleOnRight,
                                onClick = { onChangeEdgeSide(true) },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                            ) {
                                Text("右端")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "バックグラウンド履歴監視（初回のみ PC から実行）",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = adbCommand,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(10.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = { onCopyAdbCommand(adbCommand) }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("コマンドをコピー")
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onClick: () -> Unit,
    note: String? = null,
    optional: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = when {
                granted -> Icons.Outlined.CheckCircle
                optional -> Icons.Outlined.RadioButtonUnchecked
                else -> Icons.Outlined.WarningAmber
            },
            contentDescription = null,
            tint = when {
                granted -> MaterialTheme.colorScheme.primary
                optional -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.error
            },
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            if (note != null) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        // 任意の権限は、あとから OFF に戻せるよう許可後も設定への導線を残す
        if (granted && !optional) {
            Text(
                text = "許可済み",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        } else {
            TextButton(onClick = onClick) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun SnippetEditorDialog(
    initial: Snippet?,
    folders: List<SnippetFolder>,
    defaultFolderId: String,
    onDismiss: () -> Unit,
    onSave: (folderId: String, title: String, content: String) -> Unit
) {
    var folderId by remember { mutableStateOf(initial?.folderId ?: defaultFolderId) }
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember { mutableStateOf(initial?.content.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新規スニペット" else "スニペットを編集") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(folders, key = { it.id }) { folder ->
                        val selected = folder.id == folderId
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { folderId = folder.id }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(FolderPalette.color(folder.colorIndex))
                                )
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("タイトル（省略可）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("本文") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(folderId, title, content) },
                enabled = content.isNotBlank()
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("キャンセル") }
        }
    )
}

@Composable
private fun FolderEditorDialog(
    initial: SnippetFolder?,
    onDismiss: () -> Unit,
    onSave: (name: String, colorIndex: Int) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var colorIndex by remember { mutableIntStateOf(initial?.colorIndex ?: 0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "フォルダを追加" else "フォルダを編集") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("フォルダ名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FolderPalette.colors.forEachIndexed { idx, color ->
                        val selected = idx == colorIndex
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(color)
                                .clickable { colorIndex = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, colorIndex) },
                enabled = name.isNotBlank()
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("キャンセル") }
        }
    )
}

private fun formatDateTime(epochMs: Long): String {
    val formatter = SimpleDateFormat("M/d HH:mm", Locale.JAPAN)
    return formatter.format(Date(epochMs))
}
