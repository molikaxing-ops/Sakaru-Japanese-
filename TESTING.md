# Testing report, version 3.0.0

## Honest status
**The project has NOT been compiled and no test has been run for 3.0.0** (nor for 2.5.0). This environment has no Android SDK and no network, so Gradle cannot run. Version 2.0.0 was built and tested by the owner on a phone; 2.5.0 and 3.0.0 are on top of that baseline and have never been built. Please do not treat this release as verified until you have built it.

## What was done instead
- **Inspection first:** the existing Journey, map, conversation player, mascot, store and rules were read before any edit. Phase 3 was designed around what already existed.
- **Unit tests written (not run):** `Phase3Test.kt`, 12 tests: one mission per destination; every mission step well formed (4 options, exactly 1 correct, a hint, romaji, English, feedback); old conversations unchanged (24, no hints); destination readings (8 texts, 3 questions, not mixed into the general list); 48 memories (6 per destination, unique ids and titles); star and XP rules; memories found from existing progress; **destination unlocking is unchanged by missions** and the Tester Edition still opens everything; badge ids and order (old 19 untouched); badges earned from missions and memories; seasons.
- **Existing tests kept**; none removed or weakened in 3.0.0.
- **Data checks by script:** column counts and structure of the three new files; every reply has one correct option and a hint; Japanese readings checked with a morphological analyser (the only differences were known analyser variants such as 私 and 日本); romaji generated from the kana by the app's own converter; the app font was rebuilt and checked to cover all new text.
- **One independent read-only code review** of all Phase 3 Kotlin against the real definitions. It found no certain compile errors, and one bug (the mission briefing would be skipped on a second visit), which was fixed. A variable name that is a soft keyword was renamed to be safe.
- **Offline:** no new permission, no new dependency, all content is in the APK assets. Nothing in Phase 3 makes a network request.

## What you need to do
Build and run the unit tests: `./gradlew assembleNormalDebug assembleUnlockedDebug testNormalDebugUnitTest testUnlockedDebugUnitTest` (or use the GitHub Actions workflow). If something fails to compile or a test fails, send me the error text and I will fix it.

Then check on a phone (Normal Edition):
1. Learn → Travel missions: only Tokyo's mission is open. Open it; the briefing shows; start; hints work; a wrong reply is explained and the correct one must be chosen; the finish card shows stars, XP and a new memory.
2. Leave and reopen the mission: the briefing shows again; your best stars are remembered. Close the app and reopen: stars and memories are still there.
3. Finish Tokyo's three challenges: Mount Fuji opens, and so does its mission. Tester Edition: all missions open from the start.
4. Destination screen: mission card, reading card, memory strip, Sakura's suggestion. Reading: 80% gives +10 XP once and a memory.
5. Travel album: locked memories say how to find them; found ones play their sentence.
6. Map: clouds drift, a boat sails, a gold ring marks the next stop, markers show memories. Turn off mascot movement in the mascot settings: the map and petals stand still.
7. Turn on airplane mode and repeat a mission: everything still works.
8. Profile → New achievements shows 28 badges.

## Known limits and risks
- Mission and reading texts, hints and explanations were written by an AI and checked against dictionaries, not by a native speaker. Report mistakes. A few wrong options teach by contrast and are meant to be silly (for example eating a passport); tell me if you would rather have only realistic mistakes.
- The voice is the phone's synthetic text-to-speech unless you import your own recordings; the app labels which one plays.
- The spring and autumn scenery drawables are large vector files (about 100 KB). They were already in the app as themes, and Phase 3 now also uses them as banners. If scrolling feels slow on an old phone, tell me and I will swap them for lighter pictures.
- Not tested on a device: saving and loading the new `missions` key, animation smoothness, the mission screen layout on small screens.
