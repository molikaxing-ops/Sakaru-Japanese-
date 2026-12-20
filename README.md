# Sakura Japanese 🌸

An offline Android app for learning Japanese from zero. Kotlin, Jetpack Compose, Material 3.
No login, no ads, no network permission.

> **Build status (version 2.0.0, Phase 2):** the Phase 1 / 1.1.0 code is known to compile (the
> `normalDebug` build was made in Android Studio). The **Phase 2 code has not been compiled by
> its author**, who had no access to Google's Android repositories. It was reviewed line by line,
> and its logic is covered by unit tests that GitHub Actions runs, but the first real compile
> happens in Android Studio or GitHub Actions, so a fix may be needed. If the build fails, copy the
> error lines (they start with `e:`).

## Get an APK with GitHub (no Android Studio needed)

1. Create a new repository on GitHub.
2. Upload the **contents** of this folder, so `settings.gradle.kts` is at the top level.
   Make sure the hidden `.github` folder is included. With git:
   ```
   git init && git add . && git commit -m "Sakura Japanese"
   git branch -M main
   git remote add origin https://github.com/YOUR-NAME/YOUR-REPO.git
   git push -u origin main
   ```
3. Open the **Actions** tab, click the newest **Build debug APKs** run and wait for it to finish.
   If it did not start, choose the workflow on the left and press **Run workflow**.
4. Scroll to **Artifacts** at the bottom of the run page (you must be signed in to GitHub):
   - **Sakura-Japanese-Normal-APK** → `app-normal-debug.apk`
   - **Sakura-Japanese-Tester-APK** → `app-unlocked-debug.apk`
5. Each download is a ZIP. Unzip it on your phone and open the APK
   (allow "install unknown apps" when asked).

If the run fails, copy the error lines (they start with `e:`) to get them fixed.

**Already have the old repository?** Upload these files over the old ones, including
`.github/workflows/build-apk.yml`.

## Two editions

| | Normal | Tester |
|---|---|---|
| App name | Sakura Japanese | Sakura Japanese Tester |
| Application ID | `com.sakura.japanese` | `com.sakura.japanese.tester` |
| Levels N4–N1 | Unlock at 70% of the level before | All open |
| Saved progress | Its own | Its own |

Both can be installed at the same time.

**Updating an installed copy:** GitHub signs debug APKs with a new key on each runner. Android
may refuse to install a new build over an old one ("App not installed"). Uninstalling the old one
first works but **erases its saved progress**. A fixed signing key prevents this.

## Build in Android Studio

Open this folder in Android Studio (Ladybug or newer), let Gradle sync, pick `normalDebug` or
`unlockedDebug` under **Build Variants**, then press **Run**.

Command line (JDK 17 and Android SDK 35 required):

```
./gradlew assembleNormalDebug assembleUnlockedDebug   # app/build/outputs/apk/{normal,unlocked}/debug/
./gradlew testNormalDebugUnitTest
```

Versions: Gradle 8.11.1, Android Gradle Plugin 8.7.3, Kotlin 2.0.21, Compose BOM 2024.12.01,
minSdk 26 (Android 8.0), targetSdk 35.

## What is in the app

| Area | Content |
|---|---|
| Hiragana / Katakana | Basic, dakuten, handakuten, combinations, modified katakana sounds, 30 foreign words |
| Writing | Animated stroke order and stroke-by-stroke tracing with a rough check |
| Vocabulary | 210 words in 10 topics, each with an example sentence |
| Grammar | 39 lessons: 22 N5, 7 N4, 4 N3, 3 N2, 3 N1 |
| Kanji | 111 characters in 7 sets with readings, example words and a sentence |
| Practice | Multiple choice, character recognition, listening, flashcards, sentence building, typing, daily review, mistake review |
| Dictionary | Course words and kanji plus about 20,000 common JMdict entries |
| Scenery | 14 optional themes (10 scenery + 4 seasons) plus the original look |
| Progress | XP, streaks (one missed day is forgiven), daily goal, badges, statistics |

### Phase 2: Japan Adventure (all optional, added on top of everything above)

| Feature | Where | What it really does |
|---|---|---|
| Japan Journey | Learn → Japan Journey | 8 destinations (Tokyo, Mount Fuji, Kyoto, Nara, Osaka, Hiroshima, Okinawa, Hokkaido). Each has an intro, cultural facts, 6 words, and three challenges (vocabulary, grammar, conversation). Passing all three earns a stamp, XP and opens the next stop. Tester Edition: all open. |
| Explorer map | Learn → Explorer map | Illustrated map drawn from a real Japan outline. Tap places, see locked/open/completed state, a dashed travel route in journey order, and exploration points (5 per first visit, 10 per challenge, 25 per finished destination, 480 in total). |
| Conversation simulator | Learn → Conversations | 8 situations × beginner and advanced, plus one per destination (24 scripts). Japanese, reading, romaji, English; you choose replies; wrong replies are explained and can be retried; mistakes go to the notebook. Fully scripted, so it works offline. |
| Handwriting recognition | Practice → Handwriting | Real template matching against the app's KanjiVG stroke data (hiragana, katakana, 111 kanji, 265 characters in all). Checks stroke count, shape, position and direction, reports stroke-order differences, shows the correct character with the animated stroke order, and lets you retry. Also a "guess my character" mode. See the limits below. |
| Sakura-chan mascot | Home, Profile → Sakura-chan settings | Drawn in code (no images), animated, with daily greetings, encouragement, celebrations for finished destinations and new achievements. Every part can be switched off. |
| Smart flashcards | Practice → Smart flashcards | Uses the same spaced-repetition boxes as the rest of the app. Missed words are picked more often, easy words rarely; Again / Good / Easy ratings; Japanese→English, English→Japanese or mixed; romaji toggle; speech; bookmarks. |
| Typing practice | Practice → Typing practice | Type romaji and see kana appear (hiragana, katakana, vocabulary, sentences, English→Japanese). It does not install or replace any keyboard and changes no system settings. |
| Offline audio | Learn → Offline audio | Kana, every vocabulary topic, phrases, grammar examples and conversation lines. Played with the phone's text-to-speech and labelled 🤖 synthetic. You can import your own ZIP of recordings, which are then used instead and labelled 🎙. |
| Seasonal themes | Profile → Scenery theme | Spring, Summer, Autumn and Winter, added to the existing scenery list. Classic Sakura (pink) and dark mode are unchanged. |
| Daily Japanese | Learn → Daily Japanese | Word, phrase, kanji with stroke order, grammar tip, cultural fact and a 3-question mini quiz. Completion is saved per day on the phone. |
| Grammar practice | Learn / Practice → Grammar practice | Particles, sentence construction, verb conjugation (23 verbs), adjectives (15), question formation, negatives, tenses, polite/casual. Every answer is explained. |
| Mistake notebook, bookmarks, calendar, placement test, daily goal, achievements, statistics | Practice and Profile | As named. The placement test recommends a level and (Normal Edition) **opens it**, with all earlier levels; higher levels open the usual way (70% rule). It never removes or resets progress. |

### Phase 2.5, Stage 1 (N5 and N4 depth, smart learning)
- **N5 and N4 are full courses**: 33 more grammar lessons, 90 N4 words, 36 N4 kanji, 10 reading texts, 12 listening dialogues.
- **Smart study**: today's plan, weak topics, personalised revision, mastery dashboard.
- **Mock exams** for N5 and N4 (timed, four parts, saved results; practice only, not official scoring).
- **Study reminder** (optional, local notification), **Offline resources** screen, 🎙 recorded vs 🤖 synthetic labels, audio-pack licence display.
- N3, N2 and N1 are still previews. See `CHANGES.md`, `MIGRATION.md` and `TESTING.md` (2.5.0 is not yet compiled).

### Phase 3: Japan Journey expansion (version 3.0.0)
- **Travel missions** (Learn → Travel missions): 8 situations (train ticket, ryokan check-in, street food, meeting a local, directions, souvenir shopping, ramen, bus to Mount Fuji). Choose your replies; Japanese, romaji and English are shown; up to 3 stars each; Sakura gives hints.
- **Destination readings**, **travel album** (48 collectible memories), **9 new badges**, seasonal petals / leaves / snow, and a livelier map (clouds, boat, next-stop ring, memory markers).
- Memories and badges are calculated from your progress, so earlier progress counts. Nothing existing was changed or removed. See `CHANGES.md`, `MIGRATION.md` and `TESTING.md` (**3.0.0 has not been compiled or run yet**).

## Honest limits

- **Audio** is the phone's text-to-speech voice, not native-speaker recordings. A Japanese voice
  must be installed (Settings → Text-to-speech). The app offers an install button if it is missing.
  Playback can be wrong for some readings.
- **JLPT:** there is no official syllabus. N5 is the main course but not a guarantee of exam
  coverage. N4 is a starter set. N3, N2 and N1 are short previews.
- **Vocabulary and grammar** were written for this app and have not been reviewed by a native
  speaker. Words and kanji example words were checked to exist in JMdict, and kanji readings
  against KANJIDIC2. Meanings and example sentences were not machine-verified.
- **Writing practice (tracing)** in the lessons compares position, shape and direction approximately.
  It is not handwriting recognition.
- **Handwriting recognition (Phase 2)** is a lightweight offline template matcher, not a neural
  network. It only knows the 265 characters that have stroke data in the app (kana and 111 kanji), it expects the
  usual number of strokes, and it cannot read general or very messy handwriting. Look-alike pairs
  (for example ロ and 口, or ニ and 二) cannot be told apart by shape. In a desk simulation with
  noisy versions of the app's own stroke data it ranked the right character first about 94% of
  the time and in the top three every time; real fingers will be worse than the simulation.
- **Audio** is synthetic text-to-speech unless you import your own recordings. The app ships no
  recordings of native speakers.
- **N3, N2 and N1** remain short previews. The Japan Journey, conversations and grammar texts
  were written for this app and have not been reviewed by a native speaker.
- Reaching conversational fluency needs speaking practice and far more material than one app.

## Testing the two editions

1. Install **Normal** and **Tester** from the two APKs. They have different application IDs, so both
   stay installed and neither touches the other's progress.
2. Tester: Learn → Japan Journey should show all 8 destinations open; N4–N1 should be open; Mistake
   review should not be greyed out.
3. Normal: only Tokyo is open at first. Finish its three challenges to open Mount Fuji.
4. Upgrading from 1.1.0 keeps all progress: Phase 2 saves its data in a separate file
   (`sakura_phase2`) and never touches the Phase 1 save. Install over the old app only if it was
   signed with the same key; otherwise Android refuses (see the warning above).

## Project layout

```
app/src/main/assets/        learning content as tab-separated files (easy to extend)
app/src/main/java/.../data  content loading, progress rules, quiz generation, storage
app/src/main/java/.../audio text-to-speech and the optional recordings import
app/src/main/java/.../ui    Compose screens
app/src/test/               unit tests
```

## Licences of bundled data

- Stroke paths: [KanjiVG](https://kanjivg.tagaini.net/) © Ulrich Apel, CC BY-SA 3.0.
- `dictionary.tsv`: from [JMdict](https://www.edrdg.org/jmdict/j_jmdict.html) © Electronic
  Dictionary Research and Development Group, CC BY-SA 4.0.
- `sakura_jp.otf`: subset of Noto Sans CJK JP, SIL Open Font License 1.1.
- `japan_map.txt`: simplified outline from [Natural Earth](https://www.naturalearthdata.com/),
  public domain.

Keep these credits if you share the app. See `licenses/`.
