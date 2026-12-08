package com.example.ui.components.learning

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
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
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VetoOnSuccessContainer
import com.example.ui.theme.VetoSuccess
import com.example.ui.theme.VetoSuccessContainer
import com.example.ui.theme.VetoTypography

@Composable
fun EducationDisclaimerBanner(
    modifier: Modifier = Modifier,
    customText: String? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VetoSuccessContainer)
            .border(1.dp, VetoSuccess.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = "Clinical Disclaimer",
                tint = VetoSuccess,
                modifier = Modifier
                    .size(18.dp)
                    .padding(top = 2.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CLINICAL EDUCATIONAL NOTICE",
                    style = VetoTypography.badge,
                    color = VetoOnSuccessContainer,
                    letterSpacing = 0.4.sp
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = customText
                        ?: "Clinical educational/reference content only. Diagnosis and treatment decisions must be confirmed by a qualified veterinary professional.",
                    style = VetoTypography.secondaryDescription,
                    color = VetoOnSuccessContainer
                )
            }
        }
    }
}
