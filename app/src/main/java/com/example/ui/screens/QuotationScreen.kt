package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.PdfQuotationExporter
import com.example.data.Building
import com.example.data.CurrencyOption
import com.example.data.GeometryType
import com.example.data.Project
import com.example.data.QuotationEngine
import com.example.data.QuotationRecord
import com.example.data.QuotationStatus
import com.example.data.VisualDesign
import com.example.ui.components.EmptyProjectOnboardingCard
import com.example.ui.components.MetricCell
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.SwatchDot
import com.example.ui.theme.BlueprintTeal
import com.example.ui.theme.SlateNavy
import com.example.ui.theme.SlateNavyDeep
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessSoft
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningSoft
import com.example.ui.theme.TerracottaBrass
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun QuotationScreen(
    project: Project?,
    building: Building?,
    selectedDesign: VisualDesign?,
    generatedBitmap: Bitmap?,
    quoteDraft: QuotationRecord,
    calculation: QuotationEngine.QuotationCalculation,
    savedQuotations: List<QuotationRecord>,
    isBusy: Boolean,
    onLoadSampleProject: () -> Unit,
    onOpenNewProject: () -> Unit,
    onUpdateDraft: ((QuotationRecord) -> QuotationRecord) -> Unit,
    onSaveQuotation: (QuotationStatus?) -> Unit,
    onApproveQuotation: (String, String) -> Unit,
    onReviseQuotation: () -> Unit,
    onLoadQuotation: (QuotationRecord) -> Unit,
    onNewDraft: () -> Unit,
    onDeleteQuotation: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) } // 0=Schedule, 1=Rates & Terms, 2=Client Proposal
    var showApprovalDialog by remember { mutableStateOf(false) }

    val currency = CurrencyOption.fromRaw(quoteDraft.currency)
    val status = QuotationStatus.fromRaw(quoteDraft.status)
    val lockedApproved = status == QuotationStatus.APPROVED

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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

        // Executive Grand Total Masthead
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(SlateNavyDeep, SlateNavy)))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${quoteDraft.quoteNumber} • ${project.referenceCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE59568)
                                )
                                Text(
                                    text = "Bldg #${building.buildingNumber} — ${building.name}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StatusPill(
                                text = status.label,
                                containerColor = when (status) {
                                    QuotationStatus.APPROVED -> StatusSuccessSoft
                                    QuotationStatus.SENT -> Color(0xFFD8ECEE)
                                    else -> Color.White.copy(alpha = 0.16f)
                                },
                                contentColor = when (status) {
                                    QuotationStatus.APPROVED -> StatusSuccess
                                    QuotationStatus.SENT -> BlueprintTeal
                                    else -> Color.White
                                },
                                icon = if (status == QuotationStatus.APPROVED) Icons.Filled.CheckCircle else null
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = "TOTAL QUOTATION (${currency.code})",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFB3C0CC)
                        )
                        Text(
                            text = QuotationEngine.formatMoney(calculation.grandTotal, currency),
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroKpiPill("Net Area", "${QuotationEngine.formatNumber(calculation.totalNetAreaSqm)} m²", Modifier.weight(1f))
                            HeroKpiPill("Rate / m²", QuotationEngine.formatMoney(calculation.costPerSqm, currency), Modifier.weight(1f))
                            HeroKpiPill("Crew Days", QuotationEngine.formatNumber(calculation.estimatedCrewDays), Modifier.weight(1f))
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val fallbackBmp = generatedBitmap ?: BitmapFactory.decodeResource(
                                        context.resources,
                                        R.drawable.img_building_luxury
                                    )
                                    PdfQuotationExporter.generateAndSharePdf(
                                        context = context,
                                        project = project,
                                        building = building,
                                        design = selectedDesign,
                                        quote = quoteDraft,
                                        calc = calculation,
                                        previewBitmap = fallbackBmp
                                    ).onSuccess {
                                        onShowMessage("Generated PDF quotation: ${it.name}")
                                    }.onFailure {
                                        onShowMessage("PDF export failed: ${it.localizedMessage}")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TerracottaBrass,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.weight(1f).testTag("export_pdf_quote_button")
                            ) {
                                Icon(Icons.Outlined.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    if (lockedApproved) onReviseQuotation() else onSaveQuotation(null)
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                                modifier = Modifier.weight(1f).testTag("save_quote_button")
                            ) {
                                Icon(
                                    if (lockedApproved) Icons.Outlined.Refresh else Icons.Outlined.Save,
                                    null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (lockedApproved) "Revise" else "Save Quote")
                            }
                        }
                    }
                    // Accent bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .align(Alignment.BottomCenter)
                            .background(TerracottaBrass)
                    )
                }
            }
        }

        // Sub-mode switcher
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    label = { Text("Quantities & BOQ") },
                    modifier = Modifier.testTag("quote_tab_schedule")
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    label = { Text("Rates, Labour & Terms") },
                    modifier = Modifier.testTag("quote_tab_rates")
                )
                FilterChip(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    label = { Text("Client Proposal") },
                    modifier = Modifier.testTag("quote_tab_proposal")
                )
            }
        }

        when (activeTab) {
            0 -> {
                // Material & Pack Summary
                item {
                    StudioCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Material Quantities & Cost Mix",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (quoteDraft.usePackRounding) "Pack-rounded (20L / 10L / 4L / 1L drums)"
                                    else "Exact theoretical calculated litres",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Packs", style = MaterialTheme.typography.labelSmall)
                                Spacer(Modifier.width(6.dp))
                                Switch(
                                    checked = quoteDraft.usePackRounding,
                                    enabled = !lockedApproved,
                                    onCheckedChange = { checked ->
                                        onUpdateDraft { it.copy(usePackRounding = checked) }
                                    },
                                    modifier = Modifier.testTag("pack_rounding_switch")
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricCell(
                                label = "Topcoat",
                                value = "${QuotationEngine.formatNumber(calculation.billedTopcoatLitres)} L",
                                subtitle = QuotationEngine.formatMoney(calculation.totalTopcoatCost, currency),
                                modifier = Modifier.weight(1f)
                            )
                            MetricCell(
                                label = "Primer",
                                value = "${QuotationEngine.formatNumber(calculation.billedPrimerLitres)} L",
                                subtitle = QuotationEngine.formatMoney(calculation.totalPrimerCost, currency),
                                modifier = Modifier.weight(1f)
                            )
                            MetricCell(
                                label = "Prep & Labour",
                                value = QuotationEngine.formatMoney(calculation.totalLaborAndPrepCost, currency),
                                subtitle = "${QuotationEngine.formatNumber(calculation.estimatedCrewDays)} days",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        // Visual Cost Breakdown Bar
                        CostDistributionBar(calculation, currency)

                        Spacer(Modifier.height(12.dp))
                        // Measurement Confidence Provenance Bar
                        ConfidenceProvenanceBar(calculation.confidenceBreakdown)
                    }
                }

                // Financial Roll-Up
                item {
                    StudioCard {
                        Text(
                            "Commercial Roll-Up",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        FinRow("Topcoat Materials", calculation.totalTopcoatCost, currency)
                        FinRow("Primer & Sealer Materials", calculation.totalPrimerCost, currency)
                        FinRow("Surface Preparation (condition-adj.)", calculation.totalSurfacePrepCost, currency)
                        FinRow("Painting Application Labour", calculation.totalPaintingLaborCost, currency)
                        FinRow("Primer Application Labour", calculation.totalPrimerLaborCost, currency)
                        FinRow("Equipment & Scaffolding", calculation.equipmentCost, currency)
                        FinRow("Transport & Mobilisation", calculation.transportCost, currency)
                        FinRow("Sundries (Masking, Rollers, Tapes)", calculation.sundriesCost, currency)
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        FinRow("Direct Cost Subtotal", calculation.directCostSubtotal, currency, bold = true)
                        FinRow("Contractor Margin (${QuotationEngine.formatNumber(calculation.marginPercent)}%)", calculation.marginAmount, currency)
                        if (calculation.discountPercent > 0) {
                            FinRow("Client Discount (${QuotationEngine.formatNumber(calculation.discountPercent)}%)", -calculation.discountAmount, currency)
                        }
                        FinRow("Tax / VAT (${QuotationEngine.formatNumber(calculation.taxPercent)}%)", calculation.taxAmount, currency)
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        FinRow("Grand Total (${currency.code})", calculation.grandTotal, currency, bold = true, highlight = true)
                    }
                }

                // Surface-by-surface line item BOQ
                item {
                    SectionHeader(
                        eyebrow = "Itemised Surface Schedule (${calculation.lines.size})",
                        title = "Paint & Primer Breakdown"
                    )
                }

                if (calculation.lines.isEmpty()) {
                    item {
                        StudioCard {
                            Text(
                                "Add building surfaces in the Surfaces tab to populate the Bill of Quantities.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(calculation.lines, key = { it.surfaceId }) { line ->
                        SurfaceBoqLineCard(line, currency)
                    }
                }
            }

            1 -> {
                item {
                    StudioCard {
                        Text(
                            "Quotation Identity & Currency",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (lockedApproved) {
                            Spacer(Modifier.height(6.dp))
                            StatusPill(
                                text = "Approved — tap Revise in header to edit",
                                containerColor = StatusWarningSoft,
                                contentColor = StatusWarning
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = quoteDraft.title,
                            enabled = !lockedApproved,
                            onValueChange = { v -> onUpdateDraft { it.copy(title = v) } },
                            label = { Text("Quotation Title") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = quoteDraft.quoteNumber,
                                enabled = !lockedApproved,
                                onValueChange = { v -> onUpdateDraft { it.copy(quoteNumber = v) } },
                                label = { Text("Quote #") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = quoteDraft.validityDays.toString(),
                                enabled = !lockedApproved,
                                onValueChange = { v ->
                                    val days = v.toLongOrNull()?.coerceIn(1L, 365L) ?: quoteDraft.validityDays
                                    onUpdateDraft { it.copy(validityDays = days) }
                                },
                                label = { Text("Valid Days") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Currency", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CurrencyOption.entries.forEach { c ->
                                FilterChip(
                                    selected = currency == c,
                                    enabled = !lockedApproved,
                                    onClick = { onUpdateDraft { it.copy(currency = c.name) } },
                                    label = { Text("${c.code} (${c.symbol.trim()})") }
                                )
                            }
                        }
                    }
                }

                item {
                    StudioCard {
                        Text(
                            "Labour, Surface Prep & Logistics Rates",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DecimalRateField(
                                label = "Paint Labour / m²",
                                value = quoteDraft.laborRatePerSqm,
                                enabled = !lockedApproved,
                                onValue = { v -> onUpdateDraft { it.copy(laborRatePerSqm = v) } },
                                modifier = Modifier.weight(1f)
                            )
                            DecimalRateField(
                                label = "Primer Labour / m²",
                                value = quoteDraft.primerLaborRatePerSqm,
                                enabled = !lockedApproved,
                                onValue = { v -> onUpdateDraft { it.copy(primerLaborRatePerSqm = v) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DecimalRateField(
                                label = "Surface Prep / m²",
                                value = quoteDraft.surfacePrepRatePerSqm,
                                enabled = !lockedApproved,
                                onValue = { v -> onUpdateDraft { it.copy(surfacePrepRatePerSqm = v) } },
                                modifier = Modifier.weight(1f)
                            )
                            DecimalRateField(
                                label = "Crew m² / Day",
                                value = quoteDraft.crewProductivitySqmPerDay,
                                enabled = !lockedApproved,
                                onValue = { v -> onUpdateDraft { it.copy(crewProductivitySqmPerDay = v.coerceAtLeast(5.0)) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DecimalRateField(
                                label = "Equipment / Scaffold",
                                value = quoteDraft.equipmentCost,
                                enabled = !lockedApproved,
                                onValue = { v -> onUpdateDraft { it.copy(equipmentCost = v) } },
                                modifier = Modifier.weight(1f)
                            )
                            DecimalRateField(
                                label = "Transport",
                                value = quoteDraft.transportCost,
                                enabled = !lockedApproved,
                                onValue = { v -> onUpdateDraft { it.copy(transportCost = v) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        DecimalRateField(
                            label = "Sundries (masking, rollers, drop sheets)",
                            value = quoteDraft.sundriesCost,
                            enabled = !lockedApproved,
                            onValue = { v -> onUpdateDraft { it.copy(sundriesCost = v) } },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item {
                    StudioCard {
                        Text(
                            "Margin, Discount & Taxes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DecimalRateField(
                                label = "Margin %",
                                value = quoteDraft.marginPercent,
                                enabled = !lockedApproved,
                                onValue = { v -> onUpdateDraft { it.copy(marginPercent = v.coerceIn(0.0, 100.0)) } },
                                modifier = Modifier.weight(1f).testTag("margin_percent_input")
                            )
                            DecimalRateField(
                                label = "Discount %",
                                value = quoteDraft.discountPercent,
                                enabled = !lockedApproved,
                                onValue = { v -> onUpdateDraft { it.copy(discountPercent = v.coerceIn(0.0, 50.0)) } },
                                modifier = Modifier.weight(1f)
                            )
                            DecimalRateField(
                                label = "Tax / VAT %",
                                value = quoteDraft.taxPercent,
                                enabled = !lockedApproved,
                                onValue = { v -> onUpdateDraft { it.copy(taxPercent = v.coerceIn(0.0, 40.0)) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = quoteDraft.assumptionsNote,
                            enabled = !lockedApproved,
                            onValueChange = { v -> onUpdateDraft { it.copy(assumptionsNote = v) } },
                            label = { Text("Recorded Assumptions") },
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = quoteDraft.termsText,
                            enabled = !lockedApproved,
                            onValueChange = { v -> onUpdateDraft { it.copy(termsText = v) } },
                            label = { Text("Commercial Terms & Conditions") },
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            2 -> {
                // Professional Client Proposal Output Preview
                item {
                    ClientProposalPreviewCard(
                        project = project,
                        building = building,
                        design = selectedDesign,
                        generatedBitmap = generatedBitmap,
                        quote = quoteDraft,
                        calc = calculation,
                        currency = currency,
                        onApproveClick = { showApprovalDialog = true },
                        onReviseClick = onReviseQuotation,
                        onMarkSent = { onSaveQuotation(QuotationStatus.SENT) },
                        onSharePdf = {
                            val bmp = generatedBitmap ?: BitmapFactory.decodeResource(
                                context.resources,
                                R.drawable.img_building_luxury
                            )
                            PdfQuotationExporter.generateAndSharePdf(
                                context, project, building, selectedDesign, quoteDraft, calculation, bmp
                            ).onSuccess {
                                onShowMessage("PDF quotation ready to share.")
                            }.onFailure {
                                onShowMessage("PDF export failed: ${it.localizedMessage}")
                            }
                        },
                        onShareText = {
                            PdfQuotationExporter.shareQuotationSummaryText(
                                context, project, building, quoteDraft, calculation
                            )
                        }
                    )
                }
            }
        }

        // Saved Quotations History
        item {
            SectionHeader(
                eyebrow = "Saved History (${savedQuotations.size})",
                title = "Building Quotations",
                trailing = {
                    TextButton(
                        onClick = onNewDraft,
                        modifier = Modifier.testTag("new_quote_draft_button")
                    ) {
                        Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            )
        }

        if (savedQuotations.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        "No saved quotations yet for ${building.name}. Tap Save Quote to persist this proposal.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(savedQuotations, key = { it.id }) { rec ->
                val recStatus = QuotationStatus.fromRaw(rec.status)
                val recCur = CurrencyOption.fromRaw(rec.currency)
                StudioCard(
                    containerColor = if (rec.id == quoteDraft.id) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${rec.quoteNumber} • ${rec.title}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${QuotationEngine.formatMoney(rec.grandTotal, recCur)} • ${QuotationEngine.formatNumber(rec.totalPaintableAreaSqm)} m²",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        StatusPill(
                            text = recStatus.label,
                            containerColor = if (recStatus == QuotationStatus.APPROVED) StatusSuccessSoft else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (recStatus == QuotationStatus.APPROVED) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onLoadQuotation(rec) }) {
                            Icon(Icons.Outlined.Description, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open")
                        }
                        if (recStatus != QuotationStatus.APPROVED) {
                            TextButton(onClick = { onDeleteQuotation(rec.id) }) {
                                Text("Delete", color = StatusError)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showApprovalDialog) {
        ApprovalSignOffDialog(
            defaultName = quoteDraft.clientName.ifBlank { project?.clientName.orEmpty() },
            onDismiss = { showApprovalDialog = false },
            onConfirm = { name, note ->
                onApproveQuotation(name, note)
                showApprovalDialog = false
            }
        )
    }
}

@Composable
private fun HeroKpiPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.09f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Color(0xFFB3C0CC), maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CostDistributionBar(
    calc: QuotationEngine.QuotationCalculation,
    currency: CurrencyOption
) {
    val total = calc.directCostSubtotal.coerceAtLeast(0.01)
    val matPct = (calc.totalMaterialCost / total).toFloat()
    val labPct = (calc.totalLaborAndPrepCost / total).toFloat()
    val logPct = (calc.totalLogisticsCost / total).toFloat()

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("DIRECT COST MIX", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (matPct > 0f) Box(Modifier.weight(matPct.coerceAtLeast(0.01f)).height(10.dp).background(MaterialTheme.colorScheme.primary))
            if (labPct > 0f) Box(Modifier.weight(labPct.coerceAtLeast(0.01f)).height(10.dp).background(MaterialTheme.colorScheme.secondary))
            if (logPct > 0f) Box(Modifier.weight(logPct.coerceAtLeast(0.01f)).height(10.dp).background(MaterialTheme.colorScheme.tertiary))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LegendDot("Materials ${(matPct * 100).toInt()}%", MaterialTheme.colorScheme.primary)
            LegendDot("Prep/Lab ${(labPct * 100).toInt()}%", MaterialTheme.colorScheme.secondary)
            LegendDot("Logistics ${(logPct * 100).toInt()}%", MaterialTheme.colorScheme.tertiary)
        }
    }
}

@Composable
private fun ConfidenceProvenanceBar(breakdown: QuotationEngine.ConfidenceBreakdown) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("MEASUREMENT CONFIDENCE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "${breakdown.highPct.toInt()}% High • ${breakdown.mediumPct.toInt()}% Med • ${breakdown.lowPct.toInt()}% Low",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (breakdown.highPct > 0) Box(Modifier.weight(breakdown.highPct.toFloat()).height(6.dp).background(StatusSuccess))
            if (breakdown.mediumPct > 0) Box(Modifier.weight(breakdown.mediumPct.toFloat()).height(6.dp).background(StatusWarning))
            if (breakdown.lowPct > 0) Box(Modifier.weight(breakdown.lowPct.toFloat()).height(6.dp).background(StatusError))
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FinRow(
    label: String,
    amount: Double,
    currency: CurrencyOption,
    bold: Boolean = false,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = QuotationEngine.formatMoney(amount, currency),
            style = if (highlight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
            color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun SurfaceBoqLineCard(
    line: QuotationEngine.SurfaceEstimateLine,
    currency: CurrencyOption
) {
    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SwatchDot(line.colorHex, sizeDp = 28)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(line.surfaceName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "${line.coatingName} • ${line.colorName} (${line.coatCount} coats)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                QuotationEngine.formatMoney(line.lineSubtotal, currency),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Net Area: ${QuotationEngine.formatNumber(line.netAreaSqm)} m²", style = MaterialTheme.typography.labelSmall)
            Text("Cov: ${line.coverageRateSqmPerL} m²/L • ×${QuotationEngine.formatNumber(line.combinedFactor, 2)}", style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(3.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "Topcoat: ${QuotationEngine.formatNumber(line.exactPaintLitres)}L → ${line.orderedPaintPack.format()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(QuotationEngine.formatMoney(line.paintCost, currency), style = MaterialTheme.typography.labelSmall)
        }
        if (line.primerRequired) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Primer: ${QuotationEngine.formatNumber(line.exactPrimerLitres)}L → ${line.orderedPrimerPack.format()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Text(QuotationEngine.formatMoney(line.primerCost, currency), style = MaterialTheme.typography.labelSmall)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "Prep (${line.condition.prepMultiplier}x) + Labour",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                QuotationEngine.formatMoney(line.prepCost + line.paintingLaborCost + line.primerLaborCost, currency),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun DecimalRateField(
    label: String,
    value: Double,
    enabled: Boolean,
    onValue: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var text by remember(value) { mutableStateOf(QuotationEngine.formatNumber(value, 2).replace(",", "")) }
    OutlinedTextField(
        value = text,
        enabled = enabled,
        onValueChange = { raw ->
            text = raw
            raw.toDoubleOrNull()?.let { if (it >= 0.0) onValue(it) }
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier
    )
}

@Composable
private fun ClientProposalPreviewCard(
    project: Project,
    building: Building,
    design: VisualDesign?,
    generatedBitmap: Bitmap?,
    quote: QuotationRecord,
    calc: QuotationEngine.QuotationCalculation,
    currency: CurrencyOption,
    onApproveClick: () -> Unit,
    onReviseClick: () -> Unit,
    onMarkSent: () -> Unit,
    onSharePdf: () -> Unit,
    onShareText: () -> Unit
) {
    val status = QuotationStatus.fromRaw(quote.status)
    val geoType = GeometryType.fromRaw(building.geometryType)
    val fmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }
    val issueDate = remember { Date() }
    val expiryDate = remember(quote.validityDays) {
        Calendar.getInstance().apply {
            time = issueDate
            add(Calendar.DAY_OF_YEAR, quote.validityDays.toInt().coerceIn(1, 365))
        }.time
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, SlateNavy.copy(alpha = 0.25f)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            // Document Masthead
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateNavy)
                    .padding(16.dp)
            ) {
                Column {
                    Text(
                        "WALNUS GLOBAL VENTURES",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFE59568)
                    )
                    Text(
                        "COMMERCIAL FINISHING PROPOSAL",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${quote.quoteNumber} • Issued ${fmt.format(issueDate)} • Valid until ${fmt.format(expiryDate)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFC5D0DA)
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(3.dp).background(TerracottaBrass))

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Visual preview + metadata
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .width(108.dp)
                            .height(82.dp)
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        if (generatedBitmap != null) {
                            Image(
                                bitmap = generatedBitmap.asImageBitmap(),
                                contentDescription = "Proposed finish preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_building_luxury),
                                contentDescription = "Proposed finish preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            quote.clientCompany.ifBlank { project.clientCompany.ifBlank { "Client" } },
                            style = MaterialTheme.typography.titleSmall,
                            color = SlateNavyDeep,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Attn: ${quote.clientName.ifBlank { project.clientName }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF44515E)
                        )
                        Text(
                            "Bldg #${building.buildingNumber}: ${building.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF44515E)
                        )
                        Text(
                            "Basis: ${geoType.badge} • ${design?.name ?: "Custom Spec"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BlueprintTeal
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFFE0DAD0))

                // Compact totals block
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF7F5F0),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DocRow("Net Paintable Area", "${QuotationEngine.formatNumber(calc.totalNetAreaSqm)} m²")
                        DocRow("Topcoat (${if (calc.usePackRounding) "Packed" else "Exact"})", "${QuotationEngine.formatNumber(calc.billedTopcoatLitres)} L • ${QuotationEngine.formatMoney(calc.totalTopcoatCost, currency)}")
                        DocRow("Primer & Sealer", "${QuotationEngine.formatNumber(calc.billedPrimerLitres)} L • ${QuotationEngine.formatMoney(calc.totalPrimerCost, currency)}")
                        DocRow("Prep, Labour & Logistics", QuotationEngine.formatMoney(calc.totalLaborAndPrepCost + calc.totalLogisticsCost, currency))
                        DocRow("Margin (${QuotationEngine.formatNumber(calc.marginPercent)}%)", QuotationEngine.formatMoney(calc.marginAmount, currency))
                        DocRow("Tax / VAT (${QuotationEngine.formatNumber(calc.taxPercent)}%)", QuotationEngine.formatMoney(calc.taxAmount, currency))
                        HorizontalDivider(color = Color(0xFFD5CEC2))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("TOTAL (${currency.code})", style = MaterialTheme.typography.titleSmall, color = SlateNavyDeep, fontWeight = FontWeight.Bold)
                            Text(
                                QuotationEngine.formatMoney(calc.grandTotal, currency),
                                style = MaterialTheme.typography.titleMedium,
                                color = TerracottaBrass,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text("TERMS & CONDITIONS", style = MaterialTheme.typography.labelSmall, color = SlateNavy, fontWeight = FontWeight.Bold)
                Text(quote.termsText, style = MaterialTheme.typography.bodySmall, color = Color(0xFF44515E))

                HorizontalDivider(color = Color(0xFFE0DAD0))

                // Approval block
                if (status == QuotationStatus.APPROVED) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StatusSuccessSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Verified, null, tint = StatusSuccess, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("APPROVED & AUTHORISED", style = MaterialTheme.typography.labelLarge, color = StatusSuccess)
                            }
                            Text(
                                "By: ${quote.approvedByName.ifBlank { "Client" }} • ${quote.approvalNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusSuccess
                            )
                        }
                    }
                    OutlinedButton(onClick = onReviseClick, modifier = Modifier.fillMaxWidth()) {
                        Text("Create Revision (Reopen)")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onApproveClick,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess, contentColor = Color.White),
                            modifier = Modifier.weight(1f).testTag("approve_quote_button")
                        ) {
                            Icon(Icons.Outlined.EditNote, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Client Sign-Off")
                        }
                        OutlinedButton(onClick = onMarkSent, modifier = Modifier.weight(0.8f)) {
                            Text("Mark Issued")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onSharePdf,
                        colors = ButtonDefaults.buttonColors(containerColor = SlateNavy, contentColor = Color.White),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share PDF")
                    }
                    OutlinedButton(onClick = onShareText, modifier = Modifier.weight(0.8f)) {
                        Icon(Icons.Outlined.Share, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Text")
                    }
                }
            }
        }
    }
}

@Composable
private fun DocRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color(0xFF4F5D6B))
        Text(value, style = MaterialTheme.typography.labelMedium, color = SlateNavyDeep, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ApprovalSignOffDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(defaultName) }
    var note by remember { mutableStateOf("Approved proposed finish and commercial quotation.") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Client Approval & Sign-Off") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Recording client approval locks this quotation against accidental edits until formally revised.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Authorised Client Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("approver_name_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Approval Note / PO Reference") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), note.trim()) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_approval_button")
            ) {
                Text("Approve & Lock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
