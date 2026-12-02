package com.example.data

import android.util.Log
import com.example.model.BrevardDateIdea
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "SpaceCoastAiRepo"
private const val AI_TIMEOUT_MS = 60_000L

class SpaceCoastAiRepository {

    private val icebreakerModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "icebreakers" to Schema.array(
                    items = Schema.string(description = "A warm, PG-13 conversation starter referencing Space Coast or shared hobbies"),
                    description = "Exactly 3 conversation starters"
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val dateIdeasModel by lazy {
        val dateIdeaSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Short catchy date idea title"),
                "spot" to Schema.string(description = "Real Brevard County venue, beach, park, or neighborhood"),
                "city" to Schema.string(description = "City in Brevard County, Florida"),
                "vibe" to Schema.string(description = "Brief 1-sentence description of what makes this fun"),
                "estimatedCost" to Schema.string(description = "Short budget label like Free, $, or $$")
            )
        )
        val rootSchema = Schema.obj(
            properties = mapOf(
                "ideas" to Schema.array(
                    items = dateIdeaSchema,
                    description = "Exactly 3 curated Brevard County date ideas"
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = rootSchema
            }
        )
    }

    private val bioPolishModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "polishedBio" to Schema.string(description = "Warm, authentic PG-13 dating bio under 280 characters"),
                "suggestedCustomInterests" to Schema.array(
                    items = Schema.string(description = "Short 2-3 word hobby tag fitting Brevard County"),
                    description = "3 complementary custom hobby tags"
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    suspend fun generateIcebreakers(
        myName: String,
        myCity: String,
        partnerName: String,
        partnerCity: String,
        sharedInterests: List<String>
    ): Result<List<String>> {
        return try {
            val interestText = if (sharedInterests.isEmpty()) {
                "Space Coast beaches, local music, and Brevard County life"
            } else {
                sharedInterests.joinToString(", ")
            }
            val prompt = """
                You are a friendly dating wingman for Orbit 321 in Brevard County, Florida (the Space Coast).
                Write 3 concise, playful, PG-13 opening messages from $myName (in $myCity, FL) to $partnerName (in $partnerCity, FL).
                Shared interests: $interestText.
                Keep each message under 140 characters, natural, warm, and locally grounded in Brevard County (e.g., Cocoa Beach, EGAD, Cape Canaveral launches, Indian River Lagoon, Melbourne).
            """.trimIndent()

            val response = withTimeout(AI_TIMEOUT_MS) {
                icebreakerModel.generateContent(prompt)
            }
            val jsonText = response.text ?: throw IllegalStateException("Gemini returned an empty response.")
            val json = JSONObject(jsonText)
            val arr = json.getJSONArray("icebreakers")
            val results = (0 until arr.length()).mapNotNull { idx ->
                arr.optString(idx).trim().takeIf { it.isNotEmpty() }
            }.take(3)
            if (results.isEmpty()) {
                Result.failure(IllegalStateException("No icebreakers were generated."))
            } else {
                Result.success(results)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Icebreaker generation timed out", e)
            Result.failure(IllegalStateException("Gemini timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate icebreakers", e)
            Result.failure(e)
        }
    }

    suspend fun generateBrevardDateIdeas(
        myCity: String,
        partnerCity: String,
        sharedInterests: List<String>
    ): Result<List<BrevardDateIdea>> {
        return try {
            val interestText = if (sharedInterests.isEmpty()) {
                "Beaches, Space Coast activities, Live Music, Local Eats"
            } else {
                sharedInterests.joinToString(", ")
            }
            val prompt = """
                Suggest 3 real, PG-13 first-date ideas in Brevard County, Florida for two matches in $myCity and $partnerCity.
                Focus on their interests: $interestText.
                Use real Space Coast landmarks and areas such as Cocoa Beach Pier, Jetty Park, Lori Wilson Park, Eau Gallie Arts District (EGAD), Downtown Melbourne, Merritt Island National Wildlife Refuge, Playalinda Beach, Viera Avenue, or Titusville waterfront.
            """.trimIndent()

            val response = withTimeout(AI_TIMEOUT_MS) {
                dateIdeasModel.generateContent(prompt)
            }
            val jsonText = response.text ?: throw IllegalStateException("Gemini returned an empty response.")
            val json = JSONObject(jsonText)
            val arr = json.getJSONArray("ideas")
            val ideas = (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                BrevardDateIdea(
                    title = obj.optString("title", "Space Coast Sunset Stroll"),
                    spot = obj.optString("spot", "Cocoa Beach Pier"),
                    city = obj.optString("city", "Cocoa Beach"),
                    vibe = obj.optString("vibe", "Relaxed coastal evening by the Atlantic."),
                    estimatedCost = obj.optString("estimatedCost", "$")
                )
            }
            if (ideas.isEmpty()) {
                Result.failure(IllegalStateException("No date ideas were generated."))
            } else {
                Result.success(ideas)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Date idea generation timed out", e)
            Result.failure(IllegalStateException("Gemini timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate Brevard date ideas", e)
            Result.failure(e)
        }
    }

    suspend fun polishBioAndSuggestInterests(
        displayName: String,
        city: String,
        interests: List<String>,
        draftBio: String
    ): Result<Pair<String, List<String>>> {
        return try {
            val prompt = """
                You are helping $displayName in $city, Brevard County, Florida craft a warm, authentic, PG-13 dating profile bio.
                Selected interests: ${interests.joinToString(", ").ifBlank { "Space Coast lifestyle" }}.
                Draft notes: ${draftBio.ifBlank { "Enjoys Brevard beaches, meeting kind locals, and exploring the Space Coast." }}.
                Write a natural, inviting bio under 260 characters (no hashtags, no emojis overload) and suggest 3 unique custom Space Coast hobby tags (2-3 words each) not already listed.
            """.trimIndent()

            val response = withTimeout(AI_TIMEOUT_MS) {
                bioPolishModel.generateContent(prompt)
            }
            val jsonText = response.text ?: throw IllegalStateException("Gemini returned an empty response.")
            val json = JSONObject(jsonText)
            val bio = json.optString("polishedBio").trim()
            val arr = json.getJSONArray("suggestedCustomInterests")
            val tags = (0 until arr.length()).mapNotNull { idx ->
                arr.optString(idx).trim().takeIf { it.isNotEmpty() }
            }.take(3)
            if (bio.isBlank()) {
                Result.failure(IllegalStateException("Gemini returned an empty bio."))
            } else {
                Result.success(bio to tags)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Bio polish timed out", e)
            Result.failure(IllegalStateException("Gemini timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to polish bio", e)
            Result.failure(e)
        }
    }
}
