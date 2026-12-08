package com.example.ui.components.learning

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VetoOnWarningContainer
import com.example.ui.theme.VetoTypography
import com.example.ui.theme.VetoWarning
import com.example.ui.theme.VetoWarningContainer

@Composable
fun CmeBadge(
    cpdPoints: Int,
    modifier: Modifier = Modifier,
    isAccredited: Boolean = true
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(VetoWarningContainer)
            .border(1.dp, VetoWarning.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.WorkspacePremium,
                contentDescription = null,
                tint = VetoOnWarningContainer,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "$cpdPoints CPD Credits",
                style = VetoTypography.badge,
                color = VetoOnWarningContainer
            )
        }
    }
}
