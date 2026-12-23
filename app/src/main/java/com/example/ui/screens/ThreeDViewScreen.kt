package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Building
import com.example.data.BuildingSurface
import com.example.data.GeometryType
import com.example.data.Project
import com.example.ui.components.EmptyProjectOnboardingCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.SwatchDot
import com.example.ui.components.parseSwatchColor
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessSoft
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningSoft
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ThreeDViewScreen(
    project: Project?,
    building: Building?,
    surfaces: List<BuildingSurface>,
    isBusy: Boolean,
    onLoadSampleProject: () -> Unit,
    onOpenNewProject: () -> Unit,
    onUpdateGeometryType: (GeometryType) -> Unit
) {
    var yawDeg by remember { mutableFloatStateOf(-32f) }
    val facadeColor = surfaces.firstOrNull { it.category == "FACADE" }?.colorHex ?: "#E7DFD1"
    val sideColor = surfaces.firstOrNull { it.category == "SIDE_WALL" }?.colorHex ?: "#D9D0C1"
    val parapetColor = surfaces.firstOrNull { it.category == "PARAPET" }?.colorHex ?: "#C86D3B"
    val columnColor = surfaces.firstOrNull { it.category == "COLUMNS" }?.colorHex ?: "#2B3844"
    val plinthColor = surfaces.firstOrNull { it.category == "PLINTH" }?.colorHex ?: "#3B4249"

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

        item {
            val geoType = GeometryType.fromRaw(building.geometryType)
            StudioCard {
                SectionHeader(
                    eyebrow = "3D Building Visualisation",
                    title = "Bldg #${building.buildingNumber} Massing Preview",
                    trailing = {
                        StatusPill(
                            text = geoType.badge,
                            containerColor = if (geoType == GeometryType.MEASURED) StatusSuccessSoft else StatusWarningSoft,
                            contentColor = if (geoType == GeometryType.MEASURED) StatusSuccess else StatusWarning
                        )
                    }
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Outlined.Info,
                            null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Outputs are kept strictly distinct: 1) AI Visual Concept, 2) Reconstructed Geometry, and 3) Measured Model. Drag horizontally to orbit with live surface finishes applied.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))

                // Interactive Isometric Projected 3D Building Canvas
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { _, dragAmount ->
                                yawDeg = (yawDeg + dragAmount * 0.45f).coerceIn(-75f, 75f)
                            }
                        }
                ) {
                    val fCol = parseSwatchColor(facadeColor)
                    val sCol = parseSwatchColor(sideColor)
                    val pCol = parseSwatchColor(parapetColor)
                    val cCol = parseSwatchColor(columnColor)
                    val plCol = parseSwatchColor(plinthColor)
                    val outlineCol = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height * 0.56f
                        val scale = size.minDimension * 0.0044f
                        val rad = Math.toRadians(yawDeg.toDouble())
                        val cosY = cos(rad).toFloat()
                        val sinY = sin(rad).toFloat()

                        fun project(x: Float, y: Float, z: Float): Offset {
                            val rx = x * cosY - z * sinY
                            val rz = x * sinY + z * cosY
                            val px = cx + rx * scale
                            val py = cy - y * scale + rz * 0.28f * scale
                            return Offset(px, py)
                        }

                        fun drawQuad(p1: Offset, p2: Offset, p3: Offset, p4: Offset, fill: Color) {
                            val path = Path().apply {
                                moveTo(p1.x, p1.y)
                                lineTo(p2.x, p2.y)
                                lineTo(p3.x, p3.y)
                                lineTo(p4.x, p4.y)
                                close()
                            }
                            drawPath(path, color = fill)
                            drawPath(path, color = outlineCol, style = Stroke(width = 1.5f))
                        }

                        val w = 78f
                        val d = 48f
                        val h = 62f

                        // Ground shadow grid line
                        val g1 = project(-115f, -38f, 0f)
                        val g2 = project(115f, -38f, 0f)
                        drawLine(outlineCol.copy(alpha = 0.25f), g1, g2, strokeWidth = 2f)

                        // Side wall (visible depending on orbit angle)
                        if (yawDeg < 0) {
                            drawQuad(
                                project(w, -28f, -d), project(w, -28f, d),
                                project(w, h - 10f, d), project(w, h - 10f, -d),
                                sCol.copy(alpha = 0.88f)
                            )
                            drawQuad(
                                project(w, h - 10f, -d), project(w, h - 10f, d),
                                project(w, h, d), project(w, h, -d),
                                pCol.copy(alpha = 0.88f)
                            )
                            drawQuad(
                                project(w, -38f, -d), project(w, -38f, d),
                                project(w, -28f, d), project(w, -28f, -d),
                                plCol.copy(alpha = 0.88f)
                            )
                        } else {
                            drawQuad(
                                project(-w, -28f, -d), project(-w, -28f, d),
                                project(-w, h - 10f, d), project(-w, h - 10f, -d),
                                sCol.copy(alpha = 0.88f)
                            )
                            drawQuad(
                                project(-w, h - 10f, -d), project(-w, h - 10f, d),
                                project(-w, h, d), project(-w, h, -d),
                                pCol.copy(alpha = 0.88f)
                            )
                            drawQuad(
                                project(-w, -38f, -d), project(-w, -38f, d),
                                project(-w, -28f, d), project(-w, -28f, -d),
                                plCol.copy(alpha = 0.88f)
                            )
                        }

                        // Roof top slab
                        drawQuad(
                            project(-w, h, -d), project(w, h, -d),
                            project(w, h, d), project(-w, h, d),
                            Color(0xFF475563)
                        )

                        // Main front facade
                        drawQuad(
                            project(-w, -28f, d), project(w, -28f, d),
                            project(w, h - 10f, d), project(-w, h - 10f, d),
                            fCol
                        )
                        // Lower plinth band
                        drawQuad(
                            project(-w, -38f, d), project(w, -38f, d),
                            project(w, -28f, d), project(-w, -28f, d),
                            plCol
                        )
                        // Roof parapet band
                        drawQuad(
                            project(-w, h - 10f, d), project(w, h - 10f, d),
                            project(w, h, d), project(-w, h, d),
                            pCol
                        )

                        // Architectural vertical columns
                        listOf(-76f, -26f, 26f, 70f).forEach { colX ->
                            drawQuad(
                                project(colX, -28f, d + 2f), project(colX + 6f, -28f, d + 2f),
                                project(colX + 6f, h - 10f, d + 2f), project(colX, h - 10f, d + 2f),
                                cCol
                            )
                        }

                        // Glazed window bays
                        val glassCol = Color(0xFF233443).copy(alpha = 0.85f)
                        listOf(-62f, -12f, 38f).forEach { wx ->
                            // Upper storey window
                            drawQuad(
                                project(wx, 18f, d + 1.5f), project(wx + 24f, 18f, d + 1.5f),
                                project(wx + 24f, 40f, d + 1.5f), project(wx, 40f, d + 1.5f),
                                glassCol
                            )
                            // Ground storey window
                            drawQuad(
                                project(wx, -20f, d + 1.5f), project(wx + 24f, -20f, d + 1.5f),
                                project(wx + 24f, 4f, d + 1.5f), project(wx, 4f, d + 1.5f),
                                glassCol
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    "Orbit Angle: ${yawDeg.toInt()}°",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = yawDeg,
                    onValueChange = { yawDeg = it },
                    valueRange = -75f..75f
                )
            }
        }

        // Geometry Provenance Classification Selector
        item {
            StudioCard {
                Text(
                    "Asset Classification",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                val currentType = GeometryType.fromRaw(building.geometryType)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GeometryType.entries.forEach { gt ->
                        FilterChip(
                            selected = currentType == gt,
                            onClick = { onUpdateGeometryType(gt) },
                            label = {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(gt.label, fontWeight = FontWeight.SemiBold)
                                    Text(gt.disclaimer, style = MaterialTheme.typography.labelSmall)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Applied surface colour legend
        item {
            StudioCard {
                Text(
                    "Applied Surface Finishes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Main Façade" to facadeColor,
                        "Columns & Piers" to columnColor,
                        "Roof Parapet" to parapetColor,
                        "Side Walls" to sideColor,
                        "Plinth / Base" to plinthColor
                    ).forEach { (label, hex) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SwatchDot(hex, sizeDp = 22)
                                Spacer(Modifier.width(10.dp))
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(hex, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
