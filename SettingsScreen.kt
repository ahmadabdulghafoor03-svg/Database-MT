package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AppPreferences
import com.example.data.BusinessSettings
import com.example.data.DateUtils
import com.example.export.ReportExportManager
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.theme.Cyan500
import com.example.ui.theme.ExpenseRose
import com.example.viewmodel.OfficeSnapshot
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun SettingsScreen(
    snapshot: OfficeSnapshot,
    prefs: AppPreferences,
    onSaveSettings: (BusinessSettings) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleBgMusic: (Boolean) -> Unit,
    onToggleClickSfx: (Boolean) -> Unit,
    onBuildBackupJson: () -> String,
    onRestoreBackupJson: (String) -> Unit,
    onSignOut: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val currentUser = Firebase.auth.currentUser

    var businessName by remember(snapshot.settings.businessName) { mutableStateOf(snapshot.settings.businessName) }
    var ownerName by remember(snapshot.settings.ownerName) { mutableStateOf(snapshot.settings.ownerName) }
    var phone by remember(snapshot.settings.phone) { mutableStateOf(snapshot.settings.phone) }
    var address by remember(snapshot.settings.address) { mutableStateOf(snapshot.settings.address) }
    var currency by remember(snapshot.settings.currencySymbol) { mutableStateOf(snapshot.settings.currencySymbol.ifBlank { "PKR" }) }
    var taxRate by remember(snapshot.settings.taxRatePercent) { mutableStateOf(snapshot.settings.taxRatePercent.toString().removeSuffix(".0")) }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = onBuildBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onMessage("Backup saved successfully")
            }.onFailure {
                onMessage("Backup failed: ${it.message}")
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("Could not read selected file")
            }.onSuccess { json ->
                onRestoreBackupJson(json)
            }.onFailure {
                onMessage("Restore failed: ${it.message}")
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "Settings & System",
                subtitle = "Business identity, theme, audio, backup & security"
            )
        }

        // Business Profile
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Business Profile", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = businessName, onValueChange = { businessName = it }, label = { Text("Business Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("Owner / Admin Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Office Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Office Address") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text("Currency (e.g., PKR, USD)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = taxRate, onValueChange = { taxRate = it }, label = { Text("Tax %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Button(
                        onClick = {
                            onSaveSettings(
                                BusinessSettings(
                                    businessName = businessName.trim().ifBlank { "MASTER ADVERTISERS & PRINTERS" },
                                    ownerName = ownerName.trim(),
                                    phone = phone.trim(),
                                    address = address.trim(),
                                    currencySymbol = currency.trim().ifBlank { "PKR" },
                                    taxRatePercent = (taxRate.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_settings_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Business Profile")
                    }
                }
            }
        }

        // Appearance & Audio
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Appearance & Audio", style = MaterialTheme.typography.titleMedium)
                    SettingToggleRow(
                        icon = Icons.Rounded.DarkMode,
                        title = "Dark Mode",
                        subtitle = "Switch between crisp light and deep navy dark themes",
                        checked = prefs.darkMode,
                        onCheckedChange = onToggleDarkMode,
                        testTag = "dark_mode_toggle"
                    )
                    HorizontalDivider()
                    SettingToggleRow(
                        icon = Icons.Rounded.MusicNote,
                        title = "Background Music",
                        subtitle = "Soft ambient studio soundscape (OFF by default)",
                        checked = prefs.bgMusicEnabled,
                        onCheckedChange = onToggleBgMusic,
                        testTag = "bg_music_toggle"
                    )
                    HorizontalDivider()
                    SettingToggleRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = "Button Click Sound Effects",
                        subtitle = "Subtle audio feedback on navigation and actions",
                        checked = prefs.clickSfxEnabled,
                        onCheckedChange = onToggleClickSfx,
                        testTag = "click_sfx_toggle"
                    )
                }
            }
        }

        // Backup & Restore
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Backup & Restore", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Your data is automatically backed up in Cloud Firestore. You can also save or restore a local JSON snapshot anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { saveBackupLauncher.launch("MasterPrinters_Backup_${DateUtils.todayIso()}.json") },
                            modifier = Modifier.weight(1f).testTag("backup_save_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Backup")
                        }
                        OutlinedButton(
                            onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            modifier = Modifier.weight(1f).testTag("backup_restore_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val file = ReportExportManager.writeBackupJsonFile(context, onBuildBackupJson())
                            ReportExportManager.shareFile(context, file, "application/json", "Share Business Backup")
                        },
                        modifier = Modifier.fillMaxWidth().testTag("backup_share_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share JSON Backup File")
                    }
                }
            }
        }

        // Account & Sign Out
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Admin Account", style = MaterialTheme.typography.titleMedium)
                    Text(
                        currentUser?.displayName ?: "Authenticated Admin",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Cyan500
                    )
                    Text(
                        currentUser?.email ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(containerColor = ExpenseRose, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().testTag("sign_out_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun SettingToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = title, tint = Cyan500)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
