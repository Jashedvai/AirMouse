package com.example.network

import android.net.Uri
import android.util.Base64
import org.json.JSONObject
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicLong

data class PairingPayload(
    val host: String,
    val port: Int,
    val fingerprintSha256: String,
    val pinCode: String,
    val hostName: String
)

enum class PowerAction(val wireName: String) {
    LOCK("lock"),
    SLEEP("sleep"),
    RESTART("restart"),
    SHUTDOWN("shutdown")
}

object ProtocolAllowlist {
    const val TYPE_AUTH_PAIR = "auth_pair"
    const val TYPE_PING = "ping"
    const val TYPE_PONG = "pong"
    const val TYPE_MOUSE_MOVE = "mouse_move"
    const val TYPE_MOUSE_BTN = "mouse_btn"
    const val TYPE_SCROLL = "scroll"
    const val TYPE_KEY = "key"
    const val TYPE_CONSUMER = "consumer"
    const val TYPE_TEXT_UNICODE = "text_unicode"
    const val TYPE_CLIPBOARD_SET = "clipboard_set"
    const val TYPE_POWER_ACTION = "power_action"
    const val TYPE_LAUNCH_APP = "launch_app"
    const val TYPE_LAUNCH_TV_APP = "launch_tv_app"
    const val TYPE_CAST_MEDIA = "cast_media"
    const val TYPE_CAST_BROWSER = "cast_browser"
    const val TYPE_CAST_STOP = "cast_stop"
    const val TYPE_TV_APPS_LIST = "tv_apps_list"
    const val TYPE_SYSTEM_INFO = "system_info"
    const val TYPE_FILE_META = "file_meta"

    val ALLOWED_INCOMING = setOf(TYPE_PONG, TYPE_SYSTEM_INFO, TYPE_AUTH_PAIR, TYPE_TV_APPS_LIST)
    const val MAX_FRAME_BYTES = 65_536
}

/**
 * Cryptographic frame builder and validator with monotonic sequence numbers
 * and random nonces to prevent replay and oversized packet attacks.
 */
class ProtocolCodec {
    private val sequence = AtomicLong(1L)
    private val secureRandom = SecureRandom()

    fun resetSequence() {
        sequence.set(1L)
    }

    fun buildFrame(type: String, payloadBuilder: JSONObject.() -> Unit = {}): ByteArray {
        val nonceBytes = ByteArray(12)
        secureRandom.nextBytes(nonceBytes)
        val nonce = Base64.encodeToString(nonceBytes, Base64.NO_WRAP)

        val root = JSONObject().apply {
            put("v", 1)
            put("type", type)
            put("seq", sequence.getAndIncrement())
            put("ts", System.currentTimeMillis())
            put("nonce", nonce)
            put("payload", JSONObject().apply(payloadBuilder))
        }
        val body = root.toString().toByteArray(Charsets.UTF_8)
        // 4-byte big-endian length prefix + UTF-8 JSON body
        val len = body.size
        val packet = ByteArray(4 + len)
        packet[0] = ((len ushr 24) and 0xFF).toByte()
        packet[1] = ((len ushr 16) and 0xFF).toByte()
        packet[2] = ((len ushr 8) and 0xFF).toByte()
        packet[3] = (len and 0xFF).toByte()
        System.arraycopy(body, 0, packet, 4, len)
        return packet
    }

    fun parseAndValidateIncoming(
        rawBytes: ByteArray,
        lastSeenSeq: Long
    ): Result<Pair<Long, JSONObject>> {
        if (rawBytes.size > ProtocolAllowlist.MAX_FRAME_BYTES) {
            return Result.failure(IllegalArgumentException("Packet exceeds max size"))
        }
        return runCatching {
            val obj = JSONObject(String(rawBytes, Charsets.UTF_8))
            val type = obj.optString("type")
            require(type in ProtocolAllowlist.ALLOWED_INCOMING) { "Disallowed frame type: $type" }
            val seq = obj.optLong("seq", -1L)
            require(seq > lastSeenSeq) { "Replay or out-of-order sequence: $seq <= $lastSeenSeq" }
            seq to obj
        }
    }

    companion object {
        fun parsePairingUri(raw: String): PairingPayload? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            if (!trimmed.startsWith("airmouse://", ignoreCase = true)) return null
            val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
            val host = uri.getQueryParameter("host")?.trim().orEmpty()
            val port = uri.getQueryParameter("port")?.toIntOrNull()?.takeIf { it in 1024..65535 }
                ?: 8443
            val fp = uri.getQueryParameter("fp")?.trim().orEmpty()
            val pin = uri.getQueryParameter("pin")?.trim().orEmpty()
            val name = uri.getQueryParameter("name")?.trim()?.takeIf { it.isNotEmpty() } ?: host
            if (host.isEmpty()) return null
            return PairingPayload(
                host = host,
                port = port,
                fingerprintSha256 = fp,
                pinCode = pin,
                hostName = name
            )
        }

        fun isValidHostOrIp(input: String): Boolean {
            val trimmed = input.trim()
            if (trimmed.isEmpty() || trimmed.length > 253) return false
            if (trimmed.any { it.isWhitespace() || it == ';' || it == '/' }) return false
            return true
        }
    }
}
