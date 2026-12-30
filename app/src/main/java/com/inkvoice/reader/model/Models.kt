package com.inkvoice.reader.model

import kotlinx.serialization.Serializable

@Serializable
data class Book(
    val id: String,
    val title: String,
    val author: String,
    val coverPath: String? = null,
    val chapters: List<Chapter> = emptyList(),
    val lastChapterIndex: Int = 0,
    val lastParagraphIndex: Int = 0,
    val storyBible: StoryBible = StoryBible(),
    val isSample: Boolean = false
)

@Serializable
data class Chapter(
    val index: Int,
    val title: String,
    val paragraphs: List<String>
)

@Serializable
data class StoryBible(
    val characters: List<CharacterProfile> = emptyList(),
    val locations: List<LocationProfile> = emptyList(),
    val visualTone: String = ""
)

@Serializable
data class CharacterProfile(
    val name: String,
    val aliases: List<String> = emptyList(),
    val visualDescription: String,
    val voiceHint: String = ""
)

@Serializable
data class LocationProfile(
    val name: String,
    val visualDescription: String
)

@Serializable
data class ComicBeat(
    val id: String,
    val chapterIndex: Int,
    val anchorParagraphIndex: Int,
    val title: String,
    val caption: String,
    val dialogue: String = "",
    val soundEffect: String = "",
    val visualPrompt: String,
    val narrationMood: String = "",
    val imagePath: String? = null
)

@Serializable
data class ChapterDirection(
    val chapterIndex: Int,
    val paragraphStyles: Map<Int, String> = emptyMap(),
    val comicBeats: List<ComicBeat> = emptyList()
)

@Serializable
enum class ReaderTheme {
    DARK, SEPIA, LIGHT
}

@Serializable
enum class ViewMode {
    READER, THEATER
}

@Serializable
enum class ComicDensity(val label: String, val beatsPerChapter: String) {
    KEY_MOMENTS("Key Moments", "2 to 3 major dramatic or visual beats"),
    FREQUENT("Rich Comic", "4 to 6 vivid comic beats")
}

@Serializable
data class ReaderSettings(
    val geminiApiKey: String = "",
    val voiceName: String = "Charon",
    val customVoiceId: String = "",
    val narrationStyle: String = "Expressive, cinematic audiobook narrator with warm pacing, vivid character inflections, and dramatic pauses",
    val artStyle: String = "Rich graphic novel illustration, bold ink linework, dramatic cinematic lighting, expressive faces, comic book color palette",
    val comicDensity: ComicDensity = ComicDensity.KEY_MOMENTS,
    val fontSizeSp: Float = 18f,
    val readerTheme: ReaderTheme = ReaderTheme.LIGHT,
    val playbackSpeed: Float = 1.0f,
    val autoGenerateComics: Boolean = true,
    val linkedFolderUri: String = ""
) {
    val activeVoice: String
        get() = customVoiceId.trim().ifEmpty { voiceName }
}

object VoicePresets {
    data class VoiceOption(val id: String, val label: String, val vibe: String)

    val all = listOf(
        VoiceOption("Charon", "Charon", "Deep, resonant storyteller"),
        VoiceOption("Kore", "Kore", "Warm, expressive narrator"),
        VoiceOption("Fenrir", "Fenrir", "Bold, gritty & dramatic"),
        VoiceOption("Aoede", "Aoede", "Lyrical, clear & melodic"),
        VoiceOption("Puck", "Puck", "Lively, witty & energetic"),
        VoiceOption("Orus", "Orus", "Measured, authoritative"),
        VoiceOption("Zephyr", "Zephyr", "Bright, breezy & modern"),
        VoiceOption("Leda", "Leda", "Gentle, atmospheric")
    )

    val narrationStyles = listOf(
        "Cinematic Storyteller" to "Expressive, cinematic audiobook narrator with warm pacing, vivid character inflections, and dramatic pauses",
        "Theatrical Drama" to "Rich, theatrical voice actor delivery with heightened emotion, whispered tension, and booming climax moments",
        "Fireside Classic" to "Cozy, intimate fireside storyteller with soothing rhythm and gentle character differentiation",
        "Noir Detective" to "Low, smoky, world-weary noir narration with dry wit and lingering suspense"
    )

    val artStyles = listOf(
        "Graphic Novel" to "Rich graphic novel illustration, bold ink linework, dramatic cinematic lighting, expressive faces, comic book color palette",
        "Japanese Manga" to "High-contrast black and white Japanese manga panel art, screentone shading, dynamic speed lines, expressive ink brushwork",
        "Classic Comic" to "Vibrant modern superhero comic book art, crisp black inks, halftone highlights, dynamic heroic camera angles",
        "Painted Fantasy" to "Lush watercolor and ink graphic novel art, atmospheric lighting, Studio Ghibli inspired warmth and rich environments",
        "Cyberpunk Noir" to "Neon-drenched sci-fi noir comic panel, deep shadows, rain-slick reflections, bold magenta and cyan rim lighting"
    )
}
