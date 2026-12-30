package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.ImagePrepEngine
import com.example.data.AiProviderSpec
import com.example.data.AiVisualisationService
import com.example.data.Building
import com.example.data.BuildingSurface
import com.example.data.CurrencyOption
import com.example.data.DEFAULT_ASSUMPTIONS_NOTE
import com.example.data.DEFAULT_QUOTATION_TERMS
import com.example.data.DesignStatus
import com.example.data.DiagnosticEvent
import com.example.data.GeometryType
import com.example.data.Project
import com.example.data.QuotationEngine
import com.example.data.QuotationRecord
import com.example.data.QuotationStatus
import com.example.data.SmartViewRepository
import com.example.data.VisualDesign
import com.example.data.WalnusCatalog
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface AiGenState {
    data object Idle : AiGenState
    data class Running(val step: String) : AiGenState
    data class Success(val message: String) : AiGenState
    data class Error(val message: String, val retryable: Boolean) : AiGenState
}

data class StudioSelection(
    val projectId: String = "",
    val buildingId: String = ""
)

class StudioViewModel(
    private val repository: SmartViewRepository,
    private val aiService: AiVisualisationService
) : ViewModel() {

    private fun <T> observeSafe(flow: kotlinx.coroutines.flow.Flow<List<T>>, label: String): StateFlow<DataUiState<List<T>>> =
        flow.map<List<T>, DataUiState<List<T>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(DataUiState.Error((fsErr ?: error).message ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val projectsState = observeSafe(repository.observeProjects(), "projects")
    val buildingsState = observeSafe(repository.observeBuildings(), "buildings")
    val surfacesState = observeSafe(repository.observeSurfaces(), "surfaces")
    val designsState = observeSafe(repository.observeDesigns(), "designs")
    val quotationsState = observeSafe(repository.observeQuotations(), "quotations")
    val diagnosticsState = observeSafe(repository.observeDiagnostics(), "diagnostics")

    private val _selection = MutableStateFlow(StudioSelection())
    val selection: StateFlow<StudioSelection> = _selection.asStateFlow()

    private val _preparedImage = MutableStateFlow<ImagePrepEngine.PreparedImage?>(null)
    val preparedImage: StateFlow<ImagePrepEngine.PreparedImage?> = _preparedImage.asStateFlow()

    private val _generatedPreviewBitmap = MutableStateFlow<Bitmap?>(null)
    val generatedPreviewBitmap: StateFlow<Bitmap?> = _generatedPreviewBitmap.asStateFlow()

    private val _aiState = MutableStateFlow<AiGenState>(AiGenState.Idle)
    val aiState: StateFlow<AiGenState> = _aiState.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    // Live Quotation Builder Draft (instant interactive recalc before persisting)
    private val _quoteDraft = MutableStateFlow(
        QuotationRecord(
            quoteNumber = "QT-2026-101",
            title = "Exterior Finishing Quotation",
            currency = CurrencyOption.USD.name,
            usePackRounding = true,
            laborRatePerSqm = 6.50,
            primerLaborRatePerSqm = 2.80,
            surfacePrepRatePerSqm = 3.20,
            crewProductivitySqmPerDay = 85.0,
            equipmentCost = 650.0,
            transportCost = 280.0,
            sundriesCost = 195.0,
            marginPercent = 18.0,
            discountPercent = 0.0,
            taxPercent = 7.5,
            validityDays = 30L,
            termsText = DEFAULT_QUOTATION_TERMS,
            assumptionsNote = DEFAULT_ASSUMPTIONS_NOTE,
            status = QuotationStatus.DRAFT.name
        )
    )
    val quoteDraft: StateFlow<QuotationRecord> = _quoteDraft.asStateFlow()

    // API Manager candidate provider list (in-memory configuration view; credentials never stored client-side)
    private val _providers = MutableStateFlow(WalnusCatalog.defaultProviders)
    val providers: StateFlow<List<AiProviderSpec>> = _providers.asStateFlow()

    val activeProject: StateFlow<Project?> = combine(projectsState, _selection) { state, sel ->
        val list = (state as? DataUiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == sel.projectId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val projectBuildings: StateFlow<List<Building>> = combine(buildingsState, activeProject) { state, proj ->
        val list = (state as? DataUiState.Success)?.data.orEmpty()
        if (proj == null) emptyList()
        else list.filter { it.projectId == proj.id }.sortedBy { it.buildingNumber }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeBuilding: StateFlow<Building?> = combine(projectBuildings, _selection) { bldgs, sel ->
        bldgs.firstOrNull { it.id == sel.buildingId } ?: bldgs.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeSurfaces: StateFlow<List<BuildingSurface>> = combine(surfacesState, activeBuilding) { state, bldg ->
        val list = (state as? DataUiState.Success)?.data.orEmpty()
        if (bldg == null) emptyList()
        else list.filter { it.buildingId == bldg.id }.sortedBy { it.name }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeDesigns: StateFlow<List<VisualDesign>> = combine(designsState, activeBuilding) { state, bldg ->
        val list = (state as? DataUiState.Success)?.data.orEmpty()
        if (bldg == null) emptyList()
        else list.filter { it.buildingId == bldg.id }.sortedBy { it.designNumber }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeQuotations: StateFlow<List<QuotationRecord>> = combine(quotationsState, activeBuilding) { state, bldg ->
        val list = (state as? DataUiState.Success)?.data.orEmpty()
        if (bldg == null) emptyList()
        else list.filter { it.buildingId == bldg.id }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val liveCalculation: StateFlow<QuotationEngine.QuotationCalculation> =
        combine(activeSurfaces, _quoteDraft) { surfaces, draft ->
            QuotationEngine.calculate(surfaces, draft)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            QuotationEngine.calculate(emptyList(), _quoteDraft.value)
        )

    fun clearFeedback() { _feedback.value = null }
    fun clearAiState() { _aiState.value = AiGenState.Idle }

    fun selectProject(projectId: String) {
        _selection.update { StudioSelection(projectId = projectId, buildingId = "") }
    }

    fun selectBuilding(buildingId: String) {
        _selection.update { it.copy(buildingId = buildingId) }
        _generatedPreviewBitmap.value = null
    }

    fun seedSector4Project() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.seedSector4StarterProject()
            _isBusy.value = false
            res.onSuccess { projId ->
                selectProject(projId)
                _feedback.value = "Loaded Sector 4 Commercial Property (3 buildings, measured surfaces & draft quote)."
            }.onFailure {
                _feedback.value = "Could not load sample project: ${it.localizedMessage}"
            }
        }
    }

    fun createProject(
        name: String,
        clientName: String,
        clientCompany: String,
        siteAddress: String,
        refCode: String
    ) {
        if (name.isBlank()) {
            _feedback.value = "Project name is required."
            return
        }
        viewModelScope.launch {
            val res = repository.saveProject(
                Project(
                    name = name,
                    clientName = clientName,
                    clientCompany = clientCompany,
                    siteAddress = siteAddress,
                    referenceCode = refCode.ifBlank { "WGV-${(100..999).random()}" }
                )
            )
            res.onSuccess { id ->
                selectProject(id)
                // Automatically add Building 1 so the user can start immediately
                repository.saveBuilding(
                    Building(
                        projectId = id,
                        buildingNumber = 1L,
                        name = "Main Structure",
                        description = "Primary building elevation",
                        geometryType = GeometryType.AI_CONCEPT.name
                    )
                )
                _feedback.value = "Project \"$name\" created."
            }.onFailure {
                _feedback.value = "Save failed: ${it.localizedMessage}"
            }
        }
    }

    fun createBuilding(name: String, description: String, geometryType: GeometryType) {
        val proj = activeProject.value ?: return
        if (name.isBlank()) {
            _feedback.value = "Building name is required."
            return
        }
        val nextNum = (projectBuildings.value.maxOfOrNull { it.buildingNumber } ?: 0L) + 1L
        viewModelScope.launch {
            val res = repository.saveBuilding(
                Building(
                    projectId = proj.id,
                    buildingNumber = nextNum,
                    name = name,
                    description = description,
                    geometryType = geometryType.name
                )
            )
            res.onSuccess { id ->
                selectBuilding(id)
                _feedback.value = "Added Building #$nextNum — $name."
            }.onFailure {
                _feedback.value = "Failed to add building: ${it.localizedMessage}"
            }
        }
    }

    fun updateBuildingGeometryType(type: GeometryType) {
        val bldg = activeBuilding.value ?: return
        viewModelScope.launch {
            repository.saveBuilding(bldg.copy(geometryType = type.name))
                .onSuccess { _feedback.value = "Geometry basis updated to ${type.label}." }
                .onFailure { _feedback.value = "Update failed: ${it.localizedMessage}" }
        }
    }

    // --- Real 300×300 / <=180KB Image Preparation Engine ---

    fun preparePhotoFromUri(context: Context, uri: Uri, viewLabel: String) {
        val bldg = activeBuilding.value
        val proj = activeProject.value
        viewModelScope.launch {
            try {
                val prepared = withContext(Dispatchers.Default) {
                    ImagePrepEngine.prepareFromUri(context, uri)
                }
                _preparedImage.value = prepared
                if (bldg != null) {
                    repository.saveBuilding(
                        bldg.copy(
                            photoViewLabel = viewLabel,
                            origWidth = prepared.origWidth.toLong(),
                            origHeight = prepared.origHeight.toLong(),
                            prepWidth = prepared.prepWidth.toLong(),
                            prepHeight = prepared.prepHeight.toLong(),
                            prepBytes = prepared.payloadBytes.toLong(),
                            photoStatus = "Prepared ${prepared.prepWidth}×${prepared.prepHeight} (${String.format(java.util.Locale.US, "%.1f", prepared.payloadKb)} KB)"
                        )
                    )
                    repository.logDiagnostic(
                        DiagnosticEvent(
                            projectId = proj?.id.orEmpty(),
                            buildingId = bldg.id,
                            jobId = "prep-${System.currentTimeMillis() % 100000}",
                            status = "Generation image prepared",
                            provider = "LocalPrep",
                            model = "aspect-jpeg-300",
                            detail = "Orig ${prepared.origWidth}×${prepared.origHeight} → Gen ${prepared.prepWidth}×${prepared.prepHeight}, ${String.format(java.util.Locale.US, "%.1f", prepared.payloadKb)} KB (q=${prepared.jpegQuality}). Original preserved.",
                            payloadBytes = prepared.payloadBytes.toLong(),
                            durationMs = prepared.durationMs,
                            retryable = false
                        )
                    )
                }
                _feedback.value = "Photo prepared: ${prepared.prepWidth}×${prepared.prepHeight} px (${String.format(java.util.Locale.US, "%.1f", prepared.payloadKb)} KB ≤ 180 KB limit)."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedback.value = "Image validation failed: ${e.localizedMessage}"
            }
        }
    }

    fun prepareSampleBuildingPhoto(context: Context) {
        viewModelScope.launch {
            try {
                val prepared = withContext(Dispatchers.Default) {
                    ImagePrepEngine.prepareFromDrawable(context, R.drawable.img_building_front)
                }
                _preparedImage.value = prepared
            } catch (_: Exception) {
                // ignore if called pre-layout
            }
        }
    }

    // --- AI Visualisation Engine (Firebase AI Logic — Gemini) ---

    fun generateDesignProposal(
        context: Context,
        styleCategory: String,
        customInstructions: String,
        alsoRenderImage: Boolean
    ) {
        val proj = activeProject.value
        val bldg = activeBuilding.value
        if (proj == null || bldg == null) {
            _feedback.value = "Select or create a project and building first."
            return
        }
        val nextNum = (activeDesigns.value.maxOfOrNull { it.designNumber } ?: 0L) + 1L
        val jobId = "ai-${System.currentTimeMillis() % 100000}"

        viewModelScope.launch {
            _aiState.value = AiGenState.Running("Preparing ≤300×300 generation image…")
            try {
                val prep = _preparedImage.value ?: withContext(Dispatchers.Default) {
                    ImagePrepEngine.prepareFromDrawable(context, R.drawable.img_building_front)
                }.also { _preparedImage.value = it }

                _aiState.value = AiGenState.Running("Calling Gemini ($styleCategory) — preserving architecture…")
                val brief = aiService.generateDesignBrief(
                    buildingName = bldg.name,
                    styleCategory = styleCategory,
                    customInstructions = customInstructions,
                    preparedBitmap = prep.generationBitmap
                )

                var modelUsed = brief.modelUsed
                var totalDuration = brief.durationMs
                if (alsoRenderImage) {
                    _aiState.value = AiGenState.Running("Generating visual concept (gemini-nano-banana-2.1, ~30–60s)…")
                    val imgResult = aiService.generateVisualisationImage(
                        preparedBitmap = prep.generationBitmap,
                        styleCategory = styleCategory,
                        instruction = brief.promptSummary
                    )
                    _generatedPreviewBitmap.value = imgResult.bitmap
                    modelUsed = imgResult.modelUsed
                    totalDuration += imgResult.durationMs
                }

                repository.saveDesign(
                    VisualDesign(
                        projectId = proj.id,
                        buildingId = bldg.id,
                        designNumber = nextNum,
                        name = brief.name,
                        styleCategory = styleCategory,
                        primaryHex = brief.primaryHex,
                        secondaryHex = brief.secondaryHex,
                        accentHex = brief.accentHex,
                        coatingSpec = brief.coatingSpec,
                        provider = "Firebase AI Logic (Gemini)",
                        modelId = modelUsed,
                        status = DesignStatus.COMPLETED.name,
                        favorite = false,
                        selected = false,
                        promptSummary = brief.promptSummary
                    )
                )

                repository.logDiagnostic(
                    DiagnosticEvent(
                        projectId = proj.id,
                        buildingId = bldg.id,
                        jobId = jobId,
                        status = "Generation completed",
                        provider = "Firebase AI Logic (Gemini)",
                        model = modelUsed,
                        detail = "Design #$nextNum saved (${brief.name}). Prep ${prep.prepWidth}×${prep.prepHeight}.",
                        payloadBytes = prep.payloadBytes.toLong(),
                        durationMs = totalDuration,
                        httpStatus = 200L,
                        retryable = false
                    )
                )
                _aiState.value = AiGenState.Success("Design #$nextNum \"${brief.name}\" added to catalogue.")
            } catch (e: TimeoutCancellationException) {
                Log.e("StudioVM", "AI generation timed out", e)
                repository.logDiagnostic(
                    DiagnosticEvent(
                        projectId = proj.id,
                        buildingId = bldg.id,
                        jobId = jobId,
                        status = "Generation failed",
                        provider = "Firebase AI Logic (Gemini)",
                        model = "gemini-4-hydrogen",
                        detail = "Request timed out. Retryable failure.",
                        httpStatus = 504L,
                        retryable = true
                    )
                )
                _aiState.value = AiGenState.Error("Generation timed out. Please retry.", retryable = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("StudioVM", "AI generation failed", e)
                val msg = e.localizedMessage ?: "AI generation failed."
                val retryable = msg.contains("429") || msg.contains("503") || msg.contains("quota", true)
                repository.saveDesign(
                    VisualDesign(
                        projectId = proj.id,
                        buildingId = bldg.id,
                        designNumber = nextNum,
                        name = "$styleCategory (Failed)",
                        styleCategory = styleCategory,
                        primaryHex = "#E7DFD1",
                        secondaryHex = "#2B3844",
                        accentHex = "#C86D3B",
                        coatingSpec = "Retry to complete generation. Earlier designs remain saved.",
                        provider = "Firebase AI Logic (Gemini)",
                        modelId = "gemini-4-hydrogen",
                        status = DesignStatus.FAILED.name,
                        promptSummary = customInstructions,
                        errorMessage = msg.take(280)
                    )
                )
                repository.logDiagnostic(
                    DiagnosticEvent(
                        projectId = proj.id,
                        buildingId = bldg.id,
                        jobId = jobId,
                        status = "Generation failed",
                        provider = "Firebase AI Logic (Gemini)",
                        model = "gemini-4-hydrogen",
                        detail = msg.take(360),
                        httpStatus = if (retryable) 429L else 400L,
                        retryable = retryable
                    )
                )
                _aiState.value = AiGenState.Error(msg, retryable = retryable)
            }
        }
    }

    fun toggleFavoriteDesign(design: VisualDesign) {
        viewModelScope.launch {
            repository.toggleDesignFavorite(design)
        }
    }

    fun selectPreferredDesign(design: VisualDesign) {
        val bldg = activeBuilding.value ?: return
        viewModelScope.launch {
            // Mark others unselected in building
            activeDesigns.value.forEach { d ->
                val shouldSelect = d.id == design.id
                if (d.selected != shouldSelect) {
                    repository.saveDesign(d.copy(selected = shouldSelect))
                }
            }
            repository.saveBuilding(bldg.copy(preferredDesignId = design.id))
            _quoteDraft.update { it.copy(selectedDesignId = design.id) }
            _feedback.value = "Selected \"${design.name}\" as proposal linked to quotation."
        }
    }

    fun applyDesignPaletteToSurfaces(design: VisualDesign) {
        val surfaces = activeSurfaces.value
        if (surfaces.isEmpty()) {
            _feedback.value = "Add surfaces first before applying a palette."
            return
        }
        viewModelScope.launch {
            surfaces.forEach { s ->
                val newHex = when (s.category) {
                    "COLUMNS", "WINDOW_SURROUNDS", "DOOR_SURROUNDS", "PLINTH" -> design.secondaryHex
                    "PARAPET", "DECORATIVE_BANDS" -> design.accentHex
                    else -> design.primaryHex
                }
                repository.saveSurface(s.copy(colorHex = newHex, colorName = "${design.name.take(18)} Tone"))
            }
            _feedback.value = "Applied \"${design.name}\" palette across ${surfaces.size} building surfaces."
        }
    }

    fun applyClientPalette(
        context: Context,
        name: String,
        primaryHex: String,
        secondaryHex: String,
        accentHex: String
    ) {
        val project = activeProject.value
        val building = activeBuilding.value
        val surfaces = activeSurfaces.value
        val prepared = _preparedImage.value
        if (project == null || building == null) {
            _feedback.value = "Select a project and building first."
            return
        }
        if (surfaces.isEmpty()) {
            _feedback.value = "Add measured surface zones before applying a client colour palette."
            return
        }
        if (prepared == null) {
            _feedback.value = "Upload this building's actual photograph first. The visual preview will use that photo, not a sample building."
            return
        }
        if (_isBusy.value) return

        viewModelScope.launch {
            _isBusy.value = true
            _aiState.value = AiGenState.Running("Applying $name to the building surface schedule…")
            try {
                var saved = 0
                surfaces.forEach { surface ->
                    val (hex, tone) = when (surface.category) {
                        "COLUMNS", "WINDOW_SURROUNDS", "DOOR_SURROUNDS", "PLINTH" -> secondaryHex to "Detail"
                        "PARAPET", "DECORATIVE_BANDS" -> accentHex to "Accent"
                        else -> primaryHex to "Main"
                    }
                    val result = repository.saveSurface(
                        surface.copy(colorHex = hex, colorName = "$name $tone")
                    )
                    if (result.isSuccess) saved++
                }
                _aiState.value = AiGenState.Running("Rendering $name on the uploaded building photograph…")
                val instruction = """
                    CLIENT-SELECTED FACADE PALETTE — use these exact colours:
                    Main wall / facade: $primaryHex (RGB hex, exact).
                    Columns, window and door surrounds, plinth details: $secondaryHex (RGB hex, exact).
                    Parapet and decorative accent bands: $accentHex (RGB hex, exact).
                    Keep the existing building's geometry, floor count, roofline, openings, windows,
                    doors, columns, camera angle, perspective, neighbouring structures and site context
                    unchanged. Recolour only the corresponding existing exterior surfaces. Do not add,
                    remove, move or redesign architectural elements. Produce a realistic daylight finish
                    proposal. Palette name: $name.
                """.trimIndent()
                val rendered = aiService.generateVisualisationImage(
                    preparedBitmap = prepared.generationBitmap,
                    styleCategory = "Client colour selection — $name",
                    instruction = instruction
                )
                _generatedPreviewBitmap.value = rendered.bitmap

                val nextNum = (activeDesigns.value.maxOfOrNull { it.designNumber } ?: 0L) + 1L
                repository.saveDesign(
                    VisualDesign(
                        projectId = project.id,
                        buildingId = building.id,
                        designNumber = nextNum,
                        name = "$name — Client Colour Option",
                        styleCategory = "Client Colour Catalogue",
                        primaryHex = primaryHex,
                        secondaryHex = secondaryHex,
                        accentHex = accentHex,
                        coatingSpec = "Client-selected exterior palette. Main facade $primaryHex; details $secondaryHex; accents $accentHex. Existing surface coating and quantity assumptions retained.",
                        provider = "Firebase AI Logic (Gemini)",
                        modelId = rendered.modelUsed,
                        status = DesignStatus.COMPLETED.name,
                        favorite = false,
                        selected = false,
                        promptSummary = instruction.take(600)
                    )
                )
                _aiState.value = AiGenState.Success(
                    "$name rendered on the uploaded building. $saved of ${surfaces.size} surface zones updated."
                )
                _feedback.value = "$name applied. Review the visual proposal and quotation before presenting it."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("StudioVM", "Client palette visualisation failed", e)
                _aiState.value = AiGenState.Error(
                    "Palette colours were applied to the surface schedule, but the building preview could not be rendered: ${e.localizedMessage ?: "generation failed"}.",
                    retryable = true
                )
                _feedback.value = "$name surface colours saved where possible. Visual rendering needs a successful image-provider response."
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteDesign(designId: String) {
        viewModelScope.launch {
            repository.deleteDesign(designId)
        }
    }

    // --- Surface & Coating Editor ---

    fun saveSurface(surface: BuildingSurface) {
        val proj = activeProject.value ?: return
        val bldg = activeBuilding.value ?: return
        viewModelScope.launch {
            val res = repository.saveSurface(
                surface.copy(projectId = proj.id, buildingId = bldg.id)
            )
            res.onSuccess {
                _feedback.value = "Surface \"${surface.name}\" saved — quotation recalculated."
            }.onFailure {
                _feedback.value = "Failed to save surface: ${it.localizedMessage}"
            }
        }
    }

    fun deleteSurface(surfaceId: String) {
        viewModelScope.launch {
            repository.deleteSurface(surfaceId)
                .onSuccess { _feedback.value = "Surface removed from schedule." }
        }
    }

    // --- Quotation & Measurement Integration Module ---

    fun updateQuoteDraft(transform: (QuotationRecord) -> QuotationRecord) {
        _quoteDraft.update(transform)
    }

    fun loadQuotationIntoDraft(record: QuotationRecord) {
        _quoteDraft.value = record
        _feedback.value = "Loaded ${record.quoteNumber} (${QuotationStatus.fromRaw(record.status).label})."
    }

    fun startNewQuoteDraft() {
        val proj = activeProject.value
        val bldg = activeBuilding.value
        val count = activeQuotations.value.size + 101
        _quoteDraft.value = QuotationRecord(
            projectId = proj?.id.orEmpty(),
            buildingId = bldg?.id.orEmpty(),
            selectedDesignId = bldg?.preferredDesignId.orEmpty(),
            quoteNumber = "QT-2026-$count",
            title = bldg?.let { "${it.name} Finishing Proposal" } ?: "Exterior Finishing Quotation",
            clientName = proj?.clientName.orEmpty(),
            clientCompany = proj?.clientCompany.orEmpty(),
            currency = _quoteDraft.value.currency,
            usePackRounding = _quoteDraft.value.usePackRounding,
            laborRatePerSqm = _quoteDraft.value.laborRatePerSqm,
            primerLaborRatePerSqm = _quoteDraft.value.primerLaborRatePerSqm,
            surfacePrepRatePerSqm = _quoteDraft.value.surfacePrepRatePerSqm,
            crewProductivitySqmPerDay = _quoteDraft.value.crewProductivitySqmPerDay,
            equipmentCost = _quoteDraft.value.equipmentCost,
            transportCost = _quoteDraft.value.transportCost,
            sundriesCost = _quoteDraft.value.sundriesCost,
            marginPercent = _quoteDraft.value.marginPercent,
            discountPercent = _quoteDraft.value.discountPercent,
            taxPercent = _quoteDraft.value.taxPercent,
            validityDays = 30L,
            status = QuotationStatus.DRAFT.name
        )
        _feedback.value = "Started fresh draft QT-2026-$count."
    }

    fun saveCurrentQuotation(statusOverride: QuotationStatus? = null) {
        val proj = activeProject.value
        val bldg = activeBuilding.value
        if (proj == null || bldg == null) {
            _feedback.value = "Select a project and building before saving a quotation."
            return
        }
        val calc = liveCalculation.value
        val draft = _quoteDraft.value
        val targetStatus = statusOverride?.name ?: draft.status
        val toSave = draft.copy(
            projectId = proj.id,
            buildingId = bldg.id,
            selectedDesignId = draft.selectedDesignId.ifBlank { bldg.preferredDesignId },
            clientName = draft.clientName.ifBlank { proj.clientName },
            clientCompany = draft.clientCompany.ifBlank { proj.clientCompany },
            title = draft.title.ifBlank { "${bldg.name} Finishing Quotation" },
            status = targetStatus,
            totalPaintableAreaSqm = calc.totalNetAreaSqm,
            totalPaintLitres = calc.billedTopcoatLitres,
            totalPrimerLitres = calc.billedPrimerLitres,
            topcoatCost = calc.totalTopcoatCost,
            primerCost = calc.totalPrimerCost,
            prepAndLaborCost = calc.totalLaborAndPrepCost,
            grandTotal = calc.grandTotal
        )
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveQuotation(toSave)
            _isBusy.value = false
            res.onSuccess { id ->
                _quoteDraft.value = toSave.copy(id = id)
                _feedback.value = "Saved ${toSave.quoteNumber} (${QuotationStatus.fromRaw(targetStatus).label})."
            }.onFailure {
                _feedback.value = "Failed to save quotation: ${it.localizedMessage}"
            }
        }
    }

    fun approveCurrentQuotation(approverName: String, note: String) {
        val draft = _quoteDraft.value
        if (approverName.isBlank()) {
            _feedback.value = "Approver name is required for sign-off."
            return
        }
        viewModelScope.launch {
            val quoteId = if (draft.id.isBlank()) {
                val proj = activeProject.value ?: return@launch
                val bldg = activeBuilding.value ?: return@launch
                val calc = liveCalculation.value
                val newRes = repository.saveQuotation(
                    draft.copy(
                        projectId = proj.id,
                        buildingId = bldg.id,
                        totalPaintableAreaSqm = calc.totalNetAreaSqm,
                        totalPaintLitres = calc.billedTopcoatLitres,
                        totalPrimerLitres = calc.billedPrimerLitres,
                        topcoatCost = calc.totalTopcoatCost,
                        primerCost = calc.totalPrimerCost,
                        prepAndLaborCost = calc.totalLaborAndPrepCost,
                        grandTotal = calc.grandTotal
                    )
                )
                newRes.getOrElse {
                    _feedback.value = "Save failed before approval: ${it.localizedMessage}"
                    return@launch
                }
            } else draft.id

            repository.approveQuotation(quoteId, approverName, note)
                .onSuccess {
                    _quoteDraft.update {
                        it.copy(
                            id = quoteId,
                            status = QuotationStatus.APPROVED.name,
                            approvedByName = approverName,
                            approvalNote = note
                        )
                    }
                    _feedback.value = "Quotation approved & locked by $approverName."
                }
                .onFailure { _feedback.value = "Approval failed: ${it.localizedMessage}" }
        }
    }

    fun reviseApprovedQuotation() {
        val quoteId = _quoteDraft.value.id
        if (quoteId.isBlank()) return
        viewModelScope.launch {
            repository.reviseQuotation(quoteId)
                .onSuccess {
                    _quoteDraft.update { it.copy(status = QuotationStatus.REVISED.name) }
                    _feedback.value = "Quotation reopened as REVISED."
                }
                .onFailure { _feedback.value = "Could not revise quotation: ${it.localizedMessage}" }
        }
    }

    fun deleteQuotation(quoteId: String) {
        viewModelScope.launch {
            repository.deleteQuotation(quoteId)
                .onSuccess {
                    if (_quoteDraft.value.id == quoteId) {
                        startNewQuoteDraft()
                    }
                    _feedback.value = "Quotation deleted."
                }
        }
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                StudioViewModel(
                    repository = SmartViewRepository(context.applicationContext),
                    aiService = AiVisualisationService()
                )
            }
        }
    }
}
