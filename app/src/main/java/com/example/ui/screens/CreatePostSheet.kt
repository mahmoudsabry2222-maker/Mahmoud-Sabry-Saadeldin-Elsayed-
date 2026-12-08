@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.validation.HashtagNormalizer
import com.example.core.validation.PostValidator
import com.example.models.*
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

@Composable
fun CreatePostSheet(
    draftPost: DraftPost? = null,
    onDismiss: () -> Unit,
    onSaveDraft: (title: String, content: String, category: String, postType: PostType, hashtags: List<String>, pollOptions: List<String>) -> Unit,
    onSubmit: (
        title: String,
        content: String,
        hashtags: List<String>,
        category: String,
        postType: PostType,
        pollOptions: List<String>,
        references: List<Reference>
    ) -> Unit
) {
    var title by remember { mutableStateOf(draftPost?.title ?: "") }
    var content by remember { mutableStateOf(draftPost?.content ?: "") }
    var selectedCategory by remember { mutableStateOf(draftPost?.category ?: PostCategory.CLINICAL.displayName) }
    var selectedPostType by remember { mutableStateOf(draftPost?.postType ?: PostType.CLINICAL_DISCUSSION) }
    var hashtagInput by remember { mutableStateOf("") }
    var tagsList by remember { mutableStateOf(draftPost?.hashtags ?: listOf("VeterinaryMedicine", "ClinicalPearl")) }

    // Poll options
    var pollOption1 by remember { mutableStateOf(draftPost?.pollOptions?.getOrNull(0) ?: "Option A") }
    var pollOption2 by remember { mutableStateOf(draftPost?.pollOptions?.getOrNull(1) ?: "Option B") }
    var pollOption3 by remember { mutableStateOf(draftPost?.pollOptions?.getOrNull(2) ?: "") }

    // Evidence citation
    var refTitle by remember { mutableStateOf("") }
    var refJournal by remember { mutableStateOf("") }
    var refYear by remember { mutableStateOf("2024") }
    var showReferenceForm by remember { mutableStateOf(false) }

    // Attachment indicators
    var attachedImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var attachedVideo by remember { mutableStateOf<String?>(null) }

    // Discard Dialog
    var showDiscardConfirmDialog by remember { mutableStateOf(false) }

    val charCount = content.length
    val isContentValid = content.trim().isNotEmpty() && charCount <= PostValidator.MAX_CONTENT_LENGTH
    val isTitleValid = title.trim().isNotEmpty()

    if (showDiscardConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirmDialog = false },
            title = { Text("Save as Draft?", fontWeight = FontWeight.Bold, color = VetoTextHeading) },
            text = { Text("You have unsaved changes in your clinical post. Would you like to save it to your local drafts?", color = VetoTextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        val pollOpts = if (selectedPostType == PostType.POLL) listOfNotNull(pollOption1.takeIf { it.isNotBlank() }, pollOption2.takeIf { it.isNotBlank() }, pollOption3.takeIf { it.isNotBlank() }) else emptyList()
                        onSaveDraft(title, content, selectedCategory, selectedPostType, tagsList, pollOpts)
                        showDiscardConfirmDialog = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary)
                ) {
                    Text("Save Draft", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirmDialog = false
                        onDismiss()
                    }
                ) {
                    Text("Discard", color = VetoError)
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (content.isNotBlank() || title.isNotBlank()) {
                showDiscardConfirmDialog = true
            } else {
                onDismiss()
            }
        },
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
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            VetoSheetHeader(
                title = "Create Clinical Post",
                leadingIcon = Icons.Filled.Create,
                onDismiss = {
                    if (content.isNotBlank() || title.isNotBlank()) {
                        showDiscardConfirmDialog = true
                    } else {
                        onDismiss()
                    }
                },
                trailingActions = {
                    if (content.isNotBlank() || title.isNotBlank()) {
                        TextButton(
                            onClick = {
                                val pollOpts = if (selectedPostType == PostType.POLL) {
                                    listOfNotNull(
                                        pollOption1.takeIf { it.isNotBlank() },
                                        pollOption2.takeIf { it.isNotBlank() },
                                        pollOption3.takeIf { it.isNotBlank() }
                                    )
                                } else emptyList()
                                onSaveDraft(title, content, selectedCategory, selectedPostType, tagsList, pollOpts)
                                onDismiss()
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Save Draft", color = VetoPrimary, style = VetoTypography.compactButton)
                        }
                    }
                }
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Post Format Selector
                item {
                    Text("Post Format", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PostType.values().forEach { pt ->
                            FilterChip(
                                selected = selectedPostType == pt,
                                onClick = { selectedPostType = pt },
                                label = { Text(pt.label, style = MaterialTheme.typography.labelSmall, fontWeight = if (selectedPostType == pt) FontWeight.Bold else FontWeight.Medium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VetoPrimary,
                                    selectedLabelColor = Color.White,
                                    containerColor = VetoIceTeal,
                                    labelColor = VetoTextHeading
                                ),
                                border = null
                            )
                        }
                    }
                }

                // Category Selector
                item {
                    Text("Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PostCategory.values().forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat.displayName,
                                onClick = { selectedCategory = cat.displayName },
                                label = { Text(cat.displayName, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VetoSecondary,
                                    selectedLabelColor = Color.White,
                                    containerColor = VetoSurfaceVariant,
                                    labelColor = VetoTextHeading
                                ),
                                border = null
                            )
                        }
                    }
                }

                // Title Input
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Clinical Subject / Inquiry Title *") },
                        placeholder = { Text("e.g. Managing refractory hypokalemia in feline CKD") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = VetoCardBackground,
                            unfocusedContainerColor = VetoCardBackground,
                            focusedBorderColor = VetoPrimary,
                            unfocusedBorderColor = VetoOutline
                        )
                    )
                }

                // Content Input & Character Counter
                item {
                    Column {
                        OutlinedTextField(
                            value = content,
                            onValueChange = { content = it },
                            label = { Text("Clinical Description & Findings *", style = VetoTypography.inputLabel) },
                            placeholder = { Text("Share case details, surgical findings, drug dosage rationale, or diagnostic inquiry...", style = VetoTypography.inputPlaceholder) },
                            textStyle = VetoTypography.inputText,
                            minLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 140.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = VetoCardBackground,
                                unfocusedContainerColor = VetoCardBackground,
                                focusedBorderColor = VetoPrimary,
                                unfocusedBorderColor = VetoOutline
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = "$charCount / ${PostValidator.MAX_CONTENT_LENGTH}",
                                style = VetoTypography.caption,
                                color = if (charCount > PostValidator.MAX_CONTENT_LENGTH) VetoError else VetoTextSubtle
                            )
                        }
                    }
                }

                // Media Attachments
                item {
                    Surface(
                        color = VetoCardBackground,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, VetoCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Media & Clinical Imagery", style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        attachedImages = attachedImages + "img_radiograph_${attachedImages.size + 1}.jpg"
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Icon(Icons.Filled.Image, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Image", style = VetoTypography.compactButton)
                                }

                                OutlinedButton(
                                    onClick = {
                                        attachedVideo = "surgical_clip_${System.currentTimeMillis()}.mp4"
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Icon(Icons.Filled.Videocam, contentDescription = null, tint = VetoSecondary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Video", style = VetoTypography.compactButton)
                                }
                            }

                            if (attachedImages.isNotEmpty() || attachedVideo != null) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    attachedImages.forEachIndexed { idx, name ->
                                        Surface(
                                            color = VetoIceTeal,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(name, style = MaterialTheme.typography.labelSmall, color = VetoPrimary)
                                                IconButton(
                                                    onClick = { attachedImages = attachedImages.filterIndexed { i, _ -> i != idx } },
                                                    modifier = Modifier.size(18.dp)
                                                ) {
                                                    Icon(Icons.Filled.Close, contentDescription = "Remove", modifier = Modifier.size(12.dp))
                                                }
                                            }
                                        }
                                    }
                                    attachedVideo?.let { vName ->
                                        Surface(
                                            color = VetoSecondary.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(vName, style = MaterialTheme.typography.labelSmall, color = VetoSecondary)
                                                IconButton(
                                                    onClick = { attachedVideo = null },
                                                    modifier = Modifier.size(18.dp)
                                                ) {
                                                    Icon(Icons.Filled.Close, contentDescription = "Remove", modifier = Modifier.size(12.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Poll Choices if POLL format
                if (selectedPostType == PostType.POLL) {
                    item {
                        Surface(
                            color = VetoCardBackground,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, VetoCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val fieldColors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = VetoBackground,
                                    unfocusedContainerColor = VetoBackground,
                                    focusedBorderColor = VetoPrimary,
                                    unfocusedBorderColor = VetoOutline
                                )
                                Text("Poll Options", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = VetoPrimary)
                                OutlinedTextField(
                                    value = pollOption1,
                                    onValueChange = { pollOption1 = it },
                                    label = { Text("Choice 1 *") },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = pollOption2,
                                    onValueChange = { pollOption2 = it },
                                    label = { Text("Choice 2 *") },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = pollOption3,
                                    onValueChange = { pollOption3 = it },
                                    label = { Text("Choice 3 (Optional)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    singleLine = true
                                )
                            }
                        }
                    }
                }

                // Evidence Citation form
                item {
                    Surface(
                        color = VetoCardBackground,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, VetoCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Peer Reference Citation (Optional)",
                                    style = VetoTypography.label,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { showReferenceForm = !showReferenceForm },
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Text(if (showReferenceForm) "Hide" else "+ Add", color = VetoPrimary, style = VetoTypography.compactButton)
                                }
                            }

                            AnimatedVisibility(visible = showReferenceForm) {
                                val refFieldColors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = VetoBackground,
                                    unfocusedContainerColor = VetoBackground,
                                    focusedBorderColor = VetoPrimary,
                                    unfocusedBorderColor = VetoOutline
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = refTitle,
                                        onValueChange = { refTitle = it },
                                        label = { Text("Study or Guidelines Title", style = VetoTypography.inputLabel) },
                                        placeholder = { Text("e.g. 2024 ACVIM Consensus Statement", style = VetoTypography.inputPlaceholder) },
                                        textStyle = VetoTypography.inputText,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = refFieldColors,
                                        singleLine = true
                                    )
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = refJournal,
                                            onValueChange = { refJournal = it },
                                            label = { Text("Journal / Source", style = VetoTypography.inputLabel) },
                                            textStyle = VetoTypography.inputText,
                                            modifier = Modifier
                                                .weight(1.6f)
                                                .widthIn(min = 140.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = refFieldColors,
                                            singleLine = true
                                        )
                                        OutlinedTextField(
                                            value = refYear,
                                            onValueChange = { refYear = it },
                                            label = { Text("Year", style = VetoTypography.inputLabel) },
                                            textStyle = VetoTypography.inputText,
                                            modifier = Modifier
                                                .weight(1f)
                                                .widthIn(min = 90.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = refFieldColors,
                                            singleLine = true
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Hashtags
                item {
                    Surface(
                        color = VetoCardBackground,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, VetoCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Hashtags & Topics", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = VetoTextHeading)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = hashtagInput,
                                    onValueChange = { hashtagInput = it },
                                    placeholder = { Text("Add topic (e.g. Nephrology, EquineSurgery)", style = MaterialTheme.typography.bodySmall) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = VetoBackground,
                                        unfocusedContainerColor = VetoBackground,
                                        focusedBorderColor = VetoPrimary,
                                        unfocusedBorderColor = VetoOutline
                                    ),
                                    singleLine = true
                                )
                                Button(
                                    onClick = {
                                        if (hashtagInput.isNotBlank()) {
                                            val normalized = HashtagNormalizer.normalize(hashtagInput)
                                            tagsList = (tagsList + normalized).distinct()
                                            hashtagInput = ""
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary)
                                ) {
                                    Text("Add", color = Color.White)
                                }
                            }

                            if (tagsList.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    tagsList.forEach { tag ->
                                        Surface(
                                            color = VetoIceTeal,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("#$tag", style = MaterialTheme.typography.labelSmall, color = VetoPrimary, fontWeight = FontWeight.Bold)
                                                Spacer(modifier = Modifier.width(4.dp))
                                                IconButton(
                                                    onClick = { tagsList = tagsList.filterNot { it == tag } },
                                                    modifier = Modifier.size(16.dp)
                                                ) {
                                                    Icon(Icons.Filled.Close, contentDescription = "Remove", modifier = Modifier.size(12.dp))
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

            // Publish Footer
            Surface(
                color = VetoCardBackground,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, VetoCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(16.dp)) {
                    Button(
                        onClick = {
                            if (isTitleValid && isContentValid) {
                                val pollOpts = if (selectedPostType == PostType.POLL) {
                                    listOfNotNull(
                                        pollOption1.takeIf { it.isNotBlank() },
                                        pollOption2.takeIf { it.isNotBlank() },
                                        pollOption3.takeIf { it.isNotBlank() }
                                    )
                                } else emptyList()

                                val refs = if (refTitle.isNotBlank()) {
                                    listOf(
                                        Reference(
                                            id = "ref_${System.currentTimeMillis()}",
                                            title = refTitle,
                                            authors = "Peer Contributor",
                                            journalOrBook = refJournal.ifBlank { "Veterinary Medical Journal" },
                                            publicationYear = refYear.toIntOrNull() ?: 2024
                                        )
                                    )
                                } else emptyList()

                                onSubmit(title.trim(), content.trim(), tagsList, selectedCategory, selectedPostType, pollOpts, refs)
                            }
                        },
                        enabled = isTitleValid && isContentValid,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary)
                    ) {
                        Text(
                            text = "Publish to VETO Peer Community",
                            style = VetoTypography.button,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
