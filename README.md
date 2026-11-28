# OrbGram

An unofficial Telegram client for Android. It is a modified version of
[exteraGram](https://github.com/exteraSquad/exteraGram), which is based on the
[official Telegram for Android sources](https://github.com/DrKLO/Telegram).

OrbGram is not affiliated with Telegram or with the exteraGram team. It uses the Telegram API.

Download: <https://orbgram.gruu.net>

## What OrbGram changes

- No requests to exteraGram servers and bots, crash reports off by default.
- Chat lock with fingerprint or PIN.
- Notes about people, stored only on the phone.
- "Read later" list and message reminders.
- Bug reports and ideas sent to the support chat, with a screenshot.
- Own update channel, "What's new" screen, Beta and Support statuses.

The code written for OrbGram lives mostly in
`TMessagesProj/src/main/java/com/exteragram/messenger/orbgram/`.

## Building

What is not in this repository: the signing key, `google-services.json`, `API_KEYS` and the
key of the beta update channel. You need your own.

1. Clone the repository and the submodules listed in `.gitmodules`:
   ```bash
   git clone https://github.com/gruufr/orbgram-source.git
   cd orbgram-source
   git submodule update --init --recursive --depth=1
   ```
   If the submodules are not registered, clone each one from `.gitmodules` into its `path`.
2. Create `API_KEYS` in the repository root:
   ```
   APP_ID = 123456
   APP_HASH = "abcdef0123456789abcdef0123456789"
   MAPS_V2_API = your-google-maps-key

   SIGNING_KEY_PASSWORD = key-password
   SIGNING_KEY_ALIAS = key-alias
   SIGNING_KEY_STORE_PASSWORD = keystore-password
   ```
   Get your own `APP_ID` and `APP_HASH` at <https://core.telegram.org/api/obtaining_api_id>.
   Do not ship builds with someone else's keys.
3. [Generate a signing key](https://developer.android.com/studio/publish/app-signing#generate-key)
   and save it as `TMessagesProj/config/exteraGram.jks`.
4. Create a Firebase project for package `com.orbgram.messenger` and put its
   `google-services.json` into `TMessagesProj/`. For push notifications, link the FCM key to your
   API ID at <https://my.telegram.org/apps>.
5. Build (JDK 17+, Android SDK 36, NDK 29.0.14206865):
   ```bash
   ./gradlew :TMessagesProj:assembleLiteArm64Release
   ```
   The APK appears in `TMessagesProj/build/outputs/apk/`.

## Source of releases

Each OrbGram release published on the site has its source here. This snapshot is OrbGram 1.3 beta.

## Thanks

- [exteraGram](https://github.com/exteraSquad/exteraGram) and its authors
- [Telegram for Android](https://github.com/DrKLO/Telegram)

## License

[GNU General Public License v3.0 or later](LICENSE), with the
[additional terms of exteraGram](ADDITIONAL_TERMS.md). The exteraGram name and logo belong to
their owners and are used here only to say that OrbGram is based on exteraGram.
