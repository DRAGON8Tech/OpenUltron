// listen / speak / stop live in Kotlin (android/), called from the HUD as
// invoke('plugin:ultronvoice|listen'), see frontend/src/lib/phone.ts.
const COMMANDS: &[&str] = &["listen", "speak", "stop"];

fn main() {
    tauri_plugin::Builder::new(COMMANDS)
        .android_path("android")
        .build();
}
