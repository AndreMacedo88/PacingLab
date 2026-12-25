# PacingLab privacy policy

Last updated: 25 December 2026

PacingLab is a training analysis app for Android. This policy explains what data it uses and where that
data goes.

## Data PacingLab reads

With your permission, PacingLab reads health and fitness data:

- From Health Connect on your phone: workouts, heart rate, speed, distance, steps, routes, heart rate
  variability, resting heart rate, breathing rate, VO2max and sleep.
- From the Google Health API, only if you connect it in Settings > Data and privacy > Data sources and
  sign in with your Google account: the nightly HRV, oxygen saturation, skin temperature, breathing rate
  and resting heart rate that the Fitbit app derives from your device, the brief awakenings in its sleep
  records, its daily VO2max (cardio fitness score) and the VO2max it estimates from each run, read only.
- From your own Home Assistant server, only if you connect it in Settings > Data and privacy > Data
  sources: the statistics (hourly or five-minute averages) of the bedroom sensors you choose, such as
  temperature, humidity and CO2, for the nights PacingLab analyses.

PacingLab uses this data only to show you analyses of your own training, recovery and sleep.

## Where your data is kept

- Everything PacingLab reads or calculates is stored on your phone only.
- PacingLab has no server and no account, and it does not collect analytics or crash reports.
- Your health data is never sold, shared with third parties or used for advertising.
- Data from the Google Health API travels directly from Google to your phone.
- If you connect Home Assistant, PacingLab talks only to the server address you enter, which must use
  https. The access token you enter is stored on your phone, encrypted with a key that never leaves
  the phone's keystore, and is never included in a backup file.

PacingLab's use and transfer of information received from Google APIs adheres to the
[Google API Services User Data Policy](https://developers.google.com/terms/api-services-user-data-policy),
including the Limited Use requirements.

## Network requests

Besides the Google Health API and your own Home Assistant server when you use them, PacingLab makes
three kinds of requests. None of them contains a measurement such as heart rate, pace or sleep:

- Map tiles from [OpenFreeMap](https://openfreemap.org) to draw route maps. These requests reveal the
  map area being shown, as any map does.
- Weather forecasts from [Open-Meteo](https://open-meteo.com), only if you show the weather card or
  the best time to run and allow approximate location. The request contains your approximate position
  rounded to two decimal places (about 1 km) and nothing else: not when you sleep, work or run, which
  the best time to run looks at on the phone. Your location is not stored, apart from the last
  forecast, which is kept on the phone.
- The weather during your sessions, from Open-Meteo, because heat changes heart rate and with it the
  estimates made from it. This is on until you switch it off in Settings > Data and privacy. After each
  sync PacingLab looks up the runs that have no weather yet, and it looks up any other session when you
  open it. A request contains a place, which is the start of a route rounded to two decimal places
  (about 1 km), and a range of dates, so Open-Meteo can tell that someone was near that place on those
  days. A run without a route uses the start of a route recorded within three hours of it, such as the
  warm-up before an interval session; without one, nothing is looked up. Runs from the same place share
  a request. Each session is looked up once and the result is kept on the phone.

If you connect Home Assistant and switch on "Send PacingLab's values" in its settings, PacingLab sends
a summary of the day to your own server after each sync, where it appears as sensors: readiness, sleep
score, duration, need, health and debt, HRV, resting heart rate, which nightly values are out of their
range, alertness, daytime strain, form, fitness, fatigue, the week's load and running distance, VO2max,
the predicted 5 km time, training status, the last workout (title, time, distance and load) and what
waits for you in the app. It goes nowhere else.

## Your control

- You can review or revoke PacingLab's access at any time in Health Connect's settings, and for the
  Google Health API in your Google account's security settings. Location access can be revoked in
  Android's app settings. Weather for sessions can be switched off in Settings > Data and privacy.
- The morning and gym reminders and the illness notice are off until you switch them on in Settings >
  Sleep and Settings > Training; they are notifications on your phone, and an answer tapped on one is
  saved on the phone like one given in the app. They send nothing anywhere.
- Settings > Data and privacy > Back up your entries saves what you entered by hand (heart rate values,
  tests, races, ratings and settings) to a file you choose. Back up every week, off until you switch it
  on, writes the same over one file that you place yourself, once a week. PacingLab sends neither file
  anywhere, but if you put one in a cloud folder such as Google Drive, that app uploads it to your account
  there. The files are not encrypted.
- Settings > Data and privacy > Data sources > Home Assistant > Disconnect forgets the server, the token
  and the bedroom values read from it; deleting the token in Home Assistant stops all access at once.
- Uninstalling PacingLab deletes everything it stored on your phone.

## Contact

Questions about this policy: open an issue at
[github.com/AndreMacedo88/PacingLab/issues](https://github.com/AndreMacedo88/PacingLab/issues).
