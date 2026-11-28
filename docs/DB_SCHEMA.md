# Obenkyo SQLite & Asset Schema Specification

## 1. Bundled Reference Database (`assets/myDB_info.db.001` – `.006`)

### 1.1 Split Binary Format & Bootstrap Integrity
- **Parts:** 6 raw split chunks in `app/src/main/assets/`:
  - `myDB_info.db.001` .. `myDB_info.db.005`: `972,800` bytes each
  - `myDB_info.db.006`: `718,848` bytes
- **Total Concatenated Size:** `5,582,848` bytes
- **Runtime Path:** `context.getDatabasePath("obenkyo_v2.db")` (internal app storage only; legacy external SD card paths are completely removed).
- **Bootstrap Integrity Checks:**
  1. Stream-concatenate `.001`..`.006` into `obenkyo_v2.db.tmp` on `Dispatchers.IO`.
  2. Verify byte count (`5,582,848`) or SQLite header magic `"SQLite format 3\u0000"`.
  3. Open read-only and verify `PRAGMA quick_check;` returns `"ok"`, plus verify expected table row counts (`INFO >= 2494`, `EDICT >= 16725`, `KANJIVG >= 10676`, `TATOEBA >= 112`).
  4. Atomically rename `.tmp` to `obenkyo_v2.db` (and store a marker version/size pref to avoid re-copying on subsequent launches).
  5. Keep `obenkyo_v2.db` strictly **read-only** so bundled datasets are never mutated or lost.

---

### 1.2 Exact Reference Tables & Indexes (`obenkyo_v2.db`)

#### `INFO` (Kanji Dictionary & Metadata — 2,494 rows)
```sql
CREATE TABLE INFO (
    Char text primary key,
    JLPT integer,
    School integer,
    Stroke integer,
    freq integer,
    skip text,
    NELSON_N text,
    NELSON_C integer,
    context integer,
    Halpern_njecd integer,
    halpern_kkld integer,
    Gakken integer,
    Rememb integer,
    Maniette integer,
    v_On text,
    v_Kun text,
    Transl text,
    Transl_FR text,
    Transl_DE text,
    Transl_es text,
    Transl_PT text,
    Transl_RU text,
    Transl_PL text
);
```
**Indexes:**
- `sqlite_autoindex_INFO_1` (UNIQUE on `Char`)
- `idx1` ON `INFO (JLPT)`
- `idx2` ON `INFO (Stroke)`
- `idx3` ON `INFO (School)`

**Observed Column Distributions & Semantics:**
- `Char`: Single Kanji character (`TEXT PRIMARY KEY`).
- `JLPT`: `0` (284, unlisted/beyond N1), `1` (1,231), `2` (367), `3` (367), `4` (166), `5` (79). Note: legacy uses `5` = N5 (easiest) down to `1` = N1.
- `School`: `1` (80), `2` (160), `3` (200), `4` (200), `5` (185), `6` (181), `8` (1,139, Secondary/Jōyō), `9` (349, Jinmeiyō/Other). Note: legacy `get_Level(9)` queries `School == 9 OR School == 0 OR School == 10`.
- `Stroke`: `1..29`, never null/0.
- `freq`: Frequency rank (`0` when unranked, 243 rows).
- `skip`: SKIP code (e.g. `"4-1-4"`).
- `NELSON_N`, `NELSON_C`, `context`, `Halpern_njecd`, `halpern_kkld`, `Gakken`: Classical dictionary indices (`0`/empty when absent).
- `Rememb`: Heisig *Remembering the Kanji* index (`1..3304`, non-zero on all 2,494 rows). Partitioned into 62 chapters via `Rememb_group`:
  `[1, 16, 35, 53, 71, 95, 105, 127, 173, 195, 235, 250, 277, 300, 324, 353, 370, 396, 476, 509, 515, 578, 637, 767, 796, 892, 951, 1027, 1045, 1086, 1125, 1184, 1220, 1248, 1294, 1333, 1395, 1427, 1484, 1531, 1587, 1616, 1648, 1682, 1710, 1757, 1776, 1806, 1828, 1853, 1880, 1904, 1927, 1978, 2006, 2026, 2043, 2061, 2083, 2116, 2145, 2173]`.
- `Maniette`: *Les Kanjis dans la tête* index (`1..2064`, 2,055 rows; 439 rows have `0`). Partitioned into 55 chapters via `Maniette_group`:
  `[1, 16, 35, 53, 70, 96, 106, 129, 175, 199, 240, 256, 284, 307, 331, 360, 380, 407, 491, 525, 590, 649, 779, 809, 906, 960, 1036, 1054, 1095, 1134, 1192, 1228, 1256, 1303, 1345, 1407, 1439, 1496, 1545, 1601, 1630, 1663, 1698, 1726, 1773, 1792, 1824, 1845, 1870, 1898, 1923, 1946, 1997, 2025, 2045]`.
- `v_On`, `v_Kun`: Comma-separated Katakana On'yomi and Hiragana Kun'yomi readings.
- `Transl*`: Comma-separated meanings in EN (`Transl`), FR (`Transl_FR`), DE (`Transl_DE`), ES (`Transl_es`), PT (`Transl_PT`), RU (`Transl_RU`), PL (`Transl_PL`). Fallback to `Transl` when localized column is empty.

---

#### `KANJIVG` (Kanji Stroke Order & Decomposition Tree — 10,676 rows, 2,490 distinct Kanji)
```sql
CREATE TABLE KANJIVG (
    id integer primary key autoincrement not null,
    Kanji text,
    Level text,
    PATH text
);
```
**Index:** `idxvg1` ON `KANJIVG (Kanji)`
**Format Notes:**
- Ordered by `id ASC` for a given `Kanji`.
- `Level`: Radical/component hierarchy tag (e.g. `""`, `"囗"`, `"玉王"`, `"玉丶"`). Distinct non-empty prefixes enumerate the Kanji's visual radical/component decomposition.
- `PATH`: One or more SVG path `d` commands (`109x109` viewBox coordinate space; legacy KanjiVG `0..109` normalized space) separated by `;`. Optional metadata suffix after `/` on a segment is stripped before SVG path parsing (`segment.substringBefore('/')`).
- Note: 4 archaic/variant rows in `INFO` (`塡`, `頰`, `𠮟`, `剝`) have no rows in `KANJIVG`; UI handles zero-stroke fallback gracefully.

---

#### `EDICT` (Japanese Vocabulary Dictionary — 16,725 rows)
```sql
CREATE TABLE EDICT (
    id integer primary key autoincrement not null,
    Kanji text,
    Reading text,
    Meaning text,
    Meaning_fr text,
    FLAGS text,
    JLPT integer
);
```
**Observed Values & Semantics:**
- `JLPT`:
  - `5` (489), `4` (453), `3` (1,559), `2` (1,486), `1` (2,778): JLPT N5–N1 core words.
  - `0` (9,905) and `-5..-1` (55): Additional EDICT vocabulary (`-5`..`-1` are auxiliary/katakana entries; standard JLPT study buckets query `JLPT = 5..1` and `JLPT <= 0` for "Additional Vocabulary").
- `Kanji`: Written form (may equal kana reading for kana-only words).
- `Reading`: Kana reading.
- `Meaning` / `Meaning_fr`: English (always fallback when `Meaning_fr` empty) and French translations. Note: legacy Java code had dead branches referencing `Meaning_ru` which does NOT exist in the shipped SQLite file — do not query `Meaning_ru`.
- `FLAGS`: Part-of-speech / EDICT tag flags (may be empty).

---

#### `TATOEBA` (Particle Drill Example Sentences — 112 rows)
```sql
CREATE TABLE TATOEBA (
    ID integer primary key autoincrement not null,
    Phrase text,
    Kanji text,
    flags text,
    Transl_en text,
    Transl_fr text
);
```
**Format Notes:**
- `Phrase`: Annotated Japanese sentence, e.g. `[高校生] <の> [時] <は> ...` where `[...]` marks kanji compounds (paired sequentially with comma-separated readings in `Kanji`) and `<...>` marks target particles (paired sequentially with 2-char flag codes in `flags`).
- `Transl_en`, `Transl_fr`: English & French translations (note: `Transl_ru` does NOT exist in the shipped SQLite file).

---

#### Auxiliary Metadata Tables (Preserved Read-Only)
- `android_metadata (locale TEXT)` — 1 row (`'fr_FR'`)
- `sqlite_sequence (name, seq)` — 3 rows

---

## 2. Other Bundled Non-DB Educational Assets
- `res/xml/kanjivg_kana.xml`: Stroke-order SVG path trees for Hiragana & Katakana (including `prep`, `alt`, `small`, `loose`, `end="false"`, `inv="false"`, `both="false"` recognition attributes).
- `res/xml/lessons.xml`: Canonical Hiragana, Katakana, and Numbers reference tables (`card` attributes `char`, `code`, `text`, `large`, `hide`, `alt`, `kana`, `kana_alt`, `spe`).
- `res/xml/particle.xml` (+ `xml-zh/particle.xml`): Particle exercise definitions (`line`, `meaning`, `exercice`, `response`) linked to `TATOEBA` sentences.
- `res/raw/d_*` (+ localized `raw-de`, `raw-es`, `raw-fi`, `raw-fr`, `raw-lt`, `raw-pl`, `raw-pt`, `raw-ru`, `raw-sv`): Tae Kim's Japanese Grammar Guide HTML lessons (`d_1start` through `d_6advanced`), plus `about`, `gram_credits`, and `motomotto.mp3` (`UM.mp3`).
- `res/values*/strings.xml`: Preserved UI translations (`default/en`, `fr`, `de`, `es`, `pl`, `pt`, `ru`, `sv`, `lt`, `zh`, `fi`).

---

## 3. Additive User Progress & Persistence Schema (`obenkyo_user.db` — Room)

To preserve `obenkyo_v2.db` untouched while supporting real local analytics, spaced/weighted drills, flashcards, and custom lists, create a separate Room database **`obenkyo_user.db`**:

### 3.1 `study_sessions` (Powers Home Summary & Weekly/Monthly Segmented Bar Chart)
```sql
CREATE TABLE study_sessions (
    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    timestamp_ms INTEGER NOT NULL,
    module TEXT NOT NULL,           -- 'HIRAGANA' | 'KATAKANA' | 'KANJI' | 'VOCAB' | 'PARTICLES' | 'NUMBERS' | 'FLASHCARDS'
    items_reviewed INTEGER NOT NULL,
    correct_count INTEGER NOT NULL,
    duration_seconds INTEGER NOT NULL
);
CREATE INDEX idx_sessions_time ON study_sessions (timestamp_ms);
```

### 3.2 `item_weights` (Weighted Statistical Engine + Mastery LEDs)
Replaces legacy `SharedPreferences` per-item longs with indexed SQL queries:
```sql
CREATE TABLE item_weights (
    item_type TEXT NOT NULL,        -- 'H' | 'K' | '1' (Kanji) | 'V' (Vocab) | 'D' (Particle)
    item_key TEXT NOT NULL,         -- e.g. 'あ' / 'KA' / '一' / '42'
    weight INTEGER NOT NULL DEFAULT 25,
    correct_count INTEGER NOT NULL DEFAULT 0,
    error_count INTEGER NOT NULL DEFAULT 0,
    last_reviewed_ms INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (item_type, item_key)
);
CREATE INDEX idx_weights_type_weight ON item_weights (item_type, weight);
```
- **Legacy Weight Update Formula (Preserved):**
  - Default initial weight (unseen item): `25` (or neutral unseen state until first graded review; legacy LED buckets: `> 101` = Red/High Error, `> 51` = Amber, `> 21` = Yellow/Needs Work, `<= 21` = Green/Mastered).
  - **Correct / Flashcard "Got It":** `newWeight = max(1, ceil(weight * 0.5))`
  - **Wrong / Flashcard "Again":** `newWeight = min(500, ceil(weight * 1.5) + 1)`
  - Mastery classification for Analytics:
    - `Unseen`: no row in `item_weights` (or `correct_count == 0 && error_count == 0`)
    - `Mastered` (Green LED): reviewed and `weight <= 21`
    - `Needs Work` (Yellow/Amber/Red LED): reviewed and `weight > 21`

### 3.3 `personal_lists` & `personal_list_items` (Custom Study Decks & SAF Backup)
```sql
CREATE TABLE personal_lists (
    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    name TEXT NOT NULL UNIQUE,
    list_type TEXT NOT NULL,        -- 'KANJI' | 'VOCAB'
    created_at_ms INTEGER NOT NULL
);

CREATE TABLE personal_list_items (
    list_id INTEGER NOT NULL,
    item_key TEXT NOT NULL,         -- Kanji char or EDICT id string
    sort_order INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (list_id, item_key),
    FOREIGN KEY (list_id) REFERENCES personal_lists(id) ON DELETE CASCADE
);
```
- Supports SAF JSON export/import (`CreateDocument("application/json")` / `OpenDocument`) containing `study_sessions`, `item_weights`, `personal_lists`, `personal_list_items`, and user study settings.
