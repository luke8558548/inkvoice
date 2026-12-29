# InkVoice

Native Android (Kotlin / Jetpack Compose) ebook reader built for **Samsung phones & Galaxy Tabs** that reads any `.epub` or `.txt` book aloud with expressive AI narration and illustrates key story moments as comic book panels.

## Features
- **Adaptive Phone & Tablet Layout**:
  - **Galaxy Tab (`>= 720dp`)**: Two-pane split view — scrolling ebook text on the left + pinned Live Comic Stage & beat navigator on the right.
  - **Samsung Phone**: Inline comic panels anchored at key story moments + one-tap **Comic Theater Mode** (full-screen comic panel synced with narration subtitles).
- **EPUB & TXT Import**: Native Android file picker (works with Samsung My Files), extracting metadata, cover art, chapters, and clean paragraph chunks.
- **Gemini AI Engine** (`v1beta/interactions`):
  - **Story Bible & Chapter Director (`gemini-helium`)**: Tracks characters, aliases, and locations across chapters for visual continuity, assigns expressive narration cues per paragraph, and picks key moments to illustrate.
  - **Expressive Narration (`gemini-3.8-flash-tts`)**: Controllable expressive voices (`Charon`, `Kore`, `Fenrir`, `Aoede`, `Puck`, `Orus`, `Zephyr`, `Leda`, or custom Gemini Voice Design / Replication IDs) with 2-paragraph look-ahead prefetching and local caching. Includes an offline device-TTS fallback.
  - **Comic Art (`gemini-nano-banana-2.1`)**: Generates consistent comic artwork in selectable styles (*Graphic Novel*, *Japanese Manga*, *Classic Comic*, *Painted Fantasy*, *Cyberpunk Noir*), overlaid with crisp native captions, speech bubbles, and SFX badges.
- **Background Audio & Lock-Screen Controls**: AndroidX Media3 `MediaSessionService` + `ExoPlayer` for background playback, Samsung One UI lock-screen/Quick Panel controls, and Galaxy Buds disconnect auto-pause.

## Getting Started
1. Install the APK on your Samsung phone or tablet (enable *Install unknown apps* if prompted).
2. Tap **The Lighthouse at Storm's Edge** sample book to try Reader Mode, Comic Theater Mode, and playback immediately.
3. Open **Settings** and paste your [Google AI Studio](https://aistudio.google.com/apikey) Gemini API key to unlock expressive AI voices, Story Bible extraction, and comic panel illustration for any `.epub` or `.txt` book.

## Building from Source
```bash
# Requires JDK 17+ and Android SDK 35
gradle assembleDebug
```
The debug APK is output to `app/build/outputs/apk/debug/app-debug.apk`.
