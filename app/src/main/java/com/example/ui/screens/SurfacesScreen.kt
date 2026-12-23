package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Building
import com.example.data.BuildingSurface
import com.example.data.CoatingFinish
import com.example.data.CurrencyOption
import com.example.data.MeasurementConfidence
import com.example.data.Project
import com.example.data.QuotationEngine
import com.example.data.SurfaceCategory
import com.example.data.SurfaceCondition
import com.example.data.WalnusCatalog
import com.example.ui.components.EmptyProjectOnboardingCard
import com.example.ui.components.MetricCell
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.SwatchDot
import com.example.ui.components.parseSwatchColor
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessSoft
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningSoft

@Composable
fun SurfacesScreen(
    project: Project?,
    building: Building?,
    surfaces: List<BuildingSurface>,
    calculation: QuotationEngine.QuotationCalculation,
    currency: CurrencyOption,
    isBusy: Boolean,
    onLoadSampleProject: () -> Unit,
    onOpenNewProject: () -> Unit,
    onSaveSurface: (BuildingSurface) -> Unit,
    onDeleteSurface: (String) -> Unit
) {
    var editingSurface by remember { mutableStateOf<BuildingSurface?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (project == null || building == null) {
                item {
                    EmptyProjectOnboardingCard(
                        isBusy = isBusy,
                        onLoadSample = onLoadSampleProject,
                        onCreateNew = onOpenNewProject
                    )
                }
                return@LazyColumn
            }

            item {
                StudioCard {
                    SectionHeader(
                        eyebrow = "Surface & Colour Editor",
                        title = "Bldg #${building.buildingNumber} Measured Schedule"
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCell(
                            label = "Gross Area",
                            value = "${QuotationEngine.formatNumber(calculation.totalGrossAreaSqm)} m²",
                            modifier = Modifier.weight(1f)
                        )
                        MetricCell(
                            label = "Deductions",
                            value = "-${QuotationEngine.formatNumber(calculation.totalDeductionsSqm)} m²",
                            modifier = Modifier.weight(1f)
                        )
                        MetricCell(
                            label = "Net Paintable",
                            value = "${QuotationEngine.formatNumber(calculation.totalNetAreaSqm)} m²",
                            modifier = Modifier.weight(1f),
                            valueColor = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Workflow: SELECT SURFACE → COATING → COLOUR → FINISH → APPLY. Every change updates paint litres, primer demand & quotation live.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (surfaces.isEmpty()) {
                item {
                    StudioCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Layers, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                "No measured surfaces recorded yet for ${building.name}. Tap + Add Surface to record areas, coatings, and primer assumptions.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(surfaces, key = { it.id }) { surface ->
                    val line = calculation.lines.firstOrNull { it.surfaceId == surface.id }
                    SurfaceSpecCard(
                        surface = surface,
                        line = line,
                        currency = currency,
                        onEdit = {
                            editingSurface = surface
                            showEditor = true
                        },
                        onDelete = { onDeleteSurface(surface.id) }
                    )
                }
            }
        }

        if (project != null && building != null) {
            FloatingActionButton(
                onClick = {
                    editingSurface = BuildingSurface(projectId = project.id, buildingId = building.id)
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_surface_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add architectural surface")
            }
        }
    }

    if (showEditor && editingSurface != null) {
        SurfaceEditorDialog(
            initial = editingSurface!!,
            currency = currency,
            onDismiss = { showEditor = false },
            onSave = { updated ->
                onSaveSurface(updated)
                showEditor = false
            }
        )
    }
}

@Composable
private fun SurfaceSpecCard(
    surface: BuildingSurface,
    line: QuotationEngine.SurfaceEstimateLine?,
    currency: CurrencyOption,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val confidence = MeasurementConfidence.fromRaw(surface.confidence)
    val condition = SurfaceCondition.fromRaw(surface.condition)
    val cat = SurfaceCategory.fromRaw(surface.category)
    val finish = CoatingFinish.fromRaw(surface.finish)

    StudioCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SwatchDot(surface.colorHex, sizeDp = 36)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    surface.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${cat.label} • ${surface.colorName} • ${finish.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_surface_${surface.name.take(10)}")) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit surface specification")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete surface")
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            StatusPill(
                text = "${QuotationEngine.formatNumber(surface.netAreaSqm)} m² net",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                icon = Icons.Outlined.Straighten
            )
            StatusPill(
                text = when (confidence) {
                    MeasurementConfidence.HIGH -> "High conf."
                    MeasurementConfidence.MEDIUM -> "Med conf."
                    MeasurementConfidence.LOW -> "Low conf."
                },
                containerColor = when (confidence) {
                    MeasurementConfidence.HIGH -> StatusSuccessSoft
                    else -> StatusWarningSoft
                },
                contentColor = when (confidence) {
                    MeasurementConfidence.HIGH -> StatusSuccess
                    else -> StatusWarning
                }
            )
            if (surface.primerRequired) {
                StatusPill(
                    text = "Primer ${surface.primerCoatCount}c",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "${surface.coatingProductName} • ${surface.coatCount} coats @ ${surface.coverageRateSqmPerL} m²/L",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    "Substrate: ${surface.substrate} (${condition.label}) • Porosity ${surface.porosityPercent.toInt()}% • Wastage ${surface.wastagePercent.toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (line != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Paint: ${QuotationEngine.formatNumber(line.billedPaintLitres)} L (${line.orderedPaintPack.format()})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            QuotationEngine.formatMoney(line.lineSubtotal, currency),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SurfaceEditorDialog(
    initial: BuildingSurface,
    currency: CurrencyOption,
    onDismiss: () -> Unit,
    onSave: (BuildingSurface) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var category by remember { mutableStateOf(SurfaceCategory.fromRaw(initial.category)) }
    var grossAreaText by remember { mutableStateOf(if (initial.grossAreaSqm > 0) initial.grossAreaSqm.toString() else "") }
    var deductionText by remember { mutableStateOf(initial.openingsDeductionSqm.toString()) }
    var substrate by remember { mutableStateOf(initial.substrate) }
    var condition by remember { mutableStateOf(SurfaceCondition.fromRaw(initial.condition)) }
    var selectedProduct by remember {
        mutableStateOf(
            WalnusCatalog.topcoats.firstOrNull { it.id == initial.coatingProductId }
                ?: WalnusCatalog.topcoats.first()
        )
    }
    var colorName by remember { mutableStateOf(initial.colorName) }
    var colorHex by remember { mutableStateOf(initial.colorHex) }
    var coatCount by remember { mutableStateOf(initial.coatCount.toInt().coerceIn(1, 5)) }
    var coverageText by remember { mutableStateOf(initial.coverageRateSqmPerL.toString()) }
    var unitPriceText by remember { mutableStateOf(initial.unitPricePerL.toString()) }
    var primerRequired by remember { mutableStateOf(initial.primerRequired) }
    var selectedPrimer by remember {
        mutableStateOf(
            WalnusCatalog.primers.firstOrNull { it.id == initial.primerProductId }
                ?: WalnusCatalog.primers.first()
        )
    }
    var porosityText by remember { mutableStateOf(initial.porosityPercent.toString()) }
    var wastageText by remember { mutableStateOf(initial.wastagePercent.toString()) }
    var confidence by remember { mutableStateOf(MeasurementConfidence.fromRaw(initial.confidence)) }
    var provenance by remember { mutableStateOf(initial.provenance) }

    val gross = grossAreaText.toDoubleOrNull() ?: 0.0
    val ded = deductionText.toDoubleOrNull() ?: 0.0
    val netPreview = (gross - ded).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Add Measured Surface" else "Edit Surface Spec") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Surface name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("surface_name_input")
                )

                Text("Architectural Zone", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SurfaceCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = grossAreaText,
                        onValueChange = { grossAreaText = it },
                        label = { Text("Gross m² *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("surface_area_input")
                    )
                    OutlinedTextField(
                        value = deductionText,
                        onValueChange = { deductionText = it },
                        label = { Text("Openings m²") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    "Net paintable area: ${QuotationEngine.formatNumber(netPreview)} m²",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )

                OutlinedTextField(
                    value = substrate,
                    onValueChange = { substrate = it },
                    label = { Text("Substrate") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Surface Condition (scales prep & porosity)", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SurfaceCondition.entries.forEach { c ->
                        FilterChip(
                            selected = condition == c,
                            onClick = {
                                condition = c
                                porosityText = c.suggestedPorosityPercent.toString()
                                primerRequired = c.recommendPrimer
                            },
                            label = { Text(c.name, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("Coating Product (Walnus Rate Card)", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WalnusCatalog.topcoats.forEach { p ->
                        FilterChip(
                            selected = selectedProduct.id == p.id,
                            onClick = {
                                selectedProduct = p
                                coverageText = p.coverageSqmPerL.toString()
                                unitPriceText = p.unitPricePerL.toString()
                                coatCount = p.recommendedCoats
                            },
                            label = { Text(p.name.removePrefix("Walnus "), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("Walnus Colour Swatch", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WalnusCatalog.swatches.forEach { sw ->
                        val active = colorHex.equals(sw.hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(parseSwatchColor(sw.hex))
                                .border(
                                    width = if (active) 3.dp else 1.dp,
                                    color = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable {
                                    colorName = sw.name
                                    colorHex = sw.hex
                                }
                        )
                    }
                }
                Text("Selected: $colorName ($colorHex)", style = MaterialTheme.typography.labelSmall)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = coverageText,
                        onValueChange = { coverageText = it },
                        label = { Text("Cov. m²/L") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unitPriceText,
                        onValueChange = { unitPriceText = it },
                        label = { Text("${currency.symbol}/L") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Topcoat Coats: $coatCount", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3, 4).forEach { c ->
                        FilterChip(
                            selected = coatCount == c,
                            onClick = { coatCount = c },
                            label = { Text("$c coat${if (c > 1) "s" else ""}") }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Primer / Sealer Required", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = primerRequired, onCheckedChange = { primerRequired = it })
                }

                if (primerRequired) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WalnusCatalog.primers.forEach { pr ->
                            FilterChip(
                                selected = selectedPrimer.id == pr.id,
                                onClick = { selectedPrimer = pr },
                                label = { Text(pr.name.removePrefix("Walnus "), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = porosityText,
                        onValueChange = { porosityText = it },
                        label = { Text("Porosity %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = wastageText,
                        onValueChange = { wastageText = it },
                        label = { Text("Wastage %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Measurement Confidence", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MeasurementConfidence.entries.forEach { mc ->
                        FilterChip(
                            selected = confidence == mc,
                            onClick = { confidence = mc },
                            label = { Text(mc.name, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = provenance,
                    onValueChange = { provenance = it },
                    label = { Text("Provenance (e.g., Laser survey)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeName = name.trim().ifBlank { category.label }
                    onSave(
                        initial.copy(
                            name = safeName,
                            category = category.name,
                            grossAreaSqm = gross.coerceAtLeast(0.0),
                            openingsDeductionSqm = ded.coerceAtLeast(0.0),
                            substrate = substrate.ifBlank { "Plaster" },
                            condition = condition.name,
                            coatingProductId = selectedProduct.id,
                            coatingProductName = selectedProduct.name,
                            colorName = colorName,
                            colorHex = colorHex,
                            finish = selectedProduct.finish.name,
                            coatCount = coatCount.toLong(),
                            coverageRateSqmPerL = (coverageText.toDoubleOrNull() ?: selectedProduct.coverageSqmPerL).coerceIn(1.0, 40.0),
                            unitPricePerL = (unitPriceText.toDoubleOrNull() ?: selectedProduct.unitPricePerL).coerceAtLeast(0.0),
                            primerRequired = primerRequired,
                            primerProductId = selectedPrimer.id,
                            primerProductName = selectedPrimer.name,
                            primerCoverageRateSqmPerL = selectedPrimer.coverageSqmPerL,
                            primerCoatCount = if (primerRequired) 1L else 0L,
                            primerUnitPricePerL = selectedPrimer.unitPricePerL,
                            porosityPercent = (porosityText.toDoubleOrNull() ?: 5.0).coerceIn(0.0, 50.0),
                            wastagePercent = (wastageText.toDoubleOrNull() ?: 8.0).coerceIn(0.0, 40.0),
                            confidence = confidence.name,
                            provenance = provenance.ifBlank { "Site measurement" }
                        )
                    )
                },
                modifier = Modifier.testTag("save_surface_button")
            ) {
                Text("Save Surface")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
