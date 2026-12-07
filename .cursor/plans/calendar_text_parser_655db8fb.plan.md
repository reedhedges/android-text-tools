---
name: Calendar text parser
overview: Build a minimal native Android app per Calendar_Event_From_Text.md — plain or HTML share text, multilingual datetime formats, partial-date inference, basic location/title/URL identification, fast cold start, INSERT intent to Google Calendar.
todos:
  - id: scaffold-android
    content: Create Kotlin Android app module (Compose, MainActivity, launcher + ACTION_SEND text/plain and text/html)
    status: completed
  - id: html-normalizer
    content: HtmlInputNormalizer — HtmlCompat strip; rewrite a[href] to `text <url>`; title hint from b/strong
    status: pending
  - id: parser-pipeline
    content: EventTextParser + named parsing rules + PartialDateResolver + LocationHeuristics
    status: completed
  - id: parse-preferences
    content: ParsePreferences (date order, 12/24h, optional input language) persisted; map system Locale to parser locales
    status: pending
  - id: datetime-backend
    content: MultilingualDateTimeExtractor — ICU + KWhen (EN) + Whichtime cascade; evaluate Natty/Yuga if gaps
    status: completed
  - id: calendar-intent
    content: CalendarEventIntentFactory + queries + ActivityNotFound handling + end-time defaults
    status: pending
  - id: flows-ui
    content: Direct share flow, no-date AlertDialog, launcher text UI + Paste from clipboard
    status: pending
  - id: tests
    content: JVM tests from Calendar_Event_From_Text.md examples + HTML fixture; fixed reference clock
    status: in_progress
isProject: false
---

# Calendar text parser ([Calendar_Event_From_Text.md](Calendar_Event_From_Text.md))

## Language and tools

| Area | Recommendation | Why |
|------|----------------|-----|
| **Language** | **Kotlin** | First-class Android support, concise intent/share handling, aligns with current Android docs and samples. |
| **UI** | **Jetpack Compose** (Material 3) | Small surface area (one text field, paste button, optional preview/error states); less boilerplate than XML for dialogs and clipboard row. If cold-start profiling shows Compose overhead, the same flows map to a single **Activity + ViewBinding** without changing parsing logic. |
| **Build** | **Gradle Kotlin DSL**, Android Studio, **AGP 8.x**, **minSdk 26** (tunable) | Standard toolchain; minSdk 26 keeps `java.time` / common datetime libs simple. |
| **HTML input** | **`androidx.core.text.HtmlCompat`** + small `<a href>` rewriter | No Jsoup; fastest built-in strip; links in DESCRIPTION as `Link <http://…>`. |
| **Date/time** | **Layered offline stack** (ICU + KWhen + Whichtime + `PartialDateResolver`) | Ranges, partial dates, multilingual; see **Library analysis**. |
| **Dates after parse** | **kotlinx-datetime** | Stable instants, time zones, and end-time defaults. |
| **URLs** | **`android.util.Patterns.WEB_URL`** (identify only) | Detect link spans for description; **no fetching or parsing** of URL contents. Optionally mask spans during datetime parse so URLs do not confuse the date engine. |
| **Calendar handoff** | **`Intent.ACTION_INSERT`** + [`CalendarContract.Events.CONTENT_URI`](https://developer.android.com/identity/providers/calendar-provider) | No `WRITE_CALENDAR` permission; pre-fills Google Calendar’s composer. |
| **Tests** | **JUnit 5** (or 4) on **JVM** for parser pipeline | Fast feedback without emulator; instrumented tests only for intent/share smoke tests. |

**Location extraction (v1):** **very basic, non-ML NLP** only—no geocoding, NER, or address databases. After datetime/URL masking, use **keyword triggers** and **simple address-shaped patterns**; if nothing matches, leave `EVENT_LOCATION` empty and keep the text in description/title.

---

## Spec requirements (from [Calendar_Event_From_Text.md](Calendar_Event_From_Text.md))

| Requirement | Plan handling |
|-------------|----------------|
| **Plain text or HTML** | Detect HTML (leading `<` or MIME `text/html` on share); run **`HtmlInputNormalizer`** before the text pipeline. |
| **HTML: links + strip formatting** | **`HtmlInputNormalizer`**: rewrite each `<a href="…">…</a>` to `anchorText <url>` (angle brackets around URL), then **`HtmlCompat.fromHtml`** to drop other tags. **Do not** fetch URLs. |
| **DESCRIPTION link shape** | Example: `<a href="http://foo.bar/baz">Link</a>` → `Link <http://foo.bar/baz>` in final `Events.DESCRIPTION`. |
| **HTML title hint** | Optional lightweight regex on raw HTML: first `<h1>`–`<h3>` or `<strong>`/`<b>` inner text before strip. |
| **Likely dates, times, description, locations, URLs** | Ordered pipeline below; URLs **identify** only. |
| **Share + launcher UI + clipboard** | Unchanged; accept **`text/plain`** and **`text/html`** on `ACTION_SEND`. |
| **No date → warning** | Cancel / OK dialog. |
| **INSERT to Google Calendar** | `CalendarContract` intent (see Android integration). |
| **Fast load** | Lazy parsers; cascade stops on first datetime hit; cap locale retries. |
| **Any language / US·EU / 12·24h** | ICU + locale cascade + prefs (see Multilingual). |
| **Partial dates → next likely** | **`PartialDateResolver`** after library parse (missing year/month, weekday-only, day-of-month only). |
| **Multiple datetimes in one paste** | **v1:** one event — **first strong match** (see Examples). Multi-event browser = future idea. |

### Example-by-example library fit (educated guesses)

Legend (libraries): **OK** / **Partial** / **Risk** — as before.

**Event field legend** (per example): **OK** = likely correct; **Miss** = often empty or wrong without called-out rules; **Ambiguous** = multiple plausible extractions; **N/A** = not in text or not mapped to intent.

| Field | Intent extra |
|-------|----------------|
| **Start date** | `EXTRA_EVENT_BEGIN_TIME` (date part) |
| **Time / end** | begin/end millis; all-day vs timed |
| **Title** | `Events.TITLE` |
| **Location** | `EVENT_LOCATION` |
| **URLs** | in `DESCRIPTION` (identify only) |
| **Description** | `DESCRIPTION` (usually full paste) |

Libraries: **ICU**, **KWhen**, **Whichtime (EN)**, **Natty**, **PartialDateResolver**, **App** rules.

#### 1. `Tomorrow at 5pm in room 37`

| Layer | Guess | Notes |
|-------|--------|-------|
| ICU | Risk | No bare “Tomorrow” without NL rules. |
| KWhen | **OK** | “tomorrow” + “5pm” are core patterns. |
| Whichtime (EN) | **OK** | Docs include tomorrow + time combos. |
| Natty | **OK** | Same class of phrase. |
| PartialDateResolver | N/A | Full relative date from library. |
| App | **Partial** | Location: `in room 37` needs **`in`** heuristic; must not treat `37` as event title only. |

**Overall:** Datetime **OK** on KWhen/Whichtime; location/title split is the main gap.

| Field | Verdict | Miss / ambiguity |
|-------|---------|------------------|
| Start date | **OK** | — |
| Time / end | **OK** | End +1h unless range parsed. |
| Title | **Miss** or **Ambiguous** | No explicit title; remainder after dt may be empty → `"New event"` instead of e.g. `"Meeting in room 37"`. |
| Location | **Partial** | **`in room 37`** needs LocationFromInRoomPattern; may **Miss** if only `in` without `room` pattern matches. |
| URLs | **N/A** | — |
| Description | **OK** | Full string. |

#### 2. `Date: 12/20/2026 11:30 AM - Foo Deadline`

| Layer | Guess | Notes |
|-------|--------|-------|
| ICU | **OK** | US numeric date + time once `Date:` stripped or isolated. |
| KWhen | **OK** | `09/25/2025`-style + 12h clock documented. |
| Whichtime | **OK** | Explicit dates + 3pm-style times. |
| Natty | **OK** | Formal US dates are Natty’s strength. |
| PartialDateResolver | N/A | Year present. |
| App | **Partial** | Must strip **`Date:`** prefix and map **` - Foo Deadline`** to title (not in libraries). |

**Overall:** **OK** after label/title app rules.

| Field | Verdict | Miss / ambiguity |
|-------|---------|------------------|
| Start date | **OK** | Year in text. |
| Time / end | **OK** | 11:30 AM clear. |
| Title | **Miss** without SplitDateLabelAndTitle | Without label split, title may include `Date:` line or be empty. |
| Location | **Miss** | Not in text. |
| URLs | **N/A** | — |
| Description | **OK** | Full string. |

#### 3. `Super Important Event When: Sunday, December 6 at 9:00 AM Where: 65 Foobar St, Suite 9 (Third Floor), Boston MA.`

| Layer | Guess | Notes |
|-------|--------|-------|
| ICU | Partial | Could parse `December 6` + time if segment isolated; awkward in one blob. |
| KWhen | **Partial** | Should find `Sunday, December 6 at 9:00 AM` **if** `When:`/`Where:` don’t break tokenization; may include “Super Important Event” in match span. |
| Whichtime | **Partial** | Same as KWhen; less verified on labeled prose. |
| Natty | **OK** | Good at embedded datetime in longer text; span may be wide. |
| PartialDateResolver | **Partial** | **No year on “December 6”** → PartialDateResolver must pick next Dec 6 ≥ reference (or Sunday+Dec 6 consistency check). |
| App | **OK** | **`Where:`** block is ideal for location heuristic; title = text before `When:` (**“Super Important Event”**). |

**Overall:** Datetime **Partial** (missing year); location/title depend on **`When:`/`Where:`** splitting (planned).

| Field | Verdict | Miss / ambiguity |
|-------|---------|------------------|
| Start date | **Ambiguous** | **No year** → PartialDateResolver picks next Dec 6; wrong year if user meant other Sunday–Dec-6 pairing. |
| Time / end | **OK** | 9:00 AM. |
| Title | **Miss** without SplitWhenWhereLabels | May swallow into datetime span or become whole line minus when-clause. |
| Location | **OK** with SplitWhenWhereLabels | **`Where:`** block; **Miss** if label split fails. |
| URLs | **N/A** | — |
| Description | **OK** | Full string. |

#### 4. `Wendy will give you a call on the 7th at 4pm`

| Layer | Guess | Notes |
|-------|--------|-------|
| ICU | Risk | “the 7th” is NL, not ICU. |
| KWhen | **Partial** | Has “on the 3rd of March” style; bare **“on the 7th”** may or may not match—needs spike. |
| Whichtime | Risk/Partial | Relative day-of-month less prominent in docs than KWhen. |
| Natty | **Partial** | Often handles “the 7th”; resolution to next calendar 7th may need PartialDateResolver. |
| PartialDateResolver | **OK** | **Critical** if library returns day=7 without month/year. |
| App | **Partial** | Title ≈ full sentence minus datetime span (“Wendy will give you a call”). |

**Overall:** **Risk** without PartialDateResolver + possible KWhen gap on bare ordinal day—**Natty or custom ordinal rule** may be needed.

| Field | Verdict | Miss / ambiguity |
|-------|---------|------------------|
| Start date | **Ambiguous** | **Which month** for “the 7th” — PartialDateResolver picks next occurrence; wrong if caller meant different month. |
| Time / end | **OK** if date resolved | 4pm; **Miss** entire event if ordinal date fails. |
| Title | **Ambiguous** | Whole sentence vs shortened “Wendy will give you a call”; “Wendy” might be attendee not title. |
| Location | **N/A** / **Miss** | None; phone number not location. |
| URLs | **N/A** | — |
| Description | **OK** | Full string includes phone. |

#### 5. `quick check in on Friday around 3pm. Call Mary at 123-867-5309.`

| Layer | Guess | Notes |
|-------|--------|-------|
| ICU | Risk | Weekday + fuzzy “around”. |
| KWhen | **Partial** | **Friday** + **3pm** likely; **“around”** may snap to 3:00 or period default—acceptable. **Phone** must be **masked** before parse (KWhen filters some numeric noise but `867-5309` may still confuse). |
| Whichtime | Partial | Same phone risk. |
| Natty | Partial | Similar; phone in same string is a classic distractor. |
| PartialDateResolver | **OK** | Next **Friday** if only weekday returned. |
| App | **OK** | **Phone regex mask** before datetime; title from first clause. |

**Overall:** **Partial**—datetime likely if phone masked; **unmasked phone is high Risk**.

| Field | Verdict | Miss / ambiguity |
|-------|---------|------------------|
| Start date | **Ambiguous** | Which **Friday** (PartialDateResolver); unmasked phone may break date parse → **Miss** start entirely. |
| Time / end | **Ambiguous** | **~3pm** exact vs fuzzy; end +1h vs explicit if “around” not treated as 3:00. |
| Title | **Ambiguous** | First clause `quick check in` vs full first sentence vs include “Call Mary…”. |
| Location | **Miss** | **Ambiguous:** `at 123-867-5309` if phone not masked → wrong “location”. |
| URLs | **N/A** | — |
| Description | **OK** | Both sentences. |

#### 6. `Don't miss this event Sunday Nov. 29th 4-6pm at the VCC!`

| Layer | Guess | Notes |
|-------|--------|-------|
| ICU | Partial | `Nov. 29th` punctuation may foil strict formatters. |
| KWhen | **OK** | Abbrev months + **`4-6pm` range** match documented features; year missing → PartialDateResolver adds next Nov 29. |
| Whichtime | Partial | Ranges advertised; `Nov.` abbreviation unverified. |
| Natty | **OK** | “oct 1st”, ranges common. |
| PartialDateResolver | **OK** | Year inference for Nov 29. |
| App | **Partial** | Location **`at the VCC`**; title from preamble or “event” phrase. |

**Overall:** **OK** on EN stack; PartialDateResolver for year.

| Field | Verdict | Miss / ambiguity |
|-------|---------|------------------|
| Start date | **Ambiguous** | **Year** via PartialDateResolver on Nov 29; **Sunday** vs date consistency. |
| Time / end | **OK** | 4–6pm range if parsed; **Miss end** if only start captured. |
| Title | **Ambiguous** | Preamble `Don't miss this event` vs event name unknown. |
| Location | **Partial** | `at the VCC` — **Miss** if last-`at`-is-time rule misfires. |
| URLs | **N/A** | — |
| Description | **OK** | Full line. |

#### 7. `Tree Lighting at Memorial Park at 5pm.`

| Layer | Guess | Notes |
|-------|--------|-------|
| ICU | Risk | No calendar date—only time if “5pm” isolated. |
| KWhen | **Partial** | **5pm** without calendar day → may inherit reference **today** (wrong) or fail—**high Risk** unless “Tree Lighting” implies today (unacceptable). Likely **no date found** → warning unless we treat as time-only + PartialDateResolver “today” (bad UX). |
| Whichtime | Risk | Time-only on event-name sentences often wrong. |
| Natty | Risk | Same: “at 5pm” without weekday/date is ambiguous. |
| PartialDateResolver | Risk | Nothing to complete. |
| App | **Partial** | **`at Memorial Park`** vs **`at 5pm`**: heuristics should tie last **`at`** to time, earlier **`at`** to venue—**custom rule required**. |

**Overall:** **Risk** for datetime (missing date); location/title logic is the interesting part. User may need to edit in Calendar or get no-date dialog.

| Field | Verdict | Miss / ambiguity |
|-------|---------|------------------|
| Start date | **Miss** (intended) | **No calendar day** — RejectTimeWithoutCalendarDate → no-date dialog; library may wrongly imply **today**. |
| Time / end | **Ambiguous** | 5pm known but **orphan time**; must not send to Calendar without date. |
| Title | **OK** | `Tree Lighting` via DisambiguateAtVenueVersusTime / first segment. |
| Location | **Ambiguous** | `Memorial Park` vs conflating with `at 5pm` if heuristics wrong. |
| URLs | **N/A** | — |
| Description | **OK** | Full line. |

#### 8. `'Berg New Works Tickets` / `NOW ON SALE!` / `March 18-21, 2027` / body text

| Layer | Guess | Notes |
|-------|--------|-------|
| ICU | Partial | `March 18-21, 2027` not a single ICU token; ranges need NL. |
| KWhen | **OK** | **`March 18-21, 2027`** multi-day range documented. |
| Whichtime | **OK** | Explicit month ranges likely. |
| Natty | **OK** | Date ranges in long text. |
| PartialDateResolver | N/A | Year present. |
| App | **Partial** | Title from **`'Berg New Works Tickets`** (first line), not sale boilerplate; **all-day multi-day** end date from range. |

**Overall:** Datetime **OK**; title selection is app logic.

| Field | Verdict | Miss / ambiguity |
|-------|---------|------------------|
| Start date | **OK** | Mar 18–21, 2027. |
| Time / end | **Ambiguous** | **All-day multi-day** vs timed — spec range is date-only; times **Miss** (correct). End date inclusive vs exclusive. |
| Title | **Ambiguous** | `'Berg…` vs `NOW ON SALE!` if TitleFromFirstNonBoilerplateLine fails. |
| Location | **Miss** | Not in text. |
| URLs | **N/A** | — |
| Description | **OK** | All lines. |

#### 9. `Performances:` / `Thursday, March 18 @ 8 pm` / `Saturday, March 20 @ 2 pm` / ticket URL

| Layer | Guess | Notes |
|-------|--------|-------|
| ICU | Partial | Per-line `Thursday, March 18` + time if parsed separately. |
| KWhen | **OK** | Each line parseable; **@ 8 pm** matches time patterns. |
| Whichtime | **OK** | Same. |
| Natty | **OK** | Multiple groups; first match in order. |
| PartialDateResolver | N/A | Full dates in 2027? **No year in text** → PartialDateResolver must add year (next March 18 ≥ ref). |
| App | **Partial** | **v1 first event** = Thursday line; URL identify only; **year** from PartialDateResolver. |

**Overall:** **Partial** (missing year on lines); **policy** picks first show only (second show ignored until future feature).

| Field | Verdict | Miss / ambiguity |
|-------|---------|------------------|
| Start date | **Ambiguous** | **Year** on Mar 18 / Mar 20 (PartialDateResolver); wrong year possible. |
| Time / end | **OK** for first pick | Thu 8pm; **Saturday show Miss** by policy (not ambiguity). |
| Title | **Ambiguous** | `Performances` vs show name **Miss**. |
| Location | **Miss** | Not in lines. |
| URLs | **OK** | Ticket URL in description. |
| Description | **OK** | Includes both dates + URL. |

#### 10. HTML appointment email (`<br>`, `on Monday, November 23 at 11:00 AM`, `<a href="…">`, entities)

| Layer | Guess | Notes |
|-------|--------|-------|
| ICU | Partial | On stripped line, US-style month day + time works. |
| KWhen | **OK** | `Monday, November 23 at 11:00 AM` fits English patterns. |
| Whichtime | **OK** | EN locale. |
| Natty | **OK** | Embedded in sentence. |
| PartialDateResolver | **OK** | **No year** on Nov 23 → next occurrence. |
| App | **Partial** | **HtmlCompat** + **RewriteAnchorTagsAndStripHtml**; malformed `&ampp;` may degrade; anchor → `this link <url>`; title from appointment sentence or business name. |

**Overall:** **OK** with HtmlCompat + PartialDateResolver; location heuristics **Partial** on nested `at`/`on`.

| Field | Verdict | Miss / ambiguity |
|-------|---------|------------------|
| Start date | **Ambiguous** | **Year** on Nov 23 (PartialDateResolver); which **Monday** if weekday/date disagree. |
| Time / end | **OK** | 11:00 AM; end +1h. |
| Title | **Ambiguous** | “Your appointment with Christine” vs “Keene Massage Therapy” vs HTML heading hint. |
| Location | **Ambiguous** | “Keene Massage Therapy, Keene Office” vs **Miss** if `at`/`on` order confuses LocationFromAppointmentTemplate. |
| URLs | **OK** with RewriteAnchorTagsAndStripHtml | `href` → `text <url>` in description; **Miss** if `<a>` markup is too broken for regex. |
| Description | **OK** | Stripped email body + link. |

#### 11. `PyData Global 2026 is coming December 9–10`

| Layer | Guess | Notes |
|-------|--------|-------|
| ICU | Risk | En dash range `9–10` often not recognized; year on range absent. |
| KWhen | **Partial** | **`December 9-10`** after **NormalizeWhitespaceAndDashes** might parse as range; **year 2026** appears only earlier in sentence—not in KWhen’s span—**PartialDateResolver or cross-sentence year carry** needed. |
| Whichtime | Partial | Same dash + year coupling. |
| Natty | Partial | Cross-token year inheritance weak. |
| PartialDateResolver | **Partial** | Apply **2026** from nearby “2026” token (app rule) or default to reference year. |
| App | **OK** | Title **“PyData Global 2026”** from prefix; multi-day all-day end. |

**Overall:** **Partial/Risk**—**NormalizeWhitespaceAndDashes** + **propagate year from same line** is likely **App** responsibility, not library-only.

| Field | Verdict | Miss / ambiguity |
|-------|---------|------------------|
| Start date | **Ambiguous** | Dec 9 — **year** needs PropagateYearFromSameLine from “2026”; **Miss** if year not propagated. |
| Time / end | **Ambiguous** | **All-day** Dec 9–10; no clock times — timed **Miss** (expected). End Dec 10 vs 11 API convention. |
| Title | **OK** with TitleBeforeIsComingOrMonth | `PyData Global 2026` vs entire sentence. |
| Location | **Miss** | Not in text. |
| URLs | **N/A** | — |
| Description | **OK** | Full line. |

### Summary table (libraries + event fields)

| # | Example (short) | Date | Time / end | Title | Location | URLs | Top field risks |
|---|-----------------|------|------------|-------|----------|------|-----------------|
| 1 | Tomorrow 5pm room 37 | OK | OK | Miss/Ambig | Partial | — | Title empty; `in room 37` |
| 2 | Date: 12/20/2026 … | OK | OK | Miss\* | — | — | Title needs SplitDateLabelAndTitle |
| 3 | When/Where line | Ambig | OK | Miss\* | OK\* | — | Year; labels for title/loc |
| 4 | on the 7th at 4pm | Ambig | OK\* | Ambig | — | — | Month for 7th; parse fail |
| 5 | Friday ~3pm + phone | Ambig | Ambig | Ambig | Miss/wrong\* | — | Phone vs location; mask |
| 6 | Nov. 29th 4-6pm VCC | Ambig | OK | Ambig | Partial | — | Year; title preamble |
| 7 | Memorial Park at 5pm | **Miss** | Ambig | OK | Ambig | — | **No date** (by design) |
| 8 | March 18-21, 2027 | OK | Ambig | Ambig | — | — | All-day; title line pick |
| 9 | Two performance dates | Ambig | OK | Ambig | — | OK | Year; 2nd show omitted |
| 10 | HTML appointment | Ambig | OK | Ambig | Ambig | Partial | Year; venue `at`/`on` |
| 11 | Dec 9–10 + 2026 | Ambig | Ambig | OK\* | — | — | Year carry; all-day end |

\*OK only when noted app rule applies (e.g. SplitDateLabelAndTitle, RewriteAnchorTagsAndStripHtml, TitleBeforeIsComingOrMonth).

### Example-by-example custom parsing rules (our pipeline)

These are **app-owned rules** (implemented in Kotlin), composed with library datetime output where noted. “→” is the intended extraction for that example.

**Shared rules** (reused across examples):

| Name | Rule |
|------|------|
| **NormalizeWhitespaceAndDashes** | Collapse whitespace; normalize Unicode en/em dashes `–`/`—` → `-` for the datetime pass. |
| **NormalizeMonthAbbreviations** | Normalize month abbrevs: `Nov.` → `Nov`, `Sept.` → `Sep` before datetime pass. |
| **SplitWhenWhereLabels** | `(?i)^(.+?)\s+When:\s*(.+?)\s+Where:\s*(.+)$` → title, whenText, location. |
| **SplitDateLabelAndTitle** | `(?i)^Date:\s*(.+?)\s*-\s*(.+)$` → datetimeSegment, title (after datetime parsed from segment). |
| **ParseOrdinalDayOfMonth** | `(?i)\bon the (\d{1,2})(st|nd|rd|th)?\b` → day-of-month for **InferDayOfMonthOnly** when NL library misses. |
| **MaskUrlsBeforeDatetime** | Mask `https?://…` and `Patterns.WEB_URL` spans with placeholders before datetime. |
| **MaskPhoneNumbersBeforeDatetime** | Mask phone-like spans `(?<!\d)(\d{3}[-.\s]?\d{3}[-.\s]?\d{4})(?!\d)` before datetime. |
| **RunDatetimeCascade** | Run datetime cascade (ICU → Whichtime → KWhen) on masked text; record match span. |
| **InferMissingYear** | If year missing: use next future date matching month/day (and weekday if present). |
| **InferDayOfMonthOnly** | If only day-of-month (`on the Nth` / `the Nth`): next calendar day **N** ≥ today in current month, else next month. |
| **InferWeekdayOnly** | If only weekday: next occurrence ≥ today. |
| **ApplyEndFromDateTimeRange** | If match includes end time/date, set `EXTRA_EVENT_END_TIME`; multi-day → all-day from start date through end date (inclusive). |
| **ResolveEventTitle** | Title = text before structured labels, or after ` - ` on `Date:` lines, or first non-boilerplate line, else remainder after removing datetime+location spans; fallback `"New event"`. |
| **TitleFromFirstNonBoilerplateLine** | Multi-line: first non-empty line not in boilerplate set (`NOW ON SALE`, `Tickets for`, `Reserve`). |
| **TitleBeforeIsComingOrMonth** | Single-line event name before ` is coming` or before the month phrase. |
| **LocationFromWhereLabel** | `Where:` → location = rest of segment (trim at `.`). |
| **DisambiguateAtVenueVersusTime** | Last `at` + **time-like** tail (`5pm`, `8 pm`) = datetime (library); earlier `at` + non-time = venue. |
| **LocationFromInRoomPattern** | `\bin\s+(room\s+)?[\w\d]+` → location (cap length). |
| **LocationFromAtTheVenue** | `\bat\s+the\s+(\w+)` short venue (e.g. VCC) when not followed by time only. |
| **LocationFromAppointmentTemplate** | Appointment template: venue = phrase after ` at ` before `, … Office` / before ` on <weekday>`. |
| **IdentifyUrlsWithoutFetching** | Identify URLs; copy to description; do not fetch. |
| **PropagateYearFromSameLine** | On same line/sentence, if `\b(19|20)\d{2}\b` appears within N chars of a month name, attach that year to month-day range lacking year. |
| **RejectTimeWithoutCalendarDate** | If library returns time with **no** date token in span → treat as **no date** (show warning); do **not** default to today. |
| **RewriteAnchorTagsAndStripHtml** | If HTML: **(1)** Regex-rewrite `<a href="H">T</a>` → `T <H>` (trim `T`; decode basic entities in `T`; collect `H` in `ParsedEvent.urls`). **(2)** `HtmlCompat.fromHtml(..., FROM_HTML_MODE_COMPACT).toString()` on remainder to strip all other tags/entities. **(3)** Optional title hint from first `h1`–`h3` / `b` / `strong` on raw HTML. |
| **UseNormalizedHtmlForDescription** | Calendar **DESCRIPTION** uses normalized body from RewriteAnchorTagsAndStripHtml (includes `text <url>` link lines). Datetime parse uses same string; mask `<https?://…>` or URL spans before RunDatetimeCascade if needed. |
| **PickFirstDatetimeAmongSeveral** | Multiple datetimes: use first line matching performance/datetime pattern, or earliest labeled `Date:`/`When:`; ignore later showtimes in v1. |
| **PickPromoMonthRangeLine** | Multi-line body: select line matching `Month D-D, YYYY` (or localized equivalent) for datetime; ignore marketing lines. |

---

#### Example 1: `Tomorrow at 5pm in room 37`

| Field | Target |
|-------|--------|
| Start | Tomorrow 17:00 (local) |
| End | +1 hour |
| Location | `room 37` |
| Title | `"New event"` or short remainder if any |

**Rules:** **NormalizeWhitespaceAndDashes**, **MaskUrlsBeforeDatetime**, **RunDatetimeCascade** (tomorrow+5pm), **LocationFromInRoomPattern** (`in room 37` before or after datetime strip), **ResolveEventTitle** (remainder likely empty).

---

#### Example 2: `Date: 12/20/2026 11:30 AM - Foo Deadline`

| Field | Target |
|-------|--------|
| Start | 2026-12-20 11:30 |
| End | +1 hour |
| Title | `Foo Deadline` |

**Rules:** **SplitDateLabelAndTitle** — split on `(?i)^Date:\s*` → datetime segment + tail; **RunDatetimeCascade** or ICU on `12/20/2026 11:30 AM` with MDY pref; **ResolveEventTitle** — title = text after ` - ` on tail (`Foo Deadline`).

---

#### Example 3: `Super Important Event When: … Where: …`

| Field | Target |
|-------|--------|
| Title | `Super Important Event` |
| Start | Next/future **Sunday Dec 6** 09:00 (year from **InferMissingYear** + weekday check) |
| End | +1 hour |
| Location | `65 Foobar St, Suite 9 (Third Floor), Boston MA` |

**Rules:** **SplitWhenWhereLabels** — `(?i)(.+?)\s+When:\s*(.+?)\s+Where:\s*(.+?)\.?\s*$` → title / whenText / location; **RunDatetimeCascade** on `whenText` only; **InferMissingYear** (no year on December 6; prefer date where weekday matches Sunday); **LocationFromWhereLabel** via label capture (skip **DisambiguateAtVenueVersusTime**).

---

#### Example 4: `Wendy will give you a call on the 7th at 4pm`

| Field | Target |
|-------|--------|
| Start | Next **7th** 16:00 |
| End | +1 hour |
| Title | `Wendy will give you a call` |

**Rules:** **ParseOrdinalDayOfMonth** — `(?i)\bon the (\d{1,2})(st|nd|rd|th)?\b` → day-of-month if library misses; **InferDayOfMonthOnly**; **RunDatetimeCascade** on `at 4pm`; merge day + time; **ResolveEventTitle** — remove datetime + ordinal phrase from full string.

---

#### Example 5: `quick check in on Friday around 3pm. Call Mary at 123-867-5309.`

| Field | Target |
|-------|--------|
| Start | Next Friday 15:00 |
| End | +1 hour |
| Title | `quick check in` (first sentence clause) |

**Rules:** **MaskPhoneNumbersBeforeDatetime** (phone); **RunDatetimeCascade** (`Friday` + `around 3pm` → treat `around` as optional filler); **InferWeekdayOnly**; **ResolveEventTitle** — first sentence before `.`, exclude second sentence; phone stays in **description** only.

---

#### Example 6: `Don't miss this event Sunday Nov. 29th 4-6pm at the VCC!`

| Field | Target |
|-------|--------|
| Start | Next Nov 29 16:00 |
| End | Nov 29 18:00 |
| Location | `the VCC` |
| Title | `Don't miss this event` or full line minus datetime/location |

**Rules:** **NormalizeMonthAbbreviations** — `Nov.` → `Nov` for parser; **RunDatetimeCascade** + **ApplyEndFromDateTimeRange** (`4-6pm`); **InferMissingYear** (year); **LocationFromAtTheVenue** / **DisambiguateAtVenueVersusTime** (`at the VCC` after time range).

---

#### Example 7: `Tree Lighting at Memorial Park at 5pm.`

| Field | Target |
|-------|--------|
| Title | `Tree Lighting` |
| Location | `Memorial Park` |
| Start | **None** (no calendar date) → **no-date warning** per **RejectTimeWithoutCalendarDate** |

**Rules:** **DisambiguateAtVenueVersusTime** — split on `(?i)\bat\s+`; last segment matches time → library; prior segment `Memorial Park` = location; **RejectTimeWithoutCalendarDate** — reject time-only `5pm` without date; **ResolveEventTitle** — leading phrase before first ` at ` (`Tree Lighting`). User edits date in UI or OK on dialog.

*Optional policy (not recommended):* infer **today** if time is in the future today—document if ever added.

---

#### Example 8: `'Berg New Works Tickets` + `March 18-21, 2027` + sale copy

| Field | Target |
|-------|--------|
| Title | `'Berg New Works Tickets` (first non-empty line) |
| Start | 2027-03-18 all-day |
| End | 2027-03-22 (exclusive end per all-day convention) or Mar 21 end-of-day |

**Rules:** **TitleFromFirstNonBoilerplateLine** — first line not in blocklist (`NOW ON SALE`, `Tickets for`); **PickPromoMonthRangeLine** — choose line matching `(?i)[A-Za-z]+\s+\d{1,2}-\d{1,2},\s*\d{4}` for datetime; **RunDatetimeCascade** + **ApplyEndFromDateTimeRange** (multi-day all-day); ignore boilerplate lines for datetime.

---

#### Example 9: Performances list + ticket URL

| Field | Target |
|-------|--------|
| Title | `Performances` or `Show Pairing 1` from context |
| Start | First line: next **Thu Mar 18** 20:00 (year **InferMissingYear**) |
| End | +1 hour |
| URL | `https://ci.ovationtix.com/…` in description |

**Rules:** **PickFirstDatetimeAmongSeveral** — first matching `(?i)(Monday|…|Sunday),?\s+(January|…|March)\s+\d{1,2}` line with time; ignore second performance; **MaskUrlsBeforeDatetime**, **IdentifyUrlsWithoutFetching**; **InferMissingYear** for year on March 18; do not create second event.

---

#### Example 10: HTML appointment email

| Field | Target |
|-------|--------|
| Title | `Your appointment with Christine` or `Keene Massage Therapy` |
| Start | Next **Mon Nov 23** 11:00 (**InferMissingYear**) |
| End | +1 hour |
| Location | `Keene Massage Therapy, Keene Office` |
| URL | `http://someurlnowanonymized.com/…` from `href` |

**Rules:** **RewriteAnchorTagsAndStripHtml** / **UseNormalizedHtmlForDescription** (e.g. `this link <http://…>` in description); **LocationFromAppointmentTemplate** — `(?i)appointment with .+?\bat\s+(.+?),\s*[^,]+Office` or text before `, on` / ` on Monday` as venue; **RunDatetimeCascade** on `Monday, November 23 at 11:00 AM`; **InferMissingYear**; **IdentifyUrlsWithoutFetching** from `<a href>` not anchor text; full stripped text in **description** (policy, email).

---

#### Example 11: `PyData Global 2026 is coming December 9–10`

| Field | Target |
|-------|--------|
| Title | `PyData Global 2026` |
| Start | 2026-12-09 all-day |
| End | 2026-12-11 (all-day multi-day) |

**Rules:** **NormalizeWhitespaceAndDashes**; **PropagateYearFromSameLine** — attach **2026** from same line to `December 9-10`; **TitleBeforeIsComingOrMonth** — title = text before ` is coming` / before month name if short; **RunDatetimeCascade** on `December 9-10, 2026` after year injection; **ApplyEndFromDateTimeRange** (2-day all-day).

---

**Implication for stack:** KWhen (+ ICU for labeled numeric dates) covers **most** examples after **App** preprocessing; **Whichtime** adds locale breadth but similar EN gaps. **Natty** worth spiking for **#4** and long embedded sentences (**#3**, **#10**). **#7** and **#11** need explicit **app rules** (time-without-date policy, year propagation, dash normalization via **NormalizeWhitespaceAndDashes**)—libraries alone are **Risk**.

---

## Multilingual and format requirements

**Goal:** Users may paste text in **many languages** and **many formats**. The app cannot literally parse every human language offline with one model; v1 targets:

1. **Globally:** locale-aware **numeric and named-month** patterns via **ICU** / `java.time` for any `java.util.Locale` Android supports.
2. **Natural language (relative dates, weekdays, “tomorrow at 3pm”):** bundled engines for **many** languages—primary candidate **[Whichtime](https://transcodeworks.github.io/whichtime/)** (12 locales: EN, DE, ES, FR, IT, JA, NL, PT, RU, SV, UK, ZH).
3. **English NL depth (primary for spec examples):** **[KWhen](https://github.com/Pahina0/KWhen)** — Maven AAR, ranges (`4-6pm`, `March 18-21`), US/EU date order, distractors (`room 401`). Optional **[Natty](https://github.com/natty-parser/natty)** fallback after spike tests.
4. **After any parser:** app-owned **`PartialDateResolver`** for incomplete fields (spec: “next most likely date”).

**Locale hinting (your preference):** use **`Locale.getDefault()`** (system) as the **first** NLP locale and for **ambiguous numeric dates** (`03/04/2025`). Allow **other languages** via:

- Optional **“Text language”** setting (Auto / pick a supported locale).
- **Fallback cascade:** if primary locale finds no date, try a **small capped list** of other bundled locales (e.g. top 3), not all 12 on every share—keeps load time acceptable.
- Optional **lazy** **[ML Kit Language Identification](https://developers.google.com/ml-kit/language/identification)** to reorder the try-list when Auto is selected (initialize on first parse, not at app launch).

**US / European / 12h / 24h:**

| Setting | Values | Effect |
|---------|--------|--------|
| Date order | Automatic / MDY / DMY | Automatic follows system country; overrides ambiguous `dd/mm` vs `mm/dd` in ICU and EN parsers (`useEuropeanDate` where supported). |
| Time style | Automatic / 12-hour / 24-hour | Automatic uses `DateFormat.is24HourFormat(context)`; passed into parsers that support 12/24 disambiguation. |
| Text language | Automatic / explicit Whichtime locale | Drives first NLP attempt; Automatic = system locale mapped to nearest supported engine locale, else EN. |

Store preferences in **DataStore**; defaults favor system locale.

**Honest limits (document in app/help):** Arabic, Hindi, Korean, etc. may parse if written with **ISO or locale-style numerals** via ICU, but **natural phrases** only where a bundled locale exists unless you add engines later. No cloud translation in v1.

```mermaid
flowchart TD
  text[Input text]
  iso[Tier0 ISO8601 and unambiguous patterns]
  icu[Tier1 ICU java.time with Locale plus date order pref]
  nlp[Tier2 Whichtime NLP per locale in priority list]
  enK[Tier3 KWhen if EN or EN fallback]
  partial[PartialDateResolver]
  text --> iso
  iso -->|miss| icu
  icu -->|miss| nlp
  nlp -->|miss and EN| enK
  enK --> partial
  nlp --> partial
  icu --> partial
  iso --> partial
```

---

## Text parsing strategies

Parsing is a **ordered pipeline** on one string, not a single NLP call. Order matters because datetime libraries often consume substrings and may leave `remainingText` for the title.

```mermaid
flowchart LR
  raw[Raw plain or HTML]
  html[HtmlInputNormalizer if HTML]
  norm[Normalize whitespace]
  urls[Identify URLs]
  mask[Mask URLs phones for datetime]
  dt[Datetime cascade plus PartialDateResolver]
  loc[Location keywords and address patterns]
  title[Title remainder or HTML hint]
  desc[Description with URLs]
  raw --> html --> norm --> urls --> mask --> dt --> loc --> title --> desc
```

**`PartialDateResolver` (app logic, kotlinx-datetime):** If the library returns a datetime with **missing year**, choose the next future occurrence relative to reference date. **Month/day only** → next such date ≥ today. **Weekday only** → next occurrence of that weekday (including “this week” semantics). **Day-of-month only** (`the 7th`) → next calendar day 7 ≥ today. If weekday and day-of-month conflict, prefer the **more specific** token set. Do not invent a **century** for two-digit years unless the library already resolved them (dateparser-kotlin explicitly rejects ambiguous `yy` — align with that).

| Field | Strategy | Notes |
|-------|----------|-------|
| **URLs** | **`Patterns.WEB_URL`** — **identify only** | Record URL strings and byte ranges; copy into **description** (and `ParsedEvent.urls`). **Do not** HTTP-fetch, resolve redirects, or parse HTML/metadata. For datetime/title/location, run parsers on text with URL spans **masked** (same string, placeholders) so `"https://…"` does not break date detection—this is not URL parsing. |
| **Date/time** | **Tiered** ICU then multilingual NLP (below) | Always pass **reference instant** + **device `TimeZone`** + **`ParsePreferences`** so results are deterministic in tests. |
| **Title** | Remainder after spans; **labeled** and **HTML** hints | Strip `Date:`/`When:`/`Where:` labels into fields; title after ` - ` in `Date: … - Title` pattern; HTML `h1`–`h3`/`strong` candidate. |
| **Location** | **Keyword + format heuristics** (not ML) | **Keywords:** `at`, `@`, `in`, `near`, plus a small per-locale map where cheap (e.g. FR `chez`, DE `im`). Take the phrase after the keyword to end of line or next comma. **Address-shaped text:** optional patterns such as leading street number + name (`123 Main St`), comma-separated city/region/postal (`…, City, ST 12345`), or lines that look like maps pins. Reject candidates that match time/date regex; cap length. No validation against a real address index. |
| **Description** | Full original text, or remainder after title | Include URLs; avoid duplicating title + location if already in dedicated intent fields. |
| **Multiple datetimes** | First wins (v1) | Prefer earliest **labeled** `Date:`/`When:` block, else first high-confidence range/start in document order (ticket promos with many showtimes = future browser). |
| **Distractors** | Mask before datetime | Phone-like spans (`\d{3}-\d{3}-\d{4}`), ticket URLs masked; KWhen filters some numeric noise (`room N`). Optional tiny regex — skip full **libphonenumber** unless tests fail. |

**Date/time approach for this project:** **layered cascade** (not a single library). Wrap all tiers behind `MultilingualDateTimeExtractor` returning match span + `Instant` for title stripping.

---

## Library analysis and recommendations

### Recommended stack (revised after spec + examples)

| Layer | Library | Coordinates | Why this tier |
|-------|---------|-------------|---------------|
| **HTML** | **HtmlCompat** + `<a>` rewriter | `androidx.core:core-ktx` | Built-in strip; **no Jsoup**; link format `Link <http://…>`. |
| **Formats (any Locale)** | ICU / `java.time` | platform | `Date: 12/20/2026 11:30 AM` and locale numerics. |
| **EN natural language** | **KWhen** | `io.github.pahinaa.kwhen:kwhen:0.1.1` | Maven Central AAR; **ranges**, US/EU, 12/24h, distractors — matches most spec examples. |
| **12-locale NL** | **Whichtime** | [source / UniFFI](https://transcodeworks.github.io/whichtime/guide/installation) | EN, DE, ES, FR, IT, JA, NL, PT, RU, SV, UK, ZH — best offline **breadth** if JNI integration is acceptable. |
| **Partial / implied dates** | **In-app** `PartialDateResolver` | — | Spec requirement; libraries alone may not infer “7th” / weekday-only consistently. |
| **Language routing (optional)** | ML Kit Language ID | `com.google.mlkit:language-id` | Lazy; reorder Whichtime tries when language = Auto. |

**Spike before locking:** Run all [Calendar_Event_From_Text.md](Calendar_Event_From_Text.md) examples through KWhen + ICU on JVM; add **Natty** (`io.github.natty-parser:natty:1.1.4`) only for listed misses. Add **Whichtime** when native build is wired.

### KWhen — purpose and features

**Purpose:** [KWhen](https://github.com/Pahina0/KWhen) is a **Kotlin Multiplatform**, **zero runtime dependency** (beyond kotlinx-datetime) library that finds **English** temporal phrases in free text and turns them into **`LocalDateTime`** values (and optional recurrence metadata). It is aimed at reminders, assistants, and calendars—not general NLP (no locations, URLs, or entities).

**How it fits this app:** Use as the **English NL tier** after ICU and before/alongside Whichtime EN tries. It supplies **start/end**, **character `range`** (for stripping title/description), and handles many spec shapes (ranges, US/EU numerics, distractors). It does **not** replace **PartialDateResolver**, HTML/label rules, or multilingual parsing.

| Area | What KWhen does |
|------|-----------------|
| **Dates** | Today/tomorrow/yesterday; ordinals (`July 4th`, `22nd May 2026`); numeric `09/25/2025` with **US vs EU** via `ENConfig.useEuropeanDate`. |
| **Times** | 12h/24h (`3pm`, `14:30`, `noon`); vague periods (`in the morning`) mapped to default hours (`morning`, `afternoon`, etc. in config). |
| **Ranges** | Clock (`4-6pm`, `from 8am to 4pm`), overnight spans; weekday spans (`Monday to Friday`); multi-day/month phrases aligned with grammar tests. |
| **Durations** | `for 2 hours`, `in 45 mins`, spelled-out durations (`half an hour`). |
| **Recurrence** | Detects patterns like `every other Tuesday`, `daily at 9am` (`repeatTag`, `repeatOften`)—**v1 calendar intent can ignore** RRULE unless you map later. |
| **Distractors** | Designed to avoid treating some non-dates as times (e.g. `room 401`, `table for 2`)—still **mask phones/URLs** in our pipeline. |
| **Config** | `ENConfig`: fixed **reference** time (`relativeTo`), **timeZone**, `useEuropeanDate`, `use24`, period hour defaults—critical for deterministic unit tests. |
| **Output** | `Parsed`: `text`, `range`, `startTime` (list), `endTime`, granularity tags; map to `Instant` via kotlinx-datetime + device zone. |
| **Platforms** | JVM 11+, **Android API 24+** (Maven AAR), iOS/Linux/Windows KMP targets. |
| **Quality** | Upstream claims 2,200+ grammar combos, DST/leap tests, fuzz—reduces crash risk on messy paste text. |

**Limits for this project:** **English only**; bare **`on the 7th`** and **time-without-date** (`at 5pm` only) may still need **our rules** (ParseOrdinalDayOfMonth, RejectTimeWithoutCalendarDate). **Recurrence** and **multi-event** text need app policy (first match only). Not a substitute for **Whichtime** on non-English locales.

### Comparative analysis (datetime libraries)

| Library | Maven / integration | Languages | Android fit | Strengths vs spec | Weaknesses / risks |
|---------|---------------------|-----------|-------------|---------------------|-------------------|
| **[KWhen](https://github.com/Pahina0/KWhen)** | Central `0.1.1` | English | API 24+, KMP | Ranges `4-6pm`, `March 18-21`; `useEuropeanDate`; phone/room-style distractors; `around`/period words | English-only NL; young API; see **KWhen (purpose & features)** below |
| **[Natty](https://github.com/natty-parser/natty)** | `io.github.natty-parser:natty:1.1.4` | English | JVM + desugar | Long tail EN phrases; span indices; multiple groups | Java `Date`; ANTLR3; no multilingual |
| **[Whichtime](https://transcodeworks.github.io/whichtime/)** | No Central artifact yet | 12 locales | Preview: build native + Kotlin bindings | Fast Rust core; per-locale `parse(text, locale)` | Integration cost; fewer EN edge cases unproven vs KWhen |
| **[dateparser-kotlin](https://github.com/Alox1d/dateparser-kotlin)** | `io.github.alox1d:dateparser-kotlin:0.1.4` | EN, RU | minSdk 26 | `remainingText` for titles; strict invalid clocks | Only 2 NL languages; rejects short `yy` years |
| **[Yuga](https://github.com/messai-engineering/Yuga)** | `in.messai:yuga:1.0.71` | Undocumented (EN-centric) | Java jar | “Any format” marketing; one-liner API | Opaque rules; GPL listed on some indexes vs MIT LICENSE — **verify license**; unknown range/partial behavior — spike only |
| **[Kyuga](https://github.com/messai-engineering/Kyuga)** | KMP port of Yuga | Same as Yuga | Less mature than Yuga | Kotlin API | Same unknowns as Yuga |
| **[chrono-java](https://github.com/wanasit/chrono-java)** | Custom mvn repo / stale | English | Possible | chrono.js port; span indices | Unmaintained hosting; prefer Natty fork |
| **[ICU](https://developer.android.com/reference/android/icu/text/DateFormat)** | Android SDK | Locale formats | Built-in | Global numeric + named months | Not free-text NL |
| **[Stanford SUTime](https://nlp.stanford.edu/software/sutime.html)** | CoreNLP ~260MB | English (+ rules elsewhere) | **Poor** (RAM, size) | TIMEX3; partial dates in research quality | Unacceptable for “fast load” app |
| **[Duckling](https://github.com/meta/duckling)** | Haskell server / JNI fringe | Many | **Impractical** native | Gold standard breadth in server products | Haskell on Android not realistic for v1 |
| **Microsoft Recognizers-Text** | NuGet / NPM; Java incomplete | Many on .NET | Wrong stack | Huge language list on .NET | No production Java/Android path |

### HTML / URL libraries

**Chosen approach (fastest built-in):**

```text
1. Repeatedly match: <a ... href="URL" ...>INNER</a>  (single/double quotes; case-insensitive)
2. Replace with:  INNER_TRIMED <URL>     e.g. Link <http://foo.bar/baz>
3. HtmlCompat.fromHtml(html, FROM_HTML_MODE_COMPACT).toString()  → plain text for parse + DESCRIPTION
```

- **No Jsoup** — avoids ~500 KB dependency.
- **`ParsedEvent.urls`**: collect each `URL` from step 1.
- **Plain-text pastes** (no `<a>`): **`Patterns.WEB_URL`** for identification only; description keeps URL as-is unless user wants angle-bracket form for bare URLs too (v1: only rewrite `<a href>` tags).

**Limits:** Nested or malformed `<a>` / broken HTML (spec `&ampp;`) may miss a link; acceptable for v1 simplicity.

| Piece | Role |
|-------|------|
| `<a href>` regex pass | Extract `href` + inner text; emit `text <url>` |
| `HtmlCompat.fromHtml` | Strip remaining tags after anchor rewrite |

### Location / distractors

| Approach | Verdict |
|----------|---------|
| **In-app `LocationHeuristics`** | **Use** — When/Where labels, `at`/`in`/`@`, address-shaped regex. |
| **libphonenumber** `findNumbers` | **Optional** — Mask phones; adds ~2–3MB; try regex first for `867-5309` case. |
| **libpostal / Places** | **No** |

### Explicitly not recommended

- **chrono-node / Duckling on-device / CoreNLP** — size or runtime.
- **Cloud translation or Calendar REST** — network, OAuth, latency.
- **Single-library-only** approach — spec needs HTML + partial dates + ranges + multilingual.

### Supporting (recommended regardless of date library)

| Purpose | Library | Coordinates |
|---------|---------|-------------|
| Instants / time zones | kotlinx-datetime | `org.jetbrains.kotlinx:kotlinx-datetime` |
| Background parse | kotlinx-coroutines | `org.jetbrains.kotlinx:kotlinx-coroutines-android` |
| UI | Compose BOM + Material 3 | `androidx.compose:compose-bom` |
| Unit tests | JUnit + kotlinx-coroutines-test | standard Android/JVM test deps |

---

## Product behavior (from [Calendar_Event_From_Text.md](Calendar_Event_From_Text.md))

```mermaid
flowchart TD
  entry[Entry: launcher or ACTION_SEND text]
  parse[Parse pipeline on bg thread]
  hasDate{Start instant resolved?}
  calendar[Start INSERT intent to Calendar app]
  warn[AlertDialog: no date found Cancel/OK]
  ui[Show text UI plus Paste from clipboard]
  entry --> parse
  parse --> hasDate
  hasDate -->|yes direct share path| calendar
  hasDate -->|no| warn
  warn -->|OK| ui
  warn -->|Cancel| finish[Finish activity]
  launcher[Launcher entry] --> ui
  ui --> parse
```

- **Share (`ACTION_SEND` `text/plain` or `text/html`):** normalize HTML if needed; parse immediately; **if date found → open Google Calendar and finish**. If **no date** → **warning dialog** (Cancel finishes; OK shows UI with shared text in the editor).
- **Launcher:** show standard multiline text box; if clipboard has non-empty text, show **Paste from clipboard** that fills the editor (do not auto-read clipboard on every resume without user action if targeting Play policy-sensitive builds—paste button satisfies the README).
- **After parse (launcher path):** same rule—date → calendar intent; no date → dialog then stay on UI.
- **Multiple dates/times in v1:** resolve **one** event—prefer the **first** complete datetime (or earliest start); document limitation until “browse multiple events” from Future ideas.

---

## Architecture (single module app)

Repo spec: [Calendar_Event_From_Text.md](Calendar_Event_From_Text.md) (+ unrelated [Multi_Search.md](Multi_Search.md)). Add a standard `app` module:

| Piece | Responsibility |
|-------|----------------|
| `MainActivity` | Single activity: handles launcher + share, owns UI state, triggers parse, starts calendar intent or dialog. |
| `HtmlInputNormalizer` | RewriteAnchorTagsAndStripHtml: `<a href>` → `text <url>`; HtmlCompat strip; `normalizedText` + `urls` + optional `titleHint`. |
| `EventTextParser` | Plain text in: identify URLs → mask distractors → datetime cascade → `PartialDateResolver` → `LocationHeuristics` → `ParsedEvent`. |
| `LocationHeuristics` | Static rules only: keyword capture + address-format regex; locale-specific keyword map is optional and tiny. |
| `MultilingualDateTimeExtractor` | Tiered ICU + Whichtime + KWhen (+ optional Natty); `ParsePreferences`; returns span, start, end, allDay. |
| `PartialDateResolver` | Fills missing year/month/weekday per spec using kotlinx-datetime. |
| `LocaleMapping` | `java.util.Locale` → `WhichTimeLocale?`; builds ordered try-list (system, user pick, ML Kit, fallbacks). |
| `ParsePreferences` | Date order, 12/24h, text language; DataStore-backed. |
| `CalendarEventIntentFactory` | Builds `ACTION_INSERT` extras: `TITLE`, `DESCRIPTION` (includes identified URLs as plain text), `EVENT_LOCATION`, begin/end/all-day times. |
| `ShareIntentHandler` | Reads `Intent.EXTRA_TEXT` / `EXTRA_SUBJECT` from share. |

**Cold-start tactics:** no heavy `Application` initialization; **lazy** Whichtime/Natty/ML Kit on first parse; **stop cascade on first hit**; cap cross-locale retries (e.g. 3); parse on **`Dispatchers.Default`**; enable **R8** in release; avoid DI frameworks for this size.

---

## Android integration details

### Google Calendar access (what API this is)

This app does **not** call the **Google Calendar REST API** (no OAuth, API key, or `WRITE_CALENDAR`). It uses the **Android calendar intent protocol** documented with [`CalendarContract`](https://developer.android.com/reference/android/provider/CalendarContract): an implicit **`Intent.ACTION_INSERT`** whose data URI is [`CalendarContract.Events.CONTENT_URI`](https://developer.android.com/reference/android/provider/CalendarContract.Events#CONTENT_URI). The system routes that intent to a **calendar provider app**—on most Google devices that is **Google Calendar**, which opens its **new-event composer** with fields pre-filled. The user can still edit, pick a calendar, and tap Save; our app never writes the database directly.

That matches README “send the event to Google Calendar app as a new event” while keeping permissions and startup minimal.

**If `EXTRA_EVENT_BEGIN_TIME` / `EXTRA_EVENT_END_TIME` are omitted:** The Android contract treats them as **optional**—`INSERT` with only `Events.CONTENT_URI` is valid and should still open an event composer ([common intents](https://developer.android.com/guide/components/intents-common)). Handlers **choose their own defaults**; behavior is **not** “leave date/time blank.” Legacy AOSP/Google Calendar editor code defaulted start to the **next upcoming half hour** from “now” and end to **start + 1 hour** when extras are absent (`constructDefaultStartTime` / `constructDefaultEndTime` in AOSP `EditEventHelper`). Modern **Google Calendar** (Play Store) is undocumented but generally follows the same pattern: user sees a normal new-event form with **synthetic** times, not an empty date. Other apps differ (e.g. some open month view only without `beginTime`). **Implication for us:** do **not** fire the calendar intent when our parser found **no** date—**RejectTimeWithoutCalendarDate** + no-date dialog—because Calendar would still open with **misleading default** times, contradicting the spec’s “if no date is found” warning.

### Mapping parsed text → intent extras

`EventTextParser` produces a `ParsedEvent`; `CalendarEventIntentFactory` maps it to `CalendarContract` / `Events` extras:

| Parsed from text | Source in pipeline | Intent extra |
|------------------|-------------------|--------------|
| **Title** | Remaining text after masking URLs and removing the datetime span; trim; fallback first line or `"New event"` | `CalendarContract.Events.TITLE` |
| **Start** | `MultilingualDateTimeExtractor` best match → `Instant` in device zone → epoch ms | `CalendarContract.EXTRA_EVENT_BEGIN_TIME` |
| **End** | Range end from parser if present; else **defaults** (see below) | `CalendarContract.EXTRA_EVENT_END_TIME` |
| **All-day** | Date without a specific time, or parser all-day signal | `CalendarContract.EXTRA_EVENT_ALL_DAY` |
| **Location** | `LocationHeuristics` (keywords / address patterns); empty if no match | `CalendarContract.Events.EVENT_LOCATION` |
| **Description** | Full original text and/or body minus redundant title; **identified URLs** kept as plain text (not fetched) | `CalendarContract.Events.DESCRIPTION` |

**End-time defaults:** use parser **range end** when present (`4-6pm`, `March 18-21`, en-dash `9–10`); else timed start → **+ 1 hour**; date-only / all-day → **+ 1 day**.

**Not mapped in v1:** attendees (`Intent.EXTRA_EMAIL`), recurrence (`Events.RRULE`), reminders, color, or calendar account ID—those stay for the user in Google Calendar unless added later.

**Manifest** ([`AndroidManifest.xml`](app/src/main/AndroidManifest.xml)):

- Launcher activity with `MAIN` / `LAUNCHER`.
- Share target: same activity, `ACTION_SEND`, `mimeType="text/plain"` and `text/html`, `android:exported="true"`.
- **`<queries>`** (API 30+): declare `INSERT` + `vnd.android.cursor.dir/event` so `resolveActivity()` works for Calendar.

**Calendar intent** (no calendar permission):

```kotlin
Intent(Intent.ACTION_INSERT).apply {
    data = CalendarContract.Events.CONTENT_URI
    putExtra(CalendarContract.Events.TITLE, title)
    putExtra(CalendarContract.Events.DESCRIPTION, description)
    putExtra(CalendarContract.Events.EVENT_LOCATION, location)
    putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
    putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
    putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, allDay)
}
```

Wrap `startActivity` in try/catch for `ActivityNotFoundException` and show a short error if no calendar app exists.

---

## UI (Compose)

- **Launcher:** `OutlinedTextField` (multiline), **Paste from clipboard**, **Create event**; entry to **Parsing settings** (date order, 12/24h, text language).
- **Share + parsing:** blank or minimal indeterminate indicator until parse completes (target **&lt;200–400 ms** when cascade + optional ML Kit; profile and tighten locale cap).
- **No-date dialog:** Material `AlertDialog` with Cancel / OK per README; OK opens UI with text and suggests checking language/date-order settings if ambiguous.

Optional polish (not required for v1): show parsed fields read-only for one beat before auto-launch on share—skipped given **direct** flow.

---

## Testing plan

- **Unit tests** (`EventTextParserTest`): copy each fenced example from [Calendar_Event_From_Text.md](Calendar_Event_From_Text.md) (plain + HTML block) with fixed `Clock`; assert start/end, title, location, URL list.
- **Instrumented (smoke):** share intent delivers text; manifest queries allow calendar resolve on API 30+ emulator.

---

## Suggested implementation order

1. Gradle scaffold + Compose activity + share `text/plain`/`text/html`.
2. `ParsedEvent` + `CalendarEventIntentFactory` + manifest `queries`.
3. `HtmlInputNormalizer` (HtmlCompat + RewriteAnchorTagsAndStripHtml) + plain-text URL identification + label parsers.
4. `ParsePreferences` + `MultilingualDateTimeExtractor` (ICU + KWhen; Whichtime when native ready) + `PartialDateResolver`.
5. `LocationHeuristics`; wire no-date dialog + direct calendar launch.
6. Example-driven JVM tests; device test with Google Calendar.

---

## Out of scope (per your instructions)

- [Multi_Search.md](Multi_Search.md) (separate tool).
- **Future ideas** in spec (fetch URL page, browse multiple events).