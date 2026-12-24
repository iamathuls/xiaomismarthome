package com.athuls.xiaomismarthome

import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AppBackground = Color(0xFF101318)
private val Panel = Color(0xFF1A2029)
private val PanelAlt = Color(0xFF222A35)
private val Accent = Color(0xFF8CC8FF)
private val Muted = Color(0xFF9AA8B8)
private val Good = Color(0xFF7ED6A2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (
                android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                        android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                        android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        setContent { HomePanel(DeviceCredentialStore(applicationContext)) }
    }
}

@Composable
private fun HomePanel(store: DeviceCredentialStore) {
    var page by remember { mutableStateOf("Home") }
    var refresh by remember { mutableIntStateOf(0) }
    MaterialTheme(colorScheme = darkColorScheme(background = AppBackground, surface = Panel, primary = Accent, secondary = Good)) {
        Row(Modifier.fillMaxSize().background(AppBackground).padding(22.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.width(76.dp).fillMaxHeight().background(Panel, RoundedCornerShape(22.dp)).padding(vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp)) {
                NavIcon(Icons.Default.Home, "Home", page == "Home") { page = "Home" }
                HorizontalDivider(color = Color(0xFF303946), modifier = Modifier.padding(horizontal = 16.dp))
                NavIcon(Icons.Default.CleaningServices, "Vacuum", page == "Vacuum") { page = "Vacuum" }
                NavIcon(Icons.Default.Air, "Purifier", page == "Purifier") { page = "Purifier" }
                Spacer(Modifier.weight(1f))
                NavIcon(Icons.Default.Settings, "Settings", page == "Settings") { page = "Settings" }
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (page == "Home") "Home" else page, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text("Your devices, together.", color = Muted, fontSize = 13.sp)
                    }
                    Surface(color = Panel, shape = RoundedCornerShape(50)) {
                        Text("LOCAL NETWORK · SETUP REQUIRED", Modifier.padding(horizontal = 14.dp, vertical = 9.dp), color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(18.dp))
                when (page) {
                    "Settings" -> PairingPage(store) { refresh++ }
                    "Purifier" -> DeviceInfoPage("Air Purifier 4 Compact", "xiaomi.airp.cpa4m", "purifier", "192.168.1.108", store)
                    "Vacuum" -> DeviceInfoPage("Robot Vacuum S10", "Xiaomi Robot Vacuum S10", "vacuum", "192.168.1.107", store)
                    else -> Dashboard(store) { page = it }
                }
            }
        }
    }
}

@Composable
private fun NavIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(color = if (selected) PanelAlt else Color.Transparent, shape = RoundedCornerShape(14.dp), modifier = Modifier.size(48.dp).clickable(onClick = onClick)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, label, tint = if (selected) Accent else Muted, modifier = Modifier.size(26.dp)) }
    }
}

@Composable
private fun Dashboard(store: DeviceCredentialStore, navigate: (String) -> Unit) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        DashboardCard(Modifier.weight(1f).fillMaxHeight(), "Robot Vacuum S10", "Xiaomi Robot Vacuum", "vacuum", "192.168.1.107", store) { navigate("Vacuum") }
        DashboardCard(Modifier.weight(1f).fillMaxHeight(), "Air Purifier 4 Compact", "xiaomi.airp.cpa4m", "purifier", "192.168.1.108", store) { navigate("Purifier") }
    }
}

@Composable
private fun DashboardCard(modifier: Modifier, title: String, subtitle: String, key: String, defaultIp: String, store: DeviceCredentialStore, onOpen: () -> Unit) {
    Surface(modifier, color = Panel, shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 11.sp)
            Spacer(Modifier.height(22.dp))
            val configured = store.isConfigured(key)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(8.dp).background(if (configured) Good else Muted, RoundedCornerShape(50)))
                Text(if (configured) "Credentials saved" else "Not paired", color = if (configured) Good else Muted, fontSize = 13.sp)
            }
            Text("Local IP: ${store.getIp(key) ?: defaultIp}", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.weight(1f))
            Button(onClick = onOpen, Modifier.fillMaxWidth().height(48.dp)) { Text("Device details") }
            Text("Pair and configure in Settings", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun DeviceInfoPage(title: String, model: String, key: String, ip: String, store: DeviceCredentialStore) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var testing by remember { mutableStateOf(false) }
    var refreshingStatus by remember { mutableStateOf(false) }
    var changingControl by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("Connection has not been tested yet.") }
    var details by remember { mutableStateOf("") }
    var purifierStatus by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf("Live status has not been loaded yet.") }
    var vacuumRooms by remember { mutableStateOf<List<VacuumRoom>>(emptyList()) }
    var selectedRoomIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var loadingRooms by remember { mutableStateOf(false) }
    var startingRoomClean by remember { mutableStateOf(false) }
    fun runControl(command: (MiioClient) -> String) {
        val savedToken = store.getToken(key)
        val savedIp = store.getIp(key) ?: ip
        if (savedToken == null) {
            statusMessage = "No saved token. Pair the purifier in Settings first."
            return
        }
        changingControl = true
        statusMessage = "Sending purifier command…"
        (context as? ComponentActivity)?.lifecycleScope?.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val client = MiioClient(savedIp, savedToken)
                    val acknowledgement = command(client)
                    val latestStatus = client.readPurifierStatus()
                    acknowledgement to latestStatus
                }
            }
            changingControl = false
            outcome.onSuccess {
                purifierStatus = it.second
                statusMessage = it.first + " Live status refreshed."
            }.onFailure {
                statusMessage = it.message ?: "Purifier command failed."
            }
        } ?: run {
            changingControl = false
            statusMessage = "Unable to start purifier command."
        }
    }

    Surface(Modifier.fillMaxSize(), color = Panel, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Model: $model", color = Muted)
            Text("Local address: ${store.getIp(key) ?: ip}", color = Muted)
            Text(if (store.isConfigured(key)) "Authentication token stored securely on this tablet." else "Device has not been paired yet.", color = if (store.isConfigured(key)) Good else Muted)
            if (key == "purifier") {
                Button(onClick = {
                    val savedToken = store.getToken(key)
                    val savedIp = store.getIp(key) ?: ip
                    if (savedToken == null) { result = "No saved token. Pair the purifier in Settings first." }
                    else {
                        testing = true
                        result = "Testing local connection…"
                        (context as? ComponentActivity)?.lifecycleScope?.launch {
                            val response = withContext(Dispatchers.IO) { runCatching { MiioClient(savedIp, savedToken).getDeviceInfo() } }
                            testing = false
                            response.onSuccess { details = it; result = "Connected · authentication successful" }
                                .onFailure { details = ""; result = it.message ?: "Connection failed. Check the IP, token and Wi-Fi." }
                        } ?: run { testing = false; result = "Unable to start connection test." }
                    }
                }, enabled = store.isConfigured(key) && !testing, modifier = Modifier.height(48.dp)) {
                    Text(if (testing) "Testing…" else "Test local connection")
                }
                Text(result, color = if (result.startsWith("Connected")) Good else Muted)
                if (details.isNotBlank()) Text(details, color = Color.White, fontSize = 13.sp)
                Text("Power", color = Color.White, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { runControl { it.setPower(true) } },
                        enabled = store.isConfigured(key) && !testing && !refreshingStatus && !changingControl,
                        modifier = Modifier.weight(1f).height(46.dp)) { Text("Turn ON") }
                    OutlinedButton(onClick = { runControl { it.setPower(false) } },
                        enabled = store.isConfigured(key) && !testing && !refreshingStatus && !changingControl,
                        modifier = Modifier.weight(1f).height(46.dp)) { Text("Turn OFF") }
                }
                Text("Operating mode", color = Color.White, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Auto" to 0, "Sleep" to 1, "Manual" to 2).forEach { (label, value) ->
                        OutlinedButton(onClick = { runControl { it.setMode(value) } },
                            enabled = store.isConfigured(key) && !testing && !refreshingStatus && !changingControl,
                            modifier = Modifier.weight(1f).height(46.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp)) { Text(label, fontSize = 12.sp) }
                    }
                }
                Button(onClick = {
                    val savedToken = store.getToken(key)
                    val savedIp = store.getIp(key) ?: ip
                    if (savedToken == null) {
                        statusMessage = "No saved token. Pair the purifier in Settings first."
                    } else {
                        refreshingStatus = true
                        statusMessage = "Reading purifier status…"
                        (context as? ComponentActivity)?.lifecycleScope?.launch {
                            val response = withContext(Dispatchers.IO) {
                                runCatching { MiioClient(savedIp, savedToken).readPurifierStatus() }
                            }
                            refreshingStatus = false
                            response.onSuccess {
                                purifierStatus = it
                                statusMessage = "Status updated successfully."
                            }.onFailure {
                                purifierStatus = ""
                                statusMessage = it.message ?: "Could not read purifier status."
                            }
                        } ?: run {
                            refreshingStatus = false
                            statusMessage = "Unable to start status refresh."
                        }
                    }
                }, enabled = store.isConfigured(key) && !testing && !refreshingStatus && !changingControl,
                    modifier = Modifier.height(48.dp)) {
                    Text(if (refreshingStatus) "Refreshing…" else "Refresh live status")
                }
                Text(statusMessage, color = if (statusMessage.startsWith("Status updated")) Good else Muted, fontSize = 12.sp)
                if (purifierStatus.isNotBlank()) {
                    Surface(color = PanelAlt, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(purifierStatus, color = Color.White, fontSize = 15.sp,
                            modifier = Modifier.padding(18.dp), lineHeight = 25.sp)
                    }
                }
                Text("Power and mode controls send commands directly over your local Wi-Fi.", color = Muted, fontSize = 11.sp)
            } else {
                Button(onClick = {
                    val savedToken = store.getToken(key)
                    val savedIp = store.getIp(key) ?: ip
                    if (savedToken == null) {
                        result = "No saved token. Pair the vacuum in Settings first."
                    } else {
                        testing = true
                        result = "Testing vacuum authentication and reading status…"
                        (context as? ComponentActivity)?.lifecycleScope?.launch {
                            val response = withContext(Dispatchers.IO) {
                                runCatching {
                                    val client = MiioClient(savedIp, savedToken)
                                    val deviceInfo = client.getDeviceInfo()
                                    val liveStatus = client.readVacuumStatus()
                                    deviceInfo to liveStatus
                                }
                            }
                            testing = false
                            response.onSuccess {
                                details = it.first
                                purifierStatus = it.second
                                result = "Connected · authentication successful"
                                statusMessage = "Vacuum status updated successfully."
                            }.onFailure {
                                details = ""
                                purifierStatus = ""
                                result = it.message ?: "Vacuum connection failed. Check its IP, token and Wi-Fi."
                            }
                        } ?: run {
                            testing = false
                            result = "Unable to start vacuum connection test."
                        }
                    }
                }, enabled = store.isConfigured(key) && !testing && !refreshingStatus,
                    modifier = Modifier.height(48.dp)) {
                    Text(if (testing) "Testing…" else "Test vacuum connection")
                }
                Text(result, color = if (result.startsWith("Connected")) Good else Muted, fontSize = 12.sp)
                if (details.isNotBlank()) Text(details, color = Color.White, fontSize = 13.sp)
                Button(onClick = {
                    val savedToken = store.getToken(key)
                    val savedIp = store.getIp(key) ?: ip
                    if (savedToken == null) {
                        statusMessage = "No saved token. Pair the vacuum in Settings first."
                    } else {
                        refreshingStatus = true
                        statusMessage = "Reading vacuum status…"
                        (context as? ComponentActivity)?.lifecycleScope?.launch {
                            val response = withContext(Dispatchers.IO) {
                                runCatching { MiioClient(savedIp, savedToken).readVacuumStatus() }
                            }
                            refreshingStatus = false
                            response.onSuccess {
                                purifierStatus = it
                                statusMessage = "Vacuum status updated successfully."
                            }.onFailure {
                                purifierStatus = ""
                                statusMessage = it.message ?: "Could not read vacuum status."
                            }
                        } ?: run {
                            refreshingStatus = false
                            statusMessage = "Unable to start vacuum status refresh."
                        }
                    }
                }, enabled = store.isConfigured(key) && !testing && !refreshingStatus,
                    modifier = Modifier.height(48.dp)) {
                    Text(if (refreshingStatus) "Refreshing…" else "Refresh vacuum status")
                }
                Text(statusMessage, color = if (statusMessage.startsWith("Vacuum status updated")) Good else Muted, fontSize = 12.sp)
                if (purifierStatus.isNotBlank()) {
                    Surface(color = PanelAlt, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(purifierStatus, color = Color.White, fontSize = 15.sp,
                            modifier = Modifier.padding(18.dp), lineHeight = 25.sp)
                    }
                }
                Text("Room cleaning", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("Load the rooms saved in the vacuum's current map, then select one or more rooms.", color = Muted, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = {
                        val savedToken = store.getToken(key)
                        val savedIp = store.getIp(key) ?: ip
                        if (savedToken == null) {
                            statusMessage = "No saved token. Pair the vacuum in Settings first."
                        } else {
                            loadingRooms = true
                            statusMessage = "Reading rooms from the vacuum's current map…"
                            (context as? ComponentActivity)?.lifecycleScope?.launch {
                                val response = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val summary = MiioClient(savedIp, savedToken).probeSiid10Properties()
                                        withContext(Dispatchers.Main) {
                                            statusMessage = summary
                                        }
                                        emptyList<VacuumRoom>()
                                    }
                                }
                                loadingRooms = false
                                response.onSuccess { rooms ->
                                    vacuumRooms = rooms
                                    selectedRoomIds = emptySet()
                                }.onFailure {
                                    statusMessage = it.message ?: "Could not probe siid=10 properties."
                                }

                            } ?: run {
                                loadingRooms = false
                                statusMessage = "Unable to start room-list request."
                            }
                        }
                    }, enabled = store.isConfigured(key) && !testing && !refreshingStatus && !loadingRooms && !startingRoomClean,
                        modifier = Modifier.height(44.dp)) {
                        Text(if (loadingRooms) "Loading rooms…" else "Load rooms")
                    }
                    if (vacuumRooms.isNotEmpty()) {
                        TextButton(onClick = { selectedRoomIds = vacuumRooms.map { it.id }.toSet() },
                            enabled = !loadingRooms && !startingRoomClean) { Text("Select all") }
                        TextButton(onClick = { selectedRoomIds = emptySet() },
                            enabled = !loadingRooms && !startingRoomClean) { Text("Clear") }
                    }
                }
                if (vacuumRooms.isEmpty()) {
                    Text("No rooms loaded yet. Tap Load rooms to read the saved map.", color = Muted, fontSize = 12.sp)
                } else {
                    Surface(color = PanelAlt, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            vacuumRooms.forEach { room ->
                                Row(Modifier.fillMaxWidth().clickable {
                                    selectedRoomIds = if (room.id in selectedRoomIds) selectedRoomIds - room.id else selectedRoomIds + room.id
                                }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = room.id in selectedRoomIds, onCheckedChange = { checked ->
                                        selectedRoomIds = if (checked) selectedRoomIds + room.id else selectedRoomIds - room.id
                                    }, enabled = !loadingRooms && !startingRoomClean)
                                    Text(room.name, color = Color.White, modifier = Modifier.weight(1f), fontSize = 14.sp)
                                    Text("ID ${room.id}", color = Muted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    Text("${selectedRoomIds.size} of ${vacuumRooms.size} rooms selected", color = Muted, fontSize = 11.sp)
                    Button(onClick = {
                        val savedToken = store.getToken(key)
                        val savedIp = store.getIp(key) ?: ip
                        val selected = selectedRoomIds.toList().sorted()
                        if (savedToken == null) {
                            statusMessage = "No saved token. Pair the vacuum in Settings first."
                        } else if (selected.isEmpty()) {
                            statusMessage = "Select at least one room."
                        } else {
                            startingRoomClean = true
                            statusMessage = "Sending selected room-cleaning command…"
                            (context as? ComponentActivity)?.lifecycleScope?.launch {
                                val response = withContext(Dispatchers.IO) {
                                    runCatching { MiioClient(savedIp, savedToken).startVacuumRoomCleaning(selected) }
                                }
                                startingRoomClean = false
                                response.onSuccess {
                                    statusMessage = it
                                }.onFailure {
                                    statusMessage = it.message ?: "Could not start room cleaning."
                                }
                            } ?: run {
                                startingRoomClean = false
                                statusMessage = "Unable to start room-cleaning command."
                            }
                        }
                    }, enabled = store.isConfigured(key) && selectedRoomIds.isNotEmpty() && !testing && !refreshingStatus && !loadingRooms && !startingRoomClean,
                        modifier = Modifier.height(48.dp)) {
                        Text(if (startingRoomClean) "Starting…" else "Clean selected rooms")
                    }
                }
                Text("This first test only reads device information and status; it does not start or move the vacuum.", color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun PairingPage(store: DeviceCredentialStore, onSaved: () -> Unit) {
    var selected by remember { mutableStateOf("purifier") }
    var purifierIp by remember { mutableStateOf("192.168.1.108") }
    var vacuumIp by remember { mutableStateOf("192.168.1.107") }
    var token by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Tokens are encrypted with an Android Keystore key and stay on this tablet.") }
    Surface(Modifier.fillMaxSize(), color = Panel, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Device pairing", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Choose a device, confirm its LAN address and enter its 32-character token.", color = Muted, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(selected == "purifier", { selected = "purifier"; token = ""; message = "Enter the purifier token." }, label = { Text("Air Purifier") })
                FilterChip(selected == "vacuum", { selected = "vacuum"; token = ""; message = "Enter the vacuum token." }, label = { Text("Vacuum S10") })
            }
            OutlinedTextField(value = if (selected == "purifier") purifierIp else vacuumIp, onValueChange = { if (selected == "purifier") purifierIp = it else vacuumIp = it }, label = { Text("Local IP address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = token, onValueChange = { token = it.filter { c -> c.isLetterOrDigit() }.take(32) }, label = { Text("32-character device token") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii), modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                try {
                    val ip = if (selected == "purifier") purifierIp.trim() else vacuumIp.trim()
                    store.save(selected, ip, token.trim())
                    token = ""
                    message = "Credentials encrypted and saved on this tablet. Local authentication has not yet been tested."
                    onSaved()
                } catch (e: Exception) { message = e.message ?: "Could not save credentials." }
            }, enabled = token.length == 32, modifier = Modifier.height(48.dp)) { Text("Save securely") }
            Text(message, color = Muted, fontSize = 12.sp)
            Text("Never share or commit your token. Saving credentials does not yet mean the device is connected.", color = Color(0xFFFFC47A), fontSize = 11.sp)
        }
    }
}
