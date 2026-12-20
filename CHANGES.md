# Version 3.0.0: Phase 3, Japan Journey expansion

Everything is **added** on top of 2.5.0. Nothing was removed or redesigned. The existing map, destinations, challenges,
stamps, unlock chain, JLPT progression, placement test, XP, achievements and settings work as before. The Japan Journey
already had the illustrated map, 8 destinations, scenery, cultural facts, vocabulary, grammar and conversation
challenges and the mascot, so Phase 3 builds on those instead of duplicating them.

## What is new
1. **Travel missions (8):** one per destination, each a scripted conversation with a goal and five choose-your-reply steps.
   - Tokyo: buying a train ticket. Kyoto: checking in at a ryokan. Osaka: ordering street food. Nara: meeting a local.
   - Hiroshima: asking for directions. Okinawa: shopping for souvenirs. Hokkaido: ordering ramen. Mount Fuji: bus and tickets.
   - Japanese text, kana, romaji and English for every line; explanations for every wrong and right reply; the voice buttons are labelled as synthetic (or recorded, if you imported a pack).
   - **Stars:** 3 for no wrong reply, 2 for one, 1 for more. Best result is kept. **XP:** +20 the first time, +10 more the first time you earn 3 stars.
   - A mission opens when its destination is open (Tester Edition: all open).
2. **Sakura hints:** a "💡 Ask Sakura for a hint" button at every mission step. Hints never cost stars.
3. **Destination readings (8):** a short text per destination with 3 questions (80% passes: +10 XP the first time). They do not appear in the general reading list.
4. **Travel album:** 48 collectible memories (6 per destination: visit, vocabulary, grammar, conversation, mission, reading). Memories are **worked out from your progress**, not stored, so anyone who already finished a destination in 2.0 or 2.5 finds the matching memories at once.
5. **9 new badges** (appended to the existing 19): First mission, Mission runner, Mission master, Three-star traveller, Travel reader, Memory keeper, Full album, Destination master, Journey legend.
6. **Sakura companion:** guides each destination ("what to do next"), cheers when a mission or memory is earned, and gives hints.
7. **Visual polish:** seasonal petals / fireflies / maple leaves / snow drifting over destination, mission and album pictures (still when the mascot's movement is switched off); seasonal sea tint, drifting clouds, a small boat and a pulsing gold "next stop" ring on the map; memory and mission markers beside each place; season scenery on the missions and album screens.
8. **Menu entries:** Learn tab (Travel missions, Travel album), buttons on the Japan Journey screen, extras on every destination screen.

## Modified existing files
| File | Change |
|---|---|
| `app/build.gradle.kts` | Version 3.0.0 (code 5). |
| `data/Phase2Content.kt` | Conversation parser shared with missions; optional `hint` on a reply; `Mission`, `TravelMemory`; `missions`, `memories`. Old conversations parse exactly as before. |
| `data/Phase2Store.kt` | New optional field `missions` (key `missions`). |
| `data/Phase2Rules.kt` | 9 achievements appended at the end. Existing ids and order unchanged. |
| `data/StudyContent.kt` | `travelReadings`; `reading(id)` also finds them. `readings` is unchanged. |
| `ui/ConversationScreens.kt` | Optional parameters (name label, hints, extra closing content). Existing callers unchanged. |
| `ui/JourneyScreens.kt` | Destination screen extras, map polish, memory text in celebrations. `isOpen` is now `internal`. |
| `ui/Phase2Menus.kt`, `ui/StudyScreens.kt`, `ui/Phase2Common.kt` | Routes and menu items, reading reward, season scene names. |
| `res/font/sakura_jp.otf` | Rebuilt for the new text. |

## New files
`data/TravelRules.kt`, `ui/TravelScreens.kt`, `test/.../Phase3Test.kt`, assets `missions.tsv`, `travel_reading.tsv`, `memories.tsv`.

## Not changed
JLPT progression, the placement test and its unlocking, Phase 1 progress format, the Tester Edition unlock logic, permissions (still no internet), dependencies (none added).

# Version 2.5.0: Phase 2.5, Stage 1 (N5 + N4 depth and smart learning)

Stage 1 of the "Ultimate Learning Expansion". Everything is **added**; nothing was removed or redesigned,
and no existing save key was renamed. N3, N2 and N1 are NOT expanded yet: they stay clearly marked as previews
(later stages).

## New content
- **Grammar:** 33 new lessons (8 N5, 25 N4), each with explanation, examples (kana, romaji, English) and quiz questions with explanations. N4 now has 32 lessons.
- **N4 vocabulary:** 90 words in 5 topics (verbs, adjectives, home and town, work and study, health and travel), each with an example sentence.
- **N4 kanji:** 36 new kanji (sets 8 to 10) with readings, example words, sentences and stroke order.
- **Reading practice:** 10 short texts (5 N5, 5 N4) with kana, romaji and English help and comprehension questions.
- **Listening practice:** 12 dialogues (6 N5, 6 N4). The transcript is hidden until you ask. All dialogue audio is the synthetic voice.
- **Daily Japanese:** 33 more phrases and 20 more cultural facts, plus two bonus challenges (a rotating conversation and a listening dialogue). The six original daily activities and their bonus are unchanged.

## New features
1. **Smart study hub:** today's plan, weak-topic detection, personalised revision session, mastery per topic and level (the progress dashboard).
2. **Mock exams (N5, N4):** timed, four parts (vocabulary and kanji, grammar, reading, listening), per-part scores, saved history. Practice pass mark only, not official JLPT scoring.
3. **Study reminder:** optional daily local notification (no internet). Skipped when you already studied that day.
4. **Offline resources screen:** what is bundled, voice status, imported recordings.
5. **Recorded vs synthetic labels** (🎙 / 🤖) on play buttons and audio lists; slow playback only for the synthetic voice.
7. **Placement test unlocks (requested by the owner):** in the Normal Edition the recommended level and all earlier levels open; higher levels keep the normal 70% rule. Uses the same saved "latched levels" list, so it only ever adds access and is saved locally. The Tester Edition stays fully open.
6. **Audio packs:** import notice about usage rights; LICENSE / README / CREDITS text files inside an imported ZIP are kept and shown.

## Bugs fixed during the code review (before adding features)
- Audio import: file names from macOS ZIPs (decomposed dakuten) did not match; now normalised.
- Audio player was not released when playback failed, and the library version was not bumped if an import failed half-way.
- Starting the synthetic voice did not stop it when a recording played.
- Typing practice: pressing Done on the keyboard skipped XP and counters.
- Handwriting screen: removed a state write inside the draw scope.
- Several label fixes (placement test length, review box text, conversation auto-scroll).

## Modified existing files
| File | Change |
|---|---|
| `app/build.gradle.kts` | Version 2.5.0 (code 4). |
| `AndroidManifest.xml` | `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED` and two receivers, for the optional reminder. Still no internet permission. |
| `data/Content.kt` | Also reads the new `*_plus.tsv` files; `plusLessonIds`. |
| `data/Course.kt` | N4 vocabulary topics (`n4-` prefix) become N4 lessons; unlock latch. |
| `data/Phase2Store.kt` | New optional fields (`latched`, `study`, `mocks`). See MIGRATION.md. |
| `data/Phase2Content.kt` | Daily phrases and facts also read `daily_plus.tsv`. |
| `data/Quiz.kt` | `Exercise.Choice` got an optional `audio` field (default empty). |
| `audio/Speaker.kt`, `audio/AudioLibrary.kt` | Recorded/synthetic check, line-by-line speech, pack info files, NFC file names. |
| `ui/Components.kt`, `ui/PracticeScreens.kt`, `ui/AudioScreens.kt`, `ui/DailyScreen.kt`, `ui/LearnScreens.kt`, `ui/Phase2Menus.kt`, `ui/Phase2Common.kt` | Labels, audio above a question, new menu items and routes, bonus challenges. |
| `MainActivity.kt` | `AppServices.study`; unlock latch wiring. |
| `test/.../LogicTest.kt` | One count changed: topics 10 to 15 (new N4 topics). No test removed or weakened. |

## New files
`data/StudyContent.kt, SmartStudy.kt, MockExam.kt, ReminderTime.kt`, `reminder/Reminders.kt`,
`ui/StudyScreens.kt, SmartStudyScreens.kt, ResourcesScreens.kt`, `test/.../Phase25Test.kt`, assets
`grammar_plus.tsv, vocab_plus.tsv, kanji_plus.tsv, strokes_plus.tsv, reading.tsv, listening.tsv, daily_plus.tsv`.

# Version 2.0.0: Phase 2, Japan Adventure expansion

Everything below is **added**. No Phase 1 screen was redesigned, no progress format was changed,
and no existing feature was removed. Phase 2 saves its own data in a separate file
(`sakura_phase2`), so existing XP, streaks, lessons and review history are untouched.

## New features
1. **Japan Journey** (8 destinations, challenges, stamps, unlock chain) and its destination screens.
2. **Explorer map** with locked/open/completed places, travel route and exploration points.
3. **Conversation simulator**: 24 offline scripts (8 situations × beginner/advanced + 8 destination talks).
4. **Handwriting recognition** (template matching against bundled stroke data; limits in the README).
5. **Sakura-chan mascot** with settings.
6. **Smart flashcards** (spaced repetition, both directions, bookmarks).
7. **Typing practice** (romaji to kana, five modes).
8. **Offline audio** library (synthetic voice, optional import of your own recordings).
9. **Seasonal themes** (spring, summer, autumn, winter) in the existing theme list. Osaka, Nara, Hokkaido and Okinawa artwork is used on the Journey screens.
10. **Daily Japanese** (six activities, saved per day).
11. **Grammar practice** (particles, building, verbs, adjectives, questions, negatives, tenses, politeness).
12. **Mistake notebook, bookmarks, learning calendar, placement test, custom daily goal, 19 new achievements, statistics.**

Tester Edition: Journey destinations are all open (`BuildConfig.ALL_UNLOCKED`); every other
Tester behaviour from 1.1.0 is unchanged.

## Modified existing files
| File | Change |
|---|---|
| `app/build.gradle.kts` | Version 2.0.0 (code 3). Nothing else. |
| `MainActivity.kt` | `AppServices` gained `p2`, `more`, `exercises`, `audio`; they are created in `onCreate`; audio is released in `onDestroy`. |
| `audio/Speaker.kt` | New optional hook so an imported recording can play instead of the synthetic voice. The original speech code moved unchanged into `speakSynthetic`. |
| `ui/App.kt` | Unknown routes are offered to the Phase 2 router before falling back to Home. |
| `ui/HomeScreen.kt` | Mascot card and a "Today's adventure" card under the banner. |
| `ui/LearnScreens.kt` | A "Japan adventure" section appended to the Learn menu. |
| `ui/PracticeScreens.kt` | `ChoiceView`, `TypingView`, `OrderingView` made `internal` (reused); a "More ways to practise" section appended. |
| `ui/ProfileScreen.kt` | Phase 2 tool entries before Settings; Reset also clears Phase 2 progress (mascot settings and bookmarks are kept); credits line. |
| `ui/Scenery.kt` | Four seasonal entries appended to the theme list. |
| `res/font/sakura_jp.otf` | Rebuilt as a superset so new kanji display. |
| `README.md`, `CHANGES.md` | Updated. |
| `.github/workflows/build-apk.yml` | Unchanged (already builds both editions and runs tests). |

## New files
- Data and logic: `data/Phase2Content.kt`, `Phase2Store.kt`, `Phase2Rules.kt`, `Phase2Exercises.kt`, `Romaji.kt`, `Recognizer.kt`; `audio/AudioLibrary.kt`.
- Screens: `ui/JourneyScreens.kt`, `ConversationScreens.kt`, `DailyScreen.kt`, `GrammarPracticeScreens.kt`, `HandwritingScreen.kt`, `KeyboardScreen.kt`, `SmartFlashcards.kt`, `AudioScreens.kt`, `ToolsScreens.kt`, `Mascot.kt`, `Phase2Common.kt`, `Phase2Menus.kt`.
- Content: `assets/conversations.tsv`, `journey.tsv`, `daily.tsv`, `practice.tsv`, `verbs.tsv`, `japan_map.txt`.
- Art: `res/drawable/scene_{spring,summer,autumn,winter,osaka,nara,hokkaido,okinawa}.xml`.
- Tests: `app/src/test/.../Phase2Test.kt`. Licence note: `licenses/NaturalEarth.txt`.

## Left untouched
All Phase 1 lesson content, the progress save format and `ProgressStore`, `Rules` (XP, streaks, spaced repetition), `QuizFactory`, `Course` and the unlock rules, stroke animation and tracing, dictionary, light/dark theme, bottom navigation, the 10 existing scenery drawables (byte-identical), both app IDs, names and icons.

## Known limits and not-yet-verified
- **Not compiled by the author.** Verified only by careful reading, an independent review pass and unit tests that run in GitHub Actions.
- (Changed in 2.5.0, see above) The placement test now opens the recommended level.
- No native-speaker audio is bundled.
- Handwriting recognition is limited to the app's own 265 characters and typical stroke counts.


# Earlier: Version 1.1.0: scenery themes, lesson navigation, Tester Edition

## Added
- **Scenery themes** (Profile → Settings → Scenery theme): sakura trees, Mount Fuji, traditional
  street, Kyoto temples and shrines, Japanese garden, torii gate, traditional houses, Tokyo at
  night, countryside, bamboo forest. They change the Home banner and add a soft background.
  "Classic Sakura" is the default and looks as before.
- **Previous / Next** bar with "Character 1 of 46" on hiragana, katakana and kanji pages.
- **Start learning / Continue** button on each kana chart and kanji set. The last character
  viewed is saved for each lesson. Finish clears it.
- **Tester Edition**: a second app with its own ID, name, icon and saved data.

## Changed in existing files
| File | Change |
|---|---|
| `app/build.gradle.kts` | `normal` and `unlocked` flavours; version 1.1.0 (code 2) |
| `.github/workflows/build-apk.yml` | Builds and uploads two APKs; new artifact names |
| `MainActivity.kt` | Creates the new bookmark/theme store; passes the unlock flag |
| `data/Course.kt` | Optional "unlock everything" flag |
| `ui/App.kt` | Draws the chosen background; new theme screen route |
| `ui/Components.kt` | `Page` accepts an optional pinned bottom bar |
| `ui/HomeScreen.kt` | Banner follows the chosen theme |
| `ui/LearnScreens.kt` | Previous/Next and Start/Continue added |
| `ui/PracticeScreens.kt` | Mistake review is never greyed out in the Tester Edition |
| `ui/ProfileScreen.kt` | Theme setting; "Reset all progress" also clears bookmarks |
| `LogicTest.kt`, `README.md` | New test and updated instructions |

## Left untouched
Lesson content (`assets/`), the progress save format, XP, streaks, daily goal, achievements,
quizzes, flashcards, typing, listening, stroke animation, writing practice, audio, dictionary,
light/dark mode, the bottom navigation, the Normal Edition's app ID and icon.

## New files
`data/ExtrasStore.kt`, `ui/Scenery.kt`, `ui/LessonNav.kt`, `res/drawable/scene_*.xml`,
`app/src/unlocked/res/`.
