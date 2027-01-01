# Capture The Flag

A street game for Android and iPhone, in Kotlin Multiplatform. `shared` has the app, `androidApp` and `iosApp` open it,
`server` runs the battles, and `core` has the rules of the battles that the app and the server share. `hosting` has the
web page where players delete their account.

## Keys

- `local.properties`: `MAPS_API_KEY` and `AR_CLOUD_ANCHORS_KEY`, for Android.
- `iosApp/iosApp/GoogleService-Info.plist`: from the Firebase console, for the iPhone app `com.lamti.capturetheflag`.
- `iosApp/Configuration/Config.xcconfig`: `TEAM_ID`, of the Apple Developer account.

## Login with Google and Apple

The login with Google is on, for Android and for the web page. The buttons stay hidden where the login isn't set up yet.

For the iPhone:

1. Apple Developer › Identifiers › `com.lamti.capturetheflag`: turn on **Sign in with Apple**.
2. Firebase › Authentication › Sign-in method: turn on **Apple**. The deletion of Apple accounts also needs the Services
   ID, the Team ID and a key from the Apple Developer site.
3. Download `GoogleService-Info.plist` again, and copy its `REVERSED_CLIENT_ID` to `GOOGLE_REVERSED_CLIENT_ID` in
   `Config.xcconfig`. Both buttons appear.

For the login with Apple on Android and on the web page, after the steps above: set `APPLE_LOGIN` to `true` in
`AndroidSocialLogin.kt`, and add `"apple"` to `SOCIAL_LOGINS` in `hosting/delete-account.html`.

Google knows the Android app by the keys that sign it: the debug key, the upload key and the one of Play App Signing. Add
the SHA-1 and SHA-256 of any new key in Firebase › Project settings, and download `androidApp/google-services.json` again.

## The page that deletes accounts

Google Play asks for its address. It needs a web app in the Firebase project, which gives it its settings. To publish it:

    firebase deploy --only hosting --project corded-racer-341709

`leave` in the page does the same as `BattleSynchronization.leave` in `core`, so they change together.

## The database rules

`firestore.rules` and `database.rules.json` say who may read and change the data. To publish them:

    firebase deploy --only firestore:rules,database --project corded-racer-341709
