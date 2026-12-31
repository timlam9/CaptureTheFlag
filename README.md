# Capture The Flag

A street game for Android and iPhone, in Kotlin Multiplatform. `shared` has the app, `androidApp` and `iosApp` open it,
`server` runs the battles, and `core` has the rules of the battles that the app and the server share. `hosting` has the
web page where players delete their account.

## Keys

- `local.properties`: `MAPS_API_KEY` and `AR_CLOUD_ANCHORS_KEY`, for Android.
- `iosApp/iosApp/GoogleService-Info.plist`: from the Firebase console, for the iPhone app `com.lamti.capturetheflag`.
- `iosApp/Configuration/Config.xcconfig`: `TEAM_ID`, of the Apple Developer account.

## Login with Google and Apple

The buttons stay hidden on each phone until the login is set up:

1. Firebase › Authentication › Sign-in method: turn on **Google** and **Apple**. Apple on Android and on the web page,
   and the deletion of Apple accounts, also need the Services ID, the Team ID and a key from the Apple Developer site.
2. Firebase › Project settings › the Android app: add the SHA-1 and SHA-256 of the debug key, of the upload key and of
   Play App Signing.
3. Apple Developer › Identifiers › `com.lamti.capturetheflag`: turn on **Sign in with Apple**.
4. Download `androidApp/google-services.json` and `GoogleService-Info.plist` again, and copy the `REVERSED_CLIENT_ID` of
   the second one to `GOOGLE_REVERSED_CLIENT_ID` in `Config.xcconfig`.
5. Set `SOCIAL_LOGIN` to `true` in `hosting/delete-account.html` and publish the page.

## The page that deletes accounts

Google Play asks for its address. It needs a web app in the Firebase project, which gives it its settings. To publish it:

    firebase deploy --only hosting --project corded-racer-341709

`leave` in the page does the same as `BattleSynchronization.leave` in `core`, so they change together.
