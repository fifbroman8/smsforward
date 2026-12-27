# SMS Forward

An Android app that forwards incoming SMS messages to a DingTalk custom robot webhook after the device owner explicitly enables forwarding.

## Privacy and operation

- The app requests SMS and notification permissions before forwarding can be enabled. Forwarding can be paused from the app at any time.
- While enabled, a persistent notification shows that forwarding is active. The enabled setting survives a reboot; Android wakes the SMS receiver when a message arrives, so the app does not keep an unnecessary process running continuously.
- The webhook URL is restricted to DingTalk's HTTPS robot endpoint and encrypted with AES-GCM using a key held in Android Keystore. SMS text is sent only to that endpoint and is not written to app logs. Configure keyword security to accept `短信`, which is included in each message. Signature-based robot security is not supported.
- SMS contents are sensitive. Only enable forwarding on a device you own or are authorized to manage. If Android or a device manufacturer's battery/autostart controls block background broadcasts, allow this app to run in the background. Android does not deliver broadcasts to force-stopped apps until they are opened again.

## Build

Open the project in Android Studio, or build it with Gradle 8.9 and Android SDK Platform 35:

```sh
gradle assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
