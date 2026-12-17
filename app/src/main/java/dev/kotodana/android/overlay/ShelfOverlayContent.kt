package dev.kotodana.android.overlay

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.kotodana.android.data.KotodanaRepository
import dev.kotodana.android.data.ShelfCard
import dev.kotodana.android.ui.theme.FolderPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface ShelfTab {
    data object History : ShelfTab
    data class Folder(val folderId: String) : ShelfTab
}

@Composable
fun ShelfOverlayContent(
    repository: KotodanaRepository,
    onDismiss: () -> Unit,
    onRequestFocusable: (Boolean) -> Unit,
    onPasteText: (text: String, historyId: String?) -> Unit,
    onCopyText: (text: String, historyId: String?) -> Unit,
    onOpenManager: () -> Unit
) {
    val context = LocalContext.current
    val history by repository.history.collectAsState()
    val folders by repository.folders.collectAsState()
    val snippets by repository.snippets.collectAsState()

    var selectedTab by remember { mutableStateOf<ShelfTab>(ShelfTab.History) }
    var searchMode by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(searchMode) {
        onRequestFocusable(searchMode)
        if (searchMode) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    val isSearching = query.isNotBlank()
    val cards: List<ShelfCard> = remember(isSearching, query, selectedTab, history, folders, snippets) {
        if (isSearching) {
            repository.searchAll(query)
        } else {
            when (val tab = selectedTab) {
                ShelfTab.History -> history.map { ShelfCard.HistoryCard(it) }
                is ShelfTab.Folder -> {
                    val folder = folders.firstOrNull { it.id == tab.folderId }
                    snippets
                        .filter { it.folderId == tab.folderId }
                        .map {
                            ShelfCard.SnippetCard(
                                snippet = it,
                                folderName = folder?.name.orEmpty(),
                                folderColorIndex = folder?.colorIndex ?: 0
                            )
                        }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 6.dp,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(top = 12.dp, bottom = 14.dp)
            ) {
                // ヘッダー行：検索・管理・閉じる
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clickable { searchMode = true },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = "検索",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            if (searchMode) {
                                BasicTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(searchFocusRequester),
                                    decorationBox = { inner ->
                                        if (query.isEmpty()) {
                                            Text(
                                                text = "履歴・スニペットを検索",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        inner()
                                    }
                                )
                                if (query.isNotEmpty()) {
                                    IconButton(
                                        onClick = { query = "" },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "クリア",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "検索（タップして入力）",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    IconButton(onClick = onOpenManager, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "管理画面",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "閉じる",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // タブ行
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "tab:history") {
                        val selected = !isSearching && selectedTab == ShelfTab.History
                        ShelfTabPill(
                            selected = selected,
                            label = "履歴",
                            dotColor = null,
                            showHistoryIcon = true,
                            onClick = {
                                query = ""
                                selectedTab = ShelfTab.History
                            }
                        )
                    }
                    items(folders, key = { "tab:folder:${it.id}" }) { folder ->
                        val selected = !isSearching && selectedTab == ShelfTab.Folder(folder.id)
                        ShelfTabPill(
                            selected = selected,
                            label = folder.name,
                            dotColor = FolderPalette.color(folder.colorIndex),
                            showHistoryIcon = false,
                            onClick = {
                                query = ""
                                selectedTab = ShelfTab.Folder(folder.id)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // カード列
                if (cards.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(156.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isSearching) "一致する項目がありません" else "まだ項目がありません",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(cards, key = { it.stableId }) { card ->
                            ShelfCardItem(
                                card = card,
                                onTapPaste = {
                                    val historyId = (card as? ShelfCard.HistoryCard)?.clip?.id
                                    onPasteText(card.textToPaste, historyId)
                                },
                                onTapCopy = {
                                    val historyId = (card as? ShelfCard.HistoryCard)?.clip?.id
                                    onCopyText(card.textToPaste, historyId)
                                },
                                onSaveAsSnippet = if (card is ShelfCard.HistoryCard) {
                                    {
                                        val targetFolder = folders.firstOrNull()
                                        if (targetFolder != null) {
                                            repository.promoteHistoryToSnippet(card.clip.id, targetFolder.id)
                                            Toast.makeText(
                                                context,
                                                "「${targetFolder.name}」に保存しました",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfTabPill(
    selected: Boolean,
    label: String,
    dotColor: Color?,
    showHistoryIcon: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    }
    val textColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showHistoryIcon) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(15.dp)
                )
            } else if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ShelfCardItem(
    card: ShelfCard,
    onTapPaste: () -> Unit,
    onTapCopy: () -> Unit,
    onSaveAsSnippet: (() -> Unit)?
) {
    val headerLabel: String
    val headerSub: String
    val accentDot: Color?
    val bodyText: String

    when (card) {
        is ShelfCard.SnippetCard -> {
            headerLabel = card.snippet.title
            headerSub = card.folderName
            accentDot = FolderPalette.color(card.folderColorIndex)
            bodyText = card.snippet.content
        }
        is ShelfCard.HistoryCard -> {
            headerLabel = card.clip.sourceName ?: "クリップボード"
            headerSub = formatShortTime(card.clip.createdAt)
            accentDot = null
            bodyText = card.clip.text
        }
    }

    Surface(
        modifier = Modifier
            .width(216.dp)
            .height(162.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onTapPaste),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (accentDot != null) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accentDot)
                    )
                }
                Text(
                    text = headerLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = bodyText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = headerSub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (onSaveAsSnippet != null) {
                        IconButton(
                            onClick = onSaveAsSnippet,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkAdd,
                                contentDescription = "スニペットに保存",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onTapCopy,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "コピーのみ",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatShortTime(epochMs: Long): String {
    val formatter = SimpleDateFormat("M/d HH:mm", Locale.JAPAN)
    return formatter.format(Date(epochMs))
}
