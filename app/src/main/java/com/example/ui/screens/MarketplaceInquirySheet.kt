package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.util.CurrencyFormatter
import com.example.models.MarketplaceListing
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MarketplaceInquirySheet(
    listing: MarketplaceListing,
    onDismiss: () -> Unit,
    onSendInquiry: (message: String, offeredPrice: Double?, phone: String?, email: String?) -> Unit
) {
    var message by remember {
        mutableStateOf("Hello ${listing.sellerName}, I am interested in your ${listing.title}. Is it available for inspection and biomedical testing?")
    }
    var offerPriceText by remember { mutableStateOf("") }
    var phoneText by remember { mutableStateOf("") }
    var emailText by remember { mutableStateOf("") }
    var messageError by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (message.trim().isEmpty()) {
            messageError = "Please enter an inquiry message for the seller"
            return
        }
        val offer = offerPriceText.trim().toDoubleOrNull()
        onSendInquiry(
            message.trim(),
            offer,
            phoneText.trim().ifEmpty { null },
            emailText.trim().ifEmpty { null }
        )
    }

    val isArabic = LocalConfiguration.current.locales[0].language.startsWith("ar")
    val listingSymbol = CurrencyFormatter.displaySymbol(listing.currency, isArabic)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = VetoCardBackground,
        unfocusedContainerColor = VetoCardBackground,
        focusedBorderColor = VetoPrimary,
        unfocusedBorderColor = VetoOutline
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VetoBackground,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = VetoOutline)
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .fillMaxHeight()
            ) {
                VetoSheetHeader(
                    title = "Send Equipment Inquiry",
                    subtitle = "Contacting ${listing.sellerName} regarding listing",
                    onDismiss = onDismiss
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Item mini overview
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = VetoCardBackground,
                            border = BorderStroke(1.dp, VetoCardBorder)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = listing.title,
                                    style = VetoTypography.cardTitle,
                                    color = VetoTextHeading
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Listed at: ${
                                        CurrencyFormatter.formatPrice(
                                            amount = listing.price,
                                            currency = listing.currency,
                                            isArabic = isArabic,
                                            isPriceOnRequest = listing.isPriceOnRequest
                                        )
                                    } • ${listing.condition.displayName}",
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Message text
                    item {
                        Column {
                            Text(text = "Your Inquiry Message *", style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoTextHeading)
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = message,
                                onValueChange = {
                                    message = it
                                    if (messageError != null) messageError = null
                                },
                                placeholder = { Text("Ask about equipment state, service records, shipment, or testing...", style = VetoTypography.inputPlaceholder) },
                                textStyle = VetoTypography.inputText,
                                isError = messageError != null,
                                supportingText = messageError?.let { { Text(it, style = VetoTypography.caption, color = VetoError) } },
                                minLines = 4,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors
                            )
                        }
                    }

                    // Make an Offer (optional)
                    item {
                        Column {
                            Text(
                                text = stringResource(R.string.marketplace_make_offer_egp_label, listingSymbol),
                                style = VetoTypography.label,
                                fontWeight = FontWeight.Bold,
                                color = VetoTextHeading
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = offerPriceText,
                                onValueChange = { offerPriceText = it },
                                placeholder = { Text("e.g. 42000", style = VetoTypography.inputPlaceholder) },
                                textStyle = VetoTypography.inputText,
                                leadingIcon = { Text(listingSymbol, style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoPrimary, modifier = Modifier.padding(start = 12.dp)) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                singleLine = true
                            )
                        }
                    }

                    // Buyer contact info (optional)
                    item {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            maxItemsInEachRow = 2
                        ) {
                            OutlinedTextField(
                                value = phoneText,
                                onValueChange = { phoneText = it },
                                label = { Text("Direct Phone (Optional)", style = VetoTypography.inputLabel) },
                                placeholder = { Text("+20 10...", style = VetoTypography.inputPlaceholder) },
                                textStyle = VetoTypography.inputText,
                                modifier = Modifier
                                    .weight(1f)
                                    .widthIn(min = 135.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = emailText,
                                onValueChange = { emailText = it },
                                label = { Text("Email (Optional)", style = VetoTypography.inputLabel) },
                                placeholder = { Text("dr@veto.app", style = VetoTypography.inputPlaceholder) },
                                textStyle = VetoTypography.inputText,
                                modifier = Modifier
                                    .weight(1f)
                                    .widthIn(min = 135.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                singleLine = true
                            )
                        }
                    }
                }

                // Bottom CTA
                Surface(
                    color = VetoCardBackground,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, VetoOutlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Cancel", style = VetoTypography.button)
                        }

                        Button(
                            onClick = { submit() },
                            modifier = Modifier
                                .weight(1.5f)
                                .heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Send Inquiry", style = VetoTypography.button)
                        }
                    }
                }
            }
        }
    }
}
