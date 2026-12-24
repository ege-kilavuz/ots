package com.example.proje.ui

import com.example.proje.util.*

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proje.service.SyncService

@Composable
internal fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    confirmColor: Color?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (confirmColor != null) {
                    ButtonDefaults.buttonColors(containerColor = confirmColor, contentColor = scheme.onError)
                } else {
                    ButtonDefaults.buttonColors()
                },
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        },
    )
}

@Composable
internal fun SyncHeroCard(icon: ImageVector, title: String, message: String) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(scheme.primary, scheme.tertiary)))
            .padding(18.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(30.dp), tint = scheme.onPrimary)
        Spacer(Modifier.height(10.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.W800, color = scheme.onPrimary),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.5.sp,
                lineHeight = 18.9.sp,
                color = scheme.onPrimary.copy(alpha = 0.92f),
            ),
        )
    }
}

@Composable
internal fun SyncCardBox(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(16.dp),
    color: Color? = null,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = color ?: scheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Box(Modifier.padding(padding)) { content() }
    }
}

@Composable
internal fun SyncSectionHeader(icon: ImageVector, text: String) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = scheme.primary)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.W700))
    }
}

@Composable
private fun StepText(number: Int, text: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.size(22.dp).clip(CircleShape).background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$number",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.W800,
                    color = scheme.onPrimaryContainer,
                ),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.2.sp),
        )
    }
}

@Composable
private fun Bullet(text: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(scheme.primary),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.2.sp),
        )
    }
}

@Composable
private fun StepCard(
    icon: ImageVector,
    title: String,
    message: String,
    buttonText: String,
    busy: Boolean,
    onConfirm: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    SyncCardBox {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SyncSectionHeader(icon, title)
            Text(
                message,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.2.sp, color = scheme.onSurfaceVariant),
            )
            FilledTonalButton(onClick = onConfirm, enabled = !busy) {
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(buttonText)
            }
        }
    }
}

@Composable
internal fun SetupSection(
    name: String,
    onNameChange: (String) -> Unit,
    project: String,
    onProjectChange: (String) -> Unit,
    apiKey: String,
    onApiKeyChange: (String) -> Unit,
    busy: Boolean,
    onConnect: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(18.dp)
    SyncHeroCard(
        icon = Icons.Outlined.Groups,
        title = "Arkadaşlarınla ortak ödev",
        message = "Eşleştiğin arkadaşlarınla aynı ödevleri takviminde gör. " +
            "Bir kişi \"Eşleşme Ödevi Ekle\" dediğinde ödev gruptaki herkesin telefonuna düşer.",
    )
    Spacer(Modifier.height(16.dp))
    SyncCardBox {
        Column {
            SyncSectionHeader(Icons.Outlined.Person, "Adın")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Örn: Ahmet") },
                supportingText = { Text("Arkadaşların hangi ödevi kimin eklediğini bu isimle görür.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(4.dp),
            )
            Spacer(Modifier.height(18.dp))
            SyncSectionHeader(Icons.Outlined.Cloud, "1. Firebase bağlantısı")
            Spacer(Modifier.height(6.dp))
            Text(
                "Eşleşme ödevleri ücretsiz bir Firebase (Google) projesi üzerinden aktarılır. " +
                    "Aşağıdaki iki bilgiyi bir kez girip kaydediyorsun; sonrasında uygulama kendisi bağlanıyor.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.2.sp, color = scheme.onSurfaceVariant),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = project,
                onValueChange = onProjectChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Project ID (Proje kimliği)") },
                placeholder = { Text("Örn: ots-odev-1a2b3") },
                leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(4.dp),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = apiKey,
                onValueChange = onApiKeyChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Web API Key (API anahtarı)") },
                placeholder = { Text("AIza... ile başlar") },
                leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(4.dp),
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onConnect,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = scheme.onPrimary,
                    )
                } else {
                    Icon(Icons.Rounded.Link, contentDescription = null)
                }
                Spacer(Modifier.width(8.dp))
                Text(if (busy) "Bağlanıyor..." else "Kaydet ve Bağlan")
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    HelpCard()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HelpCard() {
    val scheme = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    SyncCardBox(padding = PaddingValues(0.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.HelpOutline, contentDescription = null, tint = scheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Firebase bilgilerini nasıl alırım?",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.W700),
                    )
                    Text(
                        "Adım adım kurulum (yaklaşık 5 dakika)",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, color = scheme.onSurfaceVariant),
                    )
                }
            }
            if (expanded) {
                Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                    StepText(
                        1,
                        "Bilgisayarında veya telefonunda console.firebase.google.com adresini aç, " +
                            "Google hesabınla giriş yap.",
                    )
                    StepText(2, "Create a project (Proje oluştur) → Proje adı: \"ÖTS-Odev\" → Analytics'i kapat → Create.")
                    StepText(
                        3,
                        "Sol menüden Build → Authentication → Get started → Sign-in method → " +
                            "\"Anonymous\" ve \"Email/Password\" seçeneklerini Enable (Etkinleştir) → Save.",
                    )
                    StepText(
                        4,
                        "Sol menüden Build → Firestore Database → Create database → " +
                            "konum olarak eur3 (europe-west) → \"Start in test mode\" → Create.",
                    )
                    StepText(
                        5,
                        "Firestore'da Rules sekmesine gel, mevcut kuralları silip depodaki firestore.rules dosyasındaki kuralları yapıştır ve Publish'e bas.",
                    )
                    StepText(
                        6,
                        "Sol üstteki ⚙ (Project settings) → General → aşağıda \"Your apps\" → " +
                            "Web simgesine (</>) bas → takma ad: \"ÖTS\" → Register app.",
                    )
                    StepText(
                        7,
                        "Açılan kodda \"apiKey: ...\" ve \"projectId: ...\" değerlerini kopyala; " +
                            "yukarıdaki iki alana yapıştır. Ücretsiz Spark planı yeterlidir, kredi kartı gerekmez.",
                    )
                }
            }
        }
    }
}

@Composable
internal fun GroupChooser(
    name: String,
    onNameChange: (String) -> Unit,
    code: String,
    onCodeChange: (String) -> Unit,
    busy: Boolean,
    onSaveName: () -> Unit,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onReset: () -> Unit,
    showReset: Boolean = true,
    scannerAvailable: Boolean = false,
    scanLabel: String = "QR ile katıl",
    scanHint: String = "Kamerayı arkadaşının ekranındaki QR koda doğrult.",
    onScanQr: () -> Unit = {},
    showGalleryScan: Boolean = false,
    onScanQrImage: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    SyncCardBox {
        Column {
            SyncSectionHeader(Icons.Outlined.Person, "Adın")
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Arkadaşların seni bu isimle görür") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(4.dp),
                )
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onSaveName, enabled = !busy) { Text("Kaydet") }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    StepCard(
        icon = Icons.Outlined.AddCircleOutline,
        title = "Yeni eşleşme oluştur",
        message = "Sana özel 6 karakterlik bir kod üretilir. Kod arkadaşına söyle, o da \"Koda katıl\" ile aynı gruba girsin. " +
            "Grup koduyla sınıf arkadaşların da katılabilir (en fazla ${SyncService.maxMembers} kişi).",
        buttonText = "Eşleşme Oluştur",
        busy = busy,
        onConfirm = onCreate,
    )
    Spacer(Modifier.height(14.dp))
    SyncCardBox {
        Column {
            SyncSectionHeader(Icons.Outlined.Login, "Koda katıl")
            Spacer(Modifier.height(6.dp))
            Text(
                "Arkadaşın sana 6 karakterlik eşleşme kodunu verdi mi? Buraya yaz ve gruba katıl. " +
                    "Ya da arkadaşının gösterdiği QR kodu okut; kod kendiliğinden dolsun.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.2.sp, color = scheme.onSurfaceVariant),
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { raw ->
                        onCodeChange(raw.filter { it.isLetterOrDigit() }.take(SyncService.codeLength))
                    },
                    modifier = Modifier.weight(1f),
                    label = { Text("Eşleşme kodu") },
                    placeholder = { Text("K7M2QX") },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.W800,
                        letterSpacing = 4.sp,
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    shape = RoundedCornerShape(4.dp),
                )
                Spacer(Modifier.width(10.dp))
                FilledTonalButton(onClick = onJoin, enabled = !busy) {
                    Icon(Icons.Outlined.Login, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Katıl")
                }
            }
            if (scannerAvailable) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onScanQr,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 10.dp),
                ) {
                    Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(scanLabel)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    scanHint,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, color = scheme.onSurfaceVariant),
                )
                if (showGalleryScan) {
                    TextButton(onClick = onScanQrImage, enabled = !busy) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Galeriden / ekran görüntüsünden QR seç")
                    }
                }
            }
        }
    }
    if (showReset) {
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = onReset, enabled = !busy) {
                Icon(
                    Icons.Outlined.SettingsBackupRestore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Firebase ayarlarını değiştir")
            }
        }
    }
}
