@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.VetoPremiumCard
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

data class AiAssistantMessage(
    val id: String,
    val text: String,
    val isUser: Boolean,
    val timestamp: String,
    val referenceNote: String? = null
)

@Composable
fun AIAssistantSheet(
    onDismiss: () -> Unit,
    currentUserName: String? = null
) {
    var queryText by remember { mutableStateOf("") }
    val greetingName = currentUserName
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let { if (it.startsWith("Dr.", ignoreCase = true)) it else "Dr. $it" }
        ?: "Doctor"

    val messages = remember(greetingName) {
        mutableStateListOf(
            AiAssistantMessage(
                id = "1",
                text = "Hello $greetingName! I am your VETO Veterinary Decision-Support Assistant. Select a clinical protocol below or enter a question for structured reference notes.",
                isUser = false,
                timestamp = "Just now",
                referenceNote = "Clinical Reference Preview • Evidence-Guided Triage"
            )
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VetoBackground,
        dragHandle = {
            Surface(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(44.dp)
                    .height(4.dp),
                shape = RoundedCornerShape(2.dp),
                color = VetoOutline
            ) {}
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            VetoSheetHeader(
                title = "VETO AI Assistant",
                subtitle = "Clinical Knowledge & Differential Support",
                leadingIcon = Icons.Filled.AutoAwesome,
                leadingBadgeText = "PREVIEW",
                onDismiss = onDismiss
            )

            // Medical Disclaimer Banner
            Surface(
                color = VetoWarningContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, VetoWarning.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = "Medical Disclaimer",
                        tint = VetoOnWarningContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Decision-support preview only. Structured reference summaries do not replace direct clinical examination, current veterinary guidelines, or professional judgment.",
                        style = VetoTypography.caption,
                        color = VetoOnWarningContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Quick clinical prompts
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Canine Parvovirus Fluid Rate",
                    "Feline FLUTD Differentials",
                    "Equine Colic Reflux Protocol"
                ).forEach { prompt ->
                    Surface(
                        onClick = {
                            val now = System.currentTimeMillis()
                            messages.add(
                                AiAssistantMessage(
                                    id = "${now}_u",
                                    text = prompt,
                                    isUser = true,
                                    timestamp = "Just now"
                                )
                            )
                            messages.add(
                                AiAssistantMessage(
                                    id = "${now}_a",
                                    text = "Structured clinical reference outline for: $prompt\n\n1. Primary triage & stabilization parameters\n2. Isotonic fluid / electrolyte considerations\n3. Targeted diagnostics, supportive therapy, and monitoring schedule\n\n(Live Gemini API clinical synthesis will be connected once enabled in the backend environment).",
                                    isUser = false,
                                    timestamp = "Just now",
                                    referenceNote = "Clinical Outline • Peer Verification Recommended"
                                )
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = VetoIceTeal,
                        border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = prompt,
                            style = VetoTypography.badge,
                            color = VetoOnPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Message history
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val isUser = msg.isUser
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                        ) {
                            if (isUser) {
                                Surface(
                                    shape = RoundedCornerShape(
                                        topStart = 18.dp,
                                        topEnd = 18.dp,
                                        bottomStart = 18.dp,
                                        bottomEnd = 4.dp
                                    ),
                                    color = VetoPrimary,
                                    modifier = Modifier.widthIn(max = 520.dp)
                                ) {
                                    Text(
                                        text = msg.text,
                                        style = VetoTypography.body,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            } else {
                                VetoPremiumCard(
                                    shape = RoundedCornerShape(
                                        topStart = 18.dp,
                                        topEnd = 18.dp,
                                        bottomStart = 4.dp,
                                        bottomEnd = 18.dp
                                    ),
                                    modifier = Modifier.widthIn(max = 560.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = msg.text,
                                            style = VetoTypography.body,
                                            color = VetoTextHeading
                                        )
                                        if (!msg.referenceNote.isNullOrBlank()) {
                                            Surface(
                                                color = VetoIceTeal.copy(alpha = 0.7f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.MenuBook,
                                                        contentDescription = null,
                                                        tint = VetoPrimary,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = msg.referenceNote,
                                                        style = VetoTypography.caption,
                                                        fontWeight = FontWeight.Medium,
                                                        color = VetoPrimary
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
            }

            // Input Composer
            Surface(
                color = VetoCardBackground,
                border = BorderStroke(1.dp, VetoCardBorder),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = queryText,
                        onValueChange = { queryText = it },
                        placeholder = { Text("Ask clinical question...", style = VetoTypography.inputPlaceholder) },
                        textStyle = VetoTypography.inputText,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = VetoBackground,
                            unfocusedContainerColor = VetoBackground,
                            focusedBorderColor = VetoPrimary,
                            unfocusedBorderColor = VetoOutline
                        ),
                        singleLine = true
                    )
                    IconButton(
                        onClick = {
                            val trimmed = queryText.trim()
                            if (trimmed.isNotEmpty()) {
                                queryText = ""
                                val now = System.currentTimeMillis()
                                messages.add(
                                    AiAssistantMessage(
                                        id = "${now}_u",
                                        text = trimmed,
                                        isUser = true,
                                        timestamp = "Just now"
                                    )
                                )
                                messages.add(
                                    AiAssistantMessage(
                                        id = "${now}_a",
                                        text = "Reference checklist for '$trimmed':\n\n• Differential considerations & red-flag triage\n• Diagnostic workup & baseline monitoring\n• Verify drug dosing in VETO Clinical Calculators before administration.",
                                        isUser = false,
                                        timestamp = "Just now",
                                        referenceNote = "Preview Guidance • Live Gemini API Pending"
                                    )
                                )
                            }
                        },
                        enabled = queryText.trim().isNotEmpty(),
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                if (queryText.trim().isNotEmpty()) VetoPrimary else VetoSurfaceVariant,
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = if (queryText.trim().isNotEmpty()) Color.White else VetoTextSubtle,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
