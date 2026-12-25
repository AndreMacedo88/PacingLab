# PacingLab

Training analysis for runners who record with a Fitbit watch. PacingLab reads workouts, heart rate,
HRV, sleep and related data from Health Connect on the phone and turns them into the kind of analysis
you get from Garmin Connect, intervals.icu or Runalyze: your own HRmax and LTHR, intensity zones,
training load, fitness and fatigue, interval breakdowns, route maps and recovery trends.

All data stays on the device. There is no account, no server and no analytics.

## Status

Early development, used daily by its author. What works today:

- Sync of the full Health Connect history into a local database, with change tracking
- Workouts grouped into training sessions (a GPS warm-up plus an interval workout become one),
  with duplicates from other apps removed
- Interval sessions split into reps and recoveries from the watch's speed data, with pace, distance
  and heart rate for each
- Heart rate zones from your own maximum, threshold and resting heart rate, kept with the dates they
  apply from, and time in zones per session; left empty, the maximum and the threshold are estimated
  from your workouts and the resting heart rate measured during sleep
- Heart rate charts coloured by zone, for every session and for the whole day
- Route maps from OpenStreetMap data (OpenFreeMap tiles, no account needed), coloured by zone or pace
- Training load (Banister TRIMP, a stress score where an hour at threshold scores 100, Edwards
  TRIMP), fitness, fatigue and form, weekly training with intensity distribution, and each run held
  against the longest of the 30 days before it
- VO2max as a trend by three methods (PacingLab's own, Daniels' VDOT, Google's), critical speed, best
  efforts, race predictions, training paces, aerobic efficiency and decoupling
- Nightly HRV, resting heart rate, breathing rate and sleep, and a readiness score that compares
  them with your own baselines
- A sleep score built on the dimensions of sleep health (duration, continuity, regularity, timing)
  and a sleep screen with stages, overnight values, schedule and trends
- Sleep factors: what goes with better and worse nights, measured and felt, from a robust Bayesian
  regression of your own nights that holds the other factors equal and only calls a factor clear when
  it is likely to matter
- Alertness through the day, predicted from sleep and the body clock and calibrated with a three-minute
  reaction test (experimental)
- The best time for a run of the length you choose, today or tomorrow, from the forecast, daylight and
  your usual sleep
- Daytime strain: heart rate during still, awake minutes against your own usual for each hour of the day,
  an experimental marker of stress and other loads on the body
- Optional link to your own Home Assistant: bedroom temperature, humidity and CO2 as sleep factors, and
  PacingLab's daily values sent back as sensors for dashboards and automations
- Nine design themes, each with its own colours, light and dark
- The mathematics behind each analysis, typeset in the cards' information under "Advanced info"
- A home-screen widget, reminders to rate the morning and gym sessions, a notice when your vitals look like
  an illness two mornings in a row, and a backup of everything you entered yourself, every week if you like

The [project site](https://andremacedo88.github.io/PacingLab/) has the
[privacy policy](https://andremacedo88.github.io/PacingLab/privacy.html).

## Requirements

- Linux (the toolchain scripts target x86_64 Linux)
- About 8 GB of disk for the JDK, Android SDK and emulator image
- An Android 14+ phone with Health Connect, or the bundled emulator

## Getting started

The toolchain (JDK 21, Android SDK, emulator) lives in `.toolchain/` inside the repository and is
ignored by git. Install it once:

```sh
tools/bootstrap.sh --with-emulator   # omit the flag to skip the emulator (about 3 GB)
source tools/env.sh                  # puts java, adb and the emulator on PATH
./gradlew assembleDebug
```

Gradle keeps its download cache in `~/.gradle`, and adb stores its small pairing key in
`~/.android`. Deleting `.toolchain/`, `~/.gradle/` and `~/.android/` removes the whole setup.

### VS Code

Open the folder in VS Code and install the recommended extensions. The integrated terminal and the
tasks (Terminal > Run Task) pick up the toolchain automatically, so `source tools/env.sh` is not
needed there.

### Running on a phone

Enable developer options and USB or wireless debugging on the phone, connect it, then:

```sh
./gradlew installDebug
```

Debug builds install as "PacingLab Dev" (`app.pacinglab.debug`) and can live next to release builds.

## Common commands

| Command | What it does |
| --- | --- |
| `./gradlew test` | Unit, Robolectric and screenshot tests |
| `./gradlew verifyRoborazziDebug` | Compare screens against the committed reference screenshots |
| `./gradlew recordRoborazziDebug` | Re-record reference screenshots after an intended UI change |
| `./gradlew spotlessApply` | Format Kotlin, Gradle and text files |
| `./gradlew check` | Formatting check, tests and Android Lint |
| `./gradlew installDebug` | Build and install the debug app on a connected device |

## Project structure

```
app/                  Application, navigation, app-level wiring
build-logic/          Gradle convention plugins shared by all modules
core/model/           Domain types (plain Kotlin, no Android)
core/analytics/       Training science: zones, load, intervals, HRV (plain Kotlin, no Android)
core/designsystem/    Design themes, icons and shared UI components
core/ui/              Composables and texts that several features share
core/maps/            Route maps, still and interactive
core/database/        The local database (Room)
core/data/            Sync, repositories, reminders and backup
core/healthconnect/   Health Connect access and the data probe
core/googlehealth/    The optional Google Health API connection
core/homeassistant/   The optional Home Assistant connection
core/testing/         Shared test utilities
feature/today/        The daily briefing
feature/workouts/     Sessions: list, calendar and detail
feature/trends/       Training load
feature/performance/  Capacity: VO2max, critical speed, races and records
feature/metrics/      The body tab, detail pages and the reaction test
feature/sleep/        Sleep, by night and over time
feature/settings/     Settings and data source screens
baselineprofile/      Generates the profile that speeds up the first start
docs/                 The project site and the privacy policy
tools/                Toolchain bootstrap and environment scripts
```

The analytics module has no Android dependencies, so every calculation is tested on the plain JVM in
seconds. Screens are tested with Robolectric, and their screenshots are rendered on the JVM with
Roborazzi and compared on every run.

## Contributing

Commit messages follow [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/).
Run `./gradlew spotlessApply check` before committing.

## Licence

PacingLab is released under the [Apache License 2.0](LICENSE). The bundled Material Symbols are
also under Apache 2.0; map data comes from OpenStreetMap via OpenFreeMap and is credited on every map.
