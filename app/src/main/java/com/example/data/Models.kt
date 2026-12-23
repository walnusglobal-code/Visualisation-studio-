package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

// --- Enums with safe drift-tolerant deserialization ---

enum class GeometryType(val label: String, val badge: String, val disclaimer: String) {
    AI_CONCEPT(
        "AI Visual Concept",
        "Concept Only",
        "Image-based design proposal. Never use directly as a metrically accurate model."
    ),
    RECONSTRUCTED(
        "Reconstructed Geometry",
        "Reconstructed 3D",
        "3D representation derived from site photography. Confirm dimensions before finalising BOQ."
    ),
    MEASURED(
        "Measured Model",
        "Verified Measured",
        "Validated site dimensions with recorded measurement provenance."
    );

    companion object {
        fun fromRaw(raw: String): GeometryType =
            entries.firstOrNull { it.name == raw } ?: AI_CONCEPT
    }
}

enum class SurfaceCategory(val label: String) {
    FACADE("Main Façade"),
    SIDE_WALL("Side Wall"),
    REAR_ELEVATION("Rear Elevation"),
    COLUMNS("Columns"),
    WINDOW_SURROUNDS("Window Surrounds"),
    DOOR_SURROUNDS("Door Surrounds"),
    BALCONIES("Balconies"),
    DECORATIVE_BANDS("Decorative Bands"),
    PARAPET("Roof Parapet"),
    PLINTH("Plinth / Base");

    companion object {
        fun fromRaw(raw: String): SurfaceCategory =
            entries.firstOrNull { it.name == raw } ?: FACADE
    }
}

enum class SurfaceCondition(
    val label: String,
    val prepMultiplier: Double,
    val suggestedPorosityPercent: Double,
    val recommendPrimer: Boolean
) {
    GOOD("Good — Clean & Sound", 0.75, 0.0, false),
    FAIR("Fair — Light Weathering", 1.0, 5.0, true),
    CHALKING("Chalking / Peeling", 1.45, 12.0, true),
    CRACKED("Cracked / Bare Masonry", 1.85, 18.0, true);

    companion object {
        fun fromRaw(raw: String): SurfaceCondition =
            entries.firstOrNull { it.name == raw } ?: FAIR
    }
}

enum class CoatingFinish(val label: String) {
    MATTE("Matte"),
    EGGSHELL("Eggshell"),
    SATIN("Satin"),
    SEMI_GLOSS("Semi-Gloss"),
    TEXTURED("Textured"),
    ELASTOMERIC("Elastomeric");

    companion object {
        fun fromRaw(raw: String): CoatingFinish =
            entries.firstOrNull { it.name == raw } ?: SATIN
    }
}

enum class MeasurementConfidence(val label: String) {
    HIGH("High (Laser / Tape)"),
    MEDIUM("Medium (Plan Scaled)"),
    LOW("Low (Photo Estimate)");

    companion object {
        fun fromRaw(raw: String): MeasurementConfidence =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class DesignStatus(val label: String) {
    QUEUED("Queued"),
    COMPLETED("Completed"),
    FAILED("Failed");

    companion object {
        fun fromRaw(raw: String): DesignStatus =
            entries.firstOrNull { it.name == raw } ?: COMPLETED
    }
}

enum class QuotationStatus(val label: String) {
    DRAFT("Draft"),
    SENT("Issued to Client"),
    APPROVED("Client Approved"),
    REVISED("Revised");

    companion object {
        fun fromRaw(raw: String): QuotationStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class CurrencyOption(val code: String, val symbol: String, val label: String) {
    USD("USD", "$", "US Dollar ($)"),
    EUR("EUR", "€", "Euro (€)"),
    GBP("GBP", "£", "British Pound (£)"),
    NGN("NGN", "₦", "Nigerian Naira (₦)"),
    GHS("GHS", "₵", "Ghana Cedi (₵)"),
    KES("KES", "KSh ", "Kenyan Shilling (KSh)"),
    ZAR("ZAR", "R", "South African Rand (R)"),
    AED("AED", "AED ", "UAE Dirham (AED)"),
    INR("INR", "₹", "Indian Rupee (₹)");

    companion object {
        fun fromRaw(raw: String): CurrencyOption =
            entries.firstOrNull { it.name == raw } ?: USD
    }
}

// --- Firestore Data Models (All properties defaulted, @Keep, no is-prefixed booleans) ---

@Keep
@IgnoreExtraProperties
data class Project(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val clientName: String = "",
    val clientCompany: String = "",
    val clientEmail: String = "",
    val clientPhone: String = "",
    val siteAddress: String = "",
    val referenceCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Building(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val buildingNumber: Long = 1L,
    val name: String = "",
    val description: String = "",
    val geometryType: String = GeometryType.AI_CONCEPT.name,
    val preferredDesignId: String = "",
    val photoViewLabel: String = "Front Elevation",
    val origWidth: Long = 0L,
    val origHeight: Long = 0L,
    val prepWidth: Long = 0L,
    val prepHeight: Long = 0L,
    val prepBytes: Long = 0L,
    val photoStatus: String = "Reference photo ready",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BuildingSurface(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val buildingId: String = "",
    val name: String = "",
    val category: String = SurfaceCategory.FACADE.name,
    val grossAreaSqm: Double = 0.0,
    val openingsDeductionSqm: Double = 0.0,
    val substrate: String = "Weathered Plaster Concrete",
    val condition: String = SurfaceCondition.FAIR.name,
    val coatingProductId: String = "wgv_shield_satin",
    val coatingProductName: String = "Walnus Shield Acrylic Satin",
    val colorName: String = "Warm Limestone",
    val colorHex: String = "#E7DFD1",
    val finish: String = CoatingFinish.SATIN.name,
    val coatCount: Long = 2L,
    val coverageRateSqmPerL: Double = 11.0,
    val unitPricePerL: Double = 18.5,
    val primerRequired: Boolean = true,
    val primerProductId: String = "wgv_alkali_primer",
    val primerProductName: String = "Walnus Alkali-Resistant Primer",
    val primerCoverageRateSqmPerL: Double = 10.0,
    val primerCoatCount: Long = 1L,
    val primerUnitPricePerL: Double = 11.2,
    val porosityPercent: Double = 5.0,
    val wastagePercent: Double = 8.0,
    val confidence: String = MeasurementConfidence.MEDIUM.name,
    val provenance: String = "Site measurement",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val netAreaSqm: Double get() = (grossAreaSqm - openingsDeductionSqm).coerceAtLeast(0.0)
}

@Keep
@IgnoreExtraProperties
data class VisualDesign(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val buildingId: String = "",
    val designNumber: Long = 1L,
    val name: String = "",
    val styleCategory: String = "Contemporary Luxury",
    val primaryHex: String = "#E7DFD1",
    val secondaryHex: String = "#2B3844",
    val accentHex: String = "#C86D3B",
    val coatingSpec: String = "",
    val provider: String = "Firebase AI Logic (Gemini)",
    val modelId: String = "gemini-4-hydrogen",
    val status: String = DesignStatus.COMPLETED.name,
    val favorite: Boolean = false,
    val selected: Boolean = false,
    val promptSummary: String = "",
    val errorMessage: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuotationRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val buildingId: String = "",
    val selectedDesignId: String = "",
    val quoteNumber: String = "",
    val title: String = "",
    val clientName: String = "",
    val clientCompany: String = "",
    val currency: String = CurrencyOption.USD.name,
    val usePackRounding: Boolean = true,
    val laborRatePerSqm: Double = 6.5,
    val primerLaborRatePerSqm: Double = 2.8,
    val surfacePrepRatePerSqm: Double = 3.2,
    val crewProductivitySqmPerDay: Double = 85.0,
    val equipmentCost: Double = 650.0,
    val transportCost: Double = 280.0,
    val sundriesCost: Double = 195.0,
    val marginPercent: Double = 18.0,
    val discountPercent: Double = 0.0,
    val taxPercent: Double = 7.5,
    val validityDays: Long = 30L,
    val termsText: String = DEFAULT_QUOTATION_TERMS,
    val assumptionsNote: String = DEFAULT_ASSUMPTIONS_NOTE,
    val status: String = QuotationStatus.DRAFT.name,
    val approvedByName: String = "",
    val approvalNote: String = "",
    val totalPaintableAreaSqm: Double = 0.0,
    val totalPaintLitres: Double = 0.0,
    val totalPrimerLitres: Double = 0.0,
    val topcoatCost: Double = 0.0,
    val primerCost: Double = 0.0,
    val prepAndLaborCost: Double = 0.0,
    val grandTotal: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DiagnosticEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val buildingId: String = "",
    val jobId: String = "",
    val status: String = "",
    val provider: String = "",
    val model: String = "",
    val detail: String = "",
    val payloadBytes: Long = 0L,
    val durationMs: Long = 0L,
    val httpStatus: Long = 0L,
    val retryable: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

// --- Walnus Approved Reference Catalogue & Constants ---

data class CoatingProduct(
    val id: String,
    val name: String,
    val finish: CoatingFinish,
    val coverageSqmPerL: Double,
    val unitPricePerL: Double,
    val recommendedCoats: Int,
    val isPrimer: Boolean = false,
    val substrateNote: String
)

data class SwatchColor(
    val name: String,
    val code: String,
    val hex: String
)

data class AiProviderSpec(
    val id: String,
    val name: String,
    val modelId: String,
    val priority: Int,
    val operational: Boolean,
    val authModel: String,
    val note: String
)

object WalnusCatalog {
    val topcoats = listOf(
        CoatingProduct(
            id = "wgv_shield_satin",
            name = "Walnus Shield Acrylic Satin",
            finish = CoatingFinish.SATIN,
            coverageSqmPerL = 11.0,
            unitPricePerL = 18.50,
            recommendedCoats = 2,
            substrateNote = "Exterior render, plaster, concrete"
        ),
        CoatingProduct(
            id = "wgv_weather_matte",
            name = "Walnus WeatherGuard Matte",
            finish = CoatingFinish.MATTE,
            coverageSqmPerL = 10.5,
            unitPricePerL = 16.00,
            recommendedCoats = 2,
            substrateNote = "Weathered facades, low-sheen hide"
        ),
        CoatingProduct(
            id = "wgv_elasto_flex",
            name = "Walnus ElastoFlex Membrane",
            finish = CoatingFinish.ELASTOMERIC,
            coverageSqmPerL = 6.5,
            unitPricePerL = 24.80,
            recommendedCoats = 2,
            substrateNote = "Hairline cracks, exposed coastal concrete"
        ),
        CoatingProduct(
            id = "wgv_arch_texture",
            name = "Walnus Architect Quartz Texture",
            finish = CoatingFinish.TEXTURED,
            coverageSqmPerL = 4.2,
            unitPricePerL = 22.40,
            recommendedCoats = 2,
            substrateNote = "Plinths, feature walls, commercial bases"
        ),
        CoatingProduct(
            id = "wgv_trim_semigloss",
            name = "Walnus TrimPro Semi-Gloss",
            finish = CoatingFinish.SEMI_GLOSS,
            coverageSqmPerL = 13.0,
            unitPricePerL = 21.20,
            recommendedCoats = 2,
            substrateNote = "Columns, window & door surrounds"
        ),
        CoatingProduct(
            id = "wgv_classic_eggshell",
            name = "Walnus Heritage Eggshell",
            finish = CoatingFinish.EGGSHELL,
            coverageSqmPerL = 12.0,
            unitPricePerL = 17.80,
            recommendedCoats = 2,
            substrateNote = "Balconies, soffits, covered elevations"
        )
    )

    val primers = listOf(
        CoatingProduct(
            id = "wgv_alkali_primer",
            name = "Walnus Alkali-Resistant Primer",
            finish = CoatingFinish.MATTE,
            coverageSqmPerL = 10.0,
            unitPricePerL = 11.20,
            recommendedCoats = 1,
            isPrimer = true,
            substrateNote = "New or weathered plaster & masonry"
        ),
        CoatingProduct(
            id = "wgv_stabiliser_pen",
            name = "Walnus Masonry Stabilising Sealer",
            finish = CoatingFinish.MATTE,
            coverageSqmPerL = 8.5,
            unitPricePerL = 13.40,
            recommendedCoats = 1,
            isPrimer = true,
            substrateNote = "Chalking or high-porosity exterior walls"
        ),
        CoatingProduct(
            id = "wgv_bond_primer",
            name = "Walnus Multi-Surface Grip Primer",
            finish = CoatingFinish.MATTE,
            coverageSqmPerL = 11.5,
            unitPricePerL = 14.00,
            recommendedCoats = 1,
            isPrimer = true,
            substrateNote = "Dense concrete, trim, previously glossed"
        )
    )

    val swatches = listOf(
        SwatchColor("Warm Limestone", "WGV-101", "#E7DFD1"),
        SwatchColor("Chalk Ivory", "WGV-104", "#F2EDE4"),
        SwatchColor("Charcoal Slate", "WGV-402", "#2B3844"),
        SwatchColor("Deep Graphite", "WGV-410", "#3B4249"),
        SwatchColor("Terracotta Brass", "WGV-215", "#C86D3B"),
        SwatchColor("Sandstone Ochre", "WGV-208", "#C8A47E"),
        SwatchColor("Blueprint Teal", "WGV-312", "#1E6F7A"),
        SwatchColor("Architectural Sage", "WGV-305", "#8B988D"),
        SwatchColor("Harbour Navy", "WGV-418", "#16222E"),
        SwatchColor("Storm Greige", "WGV-120", "#B5AFA6"),
        SwatchColor("Bronze Umber", "WGV-229", "#6C4E3C"),
        SwatchColor("Cloud Quartz", "WGV-109", "#D7D8D6")
    )

    val designCategories = listOf(
        "Modern Minimalist",
        "Contemporary Luxury",
        "Premium Commercial",
        "Corporate Architectural",
        "Classic Architectural",
        "Modern Tropical",
        "Warm Neutral",
        "Bold Contemporary",
        "Premium Residential",
        "Industrial Modern",
        "Decorative Architectural",
        "Custom Client Design"
    )

    val defaultProviders = listOf(
        AiProviderSpec(
            id = "gemini",
            name = "Gemini (Firebase AI Logic)",
            modelId = "gemini-4-hydrogen",
            priority = 1,
            operational = true,
            authModel = "App Check Attestation (No API key)",
            note = "Primary operational provider with automatic failover to gemini-3.5-flash-lite and Nano Banana image support."
        ),
        AiProviderSpec(
            id = "cloudflare",
            name = "Cloudflare Workers AI",
            modelId = "flux-img2img (pending test)",
            priority = 2,
            operational = false,
            authModel = "Server-side encrypted secret required",
            note = "Candidate adapter — unverified credentials and image-edit quota."
        ),
        AiProviderSpec(
            id = "magichour",
            name = "Magic Hour",
            modelId = "arch-edit (pending test)",
            priority = 3,
            operational = false,
            authModel = "Server-side encrypted secret required",
            note = "Candidate adapter — requires account & API verification."
        ),
        AiProviderSpec(
            id = "runware",
            name = "Runware",
            modelId = "runware:100@1 (pending test)",
            priority = 4,
            operational = false,
            authModel = "Server-side encrypted secret required",
            note = "Candidate adapter — requires API key & endpoint check."
        ),
        AiProviderSpec(
            id = "cloudinary",
            name = "Cloudinary",
            modelId = "gen-recolor (pending test)",
            priority = 5,
            operational = false,
            authModel = "Server-side encrypted secret required",
            note = "Candidate adapter — useful for surface masks & transforms after verification."
        )
    )
}

const val DEFAULT_QUOTATION_TERMS =
    "1. Validity: This commercial quotation is valid for the stated validity period from the issue date.\n" +
    "2. Payment Terms: 50% mobilisation deposit upon approval, 30% on mid-project coating inspection, 20% upon final sign-off.\n" +
    "3. Pricing Basis: Material prices reflect the Walnus Reference Rate Card and must be confirmed against supplier invoices prior to procurement.\n" +
    "4. Visualisation Disclaimer: AI visual concepts illustrate finishing direction and are distinct from metrically verified measurements.\n" +
    "5. Variations: Hidden substrate repairs or scope changes discovered during surface preparation will be quoted separately."

const val DEFAULT_ASSUMPTIONS_NOTE =
    "Paint quantity = Net paintable area × Coats × (1 + Porosity%) × (1 + Wastage%) ÷ Coverage rate (m²/L). " +
    "Standard exterior pack optimization uses 20L, 10L, 4L, and 1L containers to minimise waste."
