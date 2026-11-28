# Obenkyo v4.0

Modernized offline Japanese study app built with **Kotlin**, **Jetpack Compose**, and **Material 3** (Android 7.0–17 / SDK 24–37).

> Originally developed by **Atomusk**. Modernized (`v4.0.0`) by **RhaVans** and **Hydro (Gemini 4 Hydrogen)**.

---

## Highlights

- **100% Offline Library:** Safely unpacks 2,494 Kanji entries, 10,676 stroke-order SVGs, 16,725 vocabulary entries, 112 Tatoeba particle sentences, 61 Tae Kim grammar chapters, and audio assets into private app storage.
- **Interactive Practice Suite:** 3D perspective swipe-to-grade Flashcards with inline stroke playback, Handwriting Canvas verification, Kana Keyboard input, Multiple-Choice quizzes, and weighted spaced-repetition tracking.
- **Guided First-Run Experience:** 4-step placement onboarding + 3-card interactive trial that seeds real Day-1 study progress, followed by a 3-step Spotlight Tour on Home.
- **Trilingual Interface:** Full UI support in **English**, **Bahasa Indonesia**, and **日本語** (`locales_config` + in-app switcher), plus Warm Light & Obsidian Dark themes with motion/haptic controls and custom `.ttf`/`.otf` font loading.
- **Personal Decks & SAF Backup:** Custom Kanji/Vocab study lists, `7d`/`30d` activity analytics, and full JSON export/import via Android Storage Access Framework.

---

## Contributors & Credits

### Contributors (v4.0 Modernization)
- **RhaVans** (GitHub: [@RhaVans](https://github.com/RhaVans)) — Project Lead, Product Direction & Architecture
- **Hydro** (Gemini: **Gemini 4 Hydrogen**) — AI Co-Developer, Compose UI & Motion Engineering

### Original Author
- **Atomusk** — Creator and original developer of legacy *Obenkyo* (v3.x)

### Open Data & Creative Commons Sources
- **KanjiVG** — Kanji stroke-order SVG paths & component decompositions
- **KanjiDic (EDRDG)** — Kanji readings, stroke counts & multilingual glosses
- **EDICT & JFrench** — Japanese vocabulary corpus & translations
- **Tatoeba** — Sentence pairs & contextual particle drills
- **Tae Kim's Guide to Learning Japanese** — Grammar reference chapters ([CC BY-NC-SA 3.0](http://creativecommons.org/licenses/by-nc-sa/3.0/us/))
- **Tanos** — JLPT N5–N1 Kanji & vocabulary level classifications

---

## Build Instructions

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

To build a release-signed APK locally without committing signing keys:

```bash
./gradlew :app:assembleRelease \
  -Pobenkyo.storeFile=/path/to/release.jks \
  -Pobenkyo.storePassword=YOUR_PASSWORD \
  -Pobenkyo.keyAlias=YOUR_ALIAS \
  -Pobenkyo.keyPassword=YOUR_KEY_PASSWORD
```
