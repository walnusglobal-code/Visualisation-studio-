package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiVisualisationService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class GeneratedDesignBrief(
    val name: String,
    val styleCategory: String,
    val primaryHex: String,
    val secondaryHex: String,
    val accentHex: String,
    val coatingSpec: String,
    val promptSummary: String,
    val modelUsed: String,
    val durationMs: Long
)

data class GeneratedConceptImage(
    val bitmap: Bitmap,
    val modelUsed: String,
    val durationMs: Long
)

class AiVisualisationService {

    private val briefSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Short architectural proposal title"),
            "primaryHex" to Schema.string(description = "Main facade paint color as #RRGGBB"),
            "secondaryHex" to Schema.string(description = "Columns/surrounds color as #RRGGBB"),
            "accentHex" to Schema.string(description = "Parapet/accent trim color as #RRGGBB"),
            "coatingSpec" to Schema.string(description = "Concise coating specification referencing exterior finishes"),
            "promptSummary" to Schema.string(description = "Image-to-image finishing instruction preserving building geometry")
        )
    )

    private fun briefConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = briefSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryBriefModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = briefConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackBriefModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = briefConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val imageEditModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    /**
     * Generates a structured architectural finishing brief via Firebase AI Logic (Gemini).
     * Automatically fails over from gemini-4-hydrogen -> gemini-3.5-flash-lite on transient errors.
     */
    suspend fun generateDesignBrief(
        buildingName: String,
        styleCategory: String,
        customInstructions: String,
        preparedBitmap: Bitmap?
    ): GeneratedDesignBrief {
        val start = System.currentTimeMillis()
        val promptText = buildString {
            appendLine("You are the architectural finishing director for Walnus Global Ventures SmartView Pro.")
            appendLine("Create one cohesive exterior paint & coating design proposal for: $buildingName.")
            appendLine("Design category: $styleCategory.")
            if (customInstructions.isNotBlank()) {
                appendLine("Custom client instructions: $customInstructions")
            }
            appendLine("CRITICAL: Preserve original building shape, floors, windows, doors, roof, columns, and context.")
            appendLine("Only redesign surface paint colours, accents, and coating finishes.")
            appendLine("Return realistic architectural hex colors (#RRGGBB) suitable for commercial/residential exteriors.")
        }

        val input = content {
            if (preparedBitmap != null) {
                image(preparedBitmap)
            }
            text(promptText)
        }

        var usedModel = "gemini-4-hydrogen"
        val jsonString = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val buf = StringBuilder()
                primaryBriefModel.generateContentStream(input).collect { chunk ->
                    chunk.text?.let { buf.append(it) }
                }
                buf.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
            usedModel = "gemini-3.5-flash-lite"
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val buf = StringBuilder()
                fallbackBriefModel.generateContentStream(input).collect { chunk ->
                    chunk.text?.let { buf.append(it) }
                }
                buf.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; failing over to gemini-3.5-flash-lite", e)
            usedModel = "gemini-3.5-flash-lite"
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val buf = StringBuilder()
                fallbackBriefModel.generateContentStream(input).collect { chunk ->
                    chunk.text?.let { buf.append(it) }
                }
                buf.toString()
            }
        }

        require(jsonString.isNotBlank()) { "Gemini returned an empty design brief." }
        val json = JSONObject(jsonString)
        val duration = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        return GeneratedDesignBrief(
            name = json.optString("name", "$styleCategory Proposal").take(120),
            styleCategory = styleCategory,
            primaryHex = sanitizeHex(json.optString("primaryHex", "#E7DFD1")),
            secondaryHex = sanitizeHex(json.optString("secondaryHex", "#2B3844")),
            accentHex = sanitizeHex(json.optString("accentHex", "#C86D3B")),
            coatingSpec = json.optString("coatingSpec", "Exterior acrylic satin facade with elastomeric accent coat.").take(240),
            promptSummary = json.optString("promptSummary", promptText).take(600),
            modelUsed = usedModel,
            durationMs = duration
        )
    }

    /**
     * Generates a visualised building image preserving architecture using gemini-nano-banana-2.1.
     * Fails visibly on error (never returns mock/procedural fallback).
     */
    suspend fun generateVisualisationImage(
        preparedBitmap: Bitmap,
        styleCategory: String,
        instruction: String
    ): GeneratedConceptImage {
        val start = System.currentTimeMillis()
        val editPrompt = "Repaint and refinish this exact building exterior in a '$styleCategory' architectural style. " +
            "STRICT PRESERVATION: Keep the exact building shape, floor count, windows, doors, roof parapet, columns, and surroundings unchanged. " +
            "Only change exterior paint colours, trim accents, and coating finishes. " +
            "Details: $instruction"

        val response = withTimeout(IMAGE_TIMEOUT_MS) {
            imageEditModel.generateContent(
                content {
                    image(preparedBitmap)
                    text(editPrompt)
                }
            )
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
        val bitmap = imagePart?.image
            ?: throw IllegalStateException("No visualisation image was returned by gemini-nano-banana-2.1.")
        return GeneratedConceptImage(
            bitmap = bitmap,
            modelUsed = "gemini-nano-banana-2.1",
            durationMs = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        )
    }

    private fun sanitizeHex(raw: String): String {
        val cleaned = raw.trim().uppercase()
        return if (cleaned.matches(Regex("^#[0-9A-F]{6}$"))) cleaned else "#E7DFD1"
    }
}
