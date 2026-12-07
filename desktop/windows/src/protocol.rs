use anyhow::Result;
use rcgen::{CertificateParams, DnType, KeyPair};
use rustls::pki_types::{CertificateDer, PrivateKeyDer, PrivatePkcs8KeyDer};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use sha2::{Digest, Sha256};
use std::sync::atomic::{AtomicI64, Ordering};
use std::sync::Arc;
use std::time::{SystemTime, UNIX_EPOCH};

pub const MAX_FRAME_BYTES: usize = 65_536;

#[derive(Debug, Deserialize)]
pub struct IncomingFrame {
    pub v: u32,
    #[serde(rename = "type")]
    pub frame_type: String,
    pub seq: i64,
    #[serde(default)]
    pub payload: Value,
}

#[derive(Debug, Serialize)]
pub struct OutgoingFrame {
    pub v: u32,
    #[serde(rename = "type")]
    pub frame_type: String,
    pub seq: i64,
    pub ts: u128,
    pub nonce: String,
    pub payload: Value,
}

pub struct ServerIdentity {
    pub server_config: Arc<rustls::ServerConfig>,
    pub fingerprint_sha256: String,
    pub pin_code: String,
}

pub fn generate_server_identity(hostname: &str) -> Result<ServerIdentity> {
    let mut params = CertificateParams::new(vec![
        hostname.to_string(),
        "localhost".to_string(),
        "airmouse.local".to_string(),
    ])?;
    params
        .distinguished_name
        .push(DnType::CommonName, format!("AirMouse ({hostname})"));

    let key_pair = KeyPair::generate()?;
    let cert = params.self_signed(&key_pair)?;
    let cert_der = cert.der().to_vec();
    let key_der = key_pair.serialize_der();

    let mut hasher = Sha256::new();
    hasher.update(&cert_der);
    let digest = hasher.finalize();
    let fingerprint_sha256: String = digest.iter().map(|b| format!("{b:02x}")).collect();

    let config = rustls::ServerConfig::builder()
        .with_no_client_auth()
        .with_single_cert(
            vec![CertificateDer::from(cert_der)],
            PrivateKeyDer::Pkcs8(PrivatePkcs8KeyDer::from(key_der)),
        )?;

    let pin_num: u32 = rand::random::<u32>() % 900_000 + 100_000;
    Ok(ServerIdentity {
        server_config: Arc::new(config),
        fingerprint_sha256,
        pin_code: pin_num.to_string(),
    })
}

pub fn build_pairing_uri(host: &str, port: u16, fp: &str, pin: &str, name: &str) -> String {
    format!(
        "airmouse://pair?host={}&port={}&fp={}&pin={}&name={}",
        urlencoding::encode(host),
        port,
        urlencoding::encode(fp),
        urlencoding::encode(pin),
        urlencoding::encode(name),
    )
}

pub fn encode_frame(seq_counter: &AtomicI64, frame_type: &str, payload: Value) -> Result<Vec<u8>> {
    let ts = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap_or_default()
        .as_millis();
    let frame = OutgoingFrame {
        v: 1,
        frame_type: frame_type.to_string(),
        seq: seq_counter.fetch_add(1, Ordering::Relaxed),
        ts,
        nonce: format!("{:016x}", rand::random::<u64>()),
        payload,
    };
    let body = serde_json::to_vec(&frame)?;
    let len = (body.len() as u32).to_be_bytes();
    let mut packet = Vec::with_capacity(4 + body.len());
    packet.extend_from_slice(&len);
    packet.extend_from_slice(&body);
    Ok(packet)
}

pub fn tv_apps_payload() -> Value {
    json!({
        "apps": [
            { "id": "youtube", "title": "YouTube" },
            { "id": "netflix", "title": "Netflix" },
            { "id": "prime_video", "title": "Prime Video" },
            { "id": "disney_plus", "title": "Disney+" },
            { "id": "spotify", "title": "Spotify" },
            { "id": "browser", "title": "Web Browser" }
        ]
    })
}
