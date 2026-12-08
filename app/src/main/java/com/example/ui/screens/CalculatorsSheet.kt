@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.calculators.*
import com.example.models.Species
import com.example.models.SpeciesDoseProtocol
import com.example.models.VeterinaryDrugReference
import com.example.models.VeterinaryDrugReferenceMessages
import com.example.ui.components.VetoSheetHeader
import com.example.ui.theme.*

enum class CalculatorType(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    DOSE("Dose", Icons.Outlined.Medication),
    FLUID("Fluid Therapy", Icons.Outlined.WaterDrop),
    CRI("CRI Infusion", Icons.Outlined.ElectricBolt),
    ENERGY("Energy (RER/MER)", Icons.Outlined.LocalFireDepartment),
    DILUTION("Dilution", Icons.Outlined.Science),
    CONVERSIONS("Conversions", Icons.Outlined.SyncAlt)
}

@Composable
fun CalculatorsSheet(
    drugReferences: List<VeterinaryDrugReference> = emptyList(),
    onDismiss: () -> Unit
) {
    var selectedCalculator by remember { mutableStateOf(CalculatorType.DOSE) }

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
                .widthIn(max = 820.dp)
                .fillMaxSize()
        ) {
            VetoSheetHeader(
                title = stringResource(R.string.calc_suite_title),
                subtitle = stringResource(R.string.calc_suite_subtitle),
                leadingIcon = Icons.Filled.Calculate,
                onDismiss = onDismiss
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Safety Medical Banner
            Surface(
                color = VetoWarningContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VetoWarning.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = VetoOnWarningContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.calc_clinical_disclaimer),
                        style = VetoTypography.caption,
                        color = VetoOnWarningContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Calculator Selector Scroll
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CalculatorType.values().forEach { calc ->
                    val isSelected = selectedCalculator == calc
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCalculator = calc },
                        leadingIcon = {
                            Icon(
                                imageVector = calc.icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (isSelected) Color.White else VetoPrimary
                            )
                        },
                        label = {
                            Text(
                                text = calc.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VetoPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = VetoCardBackground,
                            labelColor = VetoTextHeading
                        ),
                        border = BorderStroke(1.dp, if (isSelected) VetoPrimary else VetoCardBorder)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Active Calculator View
            Box(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                when (selectedCalculator) {
                    CalculatorType.DOSE -> DoseCalculatorView(drugReferences = drugReferences)
                    CalculatorType.FLUID -> FluidCalculatorView()
                    CalculatorType.CRI -> CriCalculatorView()
                    CalculatorType.ENERGY -> EnergyCalculatorView()
                    CalculatorType.DILUTION -> DilutionCalculatorView()
                    CalculatorType.CONVERSIONS -> ConversionsCalculatorView()
                }
            }
            }
        }
        }
    }
}

@Composable
fun DoseCalculatorView(
    drugReferences: List<VeterinaryDrugReference> = emptyList()
) {
    var weightInput by remember { mutableStateOf("12.5") }
    var doseInput by remember { mutableStateOf("5.0") }
    var selectedDoseUnit by remember { mutableStateOf(DoseUnit.MG_PER_KG) }
    var selectedRoute by remember { mutableStateOf(DoseRoute.PO) }
    var concentrationInput by remember { mutableStateOf("50.0") }
    var selectedConcUnit by remember { mutableStateOf(ConcentrationUnit.MG_PER_ML) }
    var appliedDrugLabel by remember { mutableStateOf<String?>(null) }
    var isReferenceBrowserOpen by remember { mutableStateOf(false) }

    val isArabic = LocalConfiguration.current.locales[0].language.startsWith("ar")
    val weight = weightInput.trim().toDoubleOrNull()
    val dose = doseInput.trim().toDoubleOrNull()
    val conc = concentrationInput.trim().toDoubleOrNull()

    val needsConcentration = selectedDoseUnit != DoseUnit.ML && selectedDoseUnit != DoseUnit.ML_PER_KG

    val outcome = remember(weight, dose, selectedDoseUnit, selectedRoute, conc, selectedConcUnit) {
        VeterinaryCalculators.calculateDoseWithUnits(
            DoseCalculationRequest(
                weightKg = weight,
                doseValue = dose,
                doseUnit = selectedDoseUnit,
                route = selectedRoute,
                concentrationValue = conc,
                concentrationUnit = selectedConcUnit
            )
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(bottom = 40.dp)) {
        // Prominent Veterinary Dose Reference Button (Plumb's Primary Source)
        Surface(
            onClick = { isReferenceBrowserOpen = true },
            shape = RoundedCornerShape(16.dp),
            color = VetoIceTeal,
            border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("open_dose_reference_btn")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(VetoPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dose_ref_button_title),
                            style = VetoTypography.sectionHeading,
                            color = VetoTextHeading
                        )
                        Text(
                            text = stringResource(R.string.dose_ref_button_subtitle),
                            style = VetoTypography.caption,
                            color = VetoPrimary
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = VetoPrimary
                )
            }
        }

        if (appliedDrugLabel != null) {
            Surface(
                color = VetoInfoContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = appliedDrugLabel!!,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = VetoOnInfoContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { appliedDrugLabel = null },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear protocol tag",
                            tint = VetoOnInfoContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        CalculatorCard(stringResource(R.string.dose_calc_card_title)) {
            // Dose Unit Selector
            Text(
                text = stringResource(R.string.dose_unit_label),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = VetoTextHeading
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DoseUnit.values().forEach { unit ->
                    val isSelected = selectedDoseUnit == unit
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedDoseUnit = unit
                            if (unit == DoseUnit.IU || unit == DoseUnit.IU_PER_KG) {
                                selectedConcUnit = ConcentrationUnit.IU_PER_ML
                            } else if (unit != DoseUnit.ML && unit != DoseUnit.ML_PER_KG &&
                                selectedConcUnit == ConcentrationUnit.IU_PER_ML
                            ) {
                                selectedConcUnit = ConcentrationUnit.MG_PER_ML
                            }
                        },
                        label = {
                            Text(
                                text = unit.label,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VetoPrimary,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("dose_unit_${unit.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Route Selector
            Text(
                text = stringResource(R.string.dose_route_label),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = VetoTextHeading
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DoseRoute.values().forEach { route ->
                    val isSelected = selectedRoute == route
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedRoute = route },
                        label = { Text(route.displayLabel) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VetoSecondary,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("dose_route_${route.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = weightInput,
                onValueChange = { weightInput = it },
                label = {
                    Text(
                        if (selectedDoseUnit.perKg) {
                            stringResource(R.string.dose_weight_required_label)
                        } else {
                            stringResource(R.string.dose_weight_optional_label)
                        }
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dose_weight_input"),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = doseInput,
                onValueChange = { doseInput = it },
                label = { Text("${stringResource(R.string.dose_target_dose_label)} (${selectedDoseUnit.label})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dose_target_input"),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            if (needsConcentration) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.dose_conc_unit_label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = VetoTextHeading
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ConcentrationUnit.values().forEach { concUnit ->
                        val isSelected = selectedConcUnit == concUnit
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedConcUnit = concUnit },
                            label = { Text(concUnit.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VetoPrimary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("conc_unit_${concUnit.name}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = concentrationInput,
                    onValueChange = { concentrationInput = it },
                    label = { Text("${stringResource(R.string.dose_conc_value_label)} (${selectedConcUnit.label})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dose_conc_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
            }
        }

        when (outcome) {
            is DoseCalculationOutcome.Success -> {
                val volText = outcome.volumeDisplay ?: outcome.totalDoseDisplay
                ResultCard(
                    title = stringResource(R.string.dose_result_title),
                    primaryValue = volText,
                    secondaryValue = "${stringResource(R.string.dose_total_dose_prefix)}: ${outcome.totalDoseDisplay}",
                    detail = if (isArabic) outcome.notesAr else outcome.notesEn
                )
            }
            is DoseCalculationOutcome.IncompleteOrIncompatible -> {
                Surface(
                    color = VetoErrorContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, VetoError.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dose_calc_invalid_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = VetoOnErrorContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isArabic) outcome.messageAr else outcome.messageEn,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = VetoOnErrorContainer
                        )
                    }
                }
            }
        }
    }

    if (isReferenceBrowserOpen) {
        DoseReferenceBrowserDialog(
            references = drugReferences,
            onDismiss = { isReferenceBrowserOpen = false },
            onApplyProtocol = { ref, protocol ->
                if (ref.isVerifiedReference && protocol.suggestedDoseValue != null) {
                    doseInput = VeterinaryCalculators.formatCleanNumber(protocol.suggestedDoseValue!!)
                    selectedDoseUnit = protocol.suggestedDoseUnit
                    selectedRoute = protocol.route
                    if (protocol.suggestedConcentrationValue != null) {
                        concentrationInput = VeterinaryCalculators.formatCleanNumber(protocol.suggestedConcentrationValue!!)
                        selectedConcUnit = protocol.suggestedConcentrationUnit
                    }
                    appliedDrugLabel = "${ref.drugName} (${protocol.species.displayName}) • ${ref.sourceEdition}"
                    isReferenceBrowserOpen = false
                }
            }
        )
    }
}

@Composable
fun DoseReferenceBrowserDialog(
    references: List<VeterinaryDrugReference>,
    onDismiss: () -> Unit,
    onApplyProtocol: (VeterinaryDrugReference, SpeciesDoseProtocol) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSpeciesFilter by remember { mutableStateOf<Species?>(null) }
    val isArabic = LocalConfiguration.current.locales[0].language.startsWith("ar")

    val availableSpecies = remember(references) {
        references.flatMap { it.protocols }.map { it.species }.distinct().sortedBy { it.displayName }
    }

    val filteredReferences = remember(references, searchQuery, selectedSpeciesFilter) {
        val q = searchQuery.trim()
        references.filter { ref ->
            val matchesQuery = q.isEmpty() || ref.matchesQuery(q)
            val matchesSpecies = ref.matchesSpecies(selectedSpeciesFilter)
            matchesQuery && matchesSpecies
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = VetoBackground,
            border = BorderStroke(1.dp, VetoCardBorder)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(
                    color = VetoCardBackground,
                    border = BorderStroke(1.dp, VetoCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.dose_ref_button_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoTextHeading
                                )
                                Text(
                                    text = stringResource(R.string.dose_ref_source_header),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VetoPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = VetoTextSubtle
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.dose_ref_search_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VetoTextSubtle
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = VetoPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dose_ref_search_input")
                        )

                        if (availableSpecies.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedSpeciesFilter == null,
                                    onClick = { selectedSpeciesFilter = null },
                                    label = { Text(stringResource(R.string.dose_ref_all_species)) }
                                )
                                availableSpecies.forEach { sp ->
                                    FilterChip(
                                        selected = selectedSpeciesFilter == sp,
                                        onClick = {
                                            selectedSpeciesFilter = if (selectedSpeciesFilter == sp) null else sp
                                        },
                                        label = { Text(sp.displayName) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Clinical Handbook Disclaimer
                Surface(
                    color = VetoWarningContainer,
                    border = BorderStroke(1.dp, VetoWarning.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (isArabic) {
                            VeterinaryDrugReferenceMessages.CLINICAL_DISCLAIMER_AR
                        } else {
                            VeterinaryDrugReferenceMessages.CLINICAL_DISCLAIMER_EN
                        },
                        style = VetoTypography.caption,
                        color = VetoOnWarningContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (filteredReferences.isEmpty()) {
                        item {
                            Surface(
                                color = VetoCardBackground,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, VetoCardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                        contentDescription = null,
                                        tint = VetoTextSubtle,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = if (isArabic) {
                                            VeterinaryDrugReferenceMessages.UNVERIFIED_FALLBACK_AR
                                        } else {
                                            VeterinaryDrugReferenceMessages.UNVERIFIED_FALLBACK_EN
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = VetoTextHeading
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredReferences, key = { it.id }) { ref ->
                            DrugReferenceCard(
                                reference = ref,
                                speciesFilter = selectedSpeciesFilter,
                                onApplyProtocol = { proto -> onApplyProtocol(ref, proto) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrugReferenceCard(
    reference: VeterinaryDrugReference,
    speciesFilter: Species?,
    onApplyProtocol: (SpeciesDoseProtocol) -> Unit
) {
    val isArabic = LocalConfiguration.current.locales[0].language.startsWith("ar")
    val visibleProtocols = remember(reference.protocols, speciesFilter) {
        if (speciesFilter == null) {
            reference.protocols
        } else {
            reference.protocols.filter { it.species == speciesFilter }
        }
    }

    Surface(
        color = VetoCardBackground,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VetoCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic && reference.drugNameAr.isNotBlank()) reference.drugNameAr else reference.drugName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = VetoTextHeading
                    )
                    Text(
                        text = "${reference.activeIngredient} • ${reference.drugClass}",
                        style = MaterialTheme.typography.labelMedium,
                        color = VetoPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (reference.pharmacologySummary.isNotBlank()) {
                Text(
                    text = reference.pharmacologySummary,
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary
                )
            }

            if (!reference.isVerifiedReference || reference.protocols.isEmpty()) {
                Surface(
                    color = VetoWarningContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VetoWarning.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isArabic) {
                            VeterinaryDrugReferenceMessages.UNVERIFIED_FALLBACK_AR
                        } else {
                            VeterinaryDrugReferenceMessages.UNVERIFIED_FALLBACK_EN
                        },
                        style = VetoTypography.label,
                        fontWeight = FontWeight.Bold,
                        color = VetoOnWarningContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            } else {
                visibleProtocols.forEach { proto ->
                    Surface(
                        color = VetoSurfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, VetoCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${proto.species.displayName} • ${proto.route.displayLabel}",
                                    style = VetoTypography.label,
                                    fontWeight = FontWeight.Bold,
                                    color = VetoPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (proto.suggestedDoseValue != null) {
                                    TextButton(
                                        onClick = { onApplyProtocol(proto) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.dose_ref_apply_btn),
                                            style = VetoTypography.compactButton
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Dose Range: ${proto.doseRangeText}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = VetoTextHeading
                            )
                            Text(
                                text = "Frequency: ${proto.frequency} • Duration: ${proto.duration}",
                                style = MaterialTheme.typography.bodySmall,
                                color = VetoTextSecondary
                            )
                            if (proto.clinicalNotes.isNotBlank()) {
                                Text(
                                    text = proto.clinicalNotes,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VetoTextMuted
                                )
                            }
                        }
                    }
                }
            }

            if (reference.contraindications.isNotEmpty() || reference.precautions.isNotEmpty()) {
                Surface(
                    color = VetoErrorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (reference.contraindications.isNotEmpty()) {
                            Text(
                                text = "Contraindications: ${reference.contraindications.joinToString("; ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = VetoOnErrorContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (reference.precautions.isNotEmpty()) {
                            Text(
                                text = "Precautions: ${reference.precautions.joinToString("; ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = VetoOnErrorContainer
                            )
                        }
                    }
                }
            }

            // Explicit Source Attribution & Revision Date
            HorizontalDivider(color = VetoOutlineVariant)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Source: ${reference.sourceTitle} • ${reference.sourceEdition}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = VetoTextHeading
                )
                Text(
                    text = "${reference.sourceSection} • Last Reviewed: ${reference.lastReviewedDate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = VetoTextSubtle
                )
            }
        }
    }
}

@Composable
fun FluidCalculatorView() {
    var weightInput by remember { mutableStateOf("15.0") }
    var dehydrationInput by remember { mutableStateOf("6.0") }
    var ongoingLossesInput by remember { mutableStateOf("100.0") }
    var maintenanceRateInput by remember { mutableStateOf("50.0") }

    val weight = weightInput.toDoubleOrNull() ?: 0.0
    val dehy = dehydrationInput.toDoubleOrNull() ?: 0.0
    val losses = ongoingLossesInput.toDoubleOrNull() ?: 0.0
    val maint = maintenanceRateInput.toDoubleOrNull() ?: 50.0

    val plan = remember(weight, dehy, losses, maint) {
        if (weight > 0 && dehy >= 0) {
            try {
                VeterinaryCalculators.calculateFluidPlan(weight, dehy, losses, maint)
            } catch (_: Exception) {
                null
            }
        } else null
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(bottom = 40.dp)) {
        CalculatorCard("IV Fluid Therapy Plan (24 Hours)") {
            OutlinedTextField(
                value = weightInput,
                onValueChange = { weightInput = it },
                label = { Text("Patient Body Weight (kg)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = dehydrationInput,
                onValueChange = { dehydrationInput = it },
                label = { Text("Estimated Dehydration (%)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = ongoingLossesInput,
                onValueChange = { ongoingLossesInput = it },
                label = { Text("Anticipated Losses / Vomiting (mL/day)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = maintenanceRateInput,
                onValueChange = { maintenanceRateInput = it },
                label = { Text("Maintenance Standard (mL/kg/day)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }

        if (plan != null) {
            ResultCard(
                title = "24-Hour Fluid Plan",
                primaryValue = "${plan.hourlyRateMlPerHr} mL/hr",
                secondaryValue = "Total 24h Volume: ${plan.total24HrVolumeMl} mL",
                detail = "• Maintenance: ${plan.maintenanceMlPerDay} mL\n• Dehydration Deficit: ${plan.dehydrationDeficitMl} mL\n• Losses: ${plan.ongoingLossesMl} mL\n• Macro Drip (15 gtt/mL): ${plan.dripRate15GttPerSec} gtt/sec\n• Micro Drip (60 gtt/mL): ${plan.dripRate60GttPerSec} gtt/sec"
            )
        }
    }
}

@Composable
fun CriCalculatorView() {
    var doseRateInput by remember { mutableStateOf("5.0") }
    var weightInput by remember { mutableStateOf("10.0") }
    var fluidRateInput by remember { mutableStateOf("20.0") }
    var bagVolumeInput by remember { mutableStateOf("500.0") }
    var concInput by remember { mutableStateOf("0.05") }
    var selectedUnit by remember { mutableStateOf(CriDoseUnit.UG_KG_MIN) }

    val doseRate = doseRateInput.toDoubleOrNull() ?: 0.0
    val weight = weightInput.toDoubleOrNull() ?: 0.0
    val fluidRate = fluidRateInput.toDoubleOrNull() ?: 0.0
    val bagVol = bagVolumeInput.toDoubleOrNull() ?: 0.0
    val conc = concInput.toDoubleOrNull() ?: 0.0

    val cri = remember(doseRate, selectedUnit, weight, fluidRate, bagVol, conc) {
        if (doseRate > 0 && weight > 0 && fluidRate > 0 && bagVol > 0 && conc > 0) {
            try {
                VeterinaryCalculators.calculateCRI(doseRate, selectedUnit, weight, fluidRate, bagVol, conc)
            } catch (_: Exception) {
                null
            }
        } else null
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(bottom = 40.dp)) {
        CalculatorCard("Constant Rate Infusion (CRI)") {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedUnit == CriDoseUnit.UG_KG_MIN,
                    onClick = { selectedUnit = CriDoseUnit.UG_KG_MIN },
                    label = { Text("µg/kg/min (Fentanyl/Lido)", style = VetoTypography.label) }
                )
                FilterChip(
                    selected = selectedUnit == CriDoseUnit.MG_KG_HR,
                    onClick = { selectedUnit = CriDoseUnit.MG_KG_HR },
                    label = { Text("mg/kg/hr (Ketamine)", style = VetoTypography.label) }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = doseRateInput,
                onValueChange = { doseRateInput = it },
                label = { Text("Dose Rate (${if (selectedUnit == CriDoseUnit.UG_KG_MIN) "µg/kg/min" else "mg/kg/hr"})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = weightInput,
                onValueChange = { weightInput = it },
                label = { Text("Patient Weight (kg)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = fluidRateInput,
                onValueChange = { fluidRateInput = it },
                label = { Text("IV Fluid Delivery Rate (mL/hr)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = bagVolumeInput,
                onValueChange = { bagVolumeInput = it },
                label = { Text("Total IV Bag Volume (mL)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = concInput,
                onValueChange = { concInput = it },
                label = { Text("Stock Drug Concentration (mg/mL)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }

        if (cri != null) {
            ResultCard(
                title = "CRI Preparation Protocol",
                primaryValue = "Add ${cri.drugVolumeToAddMl} mL",
                secondaryValue = "Drug Mass to Add: ${cri.drugToAddMg} mg",
                detail = cri.summaryInstruction
            )
        }
    }
}

@Composable
fun EnergyCalculatorView() {
    var weightInput by remember { mutableStateOf("10.0") }
    var selectedFactor by remember { mutableStateOf(1.6) }

    val weight = weightInput.toDoubleOrNull() ?: 0.0
    val rer = remember(weight) { if (weight > 0) VeterinaryCalculators.calculateRER(weight) else 0.0 }
    val mer = remember(rer, selectedFactor) { if (rer > 0) (rer * selectedFactor * 10).toInt() / 10.0 else 0.0 }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(bottom = 40.dp)) {
        CalculatorCard("Resting & Maintenance Energy (RER/MER)") {
            OutlinedTextField(
                value = weightInput,
                onValueChange = { weightInput = it },
                label = { Text("Patient Weight (kg)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                "Select Patient Life Stage / Condition:",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = VetoTextHeading
            )
            Spacer(modifier = Modifier.height(6.dp))
            val options = listOf(
                Pair("Canine Neutered (1.6x)", 1.6),
                Pair("Canine Intact (1.8x)", 1.8),
                Pair("Canine Weight Loss (1.0x)", 1.0),
                Pair("Feline Neutered (1.2x)", 1.2),
                Pair("Feline Intact (1.4x)", 1.4),
                Pair("Critical Care / Hospitalized (1.0x)", 1.0)
            )
            options.forEach { (label, factor) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                ) {
                    RadioButton(
                        selected = selectedFactor == factor,
                        onClick = { selectedFactor = factor }
                    )
                    Text(text = label, style = MaterialTheme.typography.bodyMedium, color = VetoTextHeading)
                }
            }
        }

        if (rer > 0.0) {
            ResultCard(
                title = "Caloric Requirement",
                primaryValue = "$mer kcal/day (MER)",
                secondaryValue = "Resting Baseline (RER): $rer kcal/day",
                detail = "Formula: RER = 70 × (Body Weight in kg)^0.75\nMER = RER × ${selectedFactor}x"
            )
        }
    }
}

@Composable
fun DilutionCalculatorView() {
    var stockConcInput by remember { mutableStateOf("50.0") }
    var targetConcInput by remember { mutableStateOf("5.0") }
    var targetVolInput by remember { mutableStateOf("500.0") }

    val stock = stockConcInput.toDoubleOrNull() ?: 0.0
    val target = targetConcInput.toDoubleOrNull() ?: 0.0
    val vol = targetVolInput.toDoubleOrNull() ?: 0.0

    val res = remember(stock, target, vol) {
        if (stock > target && target > 0 && vol > 0) {
            try {
                VeterinaryCalculators.calculateDilution(stock, target, vol)
            } catch (_: Exception) {
                null
            }
        } else null
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(bottom = 40.dp)) {
        CalculatorCard("Liquid Dilution (C1 × V1 = C2 × V2)") {
            OutlinedTextField(
                value = stockConcInput,
                onValueChange = { stockConcInput = it },
                label = { Text("Stock Drug Concentration (%)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = targetConcInput,
                onValueChange = { targetConcInput = it },
                label = { Text("Desired Final Concentration (%)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = targetVolInput,
                onValueChange = { targetVolInput = it },
                label = { Text("Total Desired Volume (mL)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }

        if (res != null) {
            ResultCard(
                title = "Dilution Mixture",
                primaryValue = "Take ${res.stockVolumeMl} mL stock",
                secondaryValue = "Add ${res.diluentVolumeMl} mL diluent (e.g. Sterile Saline/LRS)",
                detail = "Total final volume: ${res.totalVolumeMl} mL at $targetConcInput% concentration."
            )
        }
    }
}

@Composable
fun ConversionsCalculatorView() {
    var weightKgInput by remember { mutableStateOf("10.0") }
    var glucoseMgDlInput by remember { mutableStateOf("100.0") }

    val kg = weightKgInput.toDoubleOrNull() ?: 0.0
    val lb = remember(kg) { VeterinaryCalculators.convertWeight(kg, WeightUnit.KILOGRAMS, WeightUnit.POUNDS) }

    val mgDl = glucoseMgDlInput.toDoubleOrNull() ?: 0.0
    val mmol = remember(mgDl) { VeterinaryCalculators.convertBloodGlucose(mgDl, GlucoseUnit.MG_DL, GlucoseUnit.MMOL_L) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(bottom = 40.dp)) {
        CalculatorCard("Weight & Blood Glucose Conversions") {
            Text("Weight (Kilograms to Pounds)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, color = VetoTextHeading)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = weightKgInput,
                onValueChange = { weightKgInput = it },
                label = { Text("Weight (kg)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Text(text = "Equivalent: $lb lbs", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = VetoPrimary, modifier = Modifier.padding(top = 4.dp))

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = VetoOutlineVariant)
            Spacer(modifier = Modifier.height(16.dp))

            Text("Blood Glucose (mg/dL to mmol/L)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, color = VetoTextHeading)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = glucoseMgDlInput,
                onValueChange = { glucoseMgDlInput = it },
                label = { Text("Glucose (mg/dL)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Text(text = "Equivalent: $mmol mmol/L", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = VetoPrimary, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
fun CalculatorCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = VetoCardBackground,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, VetoCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(text = title, style = VetoTypography.cardTitle, fontWeight = FontWeight.Bold, color = VetoTextHeading)
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
fun ResultCard(
    title: String,
    primaryValue: String,
    secondaryValue: String,
    detail: String
) {
    Surface(
        color = VetoIceTeal,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, VetoPrimary.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dose_calc_result_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = Icons.Filled.CheckCircle, contentDescription = null, tint = VetoPrimary, modifier = Modifier.size(20.dp))
                Text(text = title, style = VetoTypography.label, fontWeight = FontWeight.Bold, color = VetoPrimary, modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = primaryValue, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = VetoTextHeading)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = secondaryValue, style = VetoTypography.sectionHeading, fontWeight = FontWeight.SemiBold, color = VetoTextSecondary)
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = VetoCardBackground.copy(alpha = 0.92f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = detail,
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextHeading,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}
