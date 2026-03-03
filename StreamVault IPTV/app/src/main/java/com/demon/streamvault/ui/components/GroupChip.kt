package com.demon.streamvault.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.demon.streamvault.ui.util.isTvMode
import com.demon.streamvault.ui.util.tvFocusRing

@Composable
fun GroupChip(
    groupTitle: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTv = isTvMode()
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        label = { Text(groupTitle) },
        modifier = modifier.then(if (isTv) Modifier.tvFocusRing(cornerRadius = 20.dp) else Modifier),
        shape = RoundedCornerShape(20.dp),
        colors = FilterChipDefaults.filterChipColors()
    )
}
