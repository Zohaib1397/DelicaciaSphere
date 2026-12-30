# Delicacia Sphere

Food delivery apps for iPhone and Android, on the staging API at
`https://staging-food.backcaps.com/api/v1` ([documentation](https://staging-food.backcaps.com/api/documentation)).

| App | iPhone bundle ID | Android package | State |
| --- | --- | --- | --- |
| Delicacia Sphere (customers) | `BackCAPS.DelicaciaSphere` | `com.backcaps.delicaciasphere` | Built |
| Delicacia Sphere Partner (shops, drivers) | `BackCAPS.DelicaciaSphere.Partner` (proposed) | `com.backcaps.delicaciasphere.partner` (proposed) | Waits for its APIs |

## Where things are

- `DelicaciaSphere/Customer/` – the iPhone app. `Core` has the API client, session and live updates; the Partner app can use it as it is. `Components` and `Screens` are the interface.
- `android/` – the Android app in Kotlin and Jetpack Compose, split the same way into `core` and `ui`.
- `art/` – the vector drawings of drinks, ingredients, toppings and meals. `python3 art/build.py` writes them for both apps, with the table that finds one by name.
- `demo/` – `python3 demo/build.py` writes the sample answers behind the offline demo and the Android screen test.
- The older sample screens (`FoodDetailScreen`, `Homescreen`, `Practice`, …) are still in the iPhone project but the app no longer opens them.

## Running

- iPhone: open `DelicaciaSphere.xcodeproj` and run the `DelicaciaSphere` scheme (iOS 18 or later).
- Android: open `android/` in Android Studio, or run `./gradlew :app:installDebug` there with JDK 17 (Android 8 or later).
- Offline demo on iPhone (debug builds): add the launch argument `--demo`, or `--demo order`, `--demo track`, `--demo chat`… to open one screen (the list is in `Demo.swift`). Nothing reaches the server.
- Android tests: `./gradlew :app:testDebugUnitTest`. One browses staging as a guest and never places an order. `ScreensTest` draws every screen into `android/app/build/screens`, without an emulator.

The API address is `API.baseURL` in `API.swift` and `API_URL` in `android/app/build.gradle.kts`.

## Rules the apps follow

- Prices are only shown, never worked out. The dish page shows the price of the chosen size; the bucket shows the server's totals.
- One guest code per phone, sent with login and signup so the bucket and orders move to the account.
- A shop or driver who logs in is logged out again and sees "Please use the Partner app".
- Live updates use the Pusher protocol. Guests refresh on a timer.
- Alerts come from our own server, without Firebase (backend ADR 0031). A live event, or a check in the background, asks `GET /notifications?after=` and shows what is new. The code is `Alerts.swift` and `Alerts.kt`.
- Newer endpoints may not be on the server yet. A 404 shows a plain message, or the older way is used.

## In the design, but without an API yet

Google and Apple sign-in, card / JazzCash / Easypaisa payment, scheduled delivery, QR scan, and filtering by price, time or rating. These are left out of the apps until the API has them.

## Still needed

- The backend branch `feature/api-customer-account` deployed: profile, picture, password, FAQs, chat list, `?after=`.
- Alerts at once while the app is closed. Without this, Android checks about every 15 minutes and iPhone when iOS allows. For iPhone the server can send straight to Apple with an APNs key.
- Google Maps on Android: a key. Until then the map uses OpenStreetMap (`ui/OsmMap.kt`), whose public server is for light use only, not for a released app.
- The address of the terms & conditions page, to link from signup.
