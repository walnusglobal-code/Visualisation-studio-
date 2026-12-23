package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SmartViewRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String = auth.currentUser?.uid
        ?: throw IllegalStateException("Please sign in with Google before accessing SmartView Pro.")

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeUserCollection(collectionName: String): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$collectionName"
        emitAll(
            userRoot(uid).collection(collectionName)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        T::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProjects(): Flow<List<Project>> = observeUserCollection("projects")
    fun observeBuildings(): Flow<List<Building>> = observeUserCollection("buildings")
    fun observeSurfaces(): Flow<List<BuildingSurface>> = observeUserCollection("surfaces")
    fun observeDesigns(): Flow<List<VisualDesign>> = observeUserCollection("designs")
    fun observeQuotations(): Flow<List<QuotationRecord>> = observeUserCollection("quotations")
    fun observeDiagnostics(): Flow<List<DiagnosticEvent>> = observeUserCollection("diagnostics")

    // --- Projects ---

    suspend fun saveProject(project: Project): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects"
        return try {
            val uid = requireUserId()
            val col = userRoot(uid).collection("projects")
            val docRef = if (project.id.isBlank()) col.document() else col.document(project.id)
            path = docRef.path
            if (project.id.isBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to project.name.trim().take(120),
                    "clientName" to project.clientName.trim().take(120),
                    "clientCompany" to project.clientCompany.trim().take(120),
                    "clientEmail" to project.clientEmail.trim().take(160),
                    "clientPhone" to project.clientPhone.trim().take(40),
                    "siteAddress" to project.siteAddress.trim().take(240),
                    "referenceCode" to project.referenceCode.trim().take(40).ifBlank { "WGV-${System.currentTimeMillis() % 10000}" },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to project.name.trim().take(120),
                        "clientName" to project.clientName.trim().take(120),
                        "clientCompany" to project.clientCompany.trim().take(120),
                        "clientEmail" to project.clientEmail.trim().take(160),
                        "clientPhone" to project.clientPhone.trim().take(40),
                        "siteAddress" to project.siteAddress.trim().take(240),
                        "referenceCode" to project.referenceCode.trim().take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Buildings ---

    suspend fun saveBuilding(building: Building): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/buildings"
        return try {
            val uid = requireUserId()
            val col = userRoot(uid).collection("buildings")
            val docRef = if (building.id.isBlank()) col.document() else col.document(building.id)
            path = docRef.path
            if (building.id.isBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "projectId" to building.projectId,
                    "buildingNumber" to building.buildingNumber.coerceIn(1L, 999L),
                    "name" to building.name.trim().take(120),
                    "description" to building.description.trim().take(400),
                    "geometryType" to building.geometryType,
                    "preferredDesignId" to building.preferredDesignId.take(128),
                    "photoViewLabel" to building.photoViewLabel.take(60),
                    "origWidth" to building.origWidth.coerceIn(0L, 20000L),
                    "origHeight" to building.origHeight.coerceIn(0L, 20000L),
                    "prepWidth" to building.prepWidth.coerceIn(0L, 300L),
                    "prepHeight" to building.prepHeight.coerceIn(0L, 300L),
                    "prepBytes" to building.prepBytes.coerceIn(0L, 184320L),
                    "photoStatus" to building.photoStatus.take(80),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "buildingNumber" to building.buildingNumber.coerceIn(1L, 999L),
                        "name" to building.name.trim().take(120),
                        "description" to building.description.trim().take(400),
                        "geometryType" to building.geometryType,
                        "preferredDesignId" to building.preferredDesignId.take(128),
                        "photoViewLabel" to building.photoViewLabel.take(60),
                        "origWidth" to building.origWidth.coerceIn(0L, 20000L),
                        "origHeight" to building.origHeight.coerceIn(0L, 20000L),
                        "prepWidth" to building.prepWidth.coerceIn(0L, 300L),
                        "prepHeight" to building.prepHeight.coerceIn(0L, 300L),
                        "prepBytes" to building.prepBytes.coerceIn(0L, 184320L),
                        "photoStatus" to building.photoStatus.take(80),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Surfaces ---

    suspend fun saveSurface(surface: BuildingSurface): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/surfaces"
        return try {
            val uid = requireUserId()
            val col = userRoot(uid).collection("surfaces")
            val docRef = if (surface.id.isBlank()) col.document() else col.document(surface.id)
            path = docRef.path
            val baseFields = mapOf(
                "name" to surface.name.trim().take(100),
                "category" to surface.category,
                "grossAreaSqm" to surface.grossAreaSqm.coerceIn(0.0, 100000.0),
                "openingsDeductionSqm" to surface.openingsDeductionSqm.coerceIn(0.0, 100000.0),
                "substrate" to surface.substrate.trim().take(80),
                "condition" to surface.condition,
                "coatingProductId" to surface.coatingProductId.take(80),
                "coatingProductName" to surface.coatingProductName.take(120),
                "colorName" to surface.colorName.take(80),
                "colorHex" to surface.colorHex.take(9),
                "finish" to surface.finish,
                "coatCount" to surface.coatCount.coerceIn(1L, 5L),
                "coverageRateSqmPerL" to surface.coverageRateSqmPerL.coerceIn(1.0, 40.0),
                "unitPricePerL" to surface.unitPricePerL.coerceIn(0.0, 5000.0),
                "primerRequired" to surface.primerRequired,
                "primerProductId" to surface.primerProductId.take(80),
                "primerProductName" to surface.primerProductName.take(120),
                "primerCoverageRateSqmPerL" to surface.primerCoverageRateSqmPerL.coerceIn(1.0, 40.0),
                "primerCoatCount" to surface.primerCoatCount.coerceIn(0L, 3L),
                "primerUnitPricePerL" to surface.primerUnitPricePerL.coerceIn(0.0, 5000.0),
                "porosityPercent" to surface.porosityPercent.coerceIn(0.0, 50.0),
                "wastagePercent" to surface.wastagePercent.coerceIn(0.0, 40.0),
                "confidence" to surface.confidence,
                "provenance" to surface.provenance.trim().take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (surface.id.isBlank()) {
                val createPayload = baseFields + mapOf(
                    "userId" to uid,
                    "projectId" to surface.projectId,
                    "buildingId" to surface.buildingId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                docRef.update(baseFields).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSurface(surfaceId: String): Result<Unit> =
        deleteDoc("surfaces", surfaceId)

    // --- Designs ---

    suspend fun saveDesign(design: VisualDesign): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/designs"
        return try {
            val uid = requireUserId()
            val col = userRoot(uid).collection("designs")
            val docRef = if (design.id.isBlank()) col.document() else col.document(design.id)
            path = docRef.path
            val mutable = mapOf(
                "name" to design.name.trim().take(120),
                "styleCategory" to design.styleCategory.take(80),
                "primaryHex" to design.primaryHex.take(9),
                "secondaryHex" to design.secondaryHex.take(9),
                "accentHex" to design.accentHex.take(9),
                "coatingSpec" to design.coatingSpec.take(240),
                "provider" to design.provider.take(60),
                "modelId" to design.modelId.take(80),
                "status" to design.status,
                "favorite" to design.favorite,
                "selected" to design.selected,
                "promptSummary" to design.promptSummary.take(600),
                "errorMessage" to design.errorMessage.take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (design.id.isBlank()) {
                docRef.set(
                    mutable + mapOf(
                        "userId" to uid,
                        "projectId" to design.projectId,
                        "buildingId" to design.buildingId,
                        "designNumber" to design.designNumber.coerceIn(1L, 99L),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(mutable).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleDesignFavorite(design: VisualDesign): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/designs/${design.id}"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("designs").document(design.id)
            path = ref.path
            ref.update(
                mapOf(
                    "favorite" to !design.favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDesign(designId: String): Result<Unit> =
        deleteDoc("designs", designId)

    // --- Quotations ---

    suspend fun saveQuotation(quote: QuotationRecord): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/quotations"
        return try {
            val uid = requireUserId()
            val col = userRoot(uid).collection("quotations")
            val docRef = if (quote.id.isBlank()) col.document() else col.document(quote.id)
            path = docRef.path
            val mutable = mapOf(
                "selectedDesignId" to quote.selectedDesignId.take(128),
                "quoteNumber" to quote.quoteNumber.trim().take(40),
                "title" to quote.title.trim().take(140),
                "clientName" to quote.clientName.trim().take(120),
                "clientCompany" to quote.clientCompany.trim().take(120),
                "currency" to quote.currency,
                "usePackRounding" to quote.usePackRounding,
                "laborRatePerSqm" to quote.laborRatePerSqm.coerceIn(0.0, 50000.0),
                "primerLaborRatePerSqm" to quote.primerLaborRatePerSqm.coerceIn(0.0, 50000.0),
                "surfacePrepRatePerSqm" to quote.surfacePrepRatePerSqm.coerceIn(0.0, 50000.0),
                "crewProductivitySqmPerDay" to quote.crewProductivitySqmPerDay.coerceIn(5.0, 2000.0),
                "equipmentCost" to quote.equipmentCost.coerceIn(0.0, 5000000.0),
                "transportCost" to quote.transportCost.coerceIn(0.0, 5000000.0),
                "sundriesCost" to quote.sundriesCost.coerceIn(0.0, 5000000.0),
                "marginPercent" to quote.marginPercent.coerceIn(0.0, 100.0),
                "discountPercent" to quote.discountPercent.coerceIn(0.0, 50.0),
                "taxPercent" to quote.taxPercent.coerceIn(0.0, 40.0),
                "validityDays" to quote.validityDays.coerceIn(1L, 365L),
                "termsText" to quote.termsText.take(2000),
                "assumptionsNote" to quote.assumptionsNote.take(1000),
                "status" to quote.status,
                "approvedByName" to quote.approvedByName.trim().take(120),
                "approvalNote" to quote.approvalNote.trim().take(400),
                "totalPaintableAreaSqm" to quote.totalPaintableAreaSqm.coerceIn(0.0, 1000000.0),
                "totalPaintLitres" to quote.totalPaintLitres.coerceIn(0.0, 500000.0),
                "totalPrimerLitres" to quote.totalPrimerLitres.coerceIn(0.0, 500000.0),
                "topcoatCost" to quote.topcoatCost.coerceIn(0.0, 100000000.0),
                "primerCost" to quote.primerCost.coerceIn(0.0, 100000000.0),
                "prepAndLaborCost" to quote.prepAndLaborCost.coerceIn(0.0, 100000000.0),
                "grandTotal" to quote.grandTotal.coerceIn(0.0, 100000000.0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (quote.id.isBlank()) {
                docRef.set(
                    mutable + mapOf(
                        "userId" to uid,
                        "projectId" to quote.projectId,
                        "buildingId" to quote.buildingId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(mutable).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun approveQuotation(
        quoteId: String,
        approverName: String,
        note: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/quotations/$quoteId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("quotations").document(quoteId)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to QuotationStatus.APPROVED.name,
                    "approvedByName" to approverName.trim().take(120),
                    "approvalNote" to note.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviseQuotation(quoteId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/quotations/$quoteId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("quotations").document(quoteId)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to QuotationStatus.REVISED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteQuotation(quoteId: String): Result<Unit> =
        deleteDoc("quotations", quoteId)

    // --- Diagnostics ---

    suspend fun logDiagnostic(event: DiagnosticEvent): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/diagnostics"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("diagnostics").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "projectId" to event.projectId.take(128),
                    "buildingId" to event.buildingId.take(128),
                    "jobId" to event.jobId.take(128),
                    "status" to event.status.take(60),
                    "provider" to event.provider.take(60),
                    "model" to event.model.take(80),
                    "detail" to event.detail.take(400),
                    "payloadBytes" to event.payloadBytes.coerceIn(0L, 10000000L),
                    "durationMs" to event.durationMs.coerceIn(0L, 600000L),
                    "httpStatus" to event.httpStatus.coerceIn(0L, 999L),
                    "retryable" to event.retryable,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteDoc(collection: String, docId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/$collection/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID cannot be blank." }
            val ref = userRoot(uid).collection(collection).document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Seeds the Sector 4 Commercial Property example directly from the SmartView Pro specification
     * so operators can immediately inspect multi-building isolation, surfaces, pack math, and quotations.
     */
    suspend fun seedSector4StarterProject(): Result<String> {
        return try {
            val projId = saveProject(
                Project(
                    name = "Sector 4 Commercial Property",
                    clientName = "Adaeze Okafor",
                    clientCompany = "Horizon Plaza Holdings",
                    clientEmail = "facilities@horizonplaza.example",
                    clientPhone = "+1 555-0142",
                    siteAddress = "14 Sector 4 Commerce Way",
                    referenceCode = "WGV-S4-001"
                )
            ).getOrThrow()

            val b1 = saveBuilding(
                Building(
                    projectId = projId,
                    buildingNumber = 1L,
                    name = "Main Commercial Structure",
                    description = "Two-storey glazed front commercial block with columns and clean parapet roofline.",
                    geometryType = GeometryType.MEASURED.name,
                    photoViewLabel = "Front Elevation",
                    origWidth = 1400L,
                    origHeight = 1050L,
                    prepWidth = 300L,
                    prepHeight = 225L,
                    prepBytes = 42800L,
                    photoStatus = "Generation image prepared (300×225, 41.8 KB)"
                )
            ).getOrThrow()

            val b2 = saveBuilding(
                Building(
                    projectId = projId,
                    buildingNumber = 2L,
                    name = "Detached Rear Structure",
                    description = "Single-storey logistics and utility annex behind main block.",
                    geometryType = GeometryType.RECONSTRUCTED.name,
                    photoViewLabel = "Rear Elevation",
                    photoStatus = "Awaiting site elevation upload"
                )
            ).getOrThrow()

            saveBuilding(
                Building(
                    projectId = projId,
                    buildingNumber = 3L,
                    name = "Additional Site Structure",
                    description = "Security gatehouse and perimeter masonry fascia.",
                    geometryType = GeometryType.AI_CONCEPT.name,
                    photoViewLabel = "Corner Perspective",
                    photoStatus = "Concept stage only"
                )
            )

            // Measured surfaces for Building 1
            val b1Surfaces = listOf(
                BuildingSurface(
                    projectId = projId,
                    buildingId = b1,
                    name = "Main Front Façade",
                    category = SurfaceCategory.FACADE.name,
                    grossAreaSqm = 216.0,
                    openingsDeductionSqm = 54.0,
                    substrate = "Weathered Plaster Concrete",
                    condition = SurfaceCondition.FAIR.name,
                    coatingProductId = "wgv_shield_satin",
                    coatingProductName = "Walnus Shield Acrylic Satin",
                    colorName = "Warm Limestone",
                    colorHex = "#E7DFD1",
                    finish = CoatingFinish.SATIN.name,
                    coatCount = 2L,
                    coverageRateSqmPerL = 11.0,
                    unitPricePerL = 18.50,
                    primerRequired = true,
                    primerProductId = "wgv_alkali_primer",
                    primerProductName = "Walnus Alkali-Resistant Primer",
                    primerCoverageRateSqmPerL = 10.0,
                    primerCoatCount = 1L,
                    primerUnitPricePerL = 11.20,
                    porosityPercent = 6.0,
                    wastagePercent = 8.0,
                    confidence = MeasurementConfidence.HIGH.name,
                    provenance = "Laser distance meter survey"
                ),
                BuildingSurface(
                    projectId = projId,
                    buildingId = b1,
                    name = "Structural Columns & Piers",
                    category = SurfaceCategory.COLUMNS.name,
                    grossAreaSqm = 64.0,
                    openingsDeductionSqm = 0.0,
                    substrate = "Fair-Faced Concrete",
                    condition = SurfaceCondition.CHALKING.name,
                    coatingProductId = "wgv_trim_semigloss",
                    coatingProductName = "Walnus TrimPro Semi-Gloss",
                    colorName = "Charcoal Slate",
                    colorHex = "#2B3844",
                    finish = CoatingFinish.SEMI_GLOSS.name,
                    coatCount = 2L,
                    coverageRateSqmPerL = 13.0,
                    unitPricePerL = 21.20,
                    primerRequired = true,
                    primerProductId = "wgv_stabiliser_pen",
                    primerProductName = "Walnus Masonry Stabilising Sealer",
                    primerCoverageRateSqmPerL = 8.5,
                    primerCoatCount = 1L,
                    primerUnitPricePerL = 13.40,
                    porosityPercent = 10.0,
                    wastagePercent = 8.0,
                    confidence = MeasurementConfidence.HIGH.name,
                    provenance = "Laser distance meter survey"
                ),
                BuildingSurface(
                    projectId = projId,
                    buildingId = b1,
                    name = "Roof Parapet Accent Band",
                    category = SurfaceCategory.PARAPET.name,
                    grossAreaSqm = 46.5,
                    openingsDeductionSqm = 0.0,
                    substrate = "Rendered Parapet Masonry",
                    condition = SurfaceCondition.CRACKED.name,
                    coatingProductId = "wgv_elasto_flex",
                    coatingProductName = "Walnus ElastoFlex Membrane",
                    colorName = "Terracotta Brass",
                    colorHex = "#C86D3B",
                    finish = CoatingFinish.ELASTOMERIC.name,
                    coatCount = 2L,
                    coverageRateSqmPerL = 6.5,
                    unitPricePerL = 24.80,
                    primerRequired = true,
                    primerProductId = "wgv_alkali_primer",
                    primerProductName = "Walnus Alkali-Resistant Primer",
                    primerCoverageRateSqmPerL = 10.0,
                    primerCoatCount = 1L,
                    primerUnitPricePerL = 11.20,
                    porosityPercent = 15.0,
                    wastagePercent = 10.0,
                    confidence = MeasurementConfidence.MEDIUM.name,
                    provenance = "Elevation plan scaled (1:50)"
                ),
                BuildingSurface(
                    projectId = projId,
                    buildingId = b1,
                    name = "East & West Side Walls",
                    category = SurfaceCategory.SIDE_WALL.name,
                    grossAreaSqm = 168.0,
                    openingsDeductionSqm = 18.0,
                    substrate = "Cement Render",
                    condition = SurfaceCondition.FAIR.name,
                    coatingProductId = "wgv_weather_matte",
                    coatingProductName = "Walnus WeatherGuard Matte",
                    colorName = "Warm Limestone",
                    colorHex = "#E7DFD1",
                    finish = CoatingFinish.MATTE.name,
                    coatCount = 2L,
                    coverageRateSqmPerL = 10.5,
                    unitPricePerL = 16.00,
                    primerRequired = true,
                    primerProductId = "wgv_alkali_primer",
                    primerProductName = "Walnus Alkali-Resistant Primer",
                    primerCoverageRateSqmPerL = 10.0,
                    primerCoatCount = 1L,
                    primerUnitPricePerL = 11.20,
                    porosityPercent = 8.0,
                    wastagePercent = 8.0,
                    confidence = MeasurementConfidence.MEDIUM.name,
                    provenance = "Elevation plan scaled (1:50)"
                ),
                BuildingSurface(
                    projectId = projId,
                    buildingId = b1,
                    name = "Lower Plinth & Splash Zone",
                    category = SurfaceCategory.PLINTH.name,
                    grossAreaSqm = 38.0,
                    openingsDeductionSqm = 0.0,
                    substrate = "Exposed Blockwork",
                    condition = SurfaceCondition.CHALKING.name,
                    coatingProductId = "wgv_arch_texture",
                    coatingProductName = "Walnus Architect Quartz Texture",
                    colorName = "Deep Graphite",
                    colorHex = "#3B4249",
                    finish = CoatingFinish.TEXTURED.name,
                    coatCount = 2L,
                    coverageRateSqmPerL = 4.2,
                    unitPricePerL = 22.40,
                    primerRequired = true,
                    primerProductId = "wgv_stabiliser_pen",
                    primerProductName = "Walnus Masonry Stabilising Sealer",
                    primerCoverageRateSqmPerL = 8.5,
                    primerCoatCount = 1L,
                    primerUnitPricePerL = 13.40,
                    porosityPercent = 14.0,
                    wastagePercent = 10.0,
                    confidence = MeasurementConfidence.HIGH.name,
                    provenance = "Tape measurement"
                )
            )
            b1Surfaces.forEach { saveSurface(it) }

            // One surface for Building 2 so switching buildings shows distinct isolated data
            saveSurface(
                BuildingSurface(
                    projectId = projId,
                    buildingId = b2,
                    name = "Rear Annex Exterior Envelope",
                    category = SurfaceCategory.REAR_ELEVATION.name,
                    grossAreaSqm = 112.0,
                    openingsDeductionSqm = 14.0,
                    substrate = "Painted Concrete Block",
                    condition = SurfaceCondition.GOOD.name,
                    coatingProductId = "wgv_weather_matte",
                    coatingProductName = "Walnus WeatherGuard Matte",
                    colorName = "Storm Greige",
                    colorHex = "#B5AFA6",
                    finish = CoatingFinish.MATTE.name,
                    coatCount = 2L,
                    coverageRateSqmPerL = 10.5,
                    unitPricePerL = 16.00,
                    primerRequired = false,
                    porosityPercent = 0.0,
                    wastagePercent = 8.0,
                    confidence = MeasurementConfidence.LOW.name,
                    provenance = "Preliminary photo estimate"
                )
            )

            // Seed initial flagship design proposal
            val d1 = saveDesign(
                VisualDesign(
                    projectId = projId,
                    buildingId = b1,
                    designNumber = 1L,
                    name = "Limestone & Terracotta Executive",
                    styleCategory = "Contemporary Luxury",
                    primaryHex = "#E7DFD1",
                    secondaryHex = "#2B3844",
                    accentHex = "#C86D3B",
                    coatingSpec = "Shield Acrylic Satin facade, TrimPro Charcoal columns, ElastoFlex Terracotta parapet.",
                    provider = "Firebase AI Logic (Gemini)",
                    modelId = "gemini-nano-banana-2.1",
                    status = DesignStatus.COMPLETED.name,
                    favorite = true,
                    selected = true,
                    promptSummary = "Preserve exact 2-storey structure, bays, and roofline. Apply warm limestone cream satin render, deep charcoal slate columns, and terracotta brass parapet band."
                )
            ).getOrThrow()

            saveDesign(
                VisualDesign(
                    projectId = projId,
                    buildingId = b1,
                    designNumber = 2L,
                    name = "Harbour Navy Corporate",
                    styleCategory = "Corporate Architectural",
                    primaryHex = "#F2EDE4",
                    secondaryHex = "#16222E",
                    accentHex = "#1E6F7A",
                    coatingSpec = "Chalk Ivory matte envelope, Harbour Navy piers, Blueprint Teal entrance surround.",
                    provider = "Firebase AI Logic (Gemini)",
                    modelId = "gemini-4-hydrogen",
                    status = DesignStatus.COMPLETED.name,
                    favorite = false,
                    selected = false,
                    promptSummary = "Clean corporate finish with high-contrast navy columns and subtle teal trim preserving window rhythm."
                )
            )

            saveDesign(
                VisualDesign(
                    projectId = projId,
                    buildingId = b1,
                    designNumber = 3L,
                    name = "Sage & Sandstone Tropical",
                    styleCategory = "Modern Tropical",
                    primaryHex = "#D7D8D6",
                    secondaryHex = "#8B988D",
                    accentHex = "#C8A47E",
                    coatingSpec = "Cloud Quartz facade, Architectural Sage structural grid, Sandstone Ochre parapet.",
                    provider = "Firebase AI Logic (Gemini)",
                    modelId = "gemini-4-hydrogen",
                    status = DesignStatus.COMPLETED.name,
                    favorite = false,
                    selected = false,
                    promptSummary = "Soft muted botanical commercial finish suited for bright daylight climates."
                )
            )

            val starterDraft = QuotationRecord(
                projectId = projId,
                buildingId = b1,
                selectedDesignId = d1,
                quoteNumber = "QT-2026-101",
                title = "Sector 4 Bldg #1 Exterior Finishing Proposal",
                clientName = "Adaeze Okafor",
                clientCompany = "Horizon Plaza Holdings",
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
                status = QuotationStatus.DRAFT.name
            )
            val calc = QuotationEngine.calculate(b1Surfaces, starterDraft)
            saveQuotation(
                starterDraft.copy(
                    totalPaintableAreaSqm = calc.totalNetAreaSqm,
                    totalPaintLitres = calc.billedTopcoatLitres,
                    totalPrimerLitres = calc.billedPrimerLitres,
                    topcoatCost = calc.totalTopcoatCost,
                    primerCost = calc.totalPrimerCost,
                    prepAndLaborCost = calc.totalLaborAndPrepCost,
                    grandTotal = calc.grandTotal
                )
            )

            logDiagnostic(
                DiagnosticEvent(
                    projectId = projId,
                    buildingId = b1,
                    jobId = "init-prep-01",
                    status = "Generation image prepared",
                    provider = "LocalPrep",
                    model = "aspect-jpeg-300",
                    detail = "Sample Sector 4 reference prepared: 300×225 px (41.8 KB, limit 180 KB). Original preserved.",
                    payloadBytes = 42800L,
                    durationMs = 84L,
                    httpStatus = 0L,
                    retryable = false
                )
            )

            Result.success(projId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
