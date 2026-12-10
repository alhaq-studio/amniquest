# AmniQuest: Habit Science Research, UX Audit & Product Redesign Blueprint

**Date:** 2026-12-10  
**Scope:** External behavioral/UX research, read-only codebase UX audit, and prioritized P0/P1/P2 redesign roadmap for AmniQuest.  
**Core Constraints:** Minimalist distraction-free Android launcher, 100% on-device/offline-first privacy, zero telemetry, Material 3 / Jetpack Compose, optional Hard-Lock / Focus Lock enforcement, and zero emojis in UI or code.

---

## Part 1: External Research

### 1.1 User Expectations & Failure Modes in Habit Apps
- **Most commonly sought habits:** Aggregate tracker analyses (e.g., Coach.me) and behavioral self-monitoring literature cluster top user habits into four buckets:
  - **Physical Health & Fitness:** Hydration, exercise/steps, consistent sleep/bedtime, nutrition.
  - **Mindfulness & Well-being:** Meditation/breathwork, daily journaling/gratitude, screen-time boundaries.
  - **Productivity & Learning:** Daily reading, evening planning / MITs, skill practice.
  - **Hygiene & Daily Maintenance:** Flossing, skincare, getting out of bed on the first alarm.
  - Binary, hyper-specific actions (*"read 10 pages"*) consistently outperform vague goals (*"read more"*), and sustainable tracking clusters around **3–5 active habits** rather than 15–20 on day one.
- **Primary abandonment causes (steepest drop-off in weeks 1–3):**
  - **Rigid streaks & all-or-nothing guilt ("What-the-Hell Effect"):** Loss aversion turns long streaks into anxiety; a single missed day resetting progress to zero triggers perceived failure and full app abandonment (Silverman & Barasch, 2023, *Journal of Consumer Research*). In contrast, Lally et al. (2010, *European Journal of Social Psychology*, n=96, 12 weeks) found automaticity takes a median of **66 days** (range 18–254) and *"missing one opportunity to perform the behavior did not materially affect the habit formation process."*
  - **Notification fatigue & alarm dependency:** Stawarz, Cox & Blandford (CHI 2015, review of 115 habit apps + 4-week study) showed that relying on time-based alarms fosters phone-alert dependency rather than true environmental automaticity, while nagging pings cause alert blindness and guilt.
  - **Logging friction ("Chore Paradox") & onboarding overload:** Multi-step logging menus, dense settings walls, upfront permission gauntlets, and blank-page empty states cause day-zero drop-off (Nielsen Norman Group).
- **Retention mechanics that work long-term:** Implementation intentions (*"If [cue], then I will [behavior]"*, Gollwitzer & Sheeran 2006, 94 studies, d = 0.65), event-based routine cues with gradual **reminder fading** (Stawarz et al. CHI 2015), forgiving rolling consistency metrics (e.g., Loop's habit strength score, weekly targets, spatial heatmaps), 1-tap home-surface logging, and non-judgmental cue recalibration after lapses.

### 1.2 Case Study: Atoms & Top Minimalist Habit / Launcher Apps
- **Atoms (James Clear's official *Atomic Habits* app, built with MetaLab/Tiny):**
  - **Identity-first framing:** Creation anchors actions to identity (*"I will [behavior] at [time] in [location] so that I can become [identity]"*).
  - **Four Laws operationalized:** *Obvious* (time/location cue + habit stacking), *Attractive* (calm aesthetic + short daily lessons), *Easy* (constrains initial active habits + guided 2-Minute Rule scaling), *Satisfying* (tactile press-and-hold circular "atom" fill animation).
  - **Consistency philosophy:** Emphasizes *"Never Miss Twice"* and intentional skipping over brittle streak resets.
  - **Main criticism:** Subscription paywall (Atoms Pro) after free-tier limits drew user pushback — a clear differentiator for AmniQuest's open-source, offline-first core.
  - *[UNVERIFIED DIRECTLY: exact current bottom-tab labels/order and pixel-level layout in the latest live Android/iOS builds, as live app inspection was not performed.]*
- **Minimalist Android launchers:**
  - **Niagara Launcher:** Single vertical favorites list, edge-hugging "Wave Alphabet" for one-handed thumb reach, top calendar/widget stack.
  - **Olauncher:** Text-only, zero-icon home screen with clock, screen-time indicator, lower-screen text links, swipe-up searchable drawer.
  - **Before Launcher:** Lower-anchored text favorites + notification filter batching non-essential alerts.
  - **Minimalist Phone & Indistractable Launcher:** Monochrome text lists, intentional launch-delay friction (15s pause before distracting apps), and daily tasks directly on the home surface.
- **Minimalist habit trackers:**
  - **Loop Habit Tracker (FOSS):** Single-tap toggles, clean empty-state CTA, exponential-decay "Habit Score" (1 missed day after 50 does not reset to zero).
  - **HabitKit:** Spatial heatmap tile grids (missed days are blank tiles, not zeroed counters), animated tile-fill feedback.
  - **Streaks:** Strict 6-habit cap, bold iconography, rapid haptic + color-fill feedback (high accountability, higher streak anxiety).

### 1.3 Behavioral Science, Neuroscience & Classic Habit Frameworks
- **Classic frameworks:**
  - *Atomic Habits* (James Clear): Identity votes + 4 Laws mapped to Cue -> Craving -> Response -> Reward.
  - *Tiny Habits* (BJ Fogg): B = MAP (Motivation, Ability, Prompt); design for high Ability (tiny actions) + reliable Anchor Prompts + immediate emotional self-celebration (**"Shine"**).
  - *The Power of Habit* (Charles Duhigg): Cue -> Routine -> Reward loop grounded in MIT's Ann Graybiel basal ganglia chunking research; keep cue and reward, swap routine.
  - *Indistractable* (Nir Eyal): Traction vs. Distraction; master internal triggers (10-minute rule), timebox traction, hack back external triggers, and use Effort/Identity/Price Pacts as a final layer.
- **Peer-reviewed neuroscience & cognitive mechanisms:**
  - **Implementation Intentions:** Gollwitzer & Sheeran (2006), *Adv. Exp. Soc. Psychol.* 38:69–119 (94 studies): d = 0.65 goal attainment, d = 0.61 action initiation.
  - **Automaticity Curve:** Lally et al. (2010), *Eur. J. Soc. Psychol.*: median 66 days; single misses do not derail automaticity.
  - **Dopamine Reward Prediction Error (RPE):** Schultz (1998 *Nat. Neurosci.*; 2007 *Trends Neurosci.*; 2015 *Physiol. Rev.*; 2016 *Dialogues Clin. Neurosci.*): dopamine encodes RPE driving corticostriatal plasticity (associative -> dorsolateral striatum); predictable mechanical points lose RPE over time.
  - **Intrinsic vs. Extrinsic Motivation:** Deci, Koestner & Ryan (1999), *Psychol. Bull.* 125(6):627–668 (128 experiments): expected tangible rewards undermine intrinsic motivation (overjustification), whereas positive informational feedback enhances competence and autonomy.
  - **Context-Dependent Memory & Friction:** Wood & Runger (2016), *Annu. Rev. Psychol.*: habits are associative context-response links; increase friction/remove cues for distractions (minimalist launcher), minimize friction for desired habits.
  - **Streak-Loss Aversion:** Silverman & Barasch (2023), *J. Consum. Res.*: intact streaks motivate via loss aversion, but broken streaks trigger sharp collapse ("What-the-Hell" effect, Herman & Mack 1975) unless buffered by grace/repair mechanics.

### 1.4 Islamic Psychology, Spirituality & Neurobiology-Aligned Habit Formation
- **Niyyah (Intention Priming) & Ikhlas (Sincerity):** *Sahih al-Bukhari* 1 (*"Actions are judged by intentions..."*). Anchors habits to transcendent intrinsic motivation (aligning with Self-Determination Theory) rather than fragile extrinsic coin/XP loops.
- **Tadrij (Gradualism) & Consistency in Small Deeds:** *Sahih al-Bukhari* 6464–6465; *Sahih Muslim* 782 (*"The most beloved deeds to Allah are the most regular and constant even if they are small"*). Directly parallels BJ Fogg's Tiny Habits and Lally et al. (2010).
- **Salah-Anchored Habit Stacking (Circadian Zeitgebers):** *Quran* 4:103 (*kitaban mawquta*). Sleep/chronobiology reviews (e.g., BaHammam et al., PubMed/PMC) note the 5 solar-bound prayers act as fixed daily zeitgebers aligned with light-dark transitions — ideal non-negotiable anchors for Gollwitzer "If-Then" stacks (*"After Fajr, I will..."*).
- **Muhasabah (Daily Self-Accounting):** *Quran* 59:18. Structured metacognitive auditing of daily friction and intention drift without rumination.
- **Tawbah (Rapid Reset Without Despair):** *Quran* 39:53 (*"Do not despair of the mercy of Allah"*); *Sahih Muslim* 2749. *(Note: the Tirmidhi narration "All the sons of Adam are sinners..." was cited in secondary sources; exact Tirmidhi numbering was not directly verified on sunnah.com in this pass.)* Distinguishes constructive guilt from toxic shame and directly counters the Abstinence Violation / "What-the-Hell" effect (Silverman & Barasch 2023).
- **Shukr (Gratitude & Positive Affect):** *Quran* 14:7; tripartite model (heart, tongue, limbs). Converges with Emmons & McCullough (2003, *J. Pers. Soc. Psychol.*) showing gratitude journaling increases positive affect and proactive behavior — an authentic counterpart to BJ Fogg's "Shine."
- **Dhikr & Khushu' (Attentional Control & Parasympathetic Down-Regulation):** *Quran* 13:28. Doufesh, Ibrahim, Ismail & Wan Ahmad (2014, *J. Altern. Complement. Med.*, PMID: 24827587, PMCID: PMC4086364, N = 30) measured statistically significant (p < 0.05) increases in occipital/parietal EEG alpha power correlated with parasympathetic HRV (nuHF) and reduced sympathetic LF/HF ratio during Salah.

### 1.5 Mobile UX, Information Architecture & Navigation Best Practices
- **Thumb-zone ergonomics:** Hoober (2013, UXmatters, n > 1,300): 49% one-handed, ~75% thumb-driven; top corners are dead zones. Keep upper screen glanceable (clock/cue/progress) and anchor primary actions (daily quest check-ins, pinned apps, dock) in the lower-middle/bottom thumb zone.
- **Progressive disclosure & smart defaults (NN/g):** Hide advanced sliders/rules behind expandable sections; ship strong defaults; break setup into focused micro-steps with starter presets.
- **MD3 navigation & deep links:** Reserve modal dialogs for high-stakes/blocking decisions; use bottom sheets or dedicated routes for lists/creation. Notification deep links must synthesize a proper back stack (Android Principles of Navigation) so Back returns to `HomeScreen` cleanly instead of stranding or exiting.

---

## Part 2: AmniQuest Codebase & UX Audit (Read-Only)

### 2.1 Shell, Navigation, Launcher Home & Design System
- **Notification Deep-Link Bugs (Critical):**
  - **Warm launch dropped:** `MainActivity` is `launchMode="singleTask"` (`AndroidManifest.xml:78`). In `MainActivity.kt:445-456`, `onNewIntent` never reads `intent.getStringExtra("quest_id")` or navigates `navController` — tapping a quest reminder while the launcher is running does nothing.
  - **Cold launch broken back stack:** `MainActivity.kt:126-231` sets `startDestination = "${RootRoute.ViewQuest.route}${questId}"`, omitting `HomeScreen` from the back stack so Back exits the activity.
- **Dialog-Heavy Architecture & Competing Back Handlers:**
  - `HomeScreen.kt:251-298` stacks 4 local boolean dialogs (`DonationsDialog`, `SelectAppsDialog`, `LauncherDialog`, `HomeStudioDialog`) with a manual `BackHandler` competing with `LauncherDialog`'s nested `NavHost` (`dismissOnBackPress = true`, `LauncherDialogRoutes.kt:8-18`).
  - `WidgetManagementScreen` (`WidgetScreen.kt:79-100`) and `DocumentViewerScreen` (`ShowTutorial.kt:33-48`) use local booleans instead of nav routes. Side-panel `navigate(...)` calls in `HomeScreen.kt:180-200` omit `launchSingleTop = true`.
- **Home Ergonomics, Hidden Settings & Reactivity Gaps:**
  - **Silent 4-quest cap & stale state:** `HomeScreenViewModel.kt:156-184` uses one-shot `questRepository.getAllQuests().first()` (with a `LaunchedEffect(Unit)` workaround in `HomeScreen.kt:244-248`) and truncates `merged.take(4)` without exposing remaining count.
  - **No inline completion:** Completing a top-4 `SWIFT_MARK` quest takes **2+ taps** (3+ for quest #5+ via `AllQuestsDialog`).
  - **Buried Settings:** `SettingsScreen` is **unreachable directly from `HomeScreen`** (requires swipe-up to `AppList` -> pen icon -> bottom sheet button, or swipe-left to `WidgetScreen` -> gear icon).
  - **Touch-target & layout issues:** Bottom-left side-panel icons are `35.dp` at `alpha = 0.5f` with no labels (`HomeScreen.kt:576-619`); Home quest rows and `AllQuestsDialog` footer buttons (`40.dp`) / edit-stats icon (`36.dp`, misleadingly using `Icons.Default.Edit` to open `QuestStats`) fall below `48.dp`; the non-scrollable top `Column` can collide vertically with bottom-anchored shortcuts/side-panel.
  - **Low `AmniDesignSystem.kt` adoption:** Used in `CustomizeScreen.kt`, absent in `HomeScreen.kt`, `AllQuestsDialog.kt`, `AppList.kt`, `WidgetScreen.kt`, and onboarding. Missing `AmniSemanticColors`, spacing tokens, `AmniIconButton`, `AmniEmptyState`, `AmniBottomSheet`, `AmniListItem`, `AmniTextField`; `Theme.kt:34` has an unused `dynamicColor` parameter.

### 2.2 Onboarding & Permissions Flow
- **11 mandatory gates (~16–22+ taps + 4 OS permission trips):** Duplicate `terms/isAccepted` check (`OnboardActivity.kt:62-79` and `OnboardingScreen.kt:50-53, 169-190`) + 10-page locked `HorizontalPager` (`userScrollEnabled = false`, `OnBoarderView.kt:136`). Zero quests are created during onboarding, landing users on an empty Home screen (and `AllQuestsDialog`'s `EmptyQuestState` misleadingly says *"You're all caught up! Check back tomorrow."*).
- **Android 13+ permanent soft-lock:** All 4 permission pages hard-block `Next` with no `"Skip for now"`. Denying `POST_NOTIFICATIONS` twice on `NotificationPerm` (`OnboardingScreen.kt:120-130`) permanently traps the user.
- **Inconsistent CTAs, legacy branding & bugs:** `OverlayScreenPerm.kt:70` and `NotificationPerm.kt:81` hide their Grant buttons during onboarding (forcing a confusing double-Next), while `ScheduleExactAlarmPerm.kt:80` always shows it. `LoginScreen.kt:92` and `SignUpScreen.kt:102` still show `"Quest Phone"`. `UsageAccessPerm.kt:31` uses fear copy (*"Your Phone is Eating Your Life"*), `CalculateLifeStats.kt:67-85, 114` hardcodes `age = 18 / lifeExpectancy = 72` and vibrates on every spring animation frame, and Page 10 (`ShowSocialsScreen`) asks for donations/follows before the user has created a single quest.

### 2.3 Add Quests & Template Setup Flow
- **Skewed taxonomy & flat list:** `app/src/main/assets/templates/all.json` has 44 templates across 8 alphabetically sorted categories with 23/44 (52.3%) in `Faith & Reflection` and only 1 in `Household`. `isFeatured` (10 items) sorts first in `TemplatesViewModel.kt:107` but renders no section header or badge in `SelectFromTemplates.kt`.
- **Setup cognitive load & bugs:** `SetupTemplate.kt` mixes a deprecated `ClickableText` mad-libs pledge (`lines 580-675`), Axis A verification card, and an always-expanded Axis B Locking & Progression wall-of-sliders (`lines 359-504`), plus a redundant `SaveConfirmationDialog` (`lines 560-576, 844-902`) making zero-edit template addition take 4 taps (10–14+ with edits).
- **Hostile copy & hidden affordances:** `CommonSetBaseQuest.kt:86-88` contains guilt-tripping text (*"Fake a quest if you want... reminding you you're a fraud"*); `SetIntegration.kt:111-115, 141-144` hides verification docs behind an undiscoverable `onLongClick`; `SelectFromTemplates.kt:87` vs `105` shadows `showLoginRequiredDialog`.

### 2.4 Quest Execution, Tracking & Stats
- **Execution UX & DeepFocus bugs:**
  - `SwiftMarkQuestView`, `WritingReflectionQuestView`, and `DeepFocusQuestView` have no top-bar Back button.
  - `SwiftMarkQuestView.kt:71, 131` and `WritingReflectionQuestView.kt:120, 185` apply `TextDecoration.LineThrough` and hide the Complete button when `!isInTimeRange` (not just when completed), with no explanation.
  - `DeepFocusQuestView.kt:259` traps the user via empty `BackHandler(isQuestRunning) {}` with no pause/cancel escape. `startTimeKey`/`pausedElapsedKey` (`lines 99-100, 156-159`) are computed at construction time when `questKey == ""`, leaking timer prefs, and `questKey` (`line 198`) uses `title` instead of `id`.
  - **Reflection history is invisible:** `WritingReflectionQuestView.kt:75-86` saves to `SharedPreferences("local_reflections")`, which is read nowhere else in the app — past entries vanish from view once the date changes.
- **Severe Stats & HeatMap bugs:**
  - **Longest Streak capped at 1 (`BaseQuestStatsView.kt:1087-1118`):** An inner `while (currentDate <= endDate)` loop (`lines 1112-1114`) skips past `endDate` on iteration 1, making Longest Streak impossible to exceed 1 day.
  - **Brittle Current Streak (`BaseQuestStatsView.kt:1058-1083`):** Immediately breaks if `today` is not yet done (showing `"No active streak"` every morning for a 30-day streak) and risks an infinite loop if `questDays` is empty. `weeklyAverage` (`lines 1120-1130`) ignores zero-completion weeks.
  - **Punitive Edit/Delete gates (`BaseQuestStatsView.kt:342-368, 714-767, 1007-1055`):** Editing/deleting quests requires consumable shop items (`QUEST_EDITOR`/`QUEST_DELETER`); `UseItemDialog` (`line 1029`) hardcodes `"to edit this quest"` even for deletion; `deleteQuest()` (`line 246`) looks up by `title` instead of `id`.
  - **HeatMapChart bugs (`HeatMapChart.kt`):** Forces `endDate` to Jan 1 of next year (`lines 122-135`), groups `monthLabelsData` by `it.month` ignoring year (`lines 161-166`), uses one-shot `.first()` in `HeatMapChartVM` (`lines 81-102`), and renders `"null"` in `QuestTooltip` (`line 387`) for deleted quests.

### 2.5 Per-Quest Reminders
- **Critical reliability bugs:**
  - `BootReceiver` (`core/utils/receiver/BootReceiver.kt`) is **not registered** in `AndroidManifest.xml` and `RECEIVE_BOOT_COMPLETED` is **missing** — device reboots wipe all alarms.
  - `ReminderBroadcastReciever.kt:46-63` launches an untracked coroutine without `goAsync()`, uses a hardcoded PendingIntent request code `4693` (`line 89`, so multiple reminders overwrite each other), sets `.setAutoCancel(false)` (`line 106`), and uses placeholder `ic_launcher_foreground` (`line 97`).
  - `NotificationScheduler.kt:157-209` nests `cancelReminder()` and `rescheduleAllReminders()` as unreachable local functions inside `scheduleReminder()`, and `reloadAllReminders()` (`lines 219-255`) force-unwraps `questRepository!!` without cancelling destroyed quests.
- **Scheduling & tone flaws (`GenerateQuestReminder.kt`):**
  - Ignores `startMinuteOfDay`, `endMinuteOfDay`, and `dailyWindowShiftMinutes` (`lines 57, 115`, hardcoding `MINUTE = 0`); breaks on overnight windows (`22..6`); returns early on non-scheduled days (`lines 89-93`) leaving weekly quests unscheduled; swaps title/description inconsistently (`lines 76-77` vs `200-201`).
  - Reminder 1 sends generic hustle quotes (`assets/reminders.csv`); Reminder 2 sends guilt copy (`assets/quest_guilt.txt`), which also **violates the zero-emoji policy** on lines 3, 7, 8, 10, and 12.

---

## Part 3: Concrete Redesign & Prioritized Roadmap

### 3.1 App Layout, Navigation & End-to-End Flows
- **Hub-and-Spoke Minimalist IA:**
  - **Primary Destinations (`MainActivity.kt`):** `HomeScreen` (glanceable upper half: clock/widget/consistency pill + direct 48dp Settings gear; lower-middle: active today quests with 1-tap inline check-off for `SWIFT_MARK` + `"+N more"` pill; bottom thumb dock: `Quests`, `Stats`, `Add`, `Settings` + pinned shortcuts), `ListAllQuest` (tap row -> `ViewQuest`, trailing analytics icon -> `QuestStats/{id}`), `QuestStats/{id}` & Global Stats/Journal History, `StoreScreen` (strictly optional cosmetics), `SettingsScreen` (1 tap from Home).
  - **Bottom Sheets (`AmniBottomSheet`):** Migrate `AllQuestsDialog`, `HomeStudioDialog`, and `SelectAppsDialog` to `ModalBottomSheet`; flatten `LauncherDialog`'s nested `NavHost` and remove the competing `BackHandler`.
  - **Dedicated Routes:** Promote `WidgetManagementScreen` and `DocumentViewerScreen` to nav routes; add `launchSingleTop = true` to Home navigation calls.
  - **Modal Dialogs:** Reserve `AmniDialogSurface` for confirmations, disclosures, and the `UnlockAppDialog` mindful pause (offering an optional 10-second Khushu'/Dhikr breathing pause before opening distracting apps).
- **Onboarding (11 Gates -> 4 Steps, ~5–7 Taps):** (1) Deduplicated Terms + Offline-First Local default (move optional login to `SettingsScreen`), (2) Pick 1 Starter Pack or 1–3 starter quests (eliminating empty-home drop-off), (3) Single optional Permissions checklist with explicit Grant buttons + `"Skip for now"` (just-in-time re-prompting for Hard-Lock/Screen Time), (4) Done / optional Default Launcher.
- **Notification Deep Links:** Handle `quest_id` in `MainActivity.onNewIntent()` via `MutableStateFlow`, keep `startDestination = RootRoute.HomeScreen.route` so cold launches synthesize `HomeScreen -> ViewQuest`, use `questId.hashCode()` for PendingIntent/notification IDs, enable `setAutoCancel(true)`, register `BootReceiver`, and use `goAsync()`.
- **Design System & Progressive Disclosure:** Expand `AmniDesignSystem.kt` (`AmniSemanticColors`, spacing scale, 48dp `AmniIconButton`, `AmniEmptyState`, `AmniBottomSheet`, `AmniListItem`, `AmniTextField`). Replace deprecated `ClickableText` in `SetupTemplate.kt` with scannable form rows, collapse Axis B Locking & Progression under `"Focus Lock & Progression (Optional)"`, remove redundant `SaveConfirmationDialog`, separate out-of-window from completed styling, and add inline BJ Fogg "Shine" completion feedback + `"Return Home"` CTA.

### 3.2 Add Quests Categorization, Layout & Discovery
- **5 Balanced Intent-Ordered Categories:** (1) `Faith & Reflection` (sub-grouped in UI as *Daily Anchors* vs *Weekly & Sunnah*), (2) `Focus & Digital Detox`, (3) `Mind & Learning`, (4) `Body & Health`, (5) `Daily Rhythm & Home`.
- **Starter Packs Carousel (Top of `SelectFromTemplates` & Onboarding):** 1-tap 3-quest bundles (*Daily Islamic Anchor*, *Mindful Morning*, *Deep Work Starter*).
- **Dedicated Featured Section & Upgraded Cards:** Render a `"Recommended to Start"` header for `isFeatured == true`; display **2-Minute Tiny Version**, **Anchor Cue** tag (e.g., `"After Fajr"`), and **Verification Mode / Hard-Lock badges** on `ActivityCard`; add search + verification-mode filter chips.

### 3.3 Quest Tracking Improvements
- **Forgiving Consistency Metrics (`BaseQuestStatsView.kt`):** Fix `calculateLongestStreak`, `calculateCurrentStreak` (don't zero out in the morning), and `weeklyAverage`. Promote **Rolling 30-Day Consistency Score**, a **"Never Miss Twice" 1-Day Grace indicator**, and a **66-Day Automaticity Progress bar** (Lally et al. 2010).
- **Tawbah / Fresh Start Flow:** After 2+ consecutive missed scheduled days, surface a calm recalibration card (*Switch to 2-Min Version*, *Adjust Cue/Window*, or *Resume Today*). Remove `QUEST_EDITOR`/`QUEST_DELETER` shop gates and hostile copy (`CommonSetBaseQuest.kt:86-88`, `quest_guilt.txt`).
- **Local Reflection Journal Viewer:** Surface `local_reflections` entries chronologically inside `BaseQuestStatsView.kt` and a global `"Reflections"` tab with search and local Markdown export; migrate to Room (`ReflectionEntry` / extended `StatsInfo`) so reflections are included in encrypted `BackupManager` snapshots.

### 3.4 Per-Quest Reminder Improvements
- **Cue-Based Implementation-Intention Copy:** Replace `reminders.csv` and `quest_guilt.txt` with `${quest.title}` + `${cueText} -> ${twoMinVersion}` (e.g., *"After Fajr -> Read 3 verses of Quran (2-min start)."*).
- **Minute-Precision & Overnight/Weekly Fixes:** Respect `startMinuteOfDay`, `endMinuteOfDay`, and `dailyWindowShiftMinutes`; handle overnight `end < start` on `startDate.plusDays(1)`; advance weekly quests to the next scheduled `DayOfWeek`; hoist `cancelReminder`/`rescheduleAllReminders` out of `scheduleReminder`.
- **Smart Cadence, Quiet Hours, Fading & Actions:** Support optional *Pre-Window Cue* (-10m), *Anchor Reminder*, and *Gentle Closing Nudge* (-15/30m); add Global Quiet Hours + Morning/Evening digest batching for all-day quests; offer 1-tap **Reminder Fading** after >= 85% consistency over 21 days; add inline `Mark Done` (for `SWIFT_MARK`) and `Snooze 15m` notification actions.

### 3.5 Expanded & Improved Quest Suggestions (12 High-Impact Templates)

| # | Title | Category | Verification Mode (+ Hard-Lock) | 2-Minute Minimum Version | Cue / Habit-Stacking Prompt | Default Window |
|---|-------|----------|---------------------------------|--------------------------|-----------------------------|----------------|
| 1 | Fajr Prayer (Upgrade) | Faith & Reflection | `SWIFT_MARK` (Opt. Hard-Lock: Social/Video) | Make wudu and pray Fajr immediately | "When the Fajr alarm/adhan sounds, I will stand up and make wudu." | 04:30 - 06:15 |
| 2 | Daily Quran Recitation (Upgrade) | Faith & Reflection | `DEEP_FOCUS` or `SWIFT_MARK` (Opt. Hard-Lock: All except Quran app) | Read 3 verses with focus | "After Fajr (or Maghrib), I will open the Mushaf before checking my phone." | 05:30 - 07:00 |
| 3 | Evening Muhasabah & Shukr (New) | Faith & Reflection | `WRITING_REFLECTION` (min 15 words) | Write 1 blessing (Shukr) + 1 small tweak for tomorrow | "After Isha prayer, I will sit quietly for 2 minutes and reflect." | 20:30 - 22:30 |
| 4 | Morning & Evening Adhkar (Upgrade) | Faith & Reflection | `SWIFT_MARK` | Recite Ayat al-Kursi and the 3 Quls | "Right after Fajr and Asr prayers, before leaving my prayer mat." | 05:30 - 08:00 |
| 5 | No-Phone First 30 Minutes (Upgrade) | Focus & Digital Detox | `SWIFT_MARK` + **Hard-Lock Window** (Distracting apps) | Keep phone untouched for the first 10 minutes | "When I silence my morning alarm, I will leave my phone on the desk." | 06:00 - 07:30 |
| 6 | Deep Focus Work / Study Block (Upgrade) | Focus & Digital Detox | `DEEP_FOCUS` (25m) + **Hard-Lock Window** | Sit at desk and work uninterrupted for 2 minutes | "After morning coffee (or Dhuhr), I will start one distraction-free block." | 09:00 - 12:00 |
| 7 | Bedtime Digital Sunset (Upgrade) | Focus & Digital Detox | `SWIFT_MARK` + **Hard-Lock Window** (Social/Video) | Put phone on charger across the room at 22:00 | "When my 22:00 cue fires, I will plug in my phone and wind down." | 22:00 - 06:00 (overnight) |
| 8 | Daily Reading (Upgrade) | Mind & Learning | `SWIFT_MARK` or `AI_SNAP` (open book photo) | Read 2 pages of a beneficial book | "After Maghrib (or before bed), I will pick up my book instead of scrolling." | 19:00 - 22:00 |
| 9 | Evening 3-MIT Tomorrow Plan (New) | Mind & Learning | `WRITING_REFLECTION` (min 10 words) | Write down the #1 priority for tomorrow morning | "When I close my workspace for the day, I will list my top 1-3 tasks." | 18:00 - 21:00 |
| 10 | Morning Hydration (New) | Body & Health | `SWIFT_MARK` or `AI_SNAP` (water glass/bottle) | Drink 1 full glass of water | "Right after waking up (or after Fajr), I will drink a glass of water." | 06:00 - 09:00 |
| 11 | Daily Movement / Brisk Walk (New) | Body & Health | `AI_SNAP` (shoes/outdoors) or `SWIFT_MARK` | Put on shoes and step outside for 2 minutes | "After Asr prayer (or lunch), I will take a 15-minute screen-free walk." | 15:30 - 18:30 |
| 12 | 2-Minute Workspace Reset (New) | Daily Rhythm & Home | `AI_SNAP` (tidy desk) or `SWIFT_MARK` | Clear 3 items off my desk or bed | "Before ending my workday (or after Dhuhr), I will tidy for 2 minutes." | 17:00 - 20:00 |

### 3.6 Prioritized Implementation Roadmap
- **P0 (Critical Bugs, Policy Violations & Quick Wins):**
  - `AndroidManifest.xml`, `BootReceiver.kt`, `ReminderBroadcastReciever.kt`, `MainActivity.kt`, `NotificationScheduler.kt`: Register `BootReceiver` + `RECEIVE_BOOT_COMPLETED`, add `goAsync()`, unique `questId.hashCode()` PendingIntent/notification IDs, `.setAutoCancel(true)`, warm-launch `onNewIntent` deep link + cold-launch back-stack synthesis, hoist nested functions out of `scheduleReminder()`.
  - `BaseQuestStatsView.kt`, `HeatMapChart.kt`, `DeepFocusQuestView.kt`: Fix `calculateLongestStreak`, `calculateCurrentStreak`, `weeklyAverage`, `deleteQuest()` by `id`, `UseItemDialog` copy, `HeatMapChart` `endDate`/`(year, month)`/reactive Flow/`"null"` tooltip, and `DeepFocusQuestView` key-by-`id` + pause/end-early escape.
  - `assets/quest_guilt.txt`, `CommonSetBaseQuest.kt`, `OnboardingScreen.kt`, `CalculateLifeStats.kt`, `LoginScreen.kt`, `SignUpScreen.kt`, `SelectFromTemplates.kt`, `SwiftMarkQuestView.kt`, `WritingReflectionQuestView.kt`: Remove UTF-8 emojis & hostile/guilt copy, fix Android 13+ notification soft-lock & vibration spam, replace `"Quest Phone"` branding, fix shadowed dialog state, stop striking through out-of-window incomplete quests, add top-bar Back buttons.
- **P1 (Core UX, Tracking & Reminder Architecture):**
  - `AmniDesignSystem.kt`, `Theme.kt`, `HomeScreen.kt`, `HomeScreenViewModel.kt`, `AllQuestsDialog.kt`, `LauncherDialog.kt`, `WidgetScreen.kt`, `ShowTutorial.kt`, `ListAllQuests.kt`: Expand design system tokens/primitives, reactive Home quest Flow + `"+N more"`, 1-tap inline `SWIFT_MARK` check-off, 1-tap Settings, non-colliding layout, 48dp targets, `AmniBottomSheet` migration, and route promotion.
  - `OnboardingScreen.kt` / `onboard/subscreens/*`, `SetupTemplate.kt`, `CommonSetBaseQuest.kt`, `SetIntegration.kt`: 4-step onboarding with starter quest seeding; progressive disclosure in Setup; remove redundant `SaveConfirmationDialog`.
  - `BaseQuestStatsView.kt`, `GenerateQuestReminder.kt`, `ReminderData.kt`, `ReminderBroadcastReciever.kt`: Rolling 30-day consistency + 1-day grace, remove shop gates on edit/delete, local Reflection Journal History viewer, minute-precision/overnight/weekly cue-based reminders, Quiet Hours, and `Mark Done`/`Snooze 15m` actions.
- **P2 (Expanded Templates, Starter Packs & Advanced Behavioral Polish):**
  - `all.json` + template JSONs, `TemplatesViewModel.kt`, `SelectFromTemplates.kt`: 5-category rebalance, 12 upgraded/new templates with `twoMinVersion`/`cueText`, Starter Packs carousel, Featured section, search & verification filters.
  - `BaseQuestStatsView.kt`, `SwiftMarkQuestView.kt`, `WritingReflectionQuestView.kt`, `DeepFocusQuestView.kt`, `GenerateQuestReminder.kt`, `UnlockAppDialog`, `StatsInfo.kt`, `BackupManager`: 66-day automaticity bar, Tawbah / Fresh Start recalibration card, inline "Shine" feedback + optional 1-line Niyyah prompt, automatic reminder fading, Khushu'/Dhikr unlock pause, and Room migration for reflections + rich completion metadata in encrypted backups.

---

### Key Verified Sources
- **Behavioral Science & Neuroscience:** Gollwitzer & Sheeran (2006), *Adv. Exp. Soc. Psychol.* 38:69–119; Lally et al. (2010), *Eur. J. Soc. Psychol.*; Schultz (1998, 2007, 2015, 2016), PubMed/NIH; Deci, Koestner & Ryan (1999), *Psychol. Bull.* 125(6):627–668; Wood & Runger (2016), *Annu. Rev. Psychol.*; Silverman & Barasch (2023), *J. Consum. Res.* (Oxford Academic); Emmons & McCullough (2003), *J. Pers. Soc. Psychol.*; Stawarz, Cox & Blandford (CHI 2015, Univ. of Bristol / NIH).
- **Islamic Psychology & Neurophysiology:** *Quran* 4:103, 13:28, 14:7, 39:53, 59:18 (quran.com); *Sahih al-Bukhari* 1, 6464, 6465 (sunnah.com); *Sahih Muslim* 782, 2749; Doufesh et al. (2014), *J. Altern. Complement. Med.*, PMID: 24827587 / PMCID: PMC4086364; BaHammam et al. (PubMed/NIH); Yaqeen Institute (yaqeeninstitute.org).
- **Mobile UX & Benchmarks:** Atoms (James Clear / MetaLab / Tiny case studies & Play/App Store listings); Niagara, Olauncher, Before, Minimalist Phone, Indistractable, Loop Habit Tracker, HabitKit, Streaks; Hoober (2013, UXmatters); Nielsen Norman Group (Progressive Disclosure, Mobile Onboarding, Power of Defaults); Material Design 3 Navigation & Android Principles of Navigation.
