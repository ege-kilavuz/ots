package com.example.proje.ui

import com.example.proje.util.*

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proje.service.AccountService
import com.example.proje.util.kMonthNames
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone

@Composable
private fun formatBackupTime(instant: Instant): String {
    val dt = instant.atZone(TimeZone.currentSystemDefault())
    val hh = dt.hour.toString().padStart(2, '0')
    val mm = dt.minute.toString().padStart(2, '0')
    return "${dt.dayOfMonth} ${kMonthNames[dt.monthValue - 1]} ${dt.year}, $hh:$mm"
}

/**
 * Eşleşme sekmesinin üstündeki hesap kartı.
 * Hesap açan kullanıcı kişisel ödevlerini ve eşleşme grubunu bulutta yedekler.
 */
@Composable
internal fun AccountSection(
    account: AccountService,
    busy: Boolean,
    onSignIn: (email: String, password: String) -> Unit,
    onSignUp: (email: String, password: String) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    account.version

    if (account.isSignedIn) {
        SyncCardBox {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AccountCircle, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Hesabın",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.W700),
                        )
                        Text(
                            account.emailValue.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, color = scheme.onSurfaceVariant),
                        )
                    }
                    Icon(
                        if (account.lastErrorValue == null) Icons.Outlined.CloudDone else Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (account.lastErrorValue == null) scheme.primary else scheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
                val statusText = when {
                    account.isSyncing -> "Yedekleniyor..."
                    account.lastErrorValue != null -> account.lastErrorValue.orEmpty()
                    account.lastSyncAtValue != null -> "Son yedek: ${formatBackupTime(account.lastSyncAtValue!!)}"
                    else -> "Bulut yedeği hazır. Değişiklikler otomatik yedeklenir."
                }
                Text(
                    statusText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        lineHeight = 18.2.sp,
                        color = if (account.lastErrorValue != null) scheme.error else scheme.onSurfaceVariant,
                    ),
                )
                Text(
                    "Kişisel ödevlerin, eşleşme grubun ve grup kodun bu hesaba bağlıdır. " +
                        "Telefonda, bilgisayarda ya da web'de aynı hesapla giriş yapınca geri gelir. Fotoğraflar da sıkıştırılıp hesabınla eşitlenir.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp, color = scheme.onSurfaceVariant),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = onSyncNow, enabled = !busy && !account.isSyncing) {
                        if (account.isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(if (account.isSyncing) "Yedekleniyor..." else "Şimdi yedekle")
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onSignOut, enabled = !busy) {
                        Icon(Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Çıkış yap")
                    }
                }
            }
        }
        return
    }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    SyncCardBox {
        Column {
            SyncSectionHeader(Icons.Outlined.AccountCircle, "Hesabın (bulut yedekleme)")
            Spacer(Modifier.height(6.dp))
            Text(
                "Hesap oluşturursan kişisel ödevlerin ve eşleşme grubun bulutta yedeklenir. " +
                    "Eşleşme grubuna katılmak için hesap zorunludur. " +
                    "Telefon ile bilgisayarda aynı e-postayla giriş yapabilir; uygulamayı silip yeniden yüklesen bile ödevlerini ve eşleşmeni kaybetmezsin.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.2.sp, color = scheme.onSurfaceVariant),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = email,
                onValueChange = { email = it.trim() },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("E-posta") },
                placeholder = { Text("ad@ornek.com") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                shape = RoundedCornerShape(4.dp),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Şifre") },
                supportingText = { Text("En az 6 karakter") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (showPassword) "Şifreyi gizle" else "Şifreyi göster",
                        )
                    }
                },
                shape = RoundedCornerShape(4.dp),
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onSignIn(email, password) },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 11.dp),
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = scheme.onPrimary)
                    } else {
                        Icon(Icons.Outlined.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Giriş yap")
                }
                OutlinedButton(
                    onClick = { onSignUp(email, password) },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 11.dp),
                ) {
                    Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Hesap oluştur")
                }
            }
        }
    }
}
