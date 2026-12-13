# File Send 2.0

An Android-only app project with a black, mobile-first file manager interface. It uses Android's Storage Access Framework so people choose the files and folders the app can access instead of granting broad storage access.

## Features

- Browse and select files using Android's system picker, including image and video filters.
- Share one or more selected files using Android's share sheet; nearby sharing options depend on the Android device and installed share targets. This is not a custom peer-discovery or direct Wi-Fi transfer protocol.
- Receive shared files from other apps through Android's share menu.
- Create ZIP archives from selected files and choose where to save them.
- Extract ZIP archives to a folder selected by the user. Unsafe archive paths are ignored.
- App icon and dark UI inspired by the supplied File Send artwork.

There is no iOS target in this Android APK project.

## Build an APK

Open this directory in Android Studio with Android SDK 35 installed, or use a compatible Gradle 8.9 installation:

```sh
gradle assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

The current execution workspace had no Android SDK or Gradle installation and could not reach Google's SDK download host, so the APK could not be built here.
