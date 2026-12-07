mod hid_win32;
mod protocol;

use anyhow::Result;
use mdns_sd::{ServiceDaemon, ServiceInfo};
use protocol::{build_pairing_uri, encode_frame, generate_server_identity, tv_apps_payload, IncomingFrame, MAX_FRAME_BYTES};
use serde_json::json;
use std::sync::atomic::{AtomicI64, Ordering};
use std::sync::Arc;
use sysinfo::System;
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::{TcpListener, TcpStream};
use tokio::sync::Mutex;
use tokio_rustls::TlsAcceptor;

const DEFAULT_PORT: u16 = 8443;

#[tokio::main]
async fn main() -> Result<()> {
    let _ = rustls::crypto::ring::default_provider().install_default();

    let hostname = gethostname::gethostname()
        .to_string_lossy()
        .trim()
        .to_string();
    let host_label = if hostname.is_empty() {
        "Windows-PC".to_string()
    } else {
        hostname
    };

    let identity = Arc::new(generate_server_identity(&host_label)?);
    let acceptor = TlsAcceptor::from(identity.server_config.clone());

    let listener = TcpListener::bind(("0.0.0.0", DEFAULT_PORT)).await?;
    let local_ip = local_ip_address::local_ip()
        .map(|ip| ip.to_string())
        .unwrap_or_else(|_| "127.0.0.1".to_string());

    // Advertise _airmouse._tcp.local. for AirMouse Android auto-discovery
    let _mdns_guard = start_mdns(&host_label, &local_ip, DEFAULT_PORT);

    let pairing_uri = build_pairing_uri(
        &local_ip,
        DEFAULT_PORT,
        &identity.fingerprint_sha256,
        &identity.pin_code,
        &host_label,
    );

    println!("=============================================================");
    println!("  AirMouse Windows Desktop Receiver (TLS 1.3 + mDNS)");
    println!("  Copyright 2026 Jashed");
    println!("=============================================================");
    println!("  Host Name   : {host_label}");
    println!("  Local IP    : {local_ip}:{DEFAULT_PORT}");
    println!("  Pairing PIN : {}", identity.pin_code);
    println!("  SHA-256 FP  : {}", identity.fingerprint_sha256);
    println!();
    println!("  Pairing Link (paste in AirMouse -> Devices -> Pair with link):");
    println!("  {pairing_uri}");
    println!("=============================================================");
    println!("Waiting for AirMouse Android connection...");

    loop {
        let (stream, peer_addr) = listener.accept().await?;
        let acceptor_clone = acceptor.clone();
        let identity_clone = identity.clone();
        let label_clone = host_label.clone();

        tokio::spawn(async move {
            if let Err(err) = handle_client(stream, acceptor_clone, identity_clone, &label_clone).await {
                eprintln!("[{peer_addr}] Session closed: {err}");
            }
        });
    }
}

fn start_mdns(host_label: &str, ip: &str, port: u16) -> Option<ServiceDaemon> {
    let mdns = ServiceDaemon::new().ok()?;
    let service_type = "_airmouse._tcp.local.";
    let instance_name = host_label.replace(' ', "-");
    let host_fqdn = format!("{instance_name}.local.");
    let info = ServiceInfo::new(service_type, &instance_name, &host_fqdn, ip, port, None).ok()?;
    mdns.register(info).ok()?;
    Some(mdns)
}

async fn handle_client(
    stream: TcpStream,
    acceptor: TlsAcceptor,
    identity: Arc<protocol::ServerIdentity>,
    host_label: &str,
) -> Result<()> {
    let peer = stream.peer_addr()?;
    stream.set_nodelay(true)?;
    let tls_stream = acceptor.accept(stream).await?;
    println!("[{peer}] TLS 1.3 handshake complete");

    let (mut reader, writer) = tokio::io::split(tls_stream);
    let writer = Arc::new(Mutex::new(writer));
    let out_seq = Arc::new(AtomicI64::new(1));

    // Push initial desktop telemetry and allowlisted TV/desktop web apps
    {
        let mut sys = System::new_all();
        sys.refresh_cpu_all();
        let cpu = sys.global_cpu_usage().round() as i32;
        let info_frame = encode_frame(
            &out_seq,
            "system_info",
            json!({
                "os": format!("Windows ({host_label})"),
                "cpu": cpu.clamp(0, 100),
                "monitors": 1,
                "resolution": "Primary"
            }),
        )?;
        let apps_frame = encode_frame(&out_seq, "tv_apps_list", tv_apps_payload())?;
        let mut w = writer.lock().await;
        w.write_all(&info_frame).await?;
        w.write_all(&apps_frame).await?;
        w.flush().await?;
    }

    let mut last_seq = -1i64;
    let mut prev_buttons = 0i32;
    let mut authenticated = false;

    loop {
        let mut len_buf = [0u8; 4];
        if reader.read_exact(&mut len_buf).await.is_err() {
            break;
        }
        let frame_len = u32::from_be_bytes(len_buf) as usize;
        if frame_len == 0 || frame_len > MAX_FRAME_BYTES {
            anyhow::bail!("Invalid frame length: {frame_len}");
        }

        let mut body = vec![0u8; frame_len];
        reader.read_exact(&mut body).await?;
        let frame: IncomingFrame = serde_json::from_slice(&body)?;
        if frame.v != 1 || frame.seq <= last_seq {
            anyhow::bail!("Replay or invalid version seq={}", frame.seq);
        }
        last_seq = frame.seq;

        match frame.frame_type.as_str() {
            "auth_pair" => {
                let pin = frame.payload.get("pin").and_then(|v| v.as_str()).unwrap_or("");
                if pin == identity.pin_code {
                    authenticated = true;
                    println!("[{peer}] Pairing PIN verified");
                } else {
                    anyhow::bail!("Invalid pairing PIN");
                }
            }
            "ping" => {
                let pong = encode_frame(&out_seq, "pong", json!({}))?;
                let mut w = writer.lock().await;
                w.write_all(&pong).await?;
                w.flush().await?;
            }
            "mouse_move" => {
                let dx = frame.payload.get("dx").and_then(|v| v.as_i64()).unwrap_or(0) as i32;
                let dy = frame.payload.get("dy").and_then(|v| v.as_i64()).unwrap_or(0) as i32;
                let btn = frame.payload.get("buttons").and_then(|v| v.as_i64()).unwrap_or(0) as i32;
                hid_win32::send_mouse(btn, &mut prev_buttons, dx, dy);
            }
            "mouse_btn" => {
                let btn = frame.payload.get("buttons").and_then(|v| v.as_i64()).unwrap_or(0) as i32;
                hid_win32::send_mouse(btn, &mut prev_buttons, 0, 0);
            }
            "scroll" => {
                let v = frame.payload.get("v").and_then(|v| v.as_i64()).unwrap_or(0) as i32;
                let h = frame.payload.get("h").and_then(|v| v.as_i64()).unwrap_or(0) as i32;
                hid_win32::send_scroll(v, h);
            }
            "key" => {
                let mod_mask = frame.payload.get("mod").and_then(|v| v.as_u64()).unwrap_or(0) as u8;
                let keys_csv = frame.payload.get("keys").and_then(|v| v.as_str()).unwrap_or("");
                let keys: Vec<u8> = keys_csv
                    .split(',')
                    .filter_map(|s| s.trim().parse::<u8>().ok())
                    .collect();
                hid_win32::send_hid_keyboard(mod_mask, &keys);
            }
            "consumer" => {
                let usage = frame.payload.get("usage").and_then(|v| v.as_u64()).unwrap_or(0) as u16;
                hid_win32::send_consumer_usage(usage);
            }
            "text_unicode" => {
                if let Some(txt) = frame.payload.get("text").and_then(|v| v.as_str()) {
                    hid_win32::send_unicode_text(txt);
                }
            }
            "clipboard_set" => {
                if let Some(txt) = frame.payload.get("text").and_then(|v| v.as_str()) {
                    let _ = hid_win32::set_clipboard_text(txt);
                }
            }
            "power_action" => {
                if let Some(action) = frame.payload.get("action").and_then(|v| v.as_str()) {
                    if authenticated {
                        hid_win32::execute_power_action(action);
                    } else {
                        eprintln!("[{peer}] Ignored power_action '{action}': connect with pairing link or PIN first");
                    }
                }
            }
            "launch_app" | "launch_tv_app" => {
                if let Some(app_id) = frame.payload.get("appId").and_then(|v| v.as_str()) {
                    hid_win32::launch_allowlisted_app(app_id);
                }
            }
            "cast_browser" => {
                let action = frame.payload.get("action").and_then(|v| v.as_str()).unwrap_or("open");
                let url = frame.payload.get("url").and_then(|v| v.as_str()).unwrap_or("");
                match action {
                    "open" => hid_win32::open_browser_url(url),
                    "back" => hid_win32::send_consumer_usage(0x0224),
                    "forward" => hid_win32::send_consumer_usage(0x0225),
                    "refresh" => hid_win32::send_consumer_usage(0x0227),
                    _ => {}
                }
            }
            "cast_media" | "cast_stop" | "file_meta" => {
                println!("[{peer}] Received {}: {}", frame.frame_type, frame.payload);
            }
            other => {
                eprintln!("[{peer}] Ignored unknown frame type: {other}");
            }
        }
    }

    // Release any held mouse buttons on disconnect
    hid_win32::send_mouse(0, &mut prev_buttons, 0, 0);
    Ok(())
}
