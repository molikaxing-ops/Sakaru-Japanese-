# Data and migration notes (2.0.0 to 3.0.0)

There is **no database migration**. The app stores progress in SharedPreferences, and the update only adds data.

| Store | Change |
|---|---|
| `sakura_progress` (XP, streak, lessons, review items) | **Unchanged.** Same keys, same format. |
| `sakura_extras` | **Unchanged.** |
| `sakura_phase2` | Three optional keys are added when first used: `latched` (levels you have already unlocked), `study` (best reading/listening scores), `mocks` (mock exam results). Missing keys load as empty, so an old save opens normally. |
| `sakura_reminder` | **New** small file for the reminder (on/off, time). |
| `files/audio`, `files/audio_info` | Imported recordings (existing) and the licence/credit texts of packs (new). |

**Level unlock.** Version 2.5 adds lessons to N5, which lowers the completion percentage of a level.
On first start the app records which levels you had already earned (the `latched` key) so an update can
never lock a level again. A passed placement test adds the recommended level and the earlier ones to the same list (it never removes anything). A reset of progress clears it.

**Item ids.** Reading and listening answers use ids starting with `p2`, which the review schedule ignores,
so they cannot disturb existing spaced-repetition data. New N4 words, kanji and grammar use the normal ids.

**Downgrade.** Installing 2.0.0 over 2.5.0 is not supported by Android (lower version code). The extra keys are ignored by 2.0.0.


## Version 3.0.0 (Phase 3)

Again **no database migration** and nothing is rewritten.

| Store | Change |
|---|---|
| `sakura_progress`, `sakura_extras`, `sakura_reminder` | **Unchanged.** |
| `sakura_phase2` | One optional key is added when you first finish a mission: `missions` (mission id to best stars, 1 to 3). A save without it loads as "no missions done". Nothing else changes. |

**Travel memories are not saved.** They are calculated from data that already exists (visited places, passed challenges, mission stars, best reading score), so there is nothing to migrate and nothing to lose. Players who finished destinations before 3.0 will see the matching memories already collected.

**Destination readings** save their best score in the existing `study` map under `r:t-<destination>`.

**Badges.** Nine new ones are appended. The mascot may celebrate one the first time you open the app after updating if you already qualify (for example "Memory keeper"). Existing badges are unchanged.

**Reset progress** (existing button) also clears missions, because it already clears everything in `sakura_phase2` except the mascot settings and bookmarks.

**Downgrade** to 2.5.0 is not supported by Android (lower version code); the extra key would simply be ignored.
