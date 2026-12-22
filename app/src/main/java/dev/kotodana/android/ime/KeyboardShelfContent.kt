package dev.kotodana.android.ime

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.kotodana.android.data.KotodanaRepository
import dev.kotodana.android.overlay.ShelfTabsAndCards

@Composable
internal fun KeyboardShelfContent(
    repository: KotodanaRepository,
    isDeviceLocked: Boolean,
    onReturn: () -> Unit,
    onOpenManager: () -> Unit,
    onInputText: (text: String, historyId: String?) -> Unit,
    onCopyText: (text: String, historyId: String?) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 4.dp, bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onReturn) {
                    Icon(
                        imageVector = Icons.Outlined.Keyboard,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("元のキーボードに戻る")
                }
                if (!isDeviceLocked) {
                    IconButton(onClick = onOpenManager) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "管理画面",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            if (isDeviceLocked) {
                Text(
                    text = "ロックを解除すると使えます",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 24.dp)
                )
            } else {
                ShelfTabsAndCards(
                    repository = repository,
                    query = "",
                    onClearQuery = {},
                    onPasteText = onInputText,
                    onCopyText = onCopyText
                )
            }
        }
    }
}
