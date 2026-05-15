# Vidya-Vahini Android App

This folder is now an Android Studio Kotlin project for the Vidya-Vahini student commute safety app.

## How to run

1. Open Android Studio.
2. Choose **Open** and select `C:\Users\nandu\OneDrive\Desktop\intershipproject`.
3. Let Gradle sync finish.
4. Run the `app` configuration on an emulator or Android phone.

## What is implemented

- Role-based setup: Student, Parent/Guardian, Conductor/Driver, School Admin.
- Route Selection screen with search.
- Stop picker for the student's waiting landmark.
- Dashboard with ETA, last ping, and horizontal route line.
- One-tap bus ping.
- Conductor mode with GPS-assisted auto-ping.
- Manual conductor stop update as backup.
- Breakdown alert flow.
- Safety Center with Safe-Reach status.
- Safe-Reach opens the phone SMS composer with a parent message.
- Local SharedPreferences storage so it runs without Firebase setup.

## Final-year project logic

The app no longer depends only on students carrying phones. A trusted route user
such as a conductor, driver, teacher, or admin can update the bus location.
Conductor mode can use GPS to detect the nearest landmark and auto-ping the
route. If GPS is unavailable, the conductor can manually choose the current stop.
Parents and students then view ETA from the same route status.

## Firebase next step

The app currently uses `RouteRepository` as a local demo data source. Replace that repository with Firebase Realtime Database reads/writes when you add `google-services.json` and Firebase dependencies.
