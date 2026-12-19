# Ultron for Android

The Ultron HUD from `../frontend`, packaged as an Android app with Tauri, so
Ultron keeps working on the phone while the PC is off.

- **Standalone (PC off):** the phone talks to a cloud model with your own key
  (Settings > Phone: an OpenRouter key from openrouter.ai, free models need no
  card). It listens and speaks with the phone's own speech recognizer and
  text-to-speech.
- **Linked (PC on, optional):** with the PC's address and pairing key in
  Settings > Phone, the phone uses the PC's brain, tools and shared history.

## Get the APK

GitHub builds it for you: open **Actions > Android app (A57)**, pick the newest
green run, download **ultron-android-apk** under *Artifacts*, unzip it on the
phone and open the `.apk` (allow "Install unknown apps" for your browser or
file manager when Android asks).

## Build it yourself

Needs Node 22+, Rust with the `aarch64-linux-android` target, JDK 17, the
Android SDK and NDK (`NDK_HOME` set).

```bash
(cd ../frontend && npm ci && npm run build:tauri)
npm install
npx tauri android init
npx tauri icon src-tauri/icons/icon.png
npx tauri android build --debug --apk --target aarch64
```

`plugin-ultronvoice/` is the Android speech plugin the HUD calls
(`invoke('plugin:ultronvoice|listen' | 'speak' | 'stop')`, see
`frontend/src/lib/phone.ts`).
