# CamShield

Graduation project (B.Sc. Information Technology)

Location-based camera control for managed Android devices. An administrator draws restricted zones on a map, and company phones inside a zone lose camera access for every app. When they leave, the camera turns back on automatically.

**Website and interactive demo:** https://sulltanah.github.io/camshield/

## What's in this repository

| Folder | What it is |
|---|---|
| `android/` | Android app (Kotlin). Runs as Device Owner, checks the location every 5 seconds, and blocks the camera through `DevicePolicyManager`. |
| `admin/` | Admin web dashboard (HTML/JavaScript, Leaflet). Draw zones, enroll phones with a pairing code, follow live camera state and events. |
| `firebase/` | Cloud Firestore security rules (admin allow-list, server-checked pairing codes). |
| `docs/` | The project website. |
| `SETUP.md` | Full setup guide: Firebase project, admin account, Device Owner provisioning, and testing. |

## How it decides (every 5 seconds)

1. Fake GPS detected → lock
2. Inside an active zone (ray casting) → lock
3. Distance to the zone edge ≤ GPS accuracy → lock
4. Otherwise → unlock

## Results

- 13/13 unit tests, 19/19 security rule tests, 9/9 pairing tests
- 3.2 µs to check a phone against 20 zones
- Tested end to end on a real Android phone: every camera app blocked inside a zone, can't be uninstalled, stays locked with fake GPS and with no internet

## Team

Graduation project, B.Sc. Information Technology, Imam Mohammad Ibn Saud Islamic University (2026), supervised by Hend Alhedaithy.

- Sultanah Alotaibi
- Taif Alshahrani

© 2026 Sultanah Alotaibi and Taif Alshahrani.
