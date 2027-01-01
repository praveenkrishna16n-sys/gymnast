# Gymnast: rules

Status: approved on 31 December 2026 ("Yes, build it") and built the same day. The app is `gymnast.apk`; its code is in `app/`. Published on GitHub on 1 January 2027, as asked. Version 1.1 the same day: the four changes in rule 14c ("Yes, change them") and corrected bodies in rule 12l. Version 1.2 the same day: colour (rule 27) and Motion for the clips (rule 12m). On 1 January 2027: 18 more moves from Get Gymnast Fit (rule 14d) and clips drawn in Blender (rule 12n). The name stays 1.2, as asked; the hidden build number still goes up each time, or the phone refuses the update.
Rules marked **(mine)** are the assistant's choices, not something the user asked for.

## What it is

1. A gym app for gymnastics and calisthenics, covering stretches, mobility and strength.
2. It only uses what the gym has: flat, incline and decline benches, barbells, plates, dumbbells, a squat rack that holds the bar at shoulder height, rope (cable) machine, lat pulldown machine, chest fly machine, dip bars, pull-up bar, floor and wall. "Rope machine" is read as a cable machine with a rope handle, and "recline bench" as a decline bench. **(both readings, and "squat machine" as a rack with a free bar, are mine)**
3. It is an Android app for the user's own phone, with no account and no server. It is shared on GitHub, with the app file under Releases (asked for on 1 January 2027). Any other place needs a separate yes. **(mine)**
4. The training style follows Get Gymnast Fit (Instagram @get.gymnast.fit): stable spine and hollow body first, strength through the full range, small steps toward skills.

## Videos

5. Every exercise shows a video, and so does every step of every skill and strength ladder (asked for on 1 January 2027). Where Get Gymnast Fit has a free video of the drill, that one is used.
6. YouTube videos play in YouTube's own player, starting at the right drill and repeating it. They are never copied or downloaded, and the creator's name and link are shown. This needs internet. Without it, the written steps, timer and log still work.
7. Lat pulldown, rope pushdown and overhead rope extension use wger's clips (free licence CC BY-SA 4.0, author Goulart), kept inside the app and credited.
8. Other gaps (incline, decline and shoulder press, Romanian deadlift, Nordic curl, shins, rope work) use YouTube tutorials from other coaches, listed in plan.json, skills.json and tools/form.txt. The app shows each maker's name, from tools/credits.json.
9. The paid Get Gymnast Fit courses are not copied.

## Muscles

10. Each exercise shows its main muscles, its helping muscles, and one line on why it is there.
11. The week trains all 26 muscle groups in plan.json at least twice, with at least 6 sets a week (4 for small ones). A helping muscle counts as half a set. **(numbers are mine)** `python3 check-plan.py` fails if any muscle falls short.
12. A body map, front and back, shows which muscles were trained in the last 7 days and which are still missing. It is a properly drawn body with all 26 muscle groups as separate shapes (asked for on 31 December 2026). Tapping a muscle shows its sets this week and the exercises that train it. **(tapping is mine)** The drawing is the detailed anatomical body the user picked on 31 December 2026: the Fit Mit With atlas, adapted from Z-Anatomy and BodyParts3D, drawn with muscle-map-svg (CC BY-SA 4.0, credited in the app; if the app is ever shared, the drawing stays under that licence). Feet, the front of the neck and the lower back get simple areas of their own, because the atlas hides them or leaves them blank. **(the last is mine)** `tools/make-body.mjs` prepares the drawing and fails if a muscle has no shape.

12e. Below the map, a list names all 26 muscles with their sets, because serratus and rotator cuff are too small to tap reliably on the drawing. **(mine)**

## Form

12a. Every exercise, mobility drill and stretch has a form page (asked for on 31 December 2026). It opens with one tap from the set screen, the library and the week.
12b. Each page shows a looping clip of the anatomical body doing the move, with the working muscles in blue and the helping ones in light blue, then up to four short steps with breathing, the common mistakes with how to fix them, and where you should feel it. It works without internet; the video of a real person is one more tap. **(the contents are mine; clips instead of photos were asked for on 31 December 2026)**
12c. Wording and positions come from open sources first: Free Exercise DB (steps are public domain), then Get Gymnast Fit's own cues. SOURCES.md lists which source each exercise uses. Free Exercise DB's photos are not cleared for reuse, so they are only looked at, never put in the app. **(mine)**
12d. The set screen shows the clip and one form reminder at a time. The clips are used everywhere an exercise is shown: set, form, skills, library. No stick figures. Small ones in lists are still pictures, because dozens moving at once took 330 MB and a full processor core (1 January 2027). If the phone is set to remove animations, a clip shows its end position and plays on tap. **(the last sentence is mine)**

## Skills

12f. Hard moves have their own section, called Skills, in the bottom bar (asked for on 31 December 2026): L-sit, handstand, pistol squat and front lever. **(adding front lever is mine, because it is already in the week)**
12g. Each skill is a path of 6 or 7 steps in skills.json. A step has a clip, one instruction, and one clear target for moving on. You can open any step, but the app only suggests the next one after you hit the target in two sessions. **(mine)**
12h. Each skill also lists what to have first and five exercises, drills or stretches that build toward it. **(mine)**
12i. The week's skill sets use your current step from this section, so practice there and in the week count together. **(mine)**
12j. Steps come from Get Gymnast Fit's lessons and the r/bodyweightfitness wiki. Five steps come from neither and are marked "mine" in skills.json. **(mine)**
12k. Before the wall handstand, the app asks you to practise stepping out sideways safely. **(the wiki's advice)**
12l. The bodies must move like real ones (asked for on 31 December 2026): hands lie flat on floors, walls and benches, arms are locked straight in hangs, planks and handstands, fingers close around bars, the back and chest muscles stretch to the arm bone, and nothing goes through a floor or wall.
12m. The timing of the clips comes from Motion, the animation library from motion.dev (asked for on 31 December 2026). It runs on the Mac when the clips are drawn, and is not part of the app. A lift takes about 1 second and the way down 1.5; a held stretch breathes gently. **(the tempo is mine)**
12n. The clips are drawn in Blender's light version, 720 x 720, with real light and shadows (asked for on 1 January 2027). The camera starts from the side where the working muscles show best and swings slowly, 15 degrees each way; the end picture is taken from the middle. Blender stays on the Mac and is not part of the app. **(the 15 degrees and the light are mine)**

## The week

13. Six gym days, the user's own split: Chest, Triceps + abs, Back, Biceps + abs, Shoulders, Legs. One rest day. Any day can be opened in any order, and the app warns when the same muscles were trained hard the day before. **(the last sentence is mine)**
14. Every day uses the Russian gymnastics method as Get Gymnast Fit teaches it (YouTube podcast episode 21), in this order:

| Part | Sets | How it should feel |
|---|---|---|
| Warm-up: five mobility drills chosen for the day | 10 minutes **(mine)** | easy, always moving |
| Skill: handstand, L-sit, front lever, planche lean or pistol | 3-4 x 5 slow reps, or 5-second holds | full control, never rushed |
| Heavy lift: one a day | 4 x 4-6, resting 2-3 minutes | effort 7 out of 10, about three reps left |
| Strength: the other bar, dumbbell, cable and lat machine work | 2-3 x 10 | effort 5 out of 10, clean form |
| Conditioning: core, back, hips, feet | 2-3 x 20-25 | hard, still precise |
| Cool-down: three or four stretches for what was trained | 30 seconds a side, about 5 minutes **(mine)** | gentle |

14a. The heavy lifts are flat bench, dips, pull-ups, chin-ups, dumbbell shoulder press and barbell squat, one for each day. This goes beyond the coach's advice; the user agreed to it on 31 December 2026. Anyone who cannot yet do 4 clean dips, pull-ups or chin-ups does an easier step instead. **(the last sentence is mine)**
14b. Handstand is practised on four days, 5-10 minutes each. L-sit, front lever and plank lean are each practised on two days (agreed on 31 December 2026). Biceps day has no pressing, so the front shoulders rest before Shoulders day. **(the last sentence is mine)**
14c. Agreed on 31 December 2026: Chest day has 2 sets on the fly machine after the presses. Shoulders day has 3 sets of pike push-ups after the dumbbell press, and 2 sets of handstand instead of 4. The cable outward rotation is on Back and Shoulders days, not Chest. The back extension to candlestick is a floor move, because the gym has no back extension machine.

14d. More exercises from Get Gymnast Fit were asked for on 1 January 2027: 13 strength and core moves and 5 mobility drills, chosen from his free videos to fit this gym. Every training day now has two versions that take turns: the second, listed under "second" in plan.json, swaps some drills for the new ones. The heavy lift, the skills and the number of sets stay the same, and check-plan.py checks both versions. **(the choice of moves and taking turns are mine)**

15. One long stretching session a week, after Legs, about 25 minutes: pancake, front split, side split, bridge; 2-3 holds of up to 1 minute each. The coach advises against long stretching every day, so other days get moving mobility and short stretches.
15a. The rest day offers an optional 20-minute mobility routine, moving only, no long holds. **(mine)**
15b. The library has 26 mobility drills and 17 stretches, and any of them can be opened on its own at any time, picked by body area. All 16 areas come up on at least two days a week, checked by check-plan.py. **(numbers are mine)**
16. The day opens with one of the coach's short clips where one fits it, so you see the style before you start. **(mine)**

16a. Cardio, twice a week: 30 minutes easy enough to talk, after Biceps day and on the rest day. Brisk walk, jog, cycling or skipping rope. It never comes before the heavy lift or the day before Legs. A third short one is optional: 8 rounds of 30 seconds fast skipping and 60 seconds easy, after Chest day. The app counts minutes toward the World Health Organization's 150 easy or 75 hard minutes a week, and daily walks can be added by hand. **(mine)**

## Getting stronger

17. Skills are ladders of small steps: pull-up to muscle-up, dip, push-up, plank lean to planche, tuck to front lever, L-sit to V-sit, handstand, squat to pistol, pike push-up to wall handstand push-up, pancake, split, bridge.
18. After each exercise you give the effort from 1 to 10. If all reps were clean and it felt at least 2 points easier than planned, the app adds a little weight or moves you up a step. If it felt 2 or more points harder, it offers less weight or a step down. You can always choose a step yourself. **(adding weight when a planned 5 feels like 3 is the coach's rule; the rest is mine)**
19. First use asks for a few tests (hang, pull-ups, dips, push-ups, squat, toe touch) and picks your starting steps. **(mine)**

## Look and feel

24. The design is clean and neat and follows Google's Android guidelines: Material 3, built with Jetpack Compose, Google's own toolkit.
25. From Google's app quality list: buttons at least 48 dp, readable contrast, light and dark looks, screen fills to the edges, works upright and sideways, and an unfinished workout is never lost. **(the choice of points is mine)**
26. One main button per screen, at the bottom where the thumb is. During a set, the numbers can be read from two metres away. **(mine)**
27. The app is colourful (asked for on 31 December 2026). Every training day has its own colour: Chest red, Triceps orange, Back blue, Biceps purple, Shoulders teal, Legs green, rest day pink. The colour follows the day and its moves on every screen, in the 12-week calendar and in the widget; mobility and stretches are pink. A colour never stands alone: the name is always there too. A test fails if text on any of the colours is hard to read. The phone's wallpaper colours can be chosen instead under Settings. **(the colours are mine)**
28. Good-looking features **(the list is mine)**:
   - A rest timer ring that also shows as a live notification on the lock screen, and buzzes when rest is over
   - A front and back body map that fills in as muscles are trained
   - Skill paths: every ladder drawn as a path of steps, with the current one marked
   - A picture of the bar with the right plates on it
   - A 12-week training calendar and personal bests
   - A home screen widget with today's workout
   - Small, quick animations between screens; they switch off when the phone's "remove animations" setting is on

28a. Design wishes of 1 January 2027, and how the app follows them **(the details are mine)**:
   - Visual hierarchy: one big thing per screen, then the main button, then the rest in quieter cards
   - Spacing in steps of 8 (4 inside tight groups), and one type scale: 36, 28, 22, 18, 16, 14, 12
   - Today opens with a hero in the day's colour that reaches all edges, behind the status bar
   - The tab bar is a pane of frosted glass floating over the page; its marker glides from tab to tab
   - Ambient light: a soft glow in the day's colour at the top of every page
   - Switches whose thumb squashes as it moves; bars that overshoot a little and settle
   - The "More" menu grows out of its button
   - The clock and rest buttons are their own progress bars
   - Search in the library unrolls from its button
   - The big body can be tilted with a sideways drag
   - A soft placeholder holds the place of pictures and videos until they are ready
28b. Easier for newcomers (1 January 2027) **(mine)**: setup is three short pages with a "Not sure" way out; Today says how long the workout takes; the app asks for notifications during the first rest, where it can say why, and never over an exercise.

## Safety

20. A "this hurts" button swaps the exercise for an easier one. The app does not diagnose, and says to see a doctor or physio for pain that stays. **(mine)**
21. Nordic curls, bridge, neck work and handstands start at their easiest step for everyone. **(mine)**
22. No set goes to failure: 7 out of 10 at most on the heavy lift, 5 on other weights. The app says to use a spotter or safety bars for barbell bench, and dumbbells when alone. Barbell squats use the rack, with the safety bars set just below the bottom of the squat if it has them; the first sessions use the empty bar. **(mine)**
23. The app works out which plates to put on each side of the bar. It asks once for the bar weight and which plates the gym has. **(mine)**

## Not included unless asked

Food tracking, social features, AI coach, watch app, iPhone version.

## Downloads that need the yes

- Gradle (Google's standard Android build tool) and Google's Compose and Material 3 libraries, from gradle.org and Google's and Maven's own servers: roughly 500 MB on this Mac, only a few MB in the app
- wger clip "Lat Pull Down (Straight Back)", 15.7 MB
- wger clip "Overhead Cable Tricep Extension", 5.0 MB
- wger clip "Tricep Rope Pushdowns", 2.7 MB

The three clips are shrunk before they go into the app. Nothing else is downloaded.

## How it was built **(mine)**

- `cd app && JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew testDebugUnitTest assembleRelease` runs the tests and makes the app file.
- Compose is the September 2026 release: the newer ones need Android platform 37.1, which was not on the download list.
- Clips: `npm install` in `tools/` once (Motion 15.1.0, MIT licence), set up Blender's light version as the top of `tools/render.py` says (bpy 5.3.1, GPL, only used on the Mac), then `tools/blender/bin/python tools/render.py <body model> preview/clips app/src/main/assets/ends`.
- Form pages and ladders are written in `tools/form.txt`; `python3 tools/make-form.py` checks them and makes the app's form.json and skills.json. Run it after changing skills.json or credits.json too. It stops if a step has no video or no maker.
- Stretch ladders (pancake, splits, bridge) offer the next step after two sessions where every hold reached the full target.
- "Undo set" takes back the last set of the exercise you are on. "This hurts" keeps the sets already done in the workout.
- The app reads plan.json through a link, so there is one plan only.
- A ladder step moves up only when every set reaches the full target. Weighted steps end at 10 kg extra. Resting is 150 seconds after heavy sets, 90 after skill and strength, 60 after conditioning.
- Exported data can be brought back under Settings. The coach's short opening clip exists only for Back and Biceps days.
