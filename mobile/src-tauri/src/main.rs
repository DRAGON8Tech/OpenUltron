// Desktop entry point, only for `tauri dev` on a PC. The phone uses lib.rs.
#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

fn main() {
    ultron_phone_lib::run()
}
