package com.cineplay.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.cineplay.app.ui.theme.AccentRed
import com.cineplay.app.ui.theme.BgElevated
import com.cineplay.app.ui.theme.TextPrimary
import com.cineplay.app.ui.theme.TextSecondary

@Composable
fun FilterChipBar(
    items: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
    allowDeselect: Boolean = true
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items) { label ->
            val isSelected = selected.equals(label, ignoreCase = true)
            FilterChip(
                selected = isSelected,
                onClick = {
                    if (isSelected && allowDeselect) onSelect(null) else onSelect(label)
                },
                label = { Text(label) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = BgElevated,
                    labelColor = TextSecondary,
                    selectedContainerColor = AccentRed,
                    selectedLabelColor = TextPrimary
                )
            )
        }
    }
}