package com.athuls.xiaomismarthome

import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Read-only Xiaomi miIO LAN client. Never logs or exposes the device token. */
internal class MiioClient(private val ip: String, tokenHex: String) {
    private val token = tokenHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private val address = InetAddress.getByName(ip)

    init { require(token.size == 16) { "Saved token is invalid. Re-enter it in Settings." } }

    fun getDeviceInfo(): String {
        DatagramSocket().use { socket ->
            socket.soTimeout = 4000
            val hello = ByteArray(32) { 0xFF.toByte() }
            hello[0] = 0x21
            hello[1] = 0x31
            hello[2] = 0
            hello[3] = 32
            socket.send(DatagramPacket(hello, hello.size, address, 54321))
            val helloReply = receive(socket)
            if (helloReply.size != 32 || helloReply[0] != 0x21.toByte() || helloReply[1] != 0x31.toByte()) {
                throw IllegalStateException("Unexpected reply. Confirm the purifier IP address.")
            }

            // Some provisioned Xiaomi firmware hides the token in the hello response
            // by returning 16 zeroes or 16 FF bytes. Only compare when a real token
            // is disclosed; otherwise authenticate the encrypted request with our
            // securely stored token.
            val deviceToken = helloReply.copyOfRange(16, 32)
            val tokenHidden = deviceToken.all { it == 0.toByte() } ||
                deviceToken.all { it == 0xFF.toByte() }
            if (!tokenHidden && !MessageDigest.isEqual(deviceToken, token)) {
                throw IllegalStateException("The purifier disclosed a different token. Recheck the token saved in Settings.")
            }

            val deviceId = helloReply.copyOfRange(8, 12)
            val deviceStamp = readUInt32(helloReply, 12)
            val requestId = 1
            val payload = JSONObject().put("id", requestId).put("method", "miIO.info")
                .put("params", org.json.JSONArray()).toString().toByteArray(Charsets.UTF_8) + byteArrayOf(0)
            val encrypted = crypt(Cipher.ENCRYPT_MODE, payload)
            val packet = ByteArray(32 + encrypted.size)
            packet[0] = 0x21
            packet[1] = 0x31
            putUInt16(packet, 2, packet.size)
            putUInt32(packet, 4, 0)
            deviceId.copyInto(packet, 8)
            putUInt32(packet, 12, deviceStamp + 1)
            encrypted.copyInto(packet, 32)
            token.copyInto(packet, 16)
            md5(packet).copyInto(packet, 16)
            socket.send(DatagramPacket(packet, packet.size, address, 54321))
            val reply = receive(socket)
            if (reply.size < 48 || reply[0] != 0x21.toByte() || reply[1] != 0x31.toByte()) {
                throw IllegalStateException("Invalid response from purifier.")
            }
            val encryptedReply = reply.copyOfRange(32, reply.size)
            val checksumInput = reply.copyOf()
            token.copyInto(checksumInput, 16)
            if (!MessageDigest.isEqual(md5(checksumInput), reply.copyOfRange(16, 32))) {
                throw IllegalStateException("Response authentication failed. Check the saved token.")
            }
            val plain = crypt(Cipher.DECRYPT_MODE, encryptedReply)
            val json = JSONObject(String(plain, Charsets.UTF_8).trimEnd('\\u0000'))
            if (json.optInt("id", -1) != requestId) throw IllegalStateException("Unexpected response ID from purifier.")
            val info = json.optJSONObject("result") ?: throw IllegalStateException(json.optString("error", "Purifier returned no device information."))
            val foundModel = info.optString("model", "Unknown model")
            val firmware = info.optString("fw_ver", "Unknown")
            val mac = info.optString("mac", "")
            return buildString {
                append("Device: ").append(foundModel)
                append("\\nFirmware: ").append(firmware)
                if (mac.isNotBlank()) append("\\nMAC: ").append(mac)
            }
        }
    }

    private fun receive(socket: DatagramSocket): ByteArray {
        val buffer = ByteArray(2048)
        val packet = DatagramPacket(buffer, buffer.size)
        socket.receive(packet)
        if (packet.address != address) throw IllegalStateException("Reply came from an unexpected device.")
        return packet.data.copyOf(packet.length)
    }

    private fun crypt(mode: Int, input: ByteArray): ByteArray {
        val key = md5(token)
        val iv = md5(key + token)
        return Cipher.getInstance("AES/CBC/PKCS5Padding").run {
            init(mode, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
            doFinal(input)
        }
    }

    private fun md5(data: ByteArray): ByteArray = MessageDigest.getInstance("MD5").digest(data)
    private fun readUInt32(data: ByteArray, offset: Int): Long =
        ((data[offset].toLong() and 255) shl 24) or ((data[offset + 1].toLong() and 255) shl 16) or
        ((data[offset + 2].toLong() and 255) shl 8) or (data[offset + 3].toLong() and 255)
    private fun putUInt16(data: ByteArray, offset: Int, value: Int) {
        data[offset] = (value ushr 8).toByte(); data[offset + 1] = value.toByte()
    }
    private fun putUInt32(data: ByteArray, offset: Int, value: Long) {
        data[offset] = (value ushr 24).toByte(); data[offset + 1] = (value ushr 16).toByte()
        data[offset + 2] = (value ushr 8).toByte(); data[offset + 3] = value.toByte()
    }
}
