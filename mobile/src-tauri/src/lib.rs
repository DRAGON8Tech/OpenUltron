//! Ultron for Android. The UI is the same HUD as the PC (../frontend), which
//! detects the phone and runs standalone: it talks to a cloud model with the
//! user's own key, so it keeps working while the laptop is off.

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    tauri::Builder::default()
        .plugin(tauri_plugin_ultronvoice::init())
        .run(tauri::generate_context!())
        .expect("error while running Ultron");
}
