package org.example.app.ui.chatlist

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.example.app.R
import org.example.app.core.chats.ChatFolder

@Composable
fun FolderChips(chips: List<FolderChip>, selectedId: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(modifier.padding(vertical = 4.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(chips, key = { it.folder.id }) { chip ->
            val label = when (chip.folder.kind) {
                ChatFolder.Kind.All -> stringResource(R.string.folder_all)
                ChatFolder.Kind.Unread ->
                    if (chip.unreadCount > 0) stringResource(R.string.folder_unread_count, chip.unreadCount) else stringResource(R.string.folder_unread)
                ChatFolder.Kind.Custom ->
                    if (chip.folder.id == ChatListViewModel.GROUPS.id) stringResource(R.string.folder_groups) else chip.folder.name
            }
            val selected = chip.folder.id == selectedId
            FilterChip(
                selected = selected, onClick = { onSelect(chip.folder.id) },
                label = { Text(label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true, selected = selected,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            )
        }
    }
}
