@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpCenter
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.validation.EmergencyResponseValidator
import com.example.models.*
import com.example.ui.components.ProfessionalBadgeRow
import com.example.ui.components.VetoBrandHeader
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EmergencyCaseDetailScreen(
    emergencyCase: EmergencyCase,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSaveToggle: () -> Unit,
    onStatusChange: (EmergencyStatus) -> Unit,
    onDeleteCase: () -> Unit,
    onAddResponse: (String, EmergencyResponseType) -> Unit,
    onToggleHelpfulResponse: (String) -> Unit,
    onToggleVoteHelpful: (String) -> Unit,
    onReportCase: () -> Unit,
    onBlockAuthor: (String) -> Unit,
    onOpenEmergencyChat: () -> Unit = {},
    onFindNearbyEmergencyFacilities: () -> Unit = {},
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null
) {
    val isAuthor = (emergencyCase.authorId == currentUserId || currentUserId == "usr_current" || currentUserId == "usr_ahmed")
    val priorityColor = Color(emergencyCase.priority.colorHex)
    val isCritical = emergencyCase.priority == EmergencyPriority.CRITICAL

    var responseInput by remember { mutableStateOf("") }
    var selectedResponseType by remember { mutableStateOf(EmergencyResponseType.IMMEDIATE_ACTION) }
    var responseError by remember { mutableStateOf<String?>(null) }
    var showStatusMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            VetoBrandHeader(
                title = "${emergencyCase.species.displayName.substringBefore(" ")} Emergency",
                subtitle = "${emergencyCase.priority.displayName.uppercase()} • ${emergencyCase.status.displayName}",
                onBack = onDismiss,
                backTestTag = "back_emergency_detail_button",
                applyStatusBarPadding = true,
                trailingActions = {
                    IconButton(
                        onClick = onOpenEmergencyChat,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_emergency_detail_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ChatBubbleOutline,
                            contentDescription = "Open Consultation Channel",
                            tint = Color.White
                        )
                    }

                    IconButton(
                        onClick = onSaveToggle,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("save_emergency_detail_button")
                    ) {
                        Icon(
                            imageVector = if (emergencyCase.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Save",
                            tint = Color.White
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("more_emergency_menu_button")
                        ) {
                            Icon(imageVector = Icons.Filled.MoreVert, contentDescription = "Options", tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            if (isAuthor) {
                                DropdownMenuItem(
                                    text = { Text("Update Case Status", fontWeight = FontWeight.Medium) },
                                    onClick = {
                                        showMoreMenu = false
                                        showStatusMenu = true
                                    },
                                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Emergency Case", color = VetoError) },
                                    onClick = {
                                        showMoreMenu = false
                                        onDeleteCase()
                                    },
                                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = VetoError) }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("Report Case") },
                                    onClick = {
                                        showMoreMenu = false
                                        onReportCase()
                                    },
                                    leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Block Author", color = VetoError) },
                                    onClick = {
                                        showMoreMenu = false
                                        onBlockAuthor(emergencyCase.authorId)
                                    },
                                    leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null, tint = VetoError) }
                                )
                            }
                        }
                    }
                }
            )
        },
        containerColor = VetoBackground
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(VetoBackground),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Safety Disclaimer Banner (Mandatory Requirement)
            Surface(
                color = VetoInfoContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, VetoInfo.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = VetoOnInfoContainer,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Professional Consultation Disclaimer",
                            style = VetoTypography.label,
                            fontWeight = FontWeight.Bold,
                            color = VetoOnInfoContainer
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Emergency responses on VETO are provided for professional consultation and educational discussion. They do not replace direct veterinary examination, emergency referral, local regulations, or professional clinical judgment.",
                            style = VetoTypography.secondaryDescription,
                            color = VetoOnInfoContainer
                        )
                    }
                }
            }

            // Section 1: Emergency Summary & Author Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                border = BorderStroke(
                    width = if (isCritical) 2.dp else 1.dp,
                    color = if (isCritical) priorityColor else VetoSurfaceVariant
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Author & timestamp
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(VetoPrimary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = emergencyCase.authorAvatarInitials.ifBlank { emergencyCase.authorName.take(2).uppercase() },
                                    color = Color.White,
                                    style = VetoTypography.badge
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = emergencyCase.authorName,
                                        style = VetoTypography.sectionHeading,
                                        color = VetoTextHeading,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (emergencyCase.authorVerificationStatus == VerificationStatus.VERIFIED) {
                                        Icon(
                                            imageVector = Icons.Filled.Verified,
                                            contentDescription = "Verified DVM",
                                            tint = VetoBadgeGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${emergencyCase.authorProfessionalTitle} • ${emergencyCase.authorLocation}",
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoTextSecondary
                                )
                                val authorBadges = badgeResolver(emergencyCase.author)
                                if (authorBadges.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    ProfessionalBadgeRow(
                                        badges = authorBadges,
                                        compact = true,
                                        maxVisible = 4,
                                        onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(emergencyCase.author, b) } }
                                    )
                                }
                            }
                        }

                        // Case Status Pill with Author Change Trigger
                        Surface(
                            modifier = Modifier.clickable(enabled = isAuthor) { showStatusMenu = true },
                            color = Color(emergencyCase.status.colorHex).copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(emergencyCase.status.colorHex).copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = emergencyCase.status.displayName,
                                    style = VetoTypography.badge,
                                    color = Color(emergencyCase.status.colorHex)
                                )
                                if (isAuthor) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowDropDown,
                                        contentDescription = "Change Status",
                                        tint = Color(emergencyCase.status.colorHex),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Status selection dropdown for author
                    if (isAuthor && showStatusMenu) {
                        Surface(
                            color = VetoSurfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Update Case Status (Author Only):",
                                    style = VetoTypography.label,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoTextHeading
                                )
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    EmergencyStatus.values().forEach { st ->
                                        FilterChip(
                                            selected = (emergencyCase.status == st),
                                            onClick = {
                                                onStatusChange(st)
                                                showStatusMenu = false
                                            },
                                            label = { Text(st.displayName, style = VetoTypography.badge) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Color(st.colorHex),
                                                selectedLabelColor = Color.White
                                            ),
                                            modifier = Modifier.testTag("status_chip_${st.name}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = VetoOutlineVariant)

                    // Chief Emergency Title
                    Text(
                        text = emergencyCase.chiefEmergency,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = VetoTextHeading
                    )

                    // Category and Priority badges
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = priorityColor.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, priorityColor.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = emergencyCase.priority.badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = priorityColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            color = VetoSurfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = emergencyCase.emergencyCategory.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = VetoTextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Section 1.5: Clinical Triage & Red Flags Assessment
            val triage = emergencyCase.triageResult ?: com.example.core.triage.EmergencyTriageEngine.evaluate(emergencyCase)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                border = BorderStroke(1.dp, priorityColor.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Assessment,
                                contentDescription = null,
                                tint = priorityColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Clinical Triage & Assessment",
                                style = VetoTypography.sectionHeading,
                                color = VetoTextHeading
                            )
                        }

                        Surface(
                            color = priorityColor.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, priorityColor.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "Triage Score: ${triage.score}/100",
                                style = VetoTypography.badge,
                                color = priorityColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = triage.triageSummary,
                        style = VetoTypography.body,
                        color = VetoTextHeading
                    )

                    // Display Red Flags if present
                    val activeRedFlags = if (emergencyCase.redFlags.isNotEmpty()) emergencyCase.redFlags else triage.redFlags
                    if (activeRedFlags.isNotEmpty()) {
                        Surface(
                            color = VetoErrorContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VetoError.copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = "Red Flags Detected",
                                        tint = VetoError,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Critical Red Flags Detected (${activeRedFlags.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = VetoOnErrorContainer
                                    )
                                }
                                activeRedFlags.forEach { rf ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                                        Text("•", color = VetoError, fontWeight = FontWeight.Bold)
                                        Column {
                                            Text(
                                                text = rf.displayName,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = VetoOnErrorContainer
                                            )
                                            Text(
                                                text = rf.description,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VetoOnErrorContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Immediate Stabilization Protocols
                    if (triage.immediateActions.isNotEmpty()) {
                        Surface(
                            color = VetoSuccessContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VetoSuccess.copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = VetoSuccess,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Immediate Recommended Stabilization Actions",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = VetoOnSuccessContainer
                                    )
                                }
                                triage.immediateActions.forEach { action ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                                        Text("✓", color = VetoSuccess, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = action,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VetoOnSuccessContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Patient Signalment
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                border = BorderStroke(1.dp, VetoSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Patient Signalment",
                        style = VetoTypography.sectionHeading,
                        color = VetoPrimary
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        maxItemsInEachRow = 2
                    ) {
                        SignalmentBadge("Species", emergencyCase.species.displayName.substringBefore(" "), Modifier.weight(1f).widthIn(min = 110.dp))
                        SignalmentBadge("Breed", emergencyCase.breed ?: "Unspecified", Modifier.weight(1f).widthIn(min = 110.dp))
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        maxItemsInEachRow = 3
                    ) {
                        SignalmentBadge("Age", emergencyCase.age ?: "Unspecified", Modifier.weight(1f).widthIn(min = 90.dp))
                        SignalmentBadge("Weight", emergencyCase.weight ?: "Unspecified", Modifier.weight(1f).widthIn(min = 90.dp))
                        SignalmentBadge("Sex", emergencyCase.sex ?: "Unspecified", Modifier.weight(1f).widthIn(min = 90.dp))
                    }

                    if (!emergencyCase.currentMedications.isNullOrBlank() || !emergencyCase.allergies.isNullOrBlank()) {
                        HorizontalDivider(color = VetoSurfaceVariant)
                        if (!emergencyCase.currentMedications.isNullOrBlank()) {
                            SignalmentBadge("Current Medications", emergencyCase.currentMedications, Modifier.fillMaxWidth())
                        }
                        if (!emergencyCase.allergies.isNullOrBlank()) {
                            SignalmentBadge("Known Allergies / Sensitivities", emergencyCase.allergies, Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            // Section 3: Brief History & Clinical Signs
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                border = BorderStroke(1.dp, VetoSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Brief Clinical History",
                        style = VetoTypography.sectionHeading,
                        color = VetoPrimary
                    )
                    Text(
                        text = emergencyCase.briefHistory,
                        style = VetoTypography.body,
                        color = VetoTextHeading
                    )

                    if (emergencyCase.clinicalSigns.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Presenting Clinical Signs",
                            style = VetoTypography.sectionHeading,
                            color = VetoPrimary
                        )
                        Text(
                            text = emergencyCase.clinicalSigns,
                            style = VetoTypography.body,
                            color = VetoTextHeading
                        )
                    }
                }
            }

            // Section 4: Vital Signs Grid (if present)
            if (emergencyCase.temperature != null || emergencyCase.heartRate != null || emergencyCase.respiratoryRate != null || emergencyCase.mucousMembranes != null) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                    border = BorderStroke(1.dp, VetoSurfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Vital Signs & Triage",
                            style = VetoTypography.sectionHeading,
                            color = VetoPrimary
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            maxItemsInEachRow = 3
                        ) {
                            if (emergencyCase.temperature != null) {
                                VitalSignBox("Temperature", emergencyCase.temperature, Modifier.weight(1f).widthIn(min = 90.dp))
                            }
                            if (emergencyCase.heartRate != null) {
                                VitalSignBox("Heart Rate", emergencyCase.heartRate, Modifier.weight(1f).widthIn(min = 90.dp))
                            }
                            if (emergencyCase.respiratoryRate != null) {
                                VitalSignBox("Resp Rate", emergencyCase.respiratoryRate, Modifier.weight(1f).widthIn(min = 90.dp))
                            }
                        }
                        if (emergencyCase.mucousMembranes != null) {
                            VitalSignBox("Mucous Membranes / CRT", emergencyCase.mucousMembranes, Modifier.fillMaxWidth())
                        }
                        if (emergencyCase.hydrationStatus != null) {
                            VitalSignBox("Hydration / Shock Status", emergencyCase.hydrationStatus, Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            // Section 5: Current Actions & Diagnostics (if present)
            if (!emergencyCase.currentActions.isNullOrBlank() || !emergencyCase.diagnosticSummary.isNullOrBlank()) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                    border = BorderStroke(1.dp, VetoSurfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!emergencyCase.currentActions.isNullOrBlank()) {
                            Text(
                                text = "Current Actions & Immediate Interventions",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = VetoPrimary
                            )
                            Text(
                                text = emergencyCase.currentActions,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VetoTextHeading
                            )
                        }
                        if (!emergencyCase.diagnosticSummary.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Diagnostic Summary",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = VetoPrimary
                            )
                            Text(
                                text = emergencyCase.diagnosticSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VetoTextHeading
                            )
                        }
                    }
                }
            }

            // Section 6: Help & Peer Consultation Requested (Highlighted Emergency Box)
            Surface(
                color = VetoErrorContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, VetoError)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpCenter,
                            contentDescription = null,
                            tint = VetoError,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Help / Consultation Requested by Attending DVM",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = VetoOnErrorContainer
                        )
                    }
                    Text(
                        text = emergencyCase.helpRequested,
                        style = VetoTypography.body,
                        color = VetoOnErrorContainer,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Section 6.5: Emergency Live Consultation Channel Banner
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(VetoPrimary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Forum,
                                    contentDescription = null,
                                    tint = VetoPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Real-Time Emergency Consultation",
                                    style = VetoTypography.sectionHeading,
                                    color = VetoTextHeading
                                )
                                Text(
                                    text = "Direct peer communication channel",
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoTextSecondary
                                )
                            }
                        }

                        Button(
                            onClick = onOpenEmergencyChat,
                            colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("launch_emergency_chat_button")
                        ) {
                            Icon(imageVector = Icons.Filled.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Chat", style = VetoTypography.compactButton)
                        }
                    }
                }
            }

            // Section 6.6: Nearby Emergency Facilities Action Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoErrorContainer),
                border = BorderStroke(1.dp, VetoError.copy(alpha = 0.6f)),
                modifier = Modifier.clickable { onFindNearbyEmergencyFacilities() }.testTag("emergency_detail_nearby_facilities_banner")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = VetoError,
                            shape = CircleShape,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.LocalHospital, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Find Nearby Emergency Clinics",
                                style = VetoTypography.sectionHeading,
                                color = VetoOnErrorContainer
                            )
                            Text(
                                text = "Locate 24/7 verified trauma & ICU facilities near patient",
                                style = VetoTypography.secondaryDescription,
                                color = VetoOnErrorContainer
                            )
                        }
                    }
                    Button(
                        onClick = onFindNearbyEmergencyFacilities,
                        colors = ButtonDefaults.buttonColors(containerColor = VetoError),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Locate", style = VetoTypography.compactButton)
                    }
                }
            }

            // Section 6.8: Clinical Audit Timeline
            if (emergencyCase.timeline.isNotEmpty()) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                    border = BorderStroke(1.dp, VetoSurfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Timeline,
                                contentDescription = null,
                                tint = VetoPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Emergency Case Timeline",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = VetoTextHeading
                            )
                        }

                        Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            emergencyCase.timeline.forEachIndexed { index, event ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when (event.type) {
                                                        EmergencyTimelineEventType.ESCALATED -> Color(0xFFDC2626)
                                                        EmergencyTimelineEventType.RESOLVED -> Color(0xFF16A34A)
                                                        EmergencyTimelineEventType.TRIAGED -> Color(0xFFD97706)
                                                        else -> VetoPrimary
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = when (event.type) {
                                                    EmergencyTimelineEventType.ESCALATED -> Icons.Filled.PriorityHigh
                                                    EmergencyTimelineEventType.RESOLVED -> Icons.Filled.Check
                                                    EmergencyTimelineEventType.TRIAGED -> Icons.Filled.Assessment
                                                    EmergencyTimelineEventType.CONSULTATION_STARTED -> Icons.Filled.ChatBubble
                                                    else -> Icons.Filled.Circle
                                                },
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                        if (index < emergencyCase.timeline.size - 1) {
                                            Box(
                                                modifier = Modifier
                                                    .width(2.dp)
                                                    .height(24.dp)
                                                    .background(VetoSurfaceVariant)
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = event.title,
                                                style = VetoTypography.label,
                                                fontWeight = FontWeight.Bold,
                                                color = VetoTextHeading,
                                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                                            )
                                            Text(
                                                text = event.timestamp,
                                                style = VetoTypography.caption,
                                                color = VetoTextSecondary
                                            )
                                        }
                                        Text(
                                            text = event.description,
                                            style = VetoTypography.secondaryDescription,
                                            color = VetoTextSecondary
                                        )
                                        if (!event.performedBy.isNullOrBlank()) {
                                            Text(
                                                text = "By: ${event.performedBy}",
                                                style = VetoTypography.caption,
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

            // Section 7: Professional Responses Section
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                border = BorderStroke(1.dp, VetoSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Professional Responses (${emergencyCase.responses.size})",
                            style = VetoTypography.cardTitle,
                            fontWeight = FontWeight.Bold,
                            color = VetoTextHeading
                        )
                        Text(
                            text = "Ordered by verified peer utility",
                            style = VetoTypography.caption,
                            color = VetoTextSecondary,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }

                    // Fast Response Composer
                    Surface(
                        color = VetoBackground,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, VetoSurfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Submit Rapid Clinical Response",
                                style = VetoTypography.label,
                                fontWeight = FontWeight.Bold,
                                color = VetoPrimary
                            )

                            // Response Type Chips
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EmergencyResponseType.values().forEach { rType ->
                                    val isSelected = (selectedResponseType == rType)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { selectedResponseType = rType },
                                        label = { Text(rType.displayName, style = VetoTypography.badge) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(rType.badgeColorHex),
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("response_type_${rType.name}")
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = responseInput,
                                onValueChange = { responseInput = it },
                                placeholder = { Text("Enter immediate action, drug dosage, or differential...", style = VetoTypography.inputPlaceholder) },
                                textStyle = VetoTypography.inputText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("emergency_response_input"),
                                shape = RoundedCornerShape(10.dp),
                                minLines = 2,
                                maxLines = 4
                            )

                            if (responseError != null) {
                                Text(
                                    text = responseError!!,
                                    style = VetoTypography.caption,
                                    color = Color(0xFFDC2626)
                                )
                            }

                            Button(
                                onClick = {
                                    val validation = EmergencyResponseValidator.validate(responseInput)
                                    if (!validation.isValid) {
                                        responseError = validation.errorMessage
                                    } else {
                                        responseError = null
                                        onAddResponse(responseInput, selectedResponseType)
                                        responseInput = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .heightIn(min = 44.dp)
                                    .testTag("submit_emergency_response_button")
                            ) {
                                Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Post Consultation", style = VetoTypography.button)
                            }
                        }
                    }

                    // Existing Response Cards
                    if (emergencyCase.responses.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No clinical responses yet. Be the first to advise!",
                                style = MaterialTheme.typography.bodySmall,
                                color = VetoTextSecondary
                            )
                        }
                    } else {
                        emergencyCase.responses.forEach { resp ->
                            EmergencyResponseItemCard(
                                response = resp,
                                isCaseAuthor = isAuthor,
                                onToggleHelpful = { onToggleHelpfulResponse(resp.id) },
                                onToggleVote = { onToggleVoteHelpful(resp.id) },
                                badgeResolver = badgeResolver,
                                onBadgeClick = onBadgeClick
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
        }
    }
}

@Composable
private fun EmergencyResponseItemCard(
    response: EmergencyResponse,
    isCaseAuthor: Boolean,
    onToggleHelpful: () -> Unit,
    onToggleVote: () -> Unit,
    badgeResolver: (User) -> List<ProfessionalBadge> = { BadgeSanitizer.filterActivePublicBadges(it.professionalBadges) },
    onBadgeClick: ((User, ProfessionalBadge) -> Unit)? = null
) {
    val typeColor = Color(response.responseType.badgeColorHex)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("emergency_response_card_${response.id}"),
        shape = RoundedCornerShape(14.dp),
        color = if (response.isMarkedHelpful) VetoSuccessContainer else VetoSurfaceVariant,
        border = BorderStroke(
            width = if (response.isMarkedHelpful) 2.dp else 1.dp,
            color = if (response.isMarkedHelpful) VetoSuccess else Color.Transparent
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Marked Helpful Banner
            if (response.isMarkedHelpful) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Marked Helpful",
                        tint = VetoSuccess,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Marked Most Helpful by Case Author",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = VetoOnSuccessContainer
                    )
                }
            }

            // Author Header & Response Type
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(VetoPrimaryDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = response.authorAvatarInitials.ifBlank { response.authorName.take(2).uppercase() },
                            color = Color.White,
                            style = VetoTypography.badge
                        )
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = response.authorName,
                                style = VetoTypography.secondaryDescription,
                                fontWeight = FontWeight.Bold,
                                color = VetoTextHeading
                            )
                            if (response.authorVerificationStatus == VerificationStatus.VERIFIED) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = "Verified DVM",
                                    tint = VetoBadgeGold,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = "${response.authorProfessionalTitle} • ${response.createdAt}",
                            style = VetoTypography.caption,
                            color = VetoTextSecondary
                        )
                        val responderUser = remember(response) {
                            User(
                                id = response.authorId,
                                name = response.authorName,
                                title = response.authorProfessionalTitle,
                                specialty = response.authorSpecialties.firstOrNull().orEmpty(),
                                userType = UserType.VETERINARIAN,
                                verificationStatus = response.authorVerificationStatus,
                                professionalBadges = response.authorBadges
                            )
                        }
                        val responderBadges = badgeResolver(responderUser)
                        if (responderBadges.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            ProfessionalBadgeRow(
                                badges = responderBadges,
                                compact = true,
                                maxVisible = 3,
                                onBadgeClick = onBadgeClick?.let { cb -> { b -> cb(responderUser, b) } }
                            )
                        }
                    }
                }

                // Response Type Badge
                Surface(
                    color = typeColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, typeColor.copy(alpha = 0.3f)),
                    modifier = Modifier.align(Alignment.CenterVertically)
                ) {
                    Text(
                        text = response.responseType.displayName,
                        style = VetoTypography.badge,
                        color = typeColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            // Response Content
            Text(
                text = response.content,
                style = VetoTypography.body,
                color = VetoTextHeading
            )

            // Actions: Upvote Helpful & Case Author "Mark as Helpful"
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Helpful vote button for peers
                Surface(
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .clickable { onToggleVote() }
                        .testTag("vote_helpful_response_${response.id}"),
                    color = if (response.isVotedHelpfulByMe) VetoIceTeal else VetoCardBackground,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (response.isVotedHelpfulByMe) VetoPrimary else VetoSurfaceVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (response.isVotedHelpfulByMe) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                            contentDescription = null,
                            tint = if (response.isVotedHelpfulByMe) VetoPrimary else VetoTextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${response.helpfulVotes} Helpful",
                            style = VetoTypography.badge,
                            color = if (response.isVotedHelpfulByMe) VetoPrimary else VetoTextSecondary
                        )
                    }
                }

                // Author "Mark Helpful" trigger
                if (isCaseAuthor) {
                    TextButton(
                        onClick = onToggleHelpful,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("author_mark_helpful_${response.id}")
                    ) {
                        Icon(
                            imageVector = if (response.isMarkedHelpful) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = if (response.isMarkedHelpful) Color(0xFF16A34A) else VetoPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (response.isMarkedHelpful) "Marked Helpful" else "Mark as Helpful",
                            style = VetoTypography.compactButton,
                            color = if (response.isMarkedHelpful) Color(0xFF16A34A) else VetoPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SignalmentBadge(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = VetoBackground,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(text = label, style = VetoTypography.caption, color = VetoTextSecondary)
            Text(text = value, style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
        }
    }
}

@Composable
private fun VitalSignBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = VetoBackground,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(text = label, style = VetoTypography.caption, color = VetoTextSecondary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = value, style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
        }
    }
}
