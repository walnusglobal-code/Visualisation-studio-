package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ImagePrepEngine
import com.example.data.Building
import com.example.data.BuildingSurface
import com.example.data.DesignStatus
import com.example.data.GeometryType
import com.example.data.Project
import com.example.data.VisualDesign
import com.example.data.WalnusCatalog
import com.example.ui.AiGenState
import com.example.ui.components.EmptyProjectOnboardingCard
import com.example.ui.components.MetricCell
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.SwatchDot
import com.example.ui.components.parseSwatchColor
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorSoft
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessSoft
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningSoft

@Composable
fun StudioScreen(
    project: Project?,
    building: Building?,
    buildings: List<Building>,
    surfaces: List<BuildingSurface>,
    designs: List<VisualDesign>,
    preparedImage: ImagePrepEngine.PreparedImage?,
    generatedBitmap: Bitmap?,
    aiState: AiGenState,
    isBusy: Boolean,
    onLoadSampleProject: () -> Unit,
    onOpenNewProject: () -> Unit,
    onOpenNewBuilding: () -> Unit,
    onSelectBuilding: (String) -> Unit,
    onPhotoPicked: (android.net.Uri, String) -> Unit,
    onGenerateDesign: (String, String, Boolean) -> Unit,
    onClearAiState: () -> Unit,
    onToggleFavorite: (VisualDesign) -> Unit,
    onSelectDesignForQuote: (VisualDesign) -> Unit,
    onApplyPaletteToSurfaces: (VisualDesign) -> Unit,
    onApplyClientPalette: (String, String, String, String) -> Unit,
    onDeleteDesign: (String) -> Unit
) {
    val context = LocalContext.current
    var showProposalPreview by remember { mutableStateOf(true) }
    var selectedCategory by remember { mutableStateOf(WalnusCatalog.designCategories[1]) }
    var customInstructions by remember { mutableStateOf("") }
    var alsoGenerateImage by remember { mutableStateOf(false) }
    var selectedViewLabel by remember { mutableStateOf("Front Elevation") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPhotoPicked(uri, selectedViewLabel)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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

        // Building switcher strip (strict multi-building isolation)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "BUILDINGS IN ${project.referenceCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(
                        onClick = onOpenNewBuilding,
                        modifier = Modifier.testTag("add_building_button")
                    ) {
                        Text("+ Add Building")
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    buildings.forEach { b ->
                        val active = b.id == building.id
                        FilterChip(
                            selected = active,
                            onClick = { onSelectBuilding(b.id) },
                            label = {
                                Text(
                                    "B${b.buildingNumber}: ${b.name}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("building_chip_${b.buildingNumber}")
                        )
                    }
                }
            }
        }

        // Hero Building Visual Preview & Before/After Toggle
        item {
            val geoType = GeometryType.fromRaw(building.geometryType)
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bldg #${building.buildingNumber} • ${building.name}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = building.description.ifBlank { building.photoViewLabel },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    StatusPill(
                        text = geoType.badge,
                        containerColor = if (geoType == GeometryType.MEASURED) StatusSuccessSoft else StatusWarningSoft,
                        contentColor = if (geoType == GeometryType.MEASURED) StatusSuccess else StatusWarning,
                        icon = Icons.Outlined.Verified
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Before / After toggle
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showProposalPreview,
                        onClick = { showProposalPreview = false },
                        label = { Text("Original Photo") },
                        modifier = Modifier.testTag("toggle_original_photo")
                    )
                    FilterChip(
                        selected = showProposalPreview,
                        onClick = { showProposalPreview = true },
                        label = { Text("Visual Proposal") },
                        modifier = Modifier.testTag("toggle_proposal_photo")
                    )
                }

                Spacer(Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (!showProposalPreview) {
                        if (preparedImage != null) {
                            Image(
                                bitmap = preparedImage.originalBitmap.asImageBitmap(),
                                contentDescription = "Original building elevation photograph",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_building_front),
                                contentDescription = "Reference building front elevation",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    } else {
                        if (generatedBitmap != null) {
                            Image(
                                bitmap = generatedBitmap.asImageBitmap(),
                                contentDescription = "Generated AI building visualisation",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_building_luxury),
                                contentDescription = "Proposed contemporary luxury building visualisation",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = if (showProposalPreview) "AI Visual Concept — Finish Proposal" else "Source Record • ${building.photoViewLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Image Preparation Pipeline Metrics (300×300 / ≤180 KB)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val origText = if (preparedImage != null) {
                        "${preparedImage.origWidth}×${preparedImage.origHeight}"
                    } else if (building.origWidth > 0) {
                        "${building.origWidth}×${building.origHeight}"
                    } else "1400×1050"
                    val prepText = if (preparedImage != null) {
                        "${preparedImage.prepWidth}×${preparedImage.prepHeight}"
                    } else if (building.prepWidth > 0) {
                        "${building.prepWidth}×${building.prepHeight}"
                    } else "≤300×300"
                    val kbText = if (preparedImage != null) {
                        String.format(java.util.Locale.US, "%.1f KB", preparedImage.payloadKb)
                    } else if (building.prepBytes > 0) {
                        String.format(java.util.Locale.US, "%.1f KB", building.prepBytes / 1024.0)
                    } else "41.8 KB"

                    MetricCell("Original", origText, Modifier.weight(1f), "Preserved")
                    MetricCell("Gen Copy", prepText, Modifier.weight(1f), "Aspect locked")
                    MetricCell("Payload", kbText, Modifier.weight(1f), "Max 180 KB")
                }

                Spacer(Modifier.height(12.dp))

                val viewOptions = listOf("Front Elevation", "Rear Elevation", "Left Elevation", "Right Elevation", "Corner View")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    viewOptions.forEach { v ->
                        FilterChip(
                            selected = selectedViewLabel == v,
                            onClick = { selectedViewLabel = v },
                            label = { Text(v, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("upload_building_photo_button")
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Upload Photo & Prepare ≤300×300 Copy")
                }
            }
        }

        // Client-facing colour catalogue: fixed options that can be applied to this building's measured surfaces.
        item {
            StudioCard {
                SectionHeader(
                    eyebrow = "CLIENT COLOUR CATALOGUE",
                    title = "Choose a finish direction"
                )
                Text(
                    "Options are mapped to the building's surface schedule: main walls, columns / surrounds, and feature bands. Select a palette to recolour the surface schedule, update the quotation, and render the selected finish on the uploaded building photograph.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                if (surfaces.isEmpty()) {
                    Text(
                        "Add the building's surfaces in the Surfaces tab to apply a selected palette to the construction and quotation.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                } else {
                    Text(
                        "${surfaces.size} surface zones • ${surfaces.count { it.netAreaSqm > 0.0 }} with recorded area",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        items(clientColourPalettes, key = { it.name }) { palette ->
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(palette.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(palette.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(
                        text = palette.code,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PaletteColour(palette.primaryName, palette.primaryHex, "Main walls", Modifier.weight(1f))
                    PaletteColour(palette.secondaryName, palette.secondaryHex, "Columns", Modifier.weight(1f))
                    PaletteColour(palette.accentName, palette.accentHex, "Accents", Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        onApplyClientPalette(
                            palette.name,
                            palette.primaryHex,
                            palette.secondaryHex,
                            palette.accentHex
                        )
                    },
                    enabled = surfaces.isNotEmpty() && !isBusy,
                    modifier = Modifier.fillMaxWidth().testTag("apply_client_palette_${palette.code.lowercase()}")
                ) {
                    Icon(Icons.Outlined.Palette, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBusy) "Rendering selected finish…" else "Preview on building & apply")
                }
            }
        }

        // AI Visualisation Engine Panel
        item {
            StudioCard {
                SectionHeader(
                    eyebrow = "AI Visualisation Engine",
                    title = "Generate Design Proposal"
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Preserves building shape, floors, windows, doors, roof, and columns. Powered by Firebase AI Logic (Gemini).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WalnusCatalog.designCategories.forEach { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(category) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = customInstructions,
                    onValueChange = { customInstructions = it },
                    label = { Text("Refinement / custom instructions (optional)") },
                    placeholder = { Text("e.g., Warm cream walls, charcoal columns, keep roof unchanged") },
                    modifier = Modifier.fillMaxWidth().testTag("ai_prompt_input"),
                    maxLines = 3
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Render edited image concept",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            "Uses gemini-nano-banana-2.1 (30–60s, Blaze billing required)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = alsoGenerateImage,
                        onCheckedChange = { alsoGenerateImage = it },
                        modifier = Modifier.testTag("ai_render_image_switch")
                    )
                }

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = {
                        onGenerateDesign(selectedCategory, customInstructions, alsoGenerateImage)
                    },
                    enabled = aiState !is AiGenState.Running,
                    modifier = Modifier.fillMaxWidth().testTag("generate_design_button")
                ) {
                    if (aiState is AiGenState.Running) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Generating…")
                    } else {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Generate with Gemini")
                    }
                }

                AnimatedVisibility(visible = aiState !is AiGenState.Idle) {
                    Spacer(Modifier.height(10.dp))
                    when (aiState) {
                        is AiGenState.Running -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    aiState.step,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        is AiGenState.Success -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StatusSuccessSoft,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, null, tint = StatusSuccess, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = StatusSuccess, modifier = Modifier.weight(1f))
                                    TextButton(onClick = onClearAiState) { Text("OK") }
                                }
                            }
                        }
                        is AiGenState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StatusErrorSoft,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.ErrorOutline, null, tint = StatusError, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            if (aiState.retryable) "Retryable failure" else "Non-retryable error",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = StatusError
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = StatusError)
                                }
                            }
                        }
                        AiGenState.Idle -> Unit
                    }
                }
            }
        }

        // Design Catalogue (Target 12 concepts per building)
        item {
            SectionHeader(
                eyebrow = "Design Catalogue (${designs.size}/12 target)",
                title = "Alternative Proposals"
            )
        }

        if (designs.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        "No proposals yet for ${building.name}. Generate a finishing concept above to build this building's catalogue.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(designs, key = { it.id }) { design ->
                DesignCatalogueCard(
                    design = design,
                    onToggleFavorite = { onToggleFavorite(design) },
                    onSelectForQuote = { onSelectDesignForQuote(design) },
                    onApplyPalette = { onApplyPaletteToSurfaces(design) },
                    onRetry = {
                        onGenerateDesign(design.styleCategory, design.promptSummary, false)
                    },
                    onDelete = { onDeleteDesign(design.id) }
                )
            }
        }
    }
}

@Composable
private fun DesignCatalogueCard(
    design: VisualDesign,
    onToggleFavorite: () -> Unit,
    onSelectForQuote: () -> Unit,
    onApplyPalette: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit
) {
    val status = DesignStatus.fromRaw(design.status)
    StudioCard(
        containerColor = if (design.selected) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
        } else MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                SwatchDot(design.primaryHex, sizeDp = 24)
                Spacer(Modifier.width(4.dp))
                SwatchDot(design.secondaryHex, sizeDp = 20)
                Spacer(Modifier.width(4.dp))
                SwatchDot(design.accentHex, sizeDp = 18)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        "#${design.designNumber} • ${design.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${design.styleCategory} • ${design.modelId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (design.favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Toggle favourite design",
                    tint = if (design.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Colour strip bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(5.dp))
        ) {
            Box(Modifier.weight(0.55f).height(10.dp).background(parseSwatchColor(design.primaryHex)))
            Box(Modifier.weight(0.30f).height(10.dp).background(parseSwatchColor(design.secondaryHex)))
            Box(Modifier.weight(0.15f).height(10.dp).background(parseSwatchColor(design.accentHex)))
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = if (status == DesignStatus.FAILED) design.errorMessage.ifBlank { "Generation failed." }
            else design.coatingSpec,
            style = MaterialTheme.typography.bodySmall,
            color = if (status == DesignStatus.FAILED) StatusError else MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (status == DesignStatus.FAILED) {
                OutlinedButton(onClick = onRetry) {
                    Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry")
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (design.selected) {
                        StatusPill(
                            text = "Linked to Quote",
                            containerColor = StatusSuccessSoft,
                            contentColor = StatusSuccess,
                            icon = Icons.Filled.CheckCircle
                        )
                    } else {
                        OutlinedButton(onClick = onSelectForQuote) {
                            Text("Use for Quote")
                        }
                    }
                    TextButton(onClick = onApplyPalette) {
                        Icon(Icons.Outlined.Palette, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Apply Colours")
                    }
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = "Delete design proposal",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
@Composable
private fun PaletteColour(name: String, hex: String, role: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(parseSwatchColor(hex))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(9.dp))
        )
        Text(role, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(name, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(hex, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private data class ClientColourPalette(
    val code: String,
    val name: String,
    val description: String,
    val primaryName: String,
    val primaryHex: String,
    val secondaryName: String,
    val secondaryHex: String,
    val accentName: String,
    val accentHex: String
)

private val clientColourPalettes = listOf(
    ClientColourPalette("A01", "Warm Contemporary", "Soft neutral walls with a defined charcoal trim.", "Warm Limestone", "#E7DFD1", "Charcoal Slate", "#2B3844", "Terracotta Brass", "#C86D3B"),
    ClientColourPalette("A02", "Clean Ivory", "Bright, understated and easy to coordinate.", "Chalk Ivory", "#F2EDE4", "Storm Greige", "#B5AFA6", "Deep Graphite", "#3B4249"),
    ClientColourPalette("A03", "Modern Greige", "Muted stone tones with a crisp architectural edge.", "Storm Greige", "#B5AFA6", "Cloud Quartz", "#D7D8D6", "Harbour Navy", "#16222E"),
    ClientColourPalette("A04", "Tropical Sage", "Natural greens balanced by warm mineral neutrals.", "Architectural Sage", "#8B988D", "Warm Limestone", "#E7DFD1", "Bronze Umber", "#6C4E3C"),
    ClientColourPalette("A05", "Coastal Teal", "A confident cool palette for a contemporary facade.", "Cloud Quartz", "#D7D8D6", "Blueprint Teal", "#1E6F7A", "Harbour Navy", "#16222E"),
    ClientColourPalette("A06", "Graphite Luxury", "High-contrast dark accents and a warm premium base.", "Chalk Ivory", "#F2EDE4", "Deep Graphite", "#3B4249", "Bronze Umber", "#6C4E3C"),
    ClientColourPalette("A07", "Earth & Stone", "Earthy ochre and limestone for a grounded finish.", "Sandstone Ochre", "#C8A47E", "Warm Limestone", "#E7DFD1", "Terracotta Brass", "#C86D3B"),
    ClientColourPalette("A08", "Navy Statement", "Light facade with strong navy architectural details.", "Warm Limestone", "#E7DFD1", "Harbour Navy", "#16222E", "Blueprint Teal", "#1E6F7A")
)

