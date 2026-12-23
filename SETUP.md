# CamShield setup guide

```text
CamShield - Location-Based Camera Control for Managed Android Devices
======================================================================

Graduation Project 2 (IT493), Fall 2026 - Group 10
Information Technology Department, College of Computer and Information Sciences
Al Imam Mohammad Ibn Saud Islamic University

Team:        Sultanah Alotaibi, Taif Alshahrani
Supervisor:  Hend Alhedaithy


1. WHAT THE SYSTEM DOES
-----------------------
An administrator draws restricted zones as polygons on a web map. A service on
each managed Android phone checks the phone's location every 5 seconds. Inside
a zone - or near its edge when GPS accuracy is uncertain, or when a fake GPS
app is detected - the app uses the Android Device Owner API
(setCameraDisabled) to block every NEW attempt by any app to open a camera.
On the test phone (Android 9) a camera app that was already open was also
closed at the moment of the lock; Android does not document this, so it may
differ on other devices. Outside all zones camera access is allowed again. Every
entry and exit is shown live on the administrator dashboard.


2. FOLDER STRUCTURE
-------------------
README.txt                      This file
android/                        Android app (Kotlin, Android Studio project)
  app/build.gradle.kts            Dependencies (Firebase BoM 33.5.1, Play services location 21.3.0)
  app/src/main/AndroidManifest.xml
  app/src/main/java/com/camshield/app/
    EnforcementService.kt         Foreground service: location -> decision -> camera policy, events
    Geo.kt                        Ray-casting point-in-polygon test, distance to edge in meters
    ZoneStore.kt                  Active zones from Firestore + offline cache
    DevicePolicy.kt               DevicePolicyManager wrapper (camera, permissions, protections)
    EnforcementState.kt           Current state published to the screen
    MainActivity.kt               Status screen (red locked / green unlocked)
    PairActivity.kt               6-digit pairing code screen (one atomic batch)
    Prefs.kt                      Saved pairing and protection settings
    AdminReceiver.kt              Device admin component (required for Device Owner)
    BootReceiver.kt               Restarts protection after reboot
  app/src/main/res/               Layouts, colors, strings, icons
  app/src/test/.../GeoTest.kt     Unit tests for the geometry and decision rule
admin/                          Administrator web dashboard
  index.html, styles.css          Views: Overview, Zones, Devices, Event log, Enroll a device
  js/app.js                       Dashboard logic (Firebase web SDK 10.14.1, Leaflet 1.9.4, Leaflet.draw 1.0.4)
  js/firebase-config.js           Firebase web configuration (see 4.4)
  logo.svg
firebase/
  firestore.rules                 Cloud Firestore security rules (admin allow-list, pairing checks)


3. REQUIREMENTS
---------------
- Android Studio (Ladybug or newer), JDK 17, Android SDK 35
- An Android phone or emulator with Android 9 (API 28) or later
- adb (included with Android Studio: Android/Sdk/platform-tools)
- A Google account for a Firebase project (free Spark plan is enough)
- Python 3 or any static web server, and a modern browser for the dashboard
- Internet connection for Firebase and map tiles


4. FIREBASE SETUP
-----------------
4.1 Create the project
    1) console.firebase.google.com -> Create a project (e.g. "CamShield").
    2) Build -> Authentication -> Sign-in method: enable "Email/Password"
       (administrators) and "Anonymous" (phones).

4.2 Create the database and publish the rules
    1) Build -> Firestore Database -> Create database (production mode).
    2) Open the "Rules" tab, replace everything with the contents of
       firebase/firestore.rules and press Publish.
       Do this BEFORE using the dashboard: the dashboard and the app expect
       these rules.

4.3 Create the administrator (allow-list)
    An email/password account is an administrator ONLY if a document with its
    user ID exists in the "admins" collection. The rules do not let any app
    write this collection, so it is done by hand in the console:
    1) Authentication -> Users -> Add user: enter the administrator's email
       and password.
    2) Copy the "User UID" of that user from the Users list.
    3) Firestore Database -> Data -> Start collection: collection ID "admins",
       document ID = the copied UID, field  email (string) = the email.
    4) Repeat 1-3 for each extra administrator. To remove an administrator,
       delete their document in "admins" (and the user, if wanted).
    Any other account that signs in to the dashboard sees "This account is not
    an administrator." and is signed out.

4.4 Connect the dashboard and the app
    1) Project settings -> Your apps -> Add app -> Web (</>), register it and
       copy the values of firebaseConfig into admin/js/firebase-config.js.
    2) Project settings -> Add app -> Android, package name com.camshield.app.
       Download google-services.json and place it in android/app/
       (next to build.gradle.kts).

4.5 About the configuration files (what is and is not secret)
    - firebase-config.js and google-services.json contain project identifiers
      (apiKey, projectId, appId). They are not passwords: anyone who loads the
      dashboard can read them. The data is protected by the security rules,
      not by hiding these values.
    - Never put an administrator password, a service-account key or an admin
      SDK key in the dashboard, the app or this repository.
    - Optional hardening: in Google Cloud console -> APIs & Services ->
      Credentials, restrict the web API key to your dashboard's address, and
      restrict the Android key to the package name and signing certificate.


5. SECURITY MODEL AND ITS LIMITS
--------------------------------
What the rules enforce (on Google's servers, for every request):
- Only accounts in "admins" can create, change or delete zones, pairing codes
  and devices, list devices and read the event log.
- A phone signs in anonymously. Before pairing it can read nothing except a
  pairing code whose 6 digits it already knows - and only while that code is
  unused and not expired. Expiry is checked against the server's time
  (request.time), so changing the phone clock has no effect.
- Pairing is one atomic batch: create devices/{uid} with the code, mark the
  code used by this uid, add a PAIRED event. The rules accept it only if the
  code is still unused at commit time, so a code links exactly one phone,
  even if two phones try at the same moment.
- After pairing, a phone can read the zones and its own device record, update
  only its own status (not the employee fields), and add only its own events.

Known limits (prototype):
- Anyone can create an anonymous Firebase account; such an account can read
  nothing until it pairs.
- The rules cannot limit the number of attempts, so a 6-digit code could in
  principle be guessed during its 10 minutes. For production: Firebase App
  Check and a rate-limited Cloud Function for pairing.
- Administrators are added by hand in the console (4.3). For production:
  custom claims managed by a trusted server.
- Events cannot be deleted by anyone (audit history); test events stay in the
  log.


6. RUNNING THE ADMIN DASHBOARD
------------------------------
The dashboard uses ES modules, so it must be served over http (double-clicking
index.html does not work).

    cd admin
    python3 -m http.server 5500

Open http://localhost:5500 and sign in with an administrator account (4.3).
(VS Code "Live Server" also works.)


7. BUILDING THE APP AND PROVISIONING A PHONE
--------------------------------------------
7.1 Build
    Open the "android" folder in Android Studio, wait for Gradle sync, then
    Build -> Build App Bundle(s) / APK(s) -> Build APK(s).
    The file is android/app/build/outputs/apk/debug/app-debug.apk.

7.2 Provision as Device Owner (once per phone)
    Android allows a Device Owner only on a device with NO accounts:
    1) Emulator: create a new virtual device. Real phone: factory reset it and
       finish the setup WITHOUT adding a Google or Samsung account.
    2) Enable Developer options -> USB debugging and connect the phone.
    3) Install the app:   adb install app-debug.apk
    4) Make it the Device Owner:
       macOS/Linux:
         ~/Library/Android/sdk/platform-tools/adb shell dpm set-device-owner com.camshield.app/.AdminReceiver
       Windows (PowerShell):
         & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" shell dpm set-device-owner com.camshield.app/.AdminReceiver
       Expected output: "Success: Device owner set to package ComponentInfo{...}"
    5) Open CamShield. The TESTING panel at the bottom shows Device Owner: Yes.

7.3 Updating the app on a provisioned phone
    Install the new APK over the old one with the same signing key:
         adb install -r app-debug.apk
    The Device Owner role and the pairing are kept.

7.4 Reset / remove
    - Unpair a phone: delete its document in "devices" from the console, then
      clear the app's storage and pair it again with a new code.
    - Remove the Device Owner (testing only): in the app, TESTING ->
      Remove Device Owner. After that the app can be uninstalled normally.
    - Full reset: factory reset the phone.


8. SETUP AND VERIFICATION CHECKLIST
-----------------------------------
Setup
[ ] Authentication: Email/Password and Anonymous enabled
[ ] firestore.rules published (Rules tab shows the "admins" allow-list)
[ ] Administrator user created AND admins/{uid} document added
[ ] admin/js/firebase-config.js filled in; android/app/google-services.json present
[ ] APK built and installed; Device Owner: Yes on the phone

Verification (expected result in brackets)
[ ] Sign in with the administrator account                 [Overview opens]
[ ] Sign in with an email account NOT in admins            [signed out with a message]
[ ] Draw and save a zone                                    [zone on the map]
[ ] Create a pairing code, pair the phone                   [dashboard shows Linked]
[ ] Enter the same code on a second phone                   ["This code is wrong, has expired or was already used."]
[ ] Enter a code after 10 minutes                           [same message]
[ ] Move the phone into the zone                            [red screen; camera apps cannot open the camera; ENTER event]
[ ] Move it out of all zones                                [green screen; camera works; EXIT event]
[ ] Stand just outside the edge with poor accuracy          [locked "at the edge" - safety margin]
[ ] Try to switch location off on the phone                 [blocked by policy]
[ ] Turn on a fake GPS app inside a zone                    [stays locked; FAKE_LOCATION event]
[ ] Airplane mode, leave the zone                           [unlocks with cached zones; EXIT sent when online]
[ ] Reboot inside a zone                                    [locked again after boot]


9. RUNNING THE UNIT TESTS
-------------------------
In Android Studio: right-click app/src/test/java/com/camshield/app/GeoTest.kt
-> Run 'GeoTest'. Or from the android folder:

    ./gradlew test          (Windows: gradlew.bat test)

The tests cover convex and concave (L-shaped) polygons, reversed corner order,
invalid zones, distance to edge, and the decision rule (inside, near edge,
outside, fake location).


10. DECISION RULE (SUMMARY)
---------------------------
For each location (every 5 s):
  1) Fake location detected and protection on     -> LOCK (FAKE_LOCATION)
  2) Inside an active polygon (ray casting)       -> LOCK (INSIDE_ZONE)
  3) Distance to nearest edge <= GPS accuracy     -> LOCK (NEAR_EDGE, safety margin)
  4) Otherwise                                    -> UNLOCK
The decision itself takes about 3.2 microseconds for 20 zones (computation
only). What the user notices is dominated by the 5-second location interval
and the network. Events are written only when the state changes; the device
status is also sent every 30 seconds as a heartbeat.


11. TROUBLESHOOTING
-------------------
- "File google-services.json is missing": add it to android/app/ (4.4).
- Dashboard says Firebase is not set up: fill admin/js/firebase-config.js (4.4).
- "This account is not an administrator.": add admins/{uid} for that user (4.3).
- Dashboard shows empty lists or "permission denied": the rules were not
  published, or the account is not in "admins".
- Phone says "This code is wrong, has expired or was already used.": create a
  new code in Enroll a device.
- Phone says "Couldn't connect" when pairing: enable Anonymous sign-in and
  check the internet connection.
- Screen says "Camera locked" but the camera still opens: the app is not Device
  Owner (7.2), or the camera app was already open before the lock - close and
  reopen it.
- "Fake location detected" on the emulator: some emulator images report the set
  location as mock. Create a new code without "Lock camera if fake GPS is
  detected", clear the app's storage and pair again.
- A paired phone's record was deleted by mistake: an administrator can create
  it again (devices/{phone uid}) from the console, or unpair and pair again (7.4).


12. KNOWN LIMITATIONS
---------------------
- GPS is less accurate indoors; the safety margin may lock slightly outside a zone.
- Device Owner requires a new or factory-reset device.
- Ending an already open camera session was seen on the test phone but is not
  documented by Android, so it may differ on other devices.
- In 2 of 4 test runs a new lock took 12-21 s to show (target 10 s); unlocks
  took under 3 s.
- Security limits listed in section 5.

```
