package com.example.ui.screens.location

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.location.EgyptLocationDataset
import com.example.core.validation.PhoneValidator
import com.example.core.validation.RequiredValidator
import com.example.models.*
import com.example.ui.components.VetoBrandHeader
import com.example.ui.theme.*
import java.util.UUID

/**
 * Full-featured Veterinary Clinic Registration Screen.
 *
 * Implements:
 * - Bilingual English/Arabic Facility Names
 * - Facility Type & Description
 * - Service Catalog & Supported Species multi-select
 * - Primary & Secondary Phone numbers, Website
 * - Egyptian Administrative Hierarchy (Governorate -> City -> District) with strict cascading reset
 * - Map Location Picker integration (non-GPS dependent, zero-API-key)
 * - 24/7 Emergency Availability & Hours
 * - Authenticated Owner binding (prevents identity spoofing)
 * - Initial VerificationStatus.PENDING status for regulatory compliance
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RegisterClinicScreen(
    currentUser: User,
    onBack: () -> Unit,
    onSubmitClinic: (Clinic) -> Unit,
    modifier: Modifier = Modifier
) {
    // Form fields
    var nameEn by remember { mutableStateOf("") }
    var nameAr by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var facilityType by remember { mutableStateOf(VeterinaryFacilityType.CLINIC) }

    // Geographic Hierarchy
    var selectedGovernorateId by remember { mutableStateOf("CAIRO") }
    var selectedCityId by remember { mutableStateOf<String?>("CAIRO_NASR_CITY") }
    var selectedDistrictId by remember { mutableStateOf<String?>(null) }
    var streetAddress by remember { mutableStateOf("") }

    // Location coordinates & Map Picker
    var clinicLocation by remember {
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

    // Contact & Profile
    var phone by remember { mutableStateOf("+20 ") }
    var secondaryPhone by remember { mutableStateOf("") }
    var website by remember { mutableStateOf("") }
    var openingHours by remember { mutableStateOf("9:00 AM - 10:00 PM") }
    var emergencyAvailable by remember { mutableStateOf(false) }
    var syndicateNumber by remember { mutableStateOf("") }

    // Multi-select Services
    val availableServices = remember {
        listOf(
            "Emergency & Critical Care",
            "General Medicine & Checkups",
            "Soft Tissue Surgery",
            "Orthopedic Surgery",
            "Ultrasound & Imaging",
            "Digital X-Ray / CT",
            "In-House Diagnostics Lab",
            "Vaccination & Deworming",
            "Dental Care & Surgery",
            "Feline Hospitalization Ward",
            "Pet Boarding & Grooming"
        )
    }
    var selectedServices by remember {
        mutableStateOf(setOf("General Medicine & Checkups", "Vaccination & Deworming"))
    }

    // Multi-select Species
    val allSpecies = remember { Species.values().toList() }
    var selectedSpecies by remember {
        mutableStateOf(setOf(Species.CANINE, Species.FELINE))
    }

    // Validation state
    var nameEnError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    var addressError by remember { mutableStateOf<String?>(null) }

    // Dropdown expansion states
    var govMenuExpanded by remember { mutableStateOf(false) }
    var cityMenuExpanded by remember { mutableStateOf(false) }
    var districtMenuExpanded by remember { mutableStateOf(false) }
    var typeMenuExpanded by remember { mutableStateOf(false) }

    // Dynamic Lists based on selected Governorate and City
    val governorates = remember { EgyptLocationDataset.GOVERNORATES }
    val availableCities = remember(selectedGovernorateId) {
        if (!selectedGovernorateId.isBlank()) {
            EgyptLocationDataset.getCitiesByGovernorate(selectedGovernorateId)
        } else emptyList()
    }
    val availableDistricts = remember(selectedCityId) {
        selectedCityId?.let { EgyptLocationDataset.getDistrictsByCity(it) } ?: emptyList()
    }

    fun submitForm() {
        val nameRes = RequiredValidator.validate(nameEn, "Clinic Name (English)")
        val phoneRes = PhoneValidator.validate(phone)
        val addressRes = RequiredValidator.validate(streetAddress, "Street Address")

        nameEnError = nameRes.errorMessage
        phoneError = phoneRes.errorMessage
        addressError = addressRes.errorMessage

        if (nameRes.isValid && phoneRes.isValid && addressRes.isValid) {
            val generatedId = "clinic_${UUID.randomUUID().toString().take(8)}"
            val finalLocation = clinicLocation.copy(
                id = "loc_${UUID.randomUUID().toString().take(8)}",
                governorateId = selectedGovernorateId,
                cityId = selectedCityId ?: "",
                districtId = selectedDistrictId ?: "",
                address = streetAddress.trim(),
                formattedAddress = "${streetAddress.trim()}, ${availableCities.firstOrNull { it.id == selectedCityId }?.nameEn ?: ""}, Egypt"
            )

            val newClinic = Clinic(
                id = generatedId,
                name = nameEn.trim(),
                nameAr = nameAr.trim().ifBlank { nameEn.trim() },
                description = description.trim().ifBlank { "Professional veterinary medical facility providing high-quality care in Egypt." },
                facilityType = facilityType,
                ownerUserId = currentUser.id, // Strictly bound to authenticated user
                location = finalLocation,
                phone = phone.trim(),
                secondaryPhone = secondaryPhone.trim().ifBlank { null },
                website = website.trim().ifBlank { null },
                services = selectedServices.toList(),
                supportedSpecies = selectedSpecies.toList(),
                emergencyAvailable = emergencyAvailable,
                openingHours = openingHours.trim(),
                verificationStatus = VerificationStatus.PENDING,
                rating = 5.0,
                reviewCount = 0,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                isActive = true
            )

            onSubmitClinic(newClinic)
        }
    }

    Scaffold(
        topBar = {
            VetoBrandHeader(
                title = "Register Veterinary Facility",
                subtitle = "Add clinic, hospital, or emergency facility to VETO",
                onBack = onBack,
                backTestTag = "register_clinic_back_btn"
            )
        },
        containerColor = VetoBackground,
        modifier = modifier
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
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Identity Assurance Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = VetoIceTeal,
                border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = VetoPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Verified Practitioner Authentication",
                            style = VetoTypography.sectionHeading,
                            color = VetoTextHeading
                        )
                        Text(
                            text = "This clinic will be registered under your verified profile (${currentUser.name}, UID: ${currentUser.id.take(8)}...).",
                            style = VetoTypography.secondaryDescription,
                            color = VetoTextSecondary
                        )
                    }
                }
            }

            // Section 1: Basic Information
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "1. Facility Identity",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = VetoTextHeading
                    )

                    // English Name
                    OutlinedTextField(
                        value = nameEn,
                        onValueChange = {
                            nameEn = it
                            nameEnError = null
                        },
                        label = { Text("Clinic / Hospital Name (English) *") },
                        placeholder = { Text("e.g. Nile Valley Veterinary Center") },
                        isError = nameEnError != null,
                        supportingText = { nameEnError?.let { Text(it, color = VetoError) } },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinic_name_en_input")
                    )

                    // Arabic Name
                    OutlinedTextField(
                        value = nameAr,
                        onValueChange = { nameAr = it },
                        label = { Text("Facility Name in Arabic (الاسم بالعربية)") },
                        placeholder = { Text("مثال: مركز وادي النيل للطب البيطري") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinic_name_ar_input")
                    )

                    // Facility Type Dropdown
                    ExposedDropdownMenuBox(
                        expanded = typeMenuExpanded,
                        onExpandedChange = { typeMenuExpanded = !typeMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = "${facilityType.displayNameEn} (${facilityType.displayNameAr})",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Facility Type *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                .testTag("facility_type_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = typeMenuExpanded,
                            onDismissRequest = { typeMenuExpanded = false }
                        ) {
                            VeterinaryFacilityType.values().forEach { type ->
                                DropdownMenuItem(
                                    text = { Text("${type.displayNameEn} • ${type.displayNameAr}") },
                                    onClick = {
                                        facilityType = type
                                        typeMenuExpanded = false
                                    },
                                    modifier = Modifier.testTag("facility_type_${type.name}")
                                )
                            }
                        }
                    }

                    // Description
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("About the Practice / Overview") },
                        placeholder = { Text("State medical specialties, trauma theater capabilities, diagnostic lab...") },
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinic_description_input")
                    )
                }
            }

            // Section 2: Administrative Governorate & Cascading Selection
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "2. Egyptian Administrative Location",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = VetoTextHeading
                    )

                    // Governorate Selector
                    ExposedDropdownMenuBox(
                        expanded = govMenuExpanded,
                        onExpandedChange = { govMenuExpanded = !govMenuExpanded }
                    ) {
                        val currentGovName = governorates.firstOrNull { it.id == selectedGovernorateId }?.let { "${it.nameEn} - ${it.nameAr}" } ?: "Select Governorate"
                        OutlinedTextField(
                            value = currentGovName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Governorate (المحافظة) *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = govMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                .testTag("clinic_governorate_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = govMenuExpanded,
                            onDismissRequest = { govMenuExpanded = false }
                        ) {
                            governorates.forEach { gov ->
                                DropdownMenuItem(
                                    text = { Text("${gov.nameEn} • ${gov.nameAr}") },
                                    onClick = {
                                        if (selectedGovernorateId != gov.id) {
                                            selectedGovernorateId = gov.id
                                            // Golden rule: clear incompatible city and district
                                            selectedCityId = null
                                            selectedDistrictId = null
                                            clinicLocation = clinicLocation.copy(
                                                governorateId = gov.id,
                                                latitude = gov.latitude,
                                                longitude = gov.longitude
                                            )
                                        }
                                        govMenuExpanded = false
                                    },
                                    modifier = Modifier.testTag("gov_option_${gov.id}")
                                )
                            }
                        }
                    }

                    // City Selector (Filtered by Governorate)
                    ExposedDropdownMenuBox(
                        expanded = cityMenuExpanded,
                        onExpandedChange = { cityMenuExpanded = !cityMenuExpanded }
                    ) {
                        val currentCityName = availableCities.firstOrNull { it.id == selectedCityId }?.let { "${it.nameEn} - ${it.nameAr}" } ?: "Select City / Center"
                        OutlinedTextField(
                            value = currentCityName,
                            onValueChange = {},
                            readOnly = true,
                            enabled = availableCities.isNotEmpty(),
                            label = { Text("City / Center (المدينة / المركز) *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = cityMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                .testTag("clinic_city_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = cityMenuExpanded,
                            onDismissRequest = { cityMenuExpanded = false }
                        ) {
                            availableCities.forEach { city ->
                                DropdownMenuItem(
                                    text = { Text("${city.nameEn} • ${city.nameAr}") },
                                    onClick = {
                                        if (selectedCityId != city.id) {
                                            selectedCityId = city.id
                                            // Golden rule: clear incompatible district
                                            selectedDistrictId = null
                                            clinicLocation = clinicLocation.copy(
                                                cityId = city.id,
                                                latitude = city.latitude,
                                                longitude = city.longitude
                                            )
                                        }
                                        cityMenuExpanded = false
                                    },
                                    modifier = Modifier.testTag("city_option_${city.id}")
                                )
                            }
                        }
                    }

                    // District Selector (Optional, Filtered by City)
                    if (availableDistricts.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = districtMenuExpanded,
                            onExpandedChange = { districtMenuExpanded = !districtMenuExpanded }
                        ) {
                            val currentDistName = availableDistricts.firstOrNull { it.id == selectedDistrictId }?.let { "${it.nameEn} - ${it.nameAr}" } ?: "All Districts / Area"
                            OutlinedTextField(
                                value = currentDistName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("District / Neighborhood (الحي / المنطقة)") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = districtMenuExpanded) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                    .testTag("clinic_district_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = districtMenuExpanded,
                                onDismissRequest = { districtMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All Districts / Area") },
                                    onClick = {
                                        selectedDistrictId = null
                                        districtMenuExpanded = false
                                    }
                                )
                                availableDistricts.forEach { dist ->
                                    DropdownMenuItem(
                                        text = { Text("${dist.nameEn} • ${dist.nameAr}") },
                                        onClick = {
                                            selectedDistrictId = dist.id
                                            districtMenuExpanded = false
                                        },
                                        modifier = Modifier.testTag("district_option_${dist.id}")
                                    )
                                }
                            }
                        }
                    }

                    // Street Address
                    OutlinedTextField(
                        value = streetAddress,
                        onValueChange = {
                            streetAddress = it
                            addressError = null
                        },
                        label = { Text("Street Address & Building No. *") },
                        placeholder = { Text("e.g. 18 Mossadaq St, 2nd Floor") },
                        isError = addressError != null,
                        supportingText = { addressError?.let { Text(it, color = VetoError) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinic_street_address_input")
                    )

                    // Map Coordinate Display & Location Picker Trigger
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = VetoSurfaceVariant,
                        border = BorderStroke(1.dp, VetoOutline.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Map Coordinates:",
                                    style = VetoTypography.caption,
                                    color = VetoTextSubtle
                                )
                                Text(
                                    text = "Lat: %.4f • Lon: %.4f".format(clinicLocation.latitude, clinicLocation.longitude),
                                    style = VetoTypography.label,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoTextHeading
                                )
                            }

                            Button(
                                onClick = { isMapPickerOpen = true },
                                colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("open_map_picker_btn")
                            ) {
                                Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pick on Map", style = VetoTypography.compactButton)
                            }
                        }
                    }
                }
            }

            // Section 3: Contact & Hours
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "3. Contact & Hours of Operation",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = VetoTextHeading
                    )

                    // Primary Phone
                    OutlinedTextField(
                        value = phone,
                        onValueChange = {
                            phone = it
                            phoneError = null
                        },
                        label = { Text("Primary Phone / Hotline *") },
                        placeholder = { Text("+20 100 123 4567") },
                        isError = phoneError != null,
                        supportingText = { phoneError?.let { Text(it, color = VetoError) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinic_phone_input")
                    )

                    // Secondary Phone
                    OutlinedTextField(
                        value = secondaryPhone,
                        onValueChange = { secondaryPhone = it },
                        label = { Text("Secondary / Landline Phone (Optional)") },
                        placeholder = { Text("+20 2 2345 6789") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinic_secondary_phone_input")
                    )

                    // Website
                    OutlinedTextField(
                        value = website,
                        onValueChange = { website = it },
                        label = { Text("Official Website / Page (Optional)") },
                        placeholder = { Text("https://myclinic.example.com") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinic_website_input")
                    )

                    // Opening Hours
                    OutlinedTextField(
                        value = openingHours,
                        onValueChange = { openingHours = it },
                        label = { Text("Opening Hours *") },
                        placeholder = { Text("9:00 AM - 10:00 PM (Daily)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinic_hours_input")
                    )

                    // 24/7 Emergency Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (emergencyAvailable) VetoErrorContainer else VetoSurfaceVariant)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Emergency,
                                contentDescription = null,
                                tint = if (emergencyAvailable) VetoError else VetoTextSubtle
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "24/7 Emergency Availability",
                                    style = VetoTypography.label,
                                    fontWeight = FontWeight.Bold,
                                    color = if (emergencyAvailable) VetoOnErrorContainer else VetoTextHeading
                                )
                                Text(
                                    text = "Enable if facility accepts trauma & critical cases overnight",
                                    style = VetoTypography.secondaryDescription,
                                    color = VetoTextSecondary
                                )
                            }
                        }

                        Switch(
                            checked = emergencyAvailable,
                            onCheckedChange = { emergencyAvailable = it },
                            modifier = Modifier.testTag("clinic_emergency_switch")
                        )
                    }
                }
            }

            // Section 4: Services & Supported Species
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "4. Clinical Services & Species",
                        style = VetoTypography.sectionHeading,
                        color = VetoTextHeading
                    )

                    Text(
                        text = "Supported Animal Species:",
                        style = VetoTypography.label,
                        color = VetoTextSubtle
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allSpecies.forEach { sp ->
                            val isSelected = selectedSpecies.contains(sp)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedSpecies = if (isSelected) {
                                        if (selectedSpecies.size > 1) selectedSpecies - sp else selectedSpecies
                                    } else {
                                        selectedSpecies + sp
                                    }
                                },
                                label = { Text(sp.displayName, style = VetoTypography.badge) },
                                modifier = Modifier.testTag("species_chip_${sp.name}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Offered Veterinary Services:",
                        style = VetoTypography.label,
                        color = VetoTextSubtle
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableServices.forEach { srv ->
                            val isSelected = selectedServices.contains(srv)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedServices = if (isSelected) {
                                        if (selectedServices.size > 1) selectedServices - srv else selectedServices
                                    } else {
                                        selectedServices + srv
                                    }
                                },
                                label = { Text(srv, style = VetoTypography.badge) },
                                modifier = Modifier.testTag("service_chip_${srv.take(8)}")
                            )
                        }
                    }
                }
            }

            // Section 5: Verification Credentials
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VetoCardBackground),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "5. Professional Syndicate / Accreditation",
                        style = VetoTypography.sectionHeading,
                        color = VetoTextHeading
                    )
                    Text(
                        text = "Facilities will undergo credential review prior to receiving the verified green badge.",
                        style = VetoTypography.secondaryDescription,
                        color = VetoTextSecondary
                    )

                    OutlinedTextField(
                        value = syndicateNumber,
                        onValueChange = { syndicateNumber = it },
                        label = { Text("Commercial Registry / Syndicate License No.") },
                        placeholder = { Text("e.g. EVMS-CLINIC-2024-9128") },
                        textStyle = VetoTypography.inputText,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinic_syndicate_number_input")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Submit Button
            Button(
                onClick = { submitForm() },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("submit_clinic_registration_btn")
            ) {
                Icon(Icons.Filled.AddBusiness, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Register Facility & Request Verification",
                    style = VetoTypography.button,
                    textAlign = TextAlign.Center
                )
            }
        }
        }
    }

    // Modal Map Location Picker
    if (isMapPickerOpen) {
        ClinicLocationPickerSheet(
            initialLocation = clinicLocation,
            governorateId = selectedGovernorateId,
            cityId = selectedCityId,
            onLocationConfirmed = { updatedLoc ->
                clinicLocation = updatedLoc
                if (updatedLoc.address.isNotBlank()) {
                    streetAddress = updatedLoc.address
                }
            },
            onDismiss = { isMapPickerOpen = false }
        )
    }
}
