# Gymnast

An Android app for gymnastics and calisthenics in a normal gym: strength, skills, mobility and stretches.

- A six-day plan with warm-up, skill, heavy lift, strength, conditioning and cool-down
- 99 moves, each with a moving 3D body, written steps and a video
- Step-by-step paths to the L-sit, handstand, pistol squat, front lever and more
- Rest timer, plate calculator, muscle map, 12-week calendar and personal bests
- No account, no ads. Your training stays on your phone. Only the YouTube videos need internet.

## Install

Needs Android 14 or newer.

1. On your phone, download `gymnast.apk` from the [latest release](https://github.com/praveenkrishna16n-sys/gymnast/releases/latest).
2. Open it. Android asks you to allow installs from your browser or file app; say yes.
3. To update, install the newer file over the old one. Your training stays.

This app is not medical advice. Train without pain, and ask a doctor first if you have an injury or a health problem.

## Credits

Full list in [SOURCES.md](SOURCES.md).

- The training style and most videos are by [Get Gymnast Fit](https://www.youtube.com/@getgymnastfit), played in YouTube's own player. **This app is not made or endorsed by them**, or by any other coach shown.
- The body map and moving clips are adapted from the Fit Mit With atlas in [muscle-map-svg](https://github.com/thomasmikava/muscle-map-svg), from Z-Anatomy and BodyParts3D (Database Center for Life Science). Licence: [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), also for the versions here.
- Three cable clips are by Goulart, [wger.de](https://wger.de), CC BY-SA 4.0, made smaller.
- Exercise steps are based on [Free Exercise DB](https://github.com/yuhonas/free-exercise-db), public domain.

## Build

`cd app && ./gradlew testDebugUnitTest assembleRelease` with JDK 17 and the Android SDK. How the app is meant to work is in [RULES.md](RULES.md).
