//! Android speech for Ultron: the phone's own recognizer (listen) and
//! text-to-speech (speak, stop). Android's WebView has no Web Speech API,
//! so the HUD reaches these through Tauri. On other platforms it does nothing.

use tauri::{
    plugin::{Builder, TauriPlugin},
    Runtime,
};

pub fn init<R: Runtime>() -> TauriPlugin<R> {
    Builder::new("ultronvoice")
        .setup(|_app, _api| {
            #[cfg(target_os = "android")]
            _api.register_android_plugin("com.ultron.voice", "VoicePlugin")?;
            Ok(())
        })
        .build()
}
