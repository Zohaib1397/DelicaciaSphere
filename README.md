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
- `demo/` – `python3 demo/build.py` (customer) and `python3 demo/partner.py` (shop and driver) write the sample answers behind the offline demo and the Android screen tests.
- `DelicaciaSphere/Partner/` and `android/…/partner/` – the Partner app for shops and drivers. It is the target `DelicaciaPartner` on iPhone and the flavor `partner` on Android.
- The older sample screens (`FoodDetailScreen`, `Homescreen`, `Practice`, …) are still in the iPhone project but the app no longer opens them.

## Running

- iPhone: open `DelicaciaSphere.xcodeproj` and run the `DelicaciaSphere` scheme (iOS 18 or later).
- Android: open `android/` in Android Studio, or run `./gradlew :app:installCustomerDebug` or `:app:installPartnerDebug` there with JDK 17 (Android 8 or later).
- Offline demo on iPhone (debug builds): add the launch argument `--demo`, or `--demo order`, `--demo track`, `--demo chat`… to open one screen (the list is in `Demo.swift`). The Partner app opens a shop, or a driver with `--driver`. Nothing reaches the server.
- Android tests: `./gradlew :app:testCustomerDebugUnitTest`, for both apps. One browses staging as a guest and never places an order. `ScreensTest` draws every screen into `android/app/build/screens`, without an emulator.

The API address is `API.baseURL` in `API.swift` and `API_URL` in `android/app/build.gradle.kts`.

## Rules the apps follow

- Prices are only shown, never worked out. The dish page shows the price of the chosen size; the bucket shows the server's totals.
- One guest code per phone, sent with login and signup so the bucket and orders move to the account.
- A shop or driver who logs in is logged out again and sees "Please use the Partner app".
- Live updates use the Pusher protocol. Guests refresh on a timer.
- Notifications come through Firebase, which is used for nothing else. After sign-in the phone sends its address to `POST /push/devices`, and removes it on sign-out. Until the first push arrives, the app also asks our own server (`GET /notifications?after=`) on a live event or in the background, so nobody misses news where Firebase does not work. The code is `Push` and `Alerts`, in Swift and Kotlin.
- The Firebase files go in `android/app/src/customer/google-services.json` and `DelicaciaSphere/GoogleService-Info.plist`. Both apps build and run without them, without push. They are not in this public repository; download them from the Firebase project `delicacia-staging`.
- The Android release is signed when `../DelicaciaSphere-signing/keystore.properties` exists beside this folder (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Never commit the key.
- While an order is on its way, the Partner app sends the driver's place about every 10 seconds, also behind another app or a locked screen. It starts only from the open job and ends when the server says the job is over. The code is `LocationService` (Kotlin) and `PlaceSharing` (Swift). Only the Partner app asks for this: see `android/app/src/partner/AndroidManifest.xml` and `Partner-Info.plist`. A key added to `DelicaciaSphere/Info.plist` may be needed in `Partner-Info.plist` too.
- Newer endpoints may not be on the server yet. A 404 shows a plain message, or the older way is used.

## In the design, but without an API yet

Google and Apple sign-in, card / JazzCash / Easypaisa payment, scheduled delivery, QR scan, and filtering by price, time or rating. These are left out of the apps until the API has them.

## Still needed

- The backend branch `feature/api-customer-account` deployed: profile, picture, password, FAQs, chat list, `?after=`.
- Pushes on iPhone need a paid Apple Developer team; a free personal team cannot use them. Then: choose that team, set `CODE_SIGN_ENTITLEMENTS` for Debug as it is for Release, and upload the team's APNs key (.p8) to Firebase, under Project settings, Cloud Messaging. Until then debug builds use the alerts from our own server.
- Google Maps on Android: a key. Until then the map uses OpenStreetMap (`ui/OsmMap.kt`), whose public server is for light use only, not for a released app.
- The address of the terms & conditions page, to link from signup.
