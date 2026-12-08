@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens.learning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.models.KnowledgeArticle
import com.example.ui.components.SectionHeader
import com.example.ui.components.VetoPremiumCard
import com.example.ui.components.VetoSheetHeader
import com.example.ui.components.learning.EducationDisclaimerBanner
import com.example.ui.theme.*

@Composable
fun KnowledgeArticleDetailSheet(
    article: KnowledgeArticle,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onDismiss: () -> Unit
) {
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
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            VetoSheetHeader(
                title = article.title,
                subtitle = "${article.source} (${article.publicationYear})",
                leadingIcon = Icons.AutoMirrored.Filled.MenuBook,
                leadingBadgeText = article.category.displayName,
                onDismiss = onDismiss,
                trailingActions = {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (isBookmarked) VetoPrimary else VetoTextSubtle
                        )
                    }
                }
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .weight(1f)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
            ) {
                item {
                    Text(
                        text = article.title,
                        style = VetoTypography.screenTitle,
                        color = VetoTextHeading
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Authors & Source Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                        border = BorderStroke(1.dp, VetoCardBorder)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Authors: ${article.authors.joinToString(", ")}",
                                style = VetoTypography.body,
                                fontWeight = FontWeight.SemiBold,
                                color = VetoTextHeading
                            )
                            Text(
                                text = "Journal: ${article.source} (${article.publicationYear})",
                                style = VetoTypography.secondaryDescription,
                                color = VetoTextSubtle
                            )
                            if (!article.doi.isNullOrBlank()) {
                                Text(
                                    text = "DOI: ${article.doi}",
                                    style = VetoTypography.caption,
                                    color = VetoPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Disclaimer
                    EducationDisclaimerBanner()

                    Spacer(modifier = Modifier.height(16.dp))

                    // Key Clinical Takeaways
                    if (article.keyTakeaways.isNotEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = VetoWarningContainer),
                            border = BorderStroke(1.dp, VetoWarning)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lightbulb,
                                        contentDescription = null,
                                        tint = VetoOnWarningContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "KEY CLINICAL TAKEAWAYS",
                                        style = VetoTypography.badge,
                                        color = VetoOnWarningContainer
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                article.keyTakeaways.forEach { takeaway ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text("•", color = VetoOnWarningContainer, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = takeaway,
                                            style = VetoTypography.secondaryDescription,
                                            color = VetoOnWarningContainer
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // Article Summary
                    Text(
                        text = "Abstract & Summary",
                        style = VetoTypography.sectionHeading,
                        color = VetoTextHeading
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = article.summary,
                        style = VetoTypography.body,
                        color = VetoTextHeading
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Article Full Content
                    Text(
                        text = "Clinical Evidence & Discussion",
                        style = VetoTypography.sectionHeading,
                        color = VetoTextHeading
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = article.content,
                        style = VetoTypography.body,
                        color = VetoTextHeading
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // References
                    if (article.references.isNotEmpty()) {
                        Text(
                            text = "References & Citations",
                            style = VetoTypography.sectionHeading,
                            color = VetoTextHeading
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        article.references.forEach { ref ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                                border = BorderStroke(1.dp, VetoCardBorder)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = ref.title,
                                        style = VetoTypography.secondaryDescription,
                                        fontWeight = FontWeight.Bold,
                                        color = VetoTextHeading
                                    )
                                    Text(
                                        text = "${ref.authors} (${ref.year}) • ${ref.source}",
                                        style = VetoTypography.caption,
                                        color = VetoTextSubtle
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
