use anyhow::Result;
use std::process::Command;

/// Translates AirMouse HID mouse/keyboard/consumer/unicode/power/app actions
/// into native Windows Win32 SendInput events and safe system actions.
pub fn send_mouse(buttons_mask: i32, prev_buttons: &mut i32, dx: i32, dy: i32) {
    #[cfg(windows)]
    unsafe {
        use windows_sys::Win32::UI::Input::KeyboardAndMouse::{
            SendInput, INPUT, INPUT_0, INPUT_MOUSE, MOUSEEVENTF_LEFTDOWN, MOUSEEVENTF_LEFTUP,
            MOUSEEVENTF_MIDDLEDOWN, MOUSEEVENTF_MIDDLEUP, MOUSEEVENTF_MOVE, MOUSEEVENTF_RIGHTDOWN,
            MOUSEEVENTF_RIGHTUP, MOUSEEVENTF_XDOWN, MOUSEEVENTF_XUP, MOUSEINPUT,
        };

        let mut flags = 0u32;
        let mut mouse_data = 0u32;

        if dx != 0 || dy != 0 {
            flags |= MOUSEEVENTF_MOVE;
        }

        let changed = *prev_buttons ^ buttons_mask;
        if (changed & 0x01) != 0 {
            flags |= if (buttons_mask & 0x01) != 0 {
                MOUSEEVENTF_LEFTDOWN
            } else {
                MOUSEEVENTF_LEFTUP
            };
        }
        if (changed & 0x02) != 0 {
            flags |= if (buttons_mask & 0x02) != 0 {
                MOUSEEVENTF_RIGHTDOWN
            } else {
                MOUSEEVENTF_RIGHTUP
            };
        }
        if (changed & 0x04) != 0 {
            flags |= if (buttons_mask & 0x04) != 0 {
                MOUSEEVENTF_MIDDLEDOWN
            } else {
                MOUSEEVENTF_MIDDLEUP
            };
        }
        if (changed & 0x08) != 0 {
            flags |= if (buttons_mask & 0x08) != 0 {
                MOUSEEVENTF_XDOWN
            } else {
                MOUSEEVENTF_XUP
            };
            mouse_data = 0x0001; // XBUTTON1 (Back)
        } else if (changed & 0x10) != 0 {
            flags |= if (buttons_mask & 0x10) != 0 {
                MOUSEEVENTF_XDOWN
            } else {
                MOUSEEVENTF_XUP
            };
            mouse_data = 0x0002; // XBUTTON2 (Forward)
        }

        *prev_buttons = buttons_mask;
        if flags == 0 {
            return;
        }

        let input = INPUT {
            r#type: INPUT_MOUSE,
            Anonymous: INPUT_0 {
                mi: MOUSEINPUT {
                    dx,
                    dy,
                    mouseData: mouse_data,
                    dwFlags: flags,
                    time: 0,
                    dwExtraInfo: 0,
                },
            },
        };
        SendInput(1, &input, std::mem::size_of::<INPUT>() as i32);
    }

    #[cfg(not(windows))]
    {
        *prev_buttons = buttons_mask;
        let _ = (dx, dy);
    }
}

pub fn send_scroll(wheel_v: i32, wheel_h: i32) {
    #[cfg(windows)]
    unsafe {
        use windows_sys::Win32::UI::Input::KeyboardAndMouse::{
            SendInput, INPUT, INPUT_0, INPUT_MOUSE, MOUSEEVENTF_HWHEEL, MOUSEEVENTF_WHEEL,
            MOUSEINPUT,
        };
        const WHEEL_DELTA: i32 = 120;
        let mut inputs = Vec::new();
        if wheel_v != 0 {
            inputs.push(INPUT {
                r#type: INPUT_MOUSE,
                Anonymous: INPUT_0 {
                    mi: MOUSEINPUT {
                        dx: 0,
                        dy: 0,
                        mouseData: (wheel_v * WHEEL_DELTA) as u32,
                        dwFlags: MOUSEEVENTF_WHEEL,
                        time: 0,
                        dwExtraInfo: 0,
                    },
                },
            });
        }
        if wheel_h != 0 {
            inputs.push(INPUT {
                r#type: INPUT_MOUSE,
                Anonymous: INPUT_0 {
                    mi: MOUSEINPUT {
                        dx: 0,
                        dy: 0,
                        mouseData: (wheel_h * WHEEL_DELTA) as u32,
                        dwFlags: MOUSEEVENTF_HWHEEL,
                        time: 0,
                        dwExtraInfo: 0,
                    },
                },
            });
        }
        if !inputs.is_empty() {
            SendInput(
                inputs.len() as u32,
                inputs.as_ptr(),
                std::mem::size_of::<INPUT>() as i32,
            );
        }
    }

    #[cfg(not(windows))]
    let _ = (wheel_v, wheel_h);
}

pub fn send_hid_keyboard(modifier_mask: u8, hid_keys: &[u8]) {
    #[cfg(windows)]
    unsafe {
        use windows_sys::Win32::UI::Input::KeyboardAndMouse::{
            SendInput, INPUT, INPUT_0, INPUT_KEYBOARD, KEYBDINPUT, KEYEVENTF_KEYUP,
        };

        let mut mod_vks = Vec::new();
        if (modifier_mask & 0x01) != 0 { mod_vks.push(0xA2u16); } // VK_LCONTROL
        if (modifier_mask & 0x02) != 0 { mod_vks.push(0xA0u16); } // VK_LSHIFT
        if (modifier_mask & 0x04) != 0 { mod_vks.push(0xA4u16); } // VK_LMENU
        if (modifier_mask & 0x08) != 0 { mod_vks.push(0x5Bu16); } // VK_LWIN
        if (modifier_mask & 0x10) != 0 { mod_vks.push(0xA3u16); } // VK_RCONTROL
        if (modifier_mask & 0x20) != 0 { mod_vks.push(0xA1u16); } // VK_RSHIFT
        if (modifier_mask & 0x40) != 0 { mod_vks.push(0xA5u16); } // VK_RMENU
        if (modifier_mask & 0x80) != 0 { mod_vks.push(0x5Cu16); } // VK_RWIN

        let key_vks: Vec<u16> = hid_keys.iter().filter_map(|&k| hid_usage_to_vk(k)).collect();
        if mod_vks.is_empty() && key_vks.is_empty() {
            return;
        }

        let mut inputs = Vec::new();
        for &vk in &mod_vks {
            inputs.push(make_vk_input(vk, 0));
        }
        for &vk in &key_vks {
            inputs.push(make_vk_input(vk, 0));
        }
        for &vk in key_vks.iter().rev() {
            inputs.push(make_vk_input(vk, KEYEVENTF_KEYUP));
        }
        for &vk in mod_vks.iter().rev() {
            inputs.push(make_vk_input(vk, KEYEVENTF_KEYUP));
        }

        SendInput(
            inputs.len() as u32,
            inputs.as_ptr(),
            std::mem::size_of::<INPUT>() as i32,
        );

        fn make_vk_input(vk: u16, flags: u32) -> INPUT {
            INPUT {
                r#type: INPUT_KEYBOARD,
                Anonymous: INPUT_0 {
                    ki: KEYBDINPUT {
                        wVk: vk,
                        wScan: 0,
                        dwFlags: flags,
                        time: 0,
                        dwExtraInfo: 0,
                    },
                },
            }
        }
    }

    #[cfg(not(windows))]
    let _ = (modifier_mask, hid_keys);
}

pub fn send_consumer_usage(usage: u16) {
    #[cfg(windows)]
    unsafe {
        use windows_sys::Win32::UI::Input::KeyboardAndMouse::{
            SendInput, INPUT, INPUT_0, INPUT_KEYBOARD, KEYBDINPUT, KEYEVENTF_KEYUP,
        };
        let vk = match usage {
            0x00CD => Some(0xB3u16), // VK_MEDIA_PLAY_PAUSE
            0x00B7 => Some(0xB2u16), // VK_MEDIA_STOP
            0x00B5 => Some(0xB0u16), // VK_MEDIA_NEXT_TRACK
            0x00B6 => Some(0xB1u16), // VK_MEDIA_PREV_TRACK
            0x00E2 => Some(0xADu16), // VK_VOLUME_MUTE
            0x00E9 => Some(0xAFu16), // VK_VOLUME_UP
            0x00EA => Some(0xAEu16), // VK_VOLUME_DOWN
            0x0223 => Some(0xACu16), // VK_BROWSER_HOME
            0x0224 => Some(0xA6u16), // VK_BROWSER_BACK
            0x0225 => Some(0xA7u16), // VK_BROWSER_FORWARD
            0x0227 => Some(0x74u16), // VK_F5 (Refresh)
            _ => None,
        };
        if let Some(vk_code) = vk {
            let inputs = [
                INPUT {
                    r#type: INPUT_KEYBOARD,
                    Anonymous: INPUT_0 {
                        ki: KEYBDINPUT { wVk: vk_code, wScan: 0, dwFlags: 0, time: 0, dwExtraInfo: 0 },
                    },
                },
                INPUT {
                    r#type: INPUT_KEYBOARD,
                    Anonymous: INPUT_0 {
                        ki: KEYBDINPUT {
                            wVk: vk_code,
                            wScan: 0,
                            dwFlags: KEYEVENTF_KEYUP,
                            time: 0,
                            dwExtraInfo: 0,
                        },
                    },
                },
            ];
            SendInput(2, inputs.as_ptr(), std::mem::size_of::<INPUT>() as i32);
        }
    }

    #[cfg(not(windows))]
    let _ = usage;
}

pub fn send_unicode_text(text: &str) {
    #[cfg(windows)]
    unsafe {
        use windows_sys::Win32::UI::Input::KeyboardAndMouse::{
            SendInput, INPUT, INPUT_0, INPUT_KEYBOARD, KEYBDINPUT, KEYEVENTF_KEYUP,
            KEYEVENTF_UNICODE,
        };
        let mut inputs = Vec::new();
        for unit in text.encode_utf16() {
            if unit == b'\n' as u16 {
                inputs.push(INPUT {
                    r#type: INPUT_KEYBOARD,
                    Anonymous: INPUT_0 {
                        ki: KEYBDINPUT { wVk: 0x0D, wScan: 0, dwFlags: 0, time: 0, dwExtraInfo: 0 },
                    },
                });
                inputs.push(INPUT {
                    r#type: INPUT_KEYBOARD,
                    Anonymous: INPUT_0 {
                        ki: KEYBDINPUT {
                            wVk: 0x0D,
                            wScan: 0,
                            dwFlags: KEYEVENTF_KEYUP,
                            time: 0,
                            dwExtraInfo: 0,
                        },
                    },
                });
                continue;
            }
            inputs.push(INPUT {
                r#type: INPUT_KEYBOARD,
                Anonymous: INPUT_0 {
                    ki: KEYBDINPUT {
                        wVk: 0,
                        wScan: unit,
                        dwFlags: KEYEVENTF_UNICODE,
                        time: 0,
                        dwExtraInfo: 0,
                    },
                },
            });
            inputs.push(INPUT {
                r#type: INPUT_KEYBOARD,
                Anonymous: INPUT_0 {
                    ki: KEYBDINPUT {
                        wVk: 0,
                        wScan: unit,
                        dwFlags: KEYEVENTF_UNICODE | KEYEVENTF_KEYUP,
                        time: 0,
                        dwExtraInfo: 0,
                    },
                },
            });
        }
        if !inputs.is_empty() {
            SendInput(
                inputs.len() as u32,
                inputs.as_ptr(),
                std::mem::size_of::<INPUT>() as i32,
            );
        }
    }

    #[cfg(not(windows))]
    let _ = text;
}

pub fn set_clipboard_text(text: &str) -> Result<()> {
    #[cfg(windows)]
    {
        clipboard_win::set_clipboard_string(text)
            .map_err(|e| anyhow::anyhow!("Clipboard write failed: {e}"))?;
    }
    #[cfg(not(windows))]
    let _ = text;
    Ok(())
}

pub fn execute_power_action(action: &str) {
    match action {
        "lock" => {
            #[cfg(windows)]
            unsafe {
                windows_sys::Win32::System::Shutdown::LockWorkStation();
            }
        }
        "sleep" => {
            let _ = Command::new("rundll32.exe")
                .args(["powrprof.dll,SetSuspendState", "0,1,0"])
                .spawn();
        }
        "restart" => {
            let _ = Command::new("shutdown.exe").args(["/r", "/t", "3"]).spawn();
        }
        "shutdown" => {
            let _ = Command::new("shutdown.exe").args(["/s", "/t", "3"]).spawn();
        }
        _ => {}
    }
}

pub fn launch_allowlisted_app(app_id: &str) {
    let target_url = match app_id {
        "browser" => Some("https://www.google.com"),
        "youtube" => Some("https://www.youtube.com"),
        "netflix" => Some("https://www.netflix.com"),
        "prime_video" => Some("https://www.primevideo.com"),
        "disney_plus" => Some("https://www.disneyplus.com"),
        "spotify" => Some("https://open.spotify.com"),
        _ => None,
    };
    if let Some(url) = target_url {
        open_browser_url(url);
    } else if app_id == "files" {
        let _ = Command::new("explorer.exe").spawn();
    }
}

pub fn open_browser_url(url: &str) {
    let trimmed = url.trim();
    if !trimmed.starts_with("http://") && !trimmed.starts_with("https://") {
        return;
    }
    #[cfg(windows)]
    {
        let _ = Command::new("cmd").args(["/C", "start", "", trimmed]).spawn();
    }
}

#[allow(dead_code)]
fn hid_usage_to_vk(usage: u8) -> Option<u16> {
    match usage {
        0x04..=0x1D => Some(0x41 + (usage - 0x04) as u16), // A..Z
        0x1E..=0x26 => Some(0x31 + (usage - 0x1E) as u16), // 1..9
        0x27 => Some(0x30),                                // 0
        0x28 => Some(0x0D),                                // Enter
        0x29 => Some(0x1B),                                // Esc
        0x2A => Some(0x08),                                // Backspace
        0x2B => Some(0x09),                                // Tab
        0x2C => Some(0x20),                                // Space
        0x2D => Some(0xBD),                                // -
        0x2E => Some(0xBB),                                // =
        0x2F => Some(0xDB),                                // [
        0x30 => Some(0xDD),                                // ]
        0x31 => Some(0xDC),                                // \
        0x33 => Some(0xBA),                                // ;
        0x34 => Some(0xDE),                                // '
        0x35 => Some(0xC0),                                // `
        0x36 => Some(0xBC),                                // ,
        0x37 => Some(0xBE),                                // .
        0x38 => Some(0xBF),                                // /
        0x39 => Some(0x14),                                // Caps Lock
        0x3A..=0x45 => Some(0x70 + (usage - 0x3A) as u16), // F1..F12
        0x46 => Some(0x2C),                                // PrintScreen
        0x49 => Some(0x2D),                                // Insert
        0x4A => Some(0x24),                                // Home
        0x4B => Some(0x21),                                // Page Up
        0x4C => Some(0x2E),                                // Delete
        0x4D => Some(0x23),                                // End
        0x4E => Some(0x22),                                // Page Down
        0x4F => Some(0x27),                                // Right
        0x50 => Some(0x25),                                // Left
        0x51 => Some(0x28),                                // Down
        0x52 => Some(0x26),                                // Up
        0x53 => Some(0x90),                                // Num Lock
        0x54 => Some(0x6F),                                // KP /
        0x55 => Some(0x6A),                                // KP *
        0x56 => Some(0x6D),                                // KP -
        0x57 => Some(0x6B),                                // KP +
        0x58 => Some(0x0D),                                // KP Enter
        0x59..=0x61 => Some(0x61 + (usage - 0x59) as u16), // KP 1..9
        0x62 => Some(0x60),                                // KP 0
        0x63 => Some(0x6E),                                // KP .
        0x65 => Some(0x5D),                                // Menu/Apps
        _ => None,
    }
}
