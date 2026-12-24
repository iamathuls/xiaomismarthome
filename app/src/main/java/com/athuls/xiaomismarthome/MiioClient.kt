package com.athuls.xiaomismarthome

import org.json.JSONArray
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

internal data class VacuumRoom(val id: Int, val name: String)

/** Xiaomi miIO LAN client. Never logs or exposes the device token. */
internal class MiioClient(private val ip: String, tokenHex: String) {
    private val token = tokenHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private val address = InetAddress.getByName(ip)

    init { require(token.size == 16) { "Saved token is invalid. Re-enter it in Settings." } }

    fun getDeviceInfo(): String {
        val info = request("miIO.info", JSONArray()).optJSONObject("result")
            ?: throw IllegalStateException("Device returned no device information.")
        return buildString {
            append("Device: ").append(info.optString("model", "Unknown model"))
            append("\nFirmware: ").append(info.optString("fw_ver", "Unknown"))
            val mac = info.optString("mac", "")
            if (mac.isNotBlank()) append("\nMAC: ").append(mac)
        }
    }

    /** Reads the S10 MIoT status and battery properties without changing device state. */
    fun readVacuumStatus(): String {
        val params = JSONArray()
        val properties = listOf(2 to 1, 2 to 2, 2 to 4, 2 to 8, 3 to 1)
        properties.forEach { (siid, piid) ->
            params.put(JSONObject().put("did", "prop." + siid + "." + piid).put("siid", siid).put("piid", piid))
        }
        val response = request("get_properties", params)
        val values = response.optJSONArray("result")
            ?: throw IllegalStateException("Vacuum did not return MIoT properties.")
        val byProperty = mutableMapOf<Pair<Int, Int>, JSONObject>()
        for (i in 0 until values.length()) {
            val item = values.optJSONObject(i) ?: continue
            byProperty[item.optInt("siid") to item.optInt("piid")] = item
        }
        fun property(siid: Int, piid: Int): Any? {
            val item = byProperty[siid to piid] ?: return null
            if (item.optInt("code", -1) != 0 || !item.has("value")) return null
            return item.opt("value")
        }
        fun valueText(value: Any?): String =
            if (value == null || value == JSONObject.NULL) "Unavailable" else value.toString()
        val statusValue = (property(2, 1) as? Number)?.toInt()
        val status = when (statusValue) {
            0 -> "Sleep"
            1 -> "Idle"
            2 -> "Paused"
            3 -> "Returning to dock"
            4 -> "Charging"
            5 -> "Vacuuming"
            6 -> "Vacuuming and mopping"
            7 -> "Mopping"
            8 -> "Upgrading"
            null -> "Unavailable"
            else -> "Unknown ($statusValue)"
        }
        val modeValue = (property(2, 4) as? Number)?.toInt()
        val mode = when (modeValue) {
            0 -> "Vacuum"
            1 -> "Vacuum + mop"
            2 -> "Mop"
            null -> "Unavailable"
            else -> "Unknown ($modeValue)"
        }
        val sweepTypeValue = (property(2, 8) as? Number)?.toInt()
        val sweepType = when (sweepTypeValue) {
            0 -> "Global"
            1 -> "Mopping"
            2 -> "Edge"
            3 -> "Zone"
            4 -> "Point"
            5 -> "Remote"
            6 -> "Explore"
            7 -> "Room preference"
            8 -> "Floor preference"
            null -> "Unavailable"
            else -> "Unknown ($sweepTypeValue)"
        }
        val battery = property(3, 1)
        val fault = property(2, 2)
        return buildString {
            append("Status: ").append(status)
            append("\nBattery: ").append(if (battery == null) "Unavailable" else valueText(battery) + "%")
            append("\nCleaning mode: ").append(mode)
            append("\nCleaning type: ").append(sweepType)
            append("\nFault code: ").append(valueText(fault))
        }
    }

    /** Reads the current saved map and its room names using read-only map actions. */
    fun readVacuumRooms(): List<VacuumRoom> {
        // The S10 exposes the map list through action 10/1. The current map ID is
        // contained in the returned JSON string; PIID 10/2 can time out on this model.
        val mapListParams = JSONArray().put(
            JSONObject().put("did", "vacuum-get-map-list").put("siid", 10).put("aiid", 1)
                .put("in", JSONArray())
        )
        val mapListResponse = try {
            request("action", mapListParams)
        } catch (e: Exception) {
            throw IllegalStateException("Reading saved map list (map action 10/1) failed: ${e.message ?: e.javaClass.simpleName}", e)
        }
        val mapListResults = mapListResponse.optJSONArray("result")
            ?: throw IllegalStateException("Saved-map response shape unexpected. Top-level keys: ${mapListResponse.keys().asSequence().toList()}. Response: ${mapListResponse.toString().take(900)}")
        val mapListResult = mapListResults.optJSONObject(0)
            ?: throw IllegalStateException("Vacuum returned an invalid saved-map response.")
        val mapListCode = mapListResult.optInt("code", -1)
        if (mapListCode != 0) throw IllegalStateException("Vacuum rejected the saved-map request (MIoT code $mapListCode).")
        val mapListOutput = mapListResult.optJSONArray("out")
            ?: throw IllegalStateException("Vacuum did not return its saved-map list.")
        val mapListText = mapListOutput.optString(0, "")
        val mapArray = runCatching { JSONArray(mapListText) }.getOrElse {
            throw IllegalStateException("Vacuum returned an unreadable saved-map list.")
        }
        val currentMap = (0 until mapArray.length()).asSequence()
            .mapNotNull { mapArray.optJSONObject(it) }
            .firstOrNull { it.optBoolean("cur", false) }
            ?: throw IllegalStateException("No current saved map was identified by the vacuum.")
        val mapId = currentMap.optLong("id", -1L)
        if (mapId < 0L) throw IllegalStateException("Vacuum returned an invalid current map ID.")
        val actionParams = JSONArray().put(
            JSONObject().put("did", "vacuum-get-map-room-list").put("siid", 10).put("aiid", 13)
                .put("in", JSONArray().put(mapId))
        )
        val actionResponse = try {
            request("action", actionParams)
        } catch (e: Exception) {
            throw IllegalStateException("Reading room names (map action 10/13) failed: ${e.message ?: e.javaClass.simpleName}", e)
        }
        val actionResults = actionResponse.optJSONArray("result")
            ?: throw IllegalStateException("Vacuum returned no room-list response.")
        val actionResult = actionResults.optJSONObject(0)
            ?: throw IllegalStateException("Vacuum returned an invalid room-list response.")
        val code = actionResult.optInt("code", 0)
        if (code != 0) throw IllegalStateException("Vacuum rejected the room-list request (MIoT code $code).")
        val output = actionResult.optJSONArray("out")
            ?: throw IllegalStateException("Vacuum did not return its room list.")
        val payload = output.opt(0)
        val roomArray = when (payload) {
            is JSONArray -> payload
            is String -> runCatching { JSONArray(payload) }.getOrElse {
                throw IllegalStateException("Vacuum returned an unreadable room list.")
            }
            is JSONObject -> payload.optJSONArray("rooms")
            else -> null
        } ?: throw IllegalStateException("Vacuum returned an empty or unsupported room list.")
        val rooms = mutableListOf<VacuumRoom>()
        for (i in 0 until roomArray.length()) {
            val room = roomArray.optJSONObject(i) ?: continue
            val id = room.optInt("id", -1)
            val name = room.optString("name", "").trim()
            if (id >= 0 && name.isNotBlank()) rooms.add(VacuumRoom(id, name))
        }
        if (rooms.isEmpty()) throw IllegalStateException("The current map contains no named rooms.")
        return rooms.distinctBy { it.id }
    }

    /** Starts cleaning only the selected map room IDs; IDs are deliberately sent as a CSV string. */
    fun startVacuumRoomCleaning(roomIds: List<Int>): String {
        require(roomIds.isNotEmpty()) { "Select at least one room." }
        require(roomIds.all { it in 0..255 }) { "One or more room IDs are invalid." }
        val ids = roomIds.distinct().joinToString(",")
        val params = JSONArray().put(
            JSONObject().put("did", "set-room-clean").put("siid", 7).put("aiid", 3)
                .put("in", JSONArray().put(ids).put(0).put(1))
        )
        val response = request("action", params)
        val results = response.optJSONArray("result")
            ?: throw IllegalStateException("Vacuum returned no room-cleaning acknowledgement.")
        val item = results.optJSONObject(0)
            ?: throw IllegalStateException("Vacuum returned an invalid room-cleaning acknowledgement.")
        val code = item.optInt("code", -1)
        if (code != 0) throw IllegalStateException("Vacuum rejected room cleaning (MIoT code $code).")
        return "Room cleaning command accepted for room IDs: $ids."
    }

    /** Reads the model-specific MIoT properties; this method does not change device state. */
    fun readPurifierStatus(): String {
        val params = JSONArray()
        val properties = listOf(2 to 1, 2 to 4, 3 to 4, 4 to 1, 4 to 4)
        properties.forEach { (siid, piid) ->
            params.put(JSONObject().put("did", "prop." + siid + "." + piid).put("siid", siid).put("piid", piid))
        }
        val response = request("get_properties", params)
        val values = response.optJSONArray("result")
            ?: throw IllegalStateException("Purifier did not return MIoT properties: " +
                (response.optJSONObject("error")?.optString("message") ?: "unknown response"))
        val byProperty = mutableMapOf<Pair<Int, Int>, JSONObject>()
        for (i in 0 until values.length()) {
            val item = values.optJSONObject(i) ?: continue
            byProperty[item.optInt("siid") to item.optInt("piid")] = item
        }

        fun property(siid: Int, piid: Int): Any? {
            val item = byProperty[siid to piid] ?: return null
            if (item.optInt("code", -1) != 0 || !item.has("value")) return null
            return item.opt("value")
        }
        fun display(value: Any?): String = when (value) {
            null, JSONObject.NULL -> "Unavailable"
            is Boolean -> if (value) "On" else "Off"
            else -> value.toString()
        }
        val power = property(2, 1)
        val modeValue = property(2, 4)
        val mode = when ((modeValue as? Number)?.toInt()) {
            0 -> "Auto"
            1 -> "Sleep"
            2 -> "Manual"
            null -> display(modeValue)
            else -> "Unknown (" + display(modeValue) + ")"
        }
        val pm25 = property(3, 4)
        val filterLife = property(4, 1)
        val filterDays = property(4, 4)
        val powerText = if (power is Number) if (power.toInt() == 1) "On" else "Off" else display(power)
        return buildString {
            append("Power: ").append(powerText)
            append("\nMode: ").append(mode)
            append("\nPM2.5: ").append(if (pm25 == null) "Unavailable" else display(pm25) + " µg/m³")
            append("\nFilter life: ").append(if (filterLife == null) "Unavailable" else display(filterLife) + "%")
            append("\nFilter remaining: ").append(if (filterDays == null) "Unavailable" else display(filterDays) + " days")
        }
    }

    /** Writes only the requested purifier power state. */
    fun setPower(enabled: Boolean): String {
        val params = JSONArray().put(
            JSONObject().put("did", "prop.2.1").put("siid", 2).put("piid", 1).put("value", enabled)
        )
        return setProperty(params, "power")
    }

    /** MIoT mode values for this model: 0 Auto, 1 Sleep, 2 Manual. */
    fun setMode(mode: Int): String {
        require(mode in 0..2) { "Unsupported purifier mode." }
        val params = JSONArray().put(
            JSONObject().put("did", "prop.2.4").put("siid", 2).put("piid", 4).put("value", mode)
        )
        return setProperty(params, "mode")
    }

    private fun setProperty(params: JSONArray, label: String): String {
        val response = request("set_properties", params)
        val results = response.optJSONArray("result")
            ?: throw IllegalStateException("Purifier returned no acknowledgement for the " + label + " change.")
        val item = results.optJSONObject(0)
            ?: throw IllegalStateException("Purifier returned an invalid acknowledgement.")
        val code = item.optInt("code", -1)
        if (code != 0) {
            throw IllegalStateException("Purifier rejected the " + label + " change (MIoT code " + code + ").")
        }
        return "Purifier accepted the " + label + " change."
    }

    private fun request(method: String, params: JSONArray): JSONObject {
        DatagramSocket().use { socket ->
            socket.soTimeout = 5000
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

            // Some provisioned Xiaomi firmware hides the token in the hello response.
            val deviceToken = helloReply.copyOfRange(16, 32)
            val tokenHidden = deviceToken.all { it == 0.toByte() } || deviceToken.all { it == 0xFF.toByte() }
            if (!tokenHidden && !MessageDigest.isEqual(deviceToken, token)) {
                throw IllegalStateException("The purifier disclosed a different token. Recheck the token saved in Settings.")
            }

            val deviceId = helloReply.copyOfRange(8, 12)
            val deviceStamp = readUInt32(helloReply, 12)
            val requestId = 1
            val payload = JSONObject().put("id", requestId).put("method", method)
                .put("params", params).toString().toByteArray(Charsets.UTF_8) + byteArrayOf(0)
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
            val json = JSONObject(String(plain, Charsets.UTF_8).trimEnd('\u0000'))
            if (json.optInt("id", -1) != requestId) throw IllegalStateException("Unexpected response ID from purifier.")
            if (json.has("error")) {
                val error = json.optJSONObject("error")
                throw IllegalStateException(error?.optString("message") ?: "Purifier rejected the " + method + " request.")
            }
            return json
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
