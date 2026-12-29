package com.inkvoice.reader.ai

import android.util.Base64
import com.inkvoice.reader.model.Chapter
import com.inkvoice.reader.model.ChapterDirection
import com.inkvoice.reader.model.CharacterProfile
import com.inkvoice.reader.model.ComicBeat
import com.inkvoice.reader.model.ComicDensity
import com.inkvoice.reader.model.LocationProfile
import com.inkvoice.reader.model.StoryBible
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

class GeminiApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val interactionsUrl = "https://generativelanguage.googleapis.com/v1beta/interactions"

    data class DirectedChapterResult(
        val updatedBible: StoryBible,
        val direction: ChapterDirection
    )

    /**
     * Uses gemini-helium with structured JSON output to:
     * 1. Maintain cross-chapter character & location visual continuity (Story Bible).
     * 2. Assign expressive narration delivery cues to paragraphs.
     * 3. Select key dramatic/visual moments to illustrate as comic beats.
     */
    suspend fun directChapter(
        apiKey: String,
        bookTitle: String,
        chapter: Chapter,
        existingBible: StoryBible,
        density: ComicDensity
    ): DirectedChapterResult = withContext(Dispatchers.IO) {
        val numberedParagraphs = chapter.paragraphs.mapIndexed { idx, text ->
            "[$idx] $text"
        }.joinToString("\n\n").take(28_000)

        val bibleContext = buildString {
            if (existingBible.visualTone.isNotBlank()) {
                appendLine("Visual Tone: ${existingBible.visualTone}")
            }
            if (existingBible.characters.isNotEmpty()) {
                appendLine("Known Characters:")
                existingBible.characters.forEach { c ->
                    appendLine("- ${c.name} (aliases: ${c.aliases.joinToString()}): ${c.visualDescription}")
                }
            }
            if (existingBible.locations.isNotEmpty()) {
                appendLine("Known Locations:")
                existingBible.locations.forEach { l ->
                    appendLine("- ${l.name}: ${l.visualDescription}")
                }
            }
        }.ifBlank { "No prior story bible yet — extract key recurring characters and locations from this chapter." }

        val prompt = """
            You are an audiobook voice director and graphic novel storyboard artist adapting "$bookTitle" (${chapter.title}).

            EXISTING STORY BIBLE (keep character/location appearances consistent across chapters):
            $bibleContext

            CHAPTER PARAGRAPHS:
            $numberedParagraphs

            TASKS:
            1. Extract any new or refined recurring characters (with consistent visual descriptions: hair, clothing, age, build) and locations.
            2. Provide an expressive narration style cue for key paragraphs (e.g., "hushed suspenseful whisper", "warm conversational storytelling", "urgent dramatic action").
            3. Pick ${density.beatsPerChapter} that truly deserve a comic-book illustration (action peaks, emotional reveals, vivid new settings, tense dialogue).
               - Anchor each beat to an exact paragraph index from the chapter.
               - Write a short punchy comic title, a brief comic narrator caption (<= 14 words), an optional key spoken line for a speech bubble (<= 18 words, or empty string), an optional comic SFX (e.g. "KRA-KAAK!" or empty string), and a detailed visual_prompt describing camera angle, character appearances from the Story Bible, lighting, and blocking. Do NOT ask for text inside the image itself.
        """.trimIndent()

        val schema = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                put("visual_tone", buildJsonObject { put("type", "string") })
                put("characters", buildJsonObject {
                    put("type", "array")
                    put("items", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("name", buildJsonObject { put("type", "string") })
                            put("aliases", buildJsonObject {
                                put("type", "array")
                                put("items", buildJsonObject { put("type", "string") })
                            })
                            put("visual_description", buildJsonObject { put("type", "string") })
                            put("voice_hint", buildJsonObject { put("type", "string") })
                        })
                        put("required", buildJsonArray {
                            add(JsonPrimitive("name"))
                            add(JsonPrimitive("visual_description"))
                        })
                    })
                })
                put("locations", buildJsonObject {
                    put("type", "array")
                    put("items", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("name", buildJsonObject { put("type", "string") })
                            put("visual_description", buildJsonObject { put("type", "string") })
                        })
                        put("required", buildJsonArray {
                            add(JsonPrimitive("name"))
                            add(JsonPrimitive("visual_description"))
                        })
                    })
                })
                put("paragraph_cues", buildJsonObject {
                    put("type", "array")
                    put("items", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("paragraph_index", buildJsonObject { put("type", "integer") })
                            put("style", buildJsonObject { put("type", "string") })
                        })
                        put("required", buildJsonArray {
                            add(JsonPrimitive("paragraph_index"))
                            add(JsonPrimitive("style"))
                        })
                    })
                })
                put("comic_beats", buildJsonObject {
                    put("type", "array")
                    put("items", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("anchor_paragraph_index", buildJsonObject { put("type", "integer") })
                            put("title", buildJsonObject { put("type", "string") })
                            put("caption", buildJsonObject { put("type", "string") })
                            put("dialogue", buildJsonObject { put("type", "string") })
                            put("sound_effect", buildJsonObject { put("type", "string") })
                            put("visual_prompt", buildJsonObject { put("type", "string") })
                            put("narration_mood", buildJsonObject { put("type", "string") })
                        })
                        put("required", buildJsonArray {
                            add(JsonPrimitive("anchor_paragraph_index"))
                            add(JsonPrimitive("title"))
                            add(JsonPrimitive("caption"))
                            add(JsonPrimitive("visual_prompt"))
                        })
                    })
                })
            })
            put("required", buildJsonArray {
                add(JsonPrimitive("comic_beats"))
            })
        }

        val body = buildJsonObject {
            put("model", "gemini-helium")
            put("input", prompt)
            put("response_format", buildJsonObject {
                put("type", "text")
                put("mime_type", "application/json")
                put("schema", schema)
            })
        }

        val responseJson = postInteraction(apiKey, body)
        val outputText = extractOutputText(responseJson)
            ?: error("Gemini returned no text output for chapter direction.")

        val parsed = json.decodeFromString<ChapterDirectionPayload>(outputText)
        val mergedCharacters = mergeCharacters(existingBible.characters, parsed.characters)
        val mergedLocations = mergeLocations(existingBible.locations, parsed.locations)
        val updatedBible = StoryBible(
            characters = mergedCharacters,
            locations = mergedLocations,
            visualTone = parsed.visualTone.ifBlank { existingBible.visualTone }
        )

        val maxIdx = (chapter.paragraphs.size - 1).coerceAtLeast(0)
        val styleMap = parsed.paragraphCues
            .filter { it.paragraphIndex in 0..maxIdx && it.style.isNotBlank() }
            .associate { it.paragraphIndex to it.style }

        val beats = parsed.comicBeats
            .sortedBy { it.anchorParagraphIndex }
            .mapIndexed { idx, beat ->
                ComicBeat(
                    id = "ch${chapter.index}_beat_$idx",
                    chapterIndex = chapter.index,
                    anchorParagraphIndex = beat.anchorParagraphIndex.coerceIn(0, maxIdx),
                    title = beat.title,
                    caption = beat.caption,
                    dialogue = beat.dialogue,
                    soundEffect = beat.soundEffect,
                    visualPrompt = beat.visualPrompt,
                    narrationMood = beat.narrationMood
                )
            }

        DirectedChapterResult(
            updatedBible = updatedBible,
            direction = ChapterDirection(
                chapterIndex = chapter.index,
                paragraphStyles = styleMap,
                comicBeats = beats
            )
        )
    }

    /**
     * Synthesizes expressive WAV speech for a paragraph using gemini-3.8-flash-tts.
     */
    suspend fun synthesizeSpeech(
        apiKey: String,
        text: String,
        voice: String,
        styleDirection: String,
        outputFile: File
    ): File = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("model", "gemini-3.8-flash-tts")
            put("input", buildJsonArray {
                add(buildJsonObject {
                    put("type", "user_input")
                    put("content", buildJsonArray {
                        add(buildJsonObject {
                            put("type", "text")
                            put("text", text)
                            put("annotations", buildJsonArray {
                                add(buildJsonObject {
                                    put("type", "speech_metadata")
                                    put("style", styleDirection)
                                })
                            })
                        })
                    })
                })
            })
            put("response_format", buildJsonObject {
                put("type", "audio")
            })
            put("generation_config", buildJsonObject {
                put("speech_config", buildJsonArray {
                    add(buildJsonObject {
                        put("voice", voice)
                    })
                })
            })
        }

        val responseJson = postInteraction(apiKey, body)
        val audioBase64 = extractOutputMedia(responseJson, "audio")
            ?: error("Gemini TTS returned no audio data.")

        val bytes = Base64.decode(audioBase64, Base64.DEFAULT)
        outputFile.parentFile?.mkdirs()
        outputFile.writeBytes(bytes)
        outputFile
    }

    /**
     * Generates a comic panel illustration.
     * Uses Gemini (gemini-nano-banana-2.1) when a paid API key is available, and automatically
     * falls back to the free, no-membership Pollinations Flux engine when no key is set or
     * when Gemini returns a Free Tier quota/429 error.
     */
    suspend fun generateComicPanel(
        apiKey: String,
        beat: ComicBeat,
        artStyle: String,
        visualTone: String,
        outputFile: File
    ): File = withContext(Dispatchers.IO) {
        if (apiKey.isNotBlank()) {
            val geminiResult = runCatching {
                generateComicPanelWithGemini(apiKey, beat, artStyle, visualTone, outputFile)
            }
            if (geminiResult.isSuccess) {
                return@withContext geminiResult.getOrThrow()
            }
        }
        generateComicPanelFree(beat, artStyle, visualTone, outputFile)
    }

    private fun generateComicPanelWithGemini(
        apiKey: String,
        beat: ComicBeat,
        artStyle: String,
        visualTone: String,
        outputFile: File
    ): File {
        val fullPrompt = buildString {
            appendLine("Create a single cinematic graphic novel / comic book illustration panel.")
            appendLine("Art style: $artStyle.")
            if (visualTone.isNotBlank()) {
                appendLine("Book visual tone: $visualTone.")
            }
            appendLine("Scene: ${beat.visualPrompt}")
            appendLine("Important: Pure illustration artwork only—do NOT draw speech bubbles, captions, watermarks, or text inside the image.")
        }

        val body = buildJsonObject {
            put("model", "gemini-nano-banana-2.1")
            put("input", fullPrompt)
            put("response_format", buildJsonObject {
                put("type", "image")
                put("aspect_ratio", "4:3")
            })
        }

        val responseJson = postInteraction(apiKey, body)
        val imageBase64 = extractOutputMedia(responseJson, "image")
            ?: error("Gemini image model returned no image data.")

        val bytes = Base64.decode(imageBase64, Base64.DEFAULT)
        outputFile.parentFile?.mkdirs()
        outputFile.writeBytes(bytes)
        return outputFile
    }

    /**
     * Free, zero-API-key AI comic art:
     * 1) Fast free Pollinations endpoint (no paid nologo/model flags)
     * 2) Automatic fallback to AI Horde (open-source community GPU network, always free)
     */
    private fun generateComicPanelFree(
        beat: ComicBeat,
        artStyle: String,
        visualTone: String,
        outputFile: File
    ): File {
        val shortStyle = artStyle.substringBefore(',').trim().ifBlank { "vibrant graphic novel comic illustration" }
        val rawPrompt = buildString {
            append(shortStyle)
            append(", ")
            append(beat.visualPrompt.take(320))
            if (visualTone.isNotBlank()) {
                append(", ")
                append(visualTone.take(70))
            }
            append(", cinematic lighting, no text")
        }

        val pollinationsAttempt = runCatching {
            val encoded = java.net.URLEncoder.encode(rawPrompt, "UTF-8").replace("+", "%20")
            val seed = (beat.id.hashCode() and 0x7FFFFFFF) % 999_999
            val url = "https://image.pollinations.ai/prompt/$encoded?width=512&height=384&seed=$seed"

            val request = Request.Builder()
                .url(url)
                .addHeader("Accept", "image/*")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val contentType = response.header("Content-Type").orEmpty()
                val bytes = response.body?.bytes()
                if (!response.isSuccessful || !contentType.startsWith("image/") || bytes == null || bytes.size < 2048) {
                    val bodyText = bytes?.toString(Charsets.UTF_8).orEmpty()
                    val retrySec = Regex("Retry after (\\d+)s").find(bodyText)?.groupValues?.get(1)?.toIntOrNull()
                    if (response.code == 402 && retrySec != null && retrySec in 1..50) {
                        Thread.sleep((retrySec + 2) * 1000L)
                        client.newCall(request).execute().use { retryResp ->
                            val rType = retryResp.header("Content-Type").orEmpty()
                            val rBytes = retryResp.body?.bytes()
                            if (retryResp.isSuccessful && rType.startsWith("image/") && rBytes != null && rBytes.size >= 2048) {
                                outputFile.parentFile?.mkdirs()
                                outputFile.writeBytes(rBytes)
                                return@use outputFile
                            }
                        }
                    }
                    error("Pollinations HTTP ${response.code}")
                }
                outputFile.parentFile?.mkdirs()
                outputFile.writeBytes(bytes)
                outputFile
            }
        }
        if (pollinationsAttempt.isSuccess) {
            return pollinationsAttempt.getOrThrow()
        }

        // Fallback: AI Horde (100% free open-source community Stable Diffusion cluster)
        return generateComicPanelAiHorde(rawPrompt, outputFile)
    }

    private fun generateComicPanelAiHorde(prompt: String, outputFile: File): File {
        val submitBody = buildJsonObject {
            put("prompt", prompt)
            put("params", buildJsonObject {
                put("width", 512)
                put("height", 384)
                put("steps", 16)
                put("n", 1)
            })
            put("r2", true)
            put("nsfw", false)
            put("censor_nsfw", true)
        }

        val submitReq = Request.Builder()
            .url("https://stablehorde.net/api/v2/generate/async")
            .addHeader("Content-Type", "application/json")
            .addHeader("apikey", "0000000000")
            .addHeader("Client-Agent", "InkVoice:1.2.1:android")
            .post(submitBody.toString().toRequestBody(jsonMediaType))
            .build()

        val jobId = client.newCall(submitReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("Free illustration queue busy (HTTP ${resp.code}). Please try again.")
            json.parseToJsonElement(raw).jsonObject["id"]?.jsonPrimitive?.content
                ?: error("Missing illustration job id")
        }

        // Poll up to ~75 seconds
        repeat(25) {
            Thread.sleep(3000)
            val checkReq = Request.Builder()
                .url("https://stablehorde.net/api/v2/generate/check/$jobId")
                .addHeader("Client-Agent", "InkVoice:1.2.1:android")
                .get()
                .build()
            val done = client.newCall(checkReq).execute().use { resp ->
                if (!resp.isSuccessful) false
                else {
                    val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    if (obj["faulted"]?.jsonPrimitive?.content == "true") {
                        error("Illustration worker faulted, please tap again.")
                    }
                    obj["done"]?.jsonPrimitive?.content == "true"
                }
            }
            if (done) {
                val statusReq = Request.Builder()
                    .url("https://stablehorde.net/api/v2/generate/status/$jobId")
                    .addHeader("Client-Agent", "InkVoice:1.2.1:android")
                    .get()
                    .build()
                val imgUrlOrB64 = client.newCall(statusReq).execute().use { resp ->
                    val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    obj["generations"]?.jsonArray?.firstOrNull()?.jsonObject?.get("img")?.jsonPrimitive?.content
                } ?: error("No illustration returned")

                val bytes = if (imgUrlOrB64.startsWith("http")) {
                    client.newCall(Request.Builder().url(imgUrlOrB64).get().build()).execute().use { r ->
                        r.body?.bytes() ?: error("Empty image download")
                    }
                } else {
                    Base64.decode(imgUrlOrB64, Base64.DEFAULT)
                }
                outputFile.parentFile?.mkdirs()
                outputFile.writeBytes(bytes)
                return outputFile
            }
        }
        error("Illustration queue is busy right now — tap again to retry.")
    }

    /**
     * On-device heuristic key-scene director for users without any AI API key.
     * Picks 3-4 vivid moments from any chapter and builds comic beats automatically.
     */
    fun directChapterOffline(
        bookTitle: String,
        chapter: Chapter,
        existingBible: StoryBible,
        density: ComicDensity
    ): DirectedChapterResult {
        val paras = chapter.paragraphs
        if (paras.isEmpty()) {
            return DirectedChapterResult(existingBible, ChapterDirection(chapter.index))
        }
        val targetCount = if (density == ComicDensity.FREQUENT) 5 else 3
        val count = targetCount.coerceAtMost(paras.size)

        // Score paragraphs for visual/dramatic richness (dialogue, action punctuation, length)
        val scored = paras.mapIndexed { idx, p ->
            var score = 0
            if (p.contains('“') || p.contains('"')) score += 3
            if (p.contains('!') || p.contains('—')) score += 2
            if (p.length in 90..380) score += 2
            if (idx == 0) score += 1
            idx to score
        }

        // Spread beats across the chapter so illustrations are evenly paced
        val bucketSize = (paras.size.toFloat() / count.toFloat()).coerceAtLeast(1f)
        val chosenIndices = (0 until count).map { b ->
            val start = (b * bucketSize).toInt().coerceIn(0, paras.lastIndex)
            val end = (((b + 1) * bucketSize).toInt() - 1).coerceIn(start, paras.lastIndex)
            scored.subList(start, end + 1).maxByOrNull { it.second }?.first ?: start
        }.distinct().sorted()

        val beats = chosenIndices.mapIndexed { idx, pIdx ->
            val text = paras[pIdx]
            val quoteMatch = Regex("[“\"]([^”\"]{8,95})[”\"]").find(text)?.groupValues?.get(1)?.trim().orEmpty()
            val firstSentence = text.split(Regex("(?<=[.!?])\\s+")).firstOrNull().orEmpty().trim()
            val caption = firstSentence.take(78).let { if (firstSentence.length > 78) "$it…" else it }
            val title = "Scene ${idx + 1}"
            val sfx = when {
                text.contains("snap", ignoreCase = true) || text.contains("crack", ignoreCase = true) -> "KRA-KAAK!"
                text.contains("thunder", ignoreCase = true) || text.contains("boom", ignoreCase = true) -> "BOOM!"
                text.contains("shout", ignoreCase = true) || text.contains("scream", ignoreCase = true) -> "WHOA!"
                else -> ""
            }
            ComicBeat(
                id = "ch${chapter.index}_free_$idx",
                chapterIndex = chapter.index,
                anchorParagraphIndex = pIdx,
                title = title,
                caption = caption,
                dialogue = quoteMatch,
                soundEffect = sfx,
                visualPrompt = "Dramatic scene from $bookTitle (${chapter.title}): ${text.take(260)}",
                narrationMood = "expressive"
            )
        }

        return DirectedChapterResult(
            updatedBible = existingBible,
            direction = ChapterDirection(
                chapterIndex = chapter.index,
                comicBeats = beats
            )
        )
    }

    private fun postInteraction(apiKey: String, body: JsonObject): JsonObject {
        require(apiKey.isNotBlank()) { "Please add your Gemini API key in Settings first." }
        val request = Request.Builder()
            .url(interactionsUrl)
            .addHeader("x-goog-api-key", apiKey.trim())
            .addHeader("Content-Type", "application/json")
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val snippet = raw.take(300)
                error("Gemini API error (${response.code}): $snippet")
            }
            return json.parseToJsonElement(raw).jsonObject
        }
    }

    private fun extractOutputText(root: JsonObject): String? {
        val steps = root["steps"]?.jsonArray ?: return null
        val builder = StringBuilder()
        for (stepEl in steps) {
            val step = stepEl.jsonObject
            if (step["type"]?.jsonPrimitive?.content != "model_output") continue
            val content = step["content"]?.jsonArray ?: continue
            for (itemEl in content) {
                val item = itemEl.jsonObject
                if (item["type"]?.jsonPrimitive?.content == "text") {
                    item["text"]?.jsonPrimitive?.content?.let { builder.append(it) }
                }
            }
        }
        return builder.toString().takeIf { it.isNotBlank() }
    }

    private fun extractOutputMedia(root: JsonObject, mediaType: String): String? {
        val steps: JsonArray = root["steps"]?.jsonArray ?: return null
        var lastData: String? = null
        for (stepEl in steps) {
            val step = stepEl.jsonObject
            if (step["type"]?.jsonPrimitive?.content != "model_output") continue
            val content = step["content"]?.jsonArray ?: continue
            for (itemEl in content) {
                val item = itemEl.jsonObject
                if (item["type"]?.jsonPrimitive?.content == mediaType) {
                    item["data"]?.jsonPrimitive?.content?.let { lastData = it }
                }
            }
        }
        return lastData
    }

    private fun mergeCharacters(
        existing: List<CharacterProfile>,
        incoming: List<CharacterPayload>
    ): List<CharacterProfile> {
        val map = existing.associateBy { it.name.lowercase() }.toMutableMap()
        for (c in incoming) {
            val key = c.name.lowercase()
            val prev = map[key]
            if (prev == null) {
                map[key] = CharacterProfile(
                    name = c.name,
                    aliases = c.aliases,
                    visualDescription = c.visualDescription,
                    voiceHint = c.voiceHint
                )
            } else {
                map[key] = prev.copy(
                    aliases = (prev.aliases + c.aliases).distinct(),
                    visualDescription = prev.visualDescription.ifBlank { c.visualDescription },
                    voiceHint = prev.voiceHint.ifBlank { c.voiceHint }
                )
            }
        }
        return map.values.toList()
    }

    private fun mergeLocations(
        existing: List<LocationProfile>,
        incoming: List<LocationPayload>
    ): List<LocationProfile> {
        val map = existing.associateBy { it.name.lowercase() }.toMutableMap()
        for (l in incoming) {
            val key = l.name.lowercase()
            if (!map.containsKey(key)) {
                map[key] = LocationProfile(name = l.name, visualDescription = l.visualDescription)
            }
        }
        return map.values.toList()
    }

    @Serializable
    private data class ChapterDirectionPayload(
        @SerialName("visual_tone") val visualTone: String = "",
        val characters: List<CharacterPayload> = emptyList(),
        val locations: List<LocationPayload> = emptyList(),
        @SerialName("paragraph_cues") val paragraphCues: List<ParagraphCuePayload> = emptyList(),
        @SerialName("comic_beats") val comicBeats: List<ComicBeatPayload> = emptyList()
    )

    @Serializable
    private data class CharacterPayload(
        val name: String,
        val aliases: List<String> = emptyList(),
        @SerialName("visual_description") val visualDescription: String = "",
        @SerialName("voice_hint") val voiceHint: String = ""
    )

    @Serializable
    private data class LocationPayload(
        val name: String,
        @SerialName("visual_description") val visualDescription: String = ""
    )

    @Serializable
    private data class ParagraphCuePayload(
        @SerialName("paragraph_index") val paragraphIndex: Int,
        val style: String = ""
    )

    @Serializable
    private data class ComicBeatPayload(
        @SerialName("anchor_paragraph_index") val anchorParagraphIndex: Int,
        val title: String,
        val caption: String,
        val dialogue: String = "",
        @SerialName("sound_effect") val soundEffect: String = "",
        @SerialName("visual_prompt") val visualPrompt: String,
        @SerialName("narration_mood") val narrationMood: String = ""
    )
}
