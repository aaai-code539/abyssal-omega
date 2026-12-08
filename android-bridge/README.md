# OMEGA Bridge (Android)

This is an opt-in, rootless notification companion for ABYSSAL OMEGA.

## Build
Run `gradle assembleDebug` from this directory with JDK 17 and Android SDK 35 installed. GitHub Actions builds the debug APK automatically when files in this folder change. Download the artifact named `omega-bridge-debug-apk` from the workflow run.

## Install and enable
1. Install the APK on the Android phone.
2. Open OMEGA Bridge and tap **알림 접근 권한 설정**.
3. Enable **OMEGA 카카오톡 알림 연결** in Android notification access settings.
4. Return to the app and enable **카카오톡 알림 자동 분석**.

## Data and limits
- Only notifications posted by package `com.kakao.talk` are considered.
- Android only exposes the notification content that KakaoTalk chooses to include. This is not full chat-history access.
- Up to 10 recent notification strings are held locally in app preferences and included as context.
- When enabled, message text is sent to the OMEGA Render API, which forwards the request to Groq. Do not enable it for sensitive conversations unless you accept this processing.
- The app does not auto-send replies. It displays the generated answer in a notification with a copy action.
- Disable the app's analysis switch to stop processing. Revoke notification access in Android settings to stop notification delivery to the app.

## Structured debate memory
- The app asks the OMEGA API to update structured memory fields: claims, definitions, evidence, concessions, unresolved issues, and identifiable participants.
- The resulting JSON is stored in Android app-private preferences, so it remains on the phone across app restarts and Render free-instance sleep/restarts.
- The stored memory is included in later analysis context and can be viewed or cleared in the app.
- Memory updates require an additional Groq request for each successfully analyzed notification. The API rate limit applies to both analysis and memory requests.
- Current limitation: notifications from different KakaoTalk conversations are not yet separated into independent memory spaces. Do not treat this as room-specific memory.
