package com.pistolwhip.hotspot

import android.Manifest
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.VpnService
import android.net.ConnectivityManager
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

class MainActivity : ComponentActivity() {
    private enum class PendingAction { NONE, SHARE, RECEIVE }
    private var pendingAction = PendingAction.NONE
    private var showCredentialDialog by mutableStateOf(false)
    private var showCredentialPasswordStep by mutableStateOf(false)
    private var credentialSsid by mutableStateOf("")
    private var credentialPassword by mutableStateOf("")
    private var availableWifiNetworks by mutableStateOf<List<String>>(emptyList())
    private var scanningWifiNetworks by mutableStateOf(false)
    private var wifiScanMessage by mutableStateOf("Scan for nearby DIRECT-WHIP networks")
    private var pendingShareAfterWifi by mutableStateOf(false)
    private var awaitingWifiSettingsReturn = false
    private var vpnConsentInProgress = false
    private var wifiScanReceiver: BroadcastReceiver? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val nearbyPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = pendingAction
        pendingAction = PendingAction.NONE
        if (granted) performAction(action)
        else State.setReceiveMessage("Nearby Wi-Fi permission was denied")
    }

    private val locationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) refreshWifiNetworks() else wifiScanMessage = "Android requires location permission to scan nearby Wi-Fi networks."
    }

    private val vpnConsentLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        vpnConsentInProgress = false
        if (result.resultCode == RESULT_OK) openReceiveFlow()
        else {
            startService(Intent(this, ReceiveService::class.java).setAction(ReceiveService.ACTION_STOP))
            State.setReceive(this, false)
            State.setReceiveMessage("Receive needs Android VPN permission")
        }
    }

    private val qrScanner = registerForActivityResult(ScanContract()) { result ->
        val raw = result.contents
        if (raw != null) {
            val credentials = WifiCredentialRules.parseWifiQr(raw)
            if (credentials != null) {
                credentialSsid = credentials.ssid
                credentialPassword = credentials.passphrase
                showCredentialPasswordStep = true
                showCredentialDialog = true
            } else {
                State.setReceiveMessage("QR code is not a valid DIRECT-WHIP Wi-Fi credential")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 40)
        }
        setContent {
            HotspotTheme {
                Dashboard(
                    showCredentialDialog = showCredentialDialog,
                    ssid = credentialSsid,
                    password = credentialPassword,
                    passwordStep = showCredentialPasswordStep,
                    availableNetworks = availableWifiNetworks,
                    scanningNetworks = scanningWifiNetworks,
                    wifiScanMessage = wifiScanMessage,
                    onSsidChange = { credentialSsid = it },
                    onPasswordChange = { credentialPassword = it },
                    onShare = { enabled ->
                        if (enabled && !State.shareChecklistComplete(this)) {
                            Toast.makeText(this, "Complete the Share preconnect checklist first.", Toast.LENGTH_SHORT).show()
                        } else {
                            if (!enabled) State.resetShareChecklist(this)
                            toggleShare(enabled)
                        }
                    },
                    onReceive = { enabled ->
                        if (!enabled) State.resetReceiveChecklist(this)
                        toggleReceive(enabled)
                    },
                    onConnect = { ssid, password, autoReconnect ->
                        if (!State.receiveChecklistComplete(this)) {
                            Toast.makeText(this, "Complete the Receive preconnect checklist first.", Toast.LENGTH_SHORT).show()
                        } else {
                            connectToWifiDirect(ssid, password, autoReconnect)
                        }
                    },
                    onScan = { scanWifiQr() },
                    onRefreshNetworks = { refreshWifiNetworks() },
                    onSelectNetwork = { selected -> credentialSsid = selected; credentialPassword = ""; showCredentialPasswordStep = true },
                    onBackToNetworks = { showCredentialPasswordStep = false; credentialPassword = "" },
                    onDismissCredentials = {
                        showCredentialDialog = false
                        showCredentialPasswordStep = false
                        stopService(Intent(this, ReceiveService::class.java))
                        stopService(Intent(this, TunnelVpnService::class.java))
                        State.setReceive(this, false)
                    },
                    onWifiSettings = { openWifiSettings(forReceive = true) },
                    onConnectionSucceeded = { showCredentialDialog = false; showCredentialPasswordStep = false }
                )
            }
        }
    }

    private fun toggleShare(enabled: Boolean) {
        if (enabled && !State.shareChecklistComplete(this)) {
            Toast.makeText(this, "Complete the Share preconnect checklist first.", Toast.LENGTH_SHORT).show()
            return
        }
        if (!enabled) {
            startService(Intent(this, ShareService::class.java).setAction(ShareService.ACTION_STOP))
            State.setShare(this, false)
            return
        }
        ensureNearbyPermission(PendingAction.SHARE)
    }

    private fun toggleReceive(enabled: Boolean) {
        if (!enabled) {
            startService(Intent(this, ReceiveService::class.java).setAction(ReceiveService.ACTION_STOP))
            stopService(Intent(this, TunnelVpnService::class.java))
            State.setReceive(this, false)
            return
        }
        val wifi = getSystemService(Context.WIFI_SERVICE) as WifiManager
        when (ReceivePreflight.decide(wifi.isWifiEnabled, findConnectedDirectSsid())) {
            ReceivePreflight.Decision.WIFI_OFF -> {
                State.setReceiveMessage("Wi-Fi needs to be turned on before Receive can start")
                Toast.makeText(this, "Wi-Fi needs to be turned on", Toast.LENGTH_SHORT).show()
            }
            ReceivePreflight.Decision.CONNECT_TO_DIRECT -> {
                credentialSsid = ""
                credentialPassword = ""
                showCredentialPasswordStep = false
                State.setReceiveMessage("Connect to a DIRECT-WHIP network to start Receive")
                showCredentialDialog = true
            }
            ReceivePreflight.Decision.START_RECEIVE -> {
                if (!State.receiveChecklistComplete(this)) {
                    Toast.makeText(this, "Complete the Receive preconnect checklist first.", Toast.LENGTH_SHORT).show()
                    return
                }
                ensureNearbyPermission(PendingAction.RECEIVE)
            }
        }
    }

    private fun ensureNearbyPermission(action: PendingAction) {
        val permission = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.NEARBY_WIFI_DEVICES
        } else {
            Manifest.permission.ACCESS_FINE_LOCATION
        }
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            performAction(action)
        } else {
            pendingAction = action
            nearbyPermissionLauncher.launch(permission)
        }
    }

    private fun performAction(action: PendingAction) {
        when (action) {
            PendingAction.SHARE -> startShareAfterWifiEnabled()
            PendingAction.RECEIVE -> requestVpnConsentOrContinue()
            PendingAction.NONE -> Unit
        }
    }

    @Suppress("DEPRECATION")
    private fun startShareAfterWifiEnabled() {
        val wifi = getSystemService(Context.WIFI_SERVICE) as WifiManager
        if (wifi.isWifiEnabled) {
            pendingShareAfterWifi = false
            val intent = Intent(this, ShareService::class.java)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
            return
        }
        pendingShareAfterWifi = true
        // Try the Wi-Fi control API first (including OEM-granted control access).
        // Android 10+ may reject global radio toggling for ordinary apps.
        val enabled = runCatching { wifi.setWifiEnabled(true) }.getOrDefault(false)
        if (enabled) {
            mainHandler.postDelayed({
                if (wifi.isWifiEnabled && pendingShareAfterWifi) startShareAfterWifiEnabled()
                else if (pendingShareAfterWifi) openWifiSettings()
            }, 1500)
        } else {
            openWifiSettings()
        }
    }

    private fun openWifiSettings(forReceive: Boolean = false) {
        awaitingWifiSettingsReturn = forReceive
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startActivity(Intent(Settings.Panel.ACTION_WIFI))
            } else {
                startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
            }
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
            } catch (_: Exception) {
                awaitingWifiSettingsReturn = false
                State.setReceiveMessage("Could not open Android Wi-Fi settings")
            }
        }
    }

    private fun requestVpnConsentOrContinue() {
        val vpnIntent = VpnService.prepare(this)
        if (vpnIntent != null) {
            vpnConsentInProgress = true
            vpnConsentLauncher.launch(vpnIntent)
        } else {
            openReceiveFlow()
        }
    }

    @Suppress("DEPRECATION")
    private fun openReceiveFlow() {
        State.setReceive(this, true)
        val wifi = getSystemService(Context.WIFI_SERVICE) as WifiManager
        if (!wifi.isWifiEnabled) {
            if (Build.VERSION.SDK_INT < 29 && runCatching { wifi.setWifiEnabled(true) }.getOrDefault(false)) {
                State.setReceiveMessage("Turning Wi-Fi on; preparing the network list")
                mainHandler.postDelayed({ if (wifi.isWifiEnabled) openReceiveFlow() else openWifiSettingsForReceive() }, 3000)
            } else openWifiSettingsForReceive()
            return
        }
        val currentSsid = findConnectedDirectSsid().orEmpty()
        if (currentSsid.startsWith(WifiCredentialRules.SSID_PREFIX)) {
            State.setReceive(this, true)
            State.setReceiveSsid(currentSsid)
            State.setReceiveMessage("Checking the connected Wi-Fi Direct group")
            val intent = Intent(this, ReceiveService::class.java).setAction(ReceiveService.ACTION_MONITOR)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        } else {
            credentialSsid = ""
            credentialPassword = ""
            showCredentialPasswordStep = false
            State.setReceiveMessage("Select the Share phone's DIRECT-WHIP network")
            showCredentialDialog = true
        }
    }

    private fun openWifiSettingsForReceive() {
        State.setReceiveMessage("Turn Wi-Fi on in Android settings, then return here")
        openWifiSettings(forReceive = true)
    }

    @Suppress("DEPRECATION")
    private fun findConnectedDirectSsid(): String? {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val direct = cm.allNetworks.firstNotNullOfOrNull { network ->
            val caps = cm.getNetworkCapabilities(network) ?: return@firstNotNullOfOrNull null
            if (!caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)) return@firstNotNullOfOrNull null
            val info = caps.transportInfo as? WifiInfo
            info?.ssid?.trim('"')?.takeIf { it.startsWith(WifiCredentialRules.SSID_PREFIX) }
        }
        if (direct != null) return direct
        return (getSystemService(Context.WIFI_SERVICE) as WifiManager).connectionInfo?.ssid
            ?.trim('"')?.takeIf { it.startsWith(WifiCredentialRules.SSID_PREFIX) }
    }

    private fun refreshWifiNetworks() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            return
        }
        val wifi = getSystemService(Context.WIFI_SERVICE) as WifiManager
        if (!wifi.isWifiEnabled) {
            wifiScanMessage = "Turn Wi-Fi on to scan for nearby networks."
            openWifiSettings(forReceive = true)
            return
        }
        try {
            wifiScanReceiver?.let { runCatching { unregisterReceiver(it) } }
            scanningWifiNetworks = true
            wifiScanMessage = "Scanning for DIRECT-WHIP networks…"
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent?.action == WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) {
                        finishWifiScan(wifi, intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false))
                    }
                }
            }
            wifiScanReceiver = receiver
            val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            else {
                @Suppress("DEPRECATION")
                registerReceiver(receiver, filter)
            }
            val accepted = runCatching { wifi.startScan() }.getOrDefault(false)
            mainHandler.postDelayed({
                if (wifiScanReceiver === receiver) finishWifiScan(wifi, false)
            }, 8_000)
            if (!accepted) {
                // Android throttled/rejected the scan request. Only show recent cached results.
                mainHandler.postDelayed({
                    if (wifiScanReceiver === receiver) finishWifiScan(wifi, false)
                }, 250)
            }
        } catch (_: SecurityException) {
            scanningWifiNetworks = false
            wifiScanMessage = "Android denied Wi-Fi scan access. Use Android Wi-Fi settings instead."
            openWifiSettings()
        } catch (_: Exception) {
            scanningWifiNetworks = false
            wifiScanMessage = "Could not start Wi-Fi scan. Use Android Wi-Fi settings instead."
        }
    }

    private fun finishWifiScan(wifi: WifiManager, scanUpdated: Boolean) {
        val receiver = wifiScanReceiver
        wifiScanReceiver = null
        if (receiver != null) runCatching { unregisterReceiver(receiver) }
        try {
            val now = SystemClock.elapsedRealtimeNanos()
            availableWifiNetworks = wifi.scanResults.asSequence()
                .filter { it.SSID.trim().startsWith(WifiCredentialRules.SSID_PREFIX) }
                .filter { now - it.timestamp * 1_000L <= 120_000_000_000L }
                .map { it.SSID.trim() }
                .distinct().sorted().toList()
            wifiScanMessage = when {
                availableWifiNetworks.isEmpty() -> "No recent DIRECT-WHIP scan result. Ensure Share is active and try Scan again."
                scanUpdated -> "Select the Share phone's network."
                else -> "Android limited the scan; showing recent available results."
            }
        } catch (_: SecurityException) {
            wifiScanMessage = "Android did not allow Wi-Fi scan results. Open Wi-Fi settings to connect manually."
        }
        scanningWifiNetworks = false
    }

    override fun onDestroy() {
        wifiScanReceiver?.let { runCatching { unregisterReceiver(it) } }
        wifiScanReceiver = null
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        if (pendingShareAfterWifi) {
            val wifi = getSystemService(Context.WIFI_SERVICE) as WifiManager
            if (wifi.isWifiEnabled) startShareAfterWifiEnabled()
        }
        if (State.receive(this) && !vpnConsentInProgress && !findConnectedDirectSsid().isNullOrBlank()) {
            val vpnIntent = VpnService.prepare(this)
            if (vpnIntent != null) {
                vpnConsentInProgress = true
                vpnConsentLauncher.launch(vpnIntent)
            } else if (State.receiveMessage.value.startsWith("Join a DIRECT-WHIP")) {
                openReceiveFlow()
            }
        }
        if (awaitingWifiSettingsReturn) {
            awaitingWifiSettingsReturn = false
            val wifi = getSystemService(Context.WIFI_SERVICE) as WifiManager
            if (wifi.isWifiEnabled && State.receiveChecklistComplete(this)) {
                mainHandler.postDelayed({ openReceiveFlow() }, 10_000)
            } else if (!State.receiveChecklistComplete(this)) {
                State.setReceiveMessage("Complete the Receive preconnect checklist, then tap Receive again")
            } else {
                State.setReceiveMessage("Wi-Fi is still off; enable it and tap Receive again")
            }
        }
    }

    private fun connectToWifiDirect(ssid: String, password: String, autoReconnect: Boolean) {
        val cleanSsid = ssid.trim()
        if (!cleanSsid.startsWith(WifiCredentialRules.SSID_PREFIX) ||
            !WifiCredentialRules.isValidPassphrase(password)
        ) {
            State.setReceiveMessage("Enter a DIRECT-WHIP- SSID and a valid Share password")
            return
        }
        // Keep the password screen open until Android associates successfully.
        // Failure messages (including a likely wrong password) remain visible here.
        showCredentialDialog = true
        showCredentialPasswordStep = true
        State.setReceive(this, true)
        State.setReceiveSsid(cleanSsid)
        State.setReceiveMessage("Requesting Android Wi-Fi connection")
        val intent = Intent(this, ReceiveService::class.java)
            .setAction(ReceiveService.ACTION_CONNECT)
            .putExtra(ReceiveService.EXTRA_SSID, cleanSsid)
            .putExtra(ReceiveService.EXTRA_PASSWORD, password)
            .putExtra(ReceiveService.EXTRA_AUTO_RECONNECT, autoReconnect)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
    }

    private fun scanWifiQr() {
        qrScanner.launch(
            ScanOptions()
                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt("Scan the Share phone's Wi-Fi QR code")
                .setBeepEnabled(false)
                .setOrientationLocked(false)
        )
    }

    private fun serviceToggle(cls: Class<*>, stopAction: String, enabled: Boolean) {
        val intent = Intent(this, cls).apply { if (!enabled) action = stopAction }
        if (Build.VERSION.SDK_INT >= 26 && enabled) startForegroundService(intent) else startService(intent)
        if (cls == ShareService::class.java) State.setShare(this, enabled)
        else State.setReceive(this, enabled)
    }
}

@Composable
private fun HotspotTheme(content: @Composable () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val dynamic = if (Build.VERSION.SDK_INT >= 31) androidx.compose.material3.dynamicDarkColorScheme(context) else darkColorScheme()
    val scheme = dynamic.copy(background = Color.Black, surface = Color.Black, surfaceContainer = Color(0xff111111), surfaceContainerHigh = Color(0xff191919))
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
private fun Dashboard(
    showCredentialDialog: Boolean,
    ssid: String,
    password: String,
    passwordStep: Boolean,
    availableNetworks: List<String>,
    scanningNetworks: Boolean,
    wifiScanMessage: String,
    onSsidChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onShare: (Boolean) -> Unit,
    onReceive: (Boolean) -> Unit,
    onConnect: (String, String, Boolean) -> Unit,
    onScan: () -> Unit,
    onRefreshNetworks: () -> Unit,
    onSelectNetwork: (String) -> Unit,
    onBackToNetworks: () -> Unit,
    onDismissCredentials: () -> Unit,
    onWifiSettings: () -> Unit,
    onConnectionSucceeded: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(context) { State.refresh(context) }
    val sharing by State.shareActive.collectAsState()
    val receiving by State.receiveActive.collectAsState()
    val shareHealthy by State.shareHealthy.collectAsState()
    val receiveHealthy by State.receiveHealthy.collectAsState()
    val shareSsid by State.shareSsid.collectAsState()
    val sharePassphrase by State.sharePassphrase.collectAsState()
    val shareAddress by State.shareAddress.collectAsState()
    val receiveMessage by State.receiveMessage.collectAsState()
    val receiveSsid by State.receiveSsid.collectAsState()
    var shareChecklist by remember(context) { mutableStateOf(State.shareChecklist(context)) }
    var receiveChecklist by remember(context) { mutableStateOf(State.receiveChecklist(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        State.refresh(context)
        shareChecklist = State.shareChecklist(context)
        receiveChecklist = State.receiveChecklist(context)
    }
    LaunchedEffect(showCredentialDialog, passwordStep) {
        if (showCredentialDialog && !passwordStep) onRefreshNetworks()
    }
    LaunchedEffect(receiveHealthy) {
        if (receiveHealthy) onConnectionSucceeded()
    }

    Surface(Modifier.fillMaxSize(), color = Color.Black) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 24.dp,
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 22.dp,
                start = 16.dp, end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Hotspot Pistolwhip'd", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
                Text("A direct phone-to-phone connection.", color = Color(0xffaaaaaa), fontSize = 12.sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PreconnectChecklist(
                    instruction = "Prior to sharing your internet please confirm the following:",
                    items = listOf("Mobile Hotspot is off", "Wi-Fi is on & NOT connected to a Wi-Fi network"),
                    checkedItems = shareChecklist,
                    onItemChecked = { index, checked ->
                        shareChecklist = shareChecklist.toMutableList().also { it[index] = checked }
                        State.setShareChecklistItem(context, index, checked)
                    }
                )
                RoleCard("Share", "Create a Wi-Fi Direct group and share this phone's internet connection.", sharing, shareHealthy, "Wi-Fi Direct · SOCKS5") { enabled ->
                    if (!enabled) {
                        shareChecklist = listOf(false, false)
                        State.resetShareChecklist(context)
                    }
                    onShare(enabled)
                }
            }
            if (sharing && shareSsid.isNotBlank() && sharePassphrase.isNotBlank()) {
                ShareCredentialsPanel(shareSsid, sharePassphrase, shareAddress)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PreconnectChecklist(
                    instruction = "Prior to receiving internet please confirm the following:",
                    items = listOf(
                        "WI-FI is on & NOT connected to a Wi-Fi network",
                        "After tapping the toggle to activate receive choose the Wi-Fi network that begins with 'DIRECT-WHIP'"
                    ),
                    checkedItems = receiveChecklist,
                    onItemChecked = { index, checked ->
                        receiveChecklist = receiveChecklist.toMutableList().also { it[index] = checked }
                        State.setReceiveChecklistItem(context, index, checked)
                    }
                )
                RoleCard("Receive", "Join the Share phone's Wi-Fi Direct group and route device traffic through it.", receiving, receiveHealthy, "VPN · TCP + UDP") { enabled ->
                    if (!enabled) {
                        receiveChecklist = listOf(false, false)
                        State.resetReceiveChecklist(context)
                    }
                    onReceive(enabled)
                }
            }
            if (receiving) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xff111111)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(receiveSsid.ifBlank { "Receive status" }, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(receiveMessage, color = if (receiveHealthy) Color(0xff27c46b) else Color(0xffaaaaaa), fontSize = 11.sp, lineHeight = 15.sp)
                    }
                }
            }
            if (!receiving) {
                OutlinedButton(onClick = onWifiSettings, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Text("Open Wi-Fi settings", fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("P I S T O L  W H I P  P R O D U C T I O N S", color = Color(0xff666666), fontSize = 9.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }

    if (showCredentialDialog) {
        CredentialDialog(
            ssid = ssid,
            password = password,
            passwordStep = passwordStep,
            availableNetworks = availableNetworks,
            scanningNetworks = scanningNetworks,
            wifiScanMessage = wifiScanMessage,
            onSsidChange = onSsidChange,
            onPasswordChange = onPasswordChange,
            onConnect = onConnect,
            onScan = onScan,
            onRefreshNetworks = onRefreshNetworks,
            onSelectNetwork = onSelectNetwork,
            onBackToNetworks = onBackToNetworks,
            onWifiSettings = onWifiSettings,
            connectionMessage = receiveMessage,
            onDismiss = onDismissCredentials
        )
    }
}

@Composable
private fun PreconnectChecklist(
    instruction: String,
    items: List<String>,
    checkedItems: List<Boolean>,
    onItemChecked: (Int, Boolean) -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(instruction, color = Color(0xffaaaaaa), fontSize = 12.sp, lineHeight = 16.sp)
        items.forEachIndexed { index, item ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Checkbox(
                    checked = checkedItems.getOrElse(index) { false },
                    onCheckedChange = { onItemChecked(index, it) }
                )
                Text(item, color = Color(0xffbdbdbd), fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
private fun RoleCard(title: String, description: String, checked: Boolean, healthy: Boolean, detail: String, onChecked: (Boolean) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xff111111)), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(description, color = Color(0xffaaaaaa), fontSize = 12.sp, lineHeight = 16.sp)
                }
                Spacer(Modifier.width(18.dp))
                Switch(checked = checked, onCheckedChange = onChecked)
            }
            HorizontalDivider(color = Color(0xff292929))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                val color = if (checked && healthy) Color(0xff27c46b) else Color(0xffdf4747)
                val status = when {
                    !checked -> "INACTIVE"
                    healthy -> "READY"
                    else -> "WAITING"
                }
                Box(Modifier.size(7.dp).background(color, RoundedCornerShape(50)))
                Text(status, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.weight(1f))
                Text(detail, color = Color(0xff888888), fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun ShareCredentialsPanel(ssid: String, passphrase: String, address: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showQr by remember(ssid, passphrase) { mutableStateOf(false) }
    val qrBitmap = remember(ssid, passphrase) {
        runCatching {
            val payload = "WIFI:T:WPA;S:${WifiCredentialRules.escapeWifiQr(ssid)};P:${WifiCredentialRules.escapeWifiQr(passphrase)};;"
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 480, 480)
            Bitmap.createBitmap(480, 480, Bitmap.Config.ARGB_8888).also { bitmap ->
                for (x in 0 until 480) for (y in 0 until 480) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                }
            }
        }.getOrNull()
    }
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xff111111)), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("Wi-Fi Direct credentials", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("SSID  $ssid", color = Color(0xffbdbdbd), fontSize = 12.sp)
            Text("PASS  $passphrase", color = Color(0xffbdbdbd), fontSize = 12.sp)
            if (address.isNotBlank()) Text("P2P IP  $address:${ShareService.PORT}", color = Color(0xff888888), fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = {
                    val payload = "SSID: $ssid\nPassword: $passphrase"
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Wi-Fi credentials", payload))
                }, modifier = Modifier.weight(1f)) { Text("Copy") }
                OutlinedButton(onClick = { showQr = true }, modifier = Modifier.weight(1f)) { Text("QR code") }
                Button(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "SSID: $ssid\nPassword: $passphrase")
                    }
                    context.startActivity(Intent.createChooser(send, "Share Wi-Fi credentials"))
                }, modifier = Modifier.weight(1f)) { Text("Share") }
            }
        }
    }
    if (showQr) {
        AlertDialog(
            onDismissRequest = { showQr = false },
            title = { Text("Scan to join Wi-Fi") },
            text = {
                if (qrBitmap != null) Image(bitmap = qrBitmap.asImageBitmap(), contentDescription = "Wi-Fi network QR code", modifier = Modifier.fillMaxWidth())
                else Text("QR code could not be generated.")
            },
            confirmButton = { TextButton(onClick = { showQr = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun CredentialDialog(
    ssid: String,
    password: String,
    passwordStep: Boolean,
    availableNetworks: List<String>,
    scanningNetworks: Boolean,
    wifiScanMessage: String,
    onSsidChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConnect: (String, String, Boolean) -> Unit,
    onScan: () -> Unit,
    onRefreshNetworks: () -> Unit,
    onSelectNetwork: (String) -> Unit,
    onBackToNetworks: () -> Unit,
    onWifiSettings: () -> Unit,
    connectionMessage: String,
    onDismiss: () -> Unit
) {
    var autoReconnect by remember { mutableStateOf(true) }
    var manualEntry by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (passwordStep) "Connect to Share" else "Choose Wi-Fi network") },
        text = {
            Column(
                Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (!passwordStep) {
                    Text("Nearby DIRECT-WHIP networks", fontSize = 12.sp)
                    Text(wifiScanMessage, fontSize = 11.sp, color = Color(0xffaaaaaa))
                    if (scanningNetworks) CircularProgressIndicator(Modifier.size(22.dp))
                    availableNetworks.forEach { network ->
                        TextButton(onClick = { manualEntry = false; onSelectNetwork(network) }, modifier = Modifier.fillMaxWidth()) {
                            Text(network, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    OutlinedButton(onClick = onRefreshNetworks, modifier = Modifier.fillMaxWidth()) {
                        Text(if (scanningNetworks) "Scanning…" else "Scan for Wi-Fi")
                    }
                    OutlinedButton(onClick = onScan, modifier = Modifier.fillMaxWidth()) { Text("Scan QR code") }
                    OutlinedButton(onClick = onWifiSettings, modifier = Modifier.fillMaxWidth()) { Text("Open Android Wi-Fi settings") }
                    TextButton(onClick = {
                        manualEntry = true
                        onSsidChange("")
                        onPasswordChange("")
                        onSelectNetwork("")
                    }, modifier = Modifier.fillMaxWidth()) { Text("Enter network manually") }
                } else {
                    Text("Network: ${ssid.ifBlank { "Enter SSID" }}", fontSize = 12.sp)
                    if (manualEntry || ssid.isBlank()) {
                        OutlinedTextField(value = ssid, onValueChange = onSsidChange, label = { Text("Wi-Fi name (SSID)") }, singleLine = true)
                    }
                    OutlinedTextField(value = password, onValueChange = onPasswordChange, label = { Text("Password") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = autoReconnect, onCheckedChange = { autoReconnect = it })
                        Text("Let Android reconnect while Receive is active", fontSize = 11.sp)
                    }
                    Text("Android manages Wi-Fi association. The tunnel starts after the DIRECT-WHIP network and Share endpoint are verified.", fontSize = 11.sp, color = Color(0xffaaaaaa))
                    if (connectionMessage.contains("failed", ignoreCase = true) ||
                        connectionMessage.contains("check the Wi-Fi password", ignoreCase = true) ||
                        connectionMessage.contains("could not connect", ignoreCase = true) ||
                        connectionMessage.contains("unavailable", ignoreCase = true)) {
                        Text(connectionMessage, color = Color(0xffdf4747), fontSize = 11.sp)
                    }
                }
            }
        },
        confirmButton = {
            if (passwordStep) {
                Button(
                    onClick = { onConnect(ssid, password, autoReconnect) },
                    enabled = ssid.startsWith(WifiCredentialRules.SSID_PREFIX) && WifiCredentialRules.isValidPassphrase(password)
                ) { Text("Connect") }
            } else {
                TextButton(onClick = onRefreshNetworks) { Text("Refresh") }
            }
        },
        dismissButton = {
            if (passwordStep) TextButton(onClick = { manualEntry = false; onBackToNetworks() }) { Text("Back") }
            else TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
