package com.example.ui.screens.learning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.location.EgyptLocationDataset
import com.example.core.util.CurrencyFormatter
import com.example.core.validation.TrainingRegistrationValidator
import com.example.models.*
import com.example.ui.components.SectionHeader
import com.example.ui.components.VetoBrandHeader
import com.example.ui.screens.location.ClinicLocationPickerSheet
import com.example.ui.theme.*
import java.util.UUID

/**
 * Veterinary Training & Workshop Registration Screen.
 *
 * Implements:
 * - Bilingual (English & Arabic) titles and descriptions
 * - Formats: In-Person, Online, or Hybrid
 * - Speciality, target audience, prerequisites, and learning objectives
 * - Seat capacity and price validation (free or paid)
 * - Egyptian administrative hierarchy (Governorate -> City -> District) with cascading reset
 * - Reusable map location picker for in-person venue coordinates (zero Google Maps API key)
 * - Concurrency & review status: initiates in PENDING_REVIEW unless authorized
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RegisterTrainingScreen(
    currentUser: User,
    onBack: () -> Unit,
    onSubmitTraining: (Training) -> Unit,
    modifier: Modifier = Modifier
) {
    // Basic Information
    var titleEn by remember { mutableStateOf("") }
    var titleAr by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var format by remember { mutableStateOf(TrainingFormat.IN_PERSON) }
    var category by remember { mutableStateOf(TrainingCategory.SURGERY) }
    var specialty by remember { mutableStateOf("Soft Tissue & Orthopedic Surgery") }
    var targetAudience by remember { mutableStateOf("Veterinary practitioners and fresh graduates") }
    var prerequisites by remember { mutableStateOf("Basic veterinary surgical anatomy") }
    var objectives by remember { mutableStateOf("Master procedural techniques and postoperative care") }

    // Schedule & Capacity
    var seatsTotalStr by remember { mutableStateOf("20") }
    var priceStr by remember { mutableStateOf("0") }
    var currency by remember { mutableStateOf("EGP") }
    var startDate by remember { mutableStateOf("Nov 15, 2026") }
    var endDate by remember { mutableStateOf("Nov 17, 2026") }
    var duration by remember { mutableStateOf("2 Days (16 CPD Hours)") }
    var cpdPointsStr by remember { mutableStateOf("16") }

    // Location (for In-Person & Hybrid)
    var selectedGovernorateId by remember { mutableStateOf("CAIRO") }
    var selectedCityId by remember { mutableStateOf<String?>("CAIRO_NASR_CITY") }
    var selectedDistrictId by remember { mutableStateOf<String?>(null) }
    var venueName by remember { mutableStateOf("") }
    var venueStreetAddress by remember { mutableStateOf("") }

    var trainingLocation by remember {
        mutableStateOf(
            Location(
                id = "loc_${UUID.randomUUID().toString().take(8)}",
                governorateId = "CAIRO",
                cityId = "CAIRO_NASR_CITY",
                latitude = 30.0561,
                longitude = 31.3439,
                address = ""
            )
        )
    }
    var isMapPickerOpen by remember { mutableStateOf(false) }

    // Validation & Error Handling
    var validationError by remember { mutableStateOf<String?>(null) }

    val governorates: List<Governorate> = remember { EgyptLocationDataset.getAllGovernorates() }
    val cities: List<City> = remember(selectedGovernorateId) {
        EgyptLocationDataset.getCitiesInGovernorate(selectedGovernorateId)
    }
    val districts: List<District> = remember(selectedCityId) {
        selectedCityId?.let { EgyptLocationDataset.getDistrictsInCity(it) } ?: emptyList()
    }

    Scaffold(
        topBar = {
            VetoBrandHeader(
                title = "Register Training Opportunity",
                subtitle = "تسجيل ورشة عمل أو برنامج تدريبي بيطري",
                onBack = onBack,
                backTestTag = "register_training_back_button",
                applyStatusBarPadding = true
            )
        },
        containerColor = VetoBackground,
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            // Error banner
            validationError?.let { err ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Error",
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // Section 1: Basic Information
            Text(
                text = "Program Details",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = titleEn,
                onValueChange = { titleEn = it; validationError = null },
                label = { Text("Training Title (English) *") },
                placeholder = { Text("e.g. Small Animal Fracture Management") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("training_title_input"),
                singleLine = true
            )

            OutlinedTextField(
                value = titleAr,
                onValueChange = { titleAr = it },
                label = { Text("Training Title (Arabic)") },
                placeholder = { Text("مثال: ورشة عمل جراحة العظام وتثبيت الكسور") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("training_title_ar_input"),
                singleLine = true
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it; validationError = null },
                label = { Text("Course Description *") },
                placeholder = { Text("Outline training objectives, curriculum, and hands-on modules...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("training_description_input"),
                minLines = 3
            )

            // Section 2: Format Selector
            Text(
                text = "Training Format *",
                style = VetoTypography.sectionHeading,
                color = MaterialTheme.colorScheme.primary
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = format == TrainingFormat.IN_PERSON,
                    onClick = { format = TrainingFormat.IN_PERSON },
                    label = { Text("In-Person (حضوري)", style = VetoTypography.badge) },
                    leadingIcon = {
                        Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("training_format_in_person")
                )
                FilterChip(
                    selected = format == TrainingFormat.ONLINE,
                    onClick = { format = TrainingFormat.ONLINE },
                    label = { Text("Online (أونلاين)", style = VetoTypography.badge) },
                    leadingIcon = {
                        Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("training_format_online")
                )
                FilterChip(
                    selected = format == TrainingFormat.HYBRID,
                    onClick = { format = TrainingFormat.HYBRID },
                    label = { Text("Hybrid (مدمج)", style = VetoTypography.badge) },
                    leadingIcon = {
                        Icon(Icons.Default.Devices, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("training_format_hybrid")
                )
            }

            // Section 3: Specialty & Category
            OutlinedTextField(
                value = specialty,
                onValueChange = { specialty = it },
                label = { Text("Specialty / Clinical Field") },
                textStyle = VetoTypography.inputText,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = targetAudience,
                onValueChange = { targetAudience = it },
                label = { Text("Target Audience") },
                textStyle = VetoTypography.inputText,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = prerequisites,
                onValueChange = { prerequisites = it },
                label = { Text("Prerequisites") },
                textStyle = VetoTypography.inputText,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = objectives,
                onValueChange = { objectives = it },
                label = { Text("Learning Objectives") },
                textStyle = VetoTypography.inputText,
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

            // Section 4: Capacity & Pricing
            Text(
                text = "Capacity & Pricing",
                style = VetoTypography.sectionHeading,
                color = MaterialTheme.colorScheme.primary
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 2
            ) {
                OutlinedTextField(
                    value = seatsTotalStr,
                    onValueChange = { seatsTotalStr = it.filter { ch -> ch.isDigit() }; validationError = null },
                    label = { Text("Available Seats *") },
                    textStyle = VetoTypography.inputText,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 140.dp)
                        .testTag("training_seats_input"),
                    singleLine = true
                )

                OutlinedTextField(
                    value = cpdPointsStr,
                    onValueChange = { cpdPointsStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("CPD Hours / Points") },
                    textStyle = VetoTypography.inputText,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 140.dp),
                    singleLine = true
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 2
            ) {
                OutlinedTextField(
                    value = priceStr,
                    onValueChange = { priceStr = it; validationError = null },
                    label = { Text("Price (0 for Free)") },
                    textStyle = VetoTypography.inputText,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 140.dp)
                        .testTag("training_price_input"),
                    singleLine = true
                )

                OutlinedTextField(
                    value = currency,
                    onValueChange = { currency = it.uppercase().take(6) },
                    label = { Text("Currency (Default: EGP)") },
                    textStyle = VetoTypography.inputText,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 140.dp),
                    singleLine = true
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 2
            ) {
                OutlinedTextField(
                    value = startDate,
                    onValueChange = { startDate = it },
                    label = { Text("Start Date") },
                    textStyle = VetoTypography.inputText,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 140.dp),
                    singleLine = true
                )

                OutlinedTextField(
                    value = endDate,
                    onValueChange = { endDate = it },
                    label = { Text("End Date") },
                    textStyle = VetoTypography.inputText,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 140.dp),
                    singleLine = true
                )
            }

            // Section 5: Location & Venue
            if (format != TrainingFormat.ONLINE) {
                Text(
                    text = "Venue Location (In-Person / Hybrid)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = venueName,
                    onValueChange = { venueName = it },
                    label = { Text("Venue / Center Name") },
                    placeholder = { Text("e.g. Cairo Veterinary Training Academy") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Governorate Selector
                var isGovExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = isGovExpanded,
                    onExpandedChange = { isGovExpanded = it }
                ) {
                    val currentGov = EgyptLocationDataset.getGovernorate(selectedGovernorateId)
                    OutlinedTextField(
                        value = "${currentGov?.nameEn ?: ""} / ${currentGov?.nameAr ?: ""}",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Governorate (المحافظة) *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isGovExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                            .testTag("training_governorate_select")
                    )
                    ExposedDropdownMenu(
                        expanded = isGovExpanded,
                        onDismissRequest = { isGovExpanded = false }
                    ) {
                        governorates.forEach { gov ->
                            DropdownMenuItem(
                                text = { Text("${gov.nameEn} (${gov.nameAr})") },
                                onClick = {
                                    selectedGovernorateId = gov.id
                                    selectedCityId = null
                                    selectedDistrictId = null
                                    isGovExpanded = false
                                    // Update location coordinates toward governorate center
                                    trainingLocation = trainingLocation.copy(
                                        governorateId = gov.id,
                                        cityId = "",
                                        districtId = "",
                                        latitude = gov.latitude,
                                        longitude = gov.longitude
                                    )
                                }
                            )
                        }
                    }
                }

                // City Selector
                if (cities.isNotEmpty()) {
                    var isCityExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = isCityExpanded,
                        onExpandedChange = { isCityExpanded = it }
                    ) {
                        val currentCity = selectedCityId?.let { EgyptLocationDataset.getCity(it) }
                        OutlinedTextField(
                            value = currentCity?.let { "${it.nameEn} / ${it.nameAr}" } ?: "Select City...",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("City / Center (المدينة / المركز)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isCityExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                .testTag("training_city_select")
                        )
                        ExposedDropdownMenu(
                            expanded = isCityExpanded,
                            onDismissRequest = { isCityExpanded = false }
                        ) {
                            cities.forEach { city ->
                                DropdownMenuItem(
                                    text = { Text("${city.nameEn} (${city.nameAr})") },
                                    onClick = {
                                        selectedCityId = city.id
                                        selectedDistrictId = null
                                        isCityExpanded = false
                                        trainingLocation = trainingLocation.copy(
                                            cityId = city.id,
                                            districtId = "",
                                            latitude = city.latitude,
                                            longitude = city.longitude
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = venueStreetAddress,
                    onValueChange = { venueStreetAddress = it },
                    label = { Text("Street Address") },
                    placeholder = { Text("e.g. 14 Abbas El-Akkad St, Floor 2") },
                    modifier = Modifier.fillMaxWidth()
                )

                // In-App Map Picker Button
                OutlinedButton(
                    onClick = { isMapPickerOpen = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("training_map_picker_button"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (trainingLocation.hasValidCoordinates) {
                            "Coordinates: %.4f, %.4f (Click to Edit)".format(
                                trainingLocation.latitude,
                                trainingLocation.longitude
                            )
                        } else {
                            "Select Precise Location on Map (In-App)"
                        }
                    )
                }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Online training sessions do not require a physical venue or coordinates. Enrolled participants will receive the virtual masterclass link.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Submit Button
            Button(
                onClick = {
                    val seats = seatsTotalStr.toIntOrNull() ?: 0
                    val price = priceStr.toDoubleOrNull() ?: 0.0
                    val cpd = cpdPointsStr.toIntOrNull() ?: 12

                    val validation = TrainingRegistrationValidator.validate(
                        title = titleEn,
                        description = description,
                        format = format,
                        seatsTotal = seats,
                        price = price,
                        governorateId = if (format == TrainingFormat.ONLINE) null else selectedGovernorateId,
                        latitude = if (format == TrainingFormat.ONLINE) null else trainingLocation.latitude,
                        longitude = if (format == TrainingFormat.ONLINE) null else trainingLocation.longitude
                    )

                    if (!validation.isValid) {
                        validationError = validation.errorMessage
                        return@Button
                    }

                    val finalLocation = if (format == TrainingFormat.ONLINE) {
                        null
                    } else {
                        trainingLocation.copy(
                            governorateId = selectedGovernorateId,
                            cityId = selectedCityId ?: "",
                            districtId = selectedDistrictId ?: "",
                            address = if (venueStreetAddress.isNotBlank()) venueStreetAddress else venueName
                        )
                    }

                    // Auto-approve if verified specialist/trainer, else review pending
                    val initialStatus = if (currentUser.userType == UserType.SPECIALIST ||
                        currentUser.userType == UserType.TRAINER ||
                        currentUser.verificationStatus == VerificationStatus.VERIFIED
                    ) {
                        TrainingApprovalStatus.APPROVED
                    } else {
                        TrainingApprovalStatus.PENDING_REVIEW
                    }

                    val newTraining = Training(
                        id = "train_${UUID.randomUUID().toString().take(8)}",
                        title = titleEn.trim(),
                        titleAr = if (titleAr.isNotBlank()) titleAr.trim() else titleEn.trim(),
                        trainer = currentUser,
                        description = description.trim(),
                        category = category,
                        location = if (format == TrainingFormat.ONLINE) "Online Masterclass" else (if (venueName.isNotBlank()) venueName else "In-Person Clinic Venue"),
                        isOnline = format == TrainingFormat.ONLINE,
                        format = format,
                        duration = duration,
                        seatsTotal = seats,
                        seatsLeft = seats,
                        seatsReserved = 0,
                        price = price,
                        currency = CurrencyFormatter.normalizeCurrencyCode(currency),
                        startDate = startDate,
                        endDate = endDate,
                        targetAudience = targetAudience,
                        prerequisites = if (prerequisites.isNotBlank()) listOf(prerequisites) else emptyList(),
                        learningObjectives = if (objectives.isNotBlank()) listOf(objectives) else emptyList(),
                        cpdPoints = cpd,
                        specialty = specialty,
                        trainingType = when (format) {
                            TrainingFormat.ONLINE -> TrainingType.WEBINAR
                            TrainingFormat.HYBRID -> TrainingType.CASE_BASED
                            TrainingFormat.IN_PERSON -> TrainingType.WET_LAB
                        },
                        approvalStatus = initialStatus,
                        providerUserId = currentUser.id,
                        venueName = venueName,
                        locationDetail = finalLocation
                    )

                    onSubmitTraining(newTraining)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("training_submit_button"),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Submit Training Opportunity",
                    style = VetoTypography.button,
                    textAlign = TextAlign.Center
                )
            }
        }
        }
    }

    // In-App Map Location Picker Sheet
    if (isMapPickerOpen && format != TrainingFormat.ONLINE) {
        ClinicLocationPickerSheet(
            initialLocation = trainingLocation,
            governorateId = selectedGovernorateId,
            cityId = selectedCityId,
            onLocationConfirmed = { pickedLocation ->
                trainingLocation = pickedLocation
                isMapPickerOpen = false
            },
            onDismiss = { isMapPickerOpen = false }
        )
    }
}
