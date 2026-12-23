package com.abdullah.omniplay.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SortViewSheet(
    sortOrder: VideoSortOrder,
    isGrid: Boolean,
    onSort: (VideoSortOrder) -> Unit,
    onGrid: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            Text(
                stringResource(R.string.sort_and_view),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Box(Modifier.padding(vertical = 8.dp)) {
                ChoiceChips(
                    listOf(true to stringResource(R.string.layout_grid), false to stringResource(R.string.layout_list)),
                    selected = isGrid,
                    onSelect = onGrid,
                    horizontalPadding = 24.dp,
                )
            }
            Column(Modifier.selectableGroup()) {
                listOf(
                    Triple(VideoSortOrder.DATE_ADDED, R.string.sort_date_added, R.string.sort_newest_first),
                    Triple(VideoSortOrder.NAME, R.string.sort_name, R.string.sort_a_to_z),
                    Triple(VideoSortOrder.DURATION, R.string.sort_duration, R.string.sort_longest_first),
                    Triple(VideoSortOrder.SIZE, R.string.sort_size, R.string.sort_largest_first),
                ).forEach { (order, title, hint) ->
                    val selected = order == sortOrder
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = selected, role = Role.RadioButton) { onSort(order) }
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 24.dp, vertical = 6.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(title),
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                stringResource(hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
