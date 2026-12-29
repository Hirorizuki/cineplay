package com.cineplay.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cineplay.app.data.model.MediaItem
import com.cineplay.app.ui.theme.AccentRed
import com.cineplay.app.ui.theme.TextPrimary

@Composable
fun SectionRow(
    title: String,
    items: List<MediaItem>,
    onItemClick: (MediaItem) -> Unit,
    isRanked: Boolean = false
) {
    if (items.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                items = items,
                key = { index, item -> "${title}_${item.type}_${item.id}_$index" }
            ) { index, item ->
                if (isRanked) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${index + 1}",
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Black,
                            color = AccentRed.copy(alpha = 0.85f),
                            modifier = Modifier.padding(end = 4.dp, bottom = 24.dp)
                        )
                        PosterCard(
                            item = item,
                            onClick = { onItemClick(item) },
                            modifier = Modifier.width(118.dp)
                        )
                    }
                } else {
                    PosterCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        modifier = Modifier.width(124.dp)
                    )
                }
            }
        }
    }
}