package com.athuls.xiaomismarthome

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
            android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        )
        setContent { HomePanel() }
    }
}

@Composable
private fun HomePanel() {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = AppBackground,
            surface = Panel,
            primary = Accent,
            secondary = Good
        )
    ) {
        Row(
            modifier = Modifier.fillMaxSize().background(AppBackground).padding(22.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            NavigationRailPanel()
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Header()
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    DeviceCard(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        title = "Robot Vacuum S10",
                        subtitle = "Xiaomi Robot Vacuum",
                        icon = { Icon(Icons.Default.CleaningServices, null, tint = Accent, modifier = Modifier.size(34.dp)) },
                        status = "Not connected",
                        detail = "Connect to your home Wi-Fi to get live status.",
                        primaryAction = "Start cleaning",
                        secondaryAction = "Return to dock"
                    )
                    DeviceCard(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        title = "Air Purifier 4 Compact",
                        subtitle = "Mijia Air Purifier",
                        icon = { Icon(Icons.Default.Air, null, tint = Accent, modifier = Modifier.size(34.dp)) },
                        status = "Not connected",
                        detail = "Air quality and filter information will appear here.",
                        primaryAction = "Power",
                        secondaryAction = "Fan settings"
                    )
                }
                Spacer(Modifier.height(14.dp))
                Footer()
            }
        }
    }
}

@Composable
private fun NavigationRailPanel() {
    Column(
        modifier = Modifier.width(76.dp).fillMaxHeight()
            .background(Panel, RoundedCornerShape(22.dp)).padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        Icon(Icons.Default.Home, contentDescription = "Home", tint = Accent, modifier = Modifier.size(30.dp))
        HorizontalDivider(color = Color(0xFF303946), modifier = Modifier.padding(horizontal = 16.dp))
        Icon(Icons.Default.CleaningServices, contentDescription = "Vacuum", tint = Muted, modifier = Modifier.size(26.dp))
        Icon(Icons.Default.Air, contentDescription = "Air purifier", tint = Muted, modifier = Modifier.size(26.dp))
        Spacer(Modifier.weight(1f))
        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Muted, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Home", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Your devices, together.", color = Muted, fontSize = 13.sp)
        }
        Surface(color = Panel, shape = RoundedCornerShape(50)) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.size(8.dp).background(Muted, RoundedCornerShape(50)))
                Text("LOCAL NETWORK · SETUP REQUIRED", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun DeviceCard(
    modifier: Modifier,
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    status: String,
    detail: String,
    primaryAction: String,
    secondaryAction: String
) {
    Surface(modifier = modifier, color = Panel, shape = RoundedCornerShape(22.dp)) {
        Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = PanelAlt, shape = RoundedCornerShape(14.dp), modifier = Modifier.size(58.dp)) {
                    Box(contentAlignment = Alignment.Center) { icon() }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(subtitle, color = Muted, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(8.dp).background(Muted, RoundedCornerShape(50)))
                Text(status, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(8.dp))
            Text(detail, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { },
                enabled = false,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(13.dp)
            ) { Text(primaryAction) }
            Spacer(Modifier.height(9.dp))
            OutlinedButton(
                onClick = { },
                enabled = false,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(13.dp)
            ) { Text(secondaryAction) }
            Text("Controls activate after device pairing", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun Footer() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("XIAOMI HOME PANEL", color = Muted, fontSize = 10.sp, letterSpacing = 1.4.sp)
        Spacer(Modifier.weight(1f))
        Text("LOCAL-FIRST  •  VERSION 0.1.0", color = Muted, fontSize = 10.sp, letterSpacing = 0.8.sp)
    }
}
