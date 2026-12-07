# AirMouse Windows Receiver (`AirMouseReceiver.exe`)

Portable Windows desktop receiver for **AirMouse** over local Wi-Fi (TLS 1.3 + mDNS `_airmouse._tcp.` on port `8443`).

## Building `AirMouseReceiver.exe` on Windows
1. Export or push this project to your Windows PC (or trigger the included GitHub Actions workflow `.github/workflows/build-windows-exe.yml` to download `AirMouseReceiver.exe` as a release artifact).
2. In PowerShell inside `desktop/windows/`:
   ```powershell
   .\build_exe.ps1
   ```
   This installs Rust if missing, compiles a standalone `AirMouseReceiver.exe`, and places it in `desktop/windows/AirMouseReceiver.exe`.

## Connecting from the AirMouse Android App
1. Double-click `AirMouseReceiver.exe` on your Windows laptop (allow Private Network access in Windows Defender Firewall on TCP `8443` / mDNS UDP `5353` when prompted).
2. Keep both your phone and laptop on the **same Wi-Fi network**.
3. On your Android phone, open **AirMouse -> Devices**:
   - **Auto-discovery**: Tap **Discover** and select your laptop under `_airmouse._tcp.`.
   - **Full PIN + fingerprint pairing** (enables Power controls as well): Copy the `airmouse://pair?...` link printed in the receiver window, paste it into **Paste pairing link**, and tap **Pair with link**, or type the IP, port `8443`, and 6-digit PIN manually.

© 2026 Jashed
