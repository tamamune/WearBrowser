package com.wearbrowser.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wearbrowser.app.data.CredentialVault
import com.wearbrowser.app.data.MobileWearClient
import com.wearbrowser.app.service.MobileEventBus
import kotlinx.coroutines.launch

/**
 * Watch からのログイン情報入力リクエスト受信・送信・暗号化保存・リモート文字入力タブ。
 */
@Composable
fun CredentialsTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pendingRequest by MobileEventBus.latestCredentialRequest.collectAsState()
    val savedCredentials by CredentialVault.credentials.collectAsState()

    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var autoSubmit by remember { mutableStateOf(false) }
    var saveToVault by remember { mutableStateOf(true) }
    var remoteText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (pendingRequest != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Watch から入力リクエストを受信", style = MaterialTheme.typography.titleMedium)
                        Text(pendingRequest!!.title, style = MaterialTheme.typography.bodyMedium)
                        Text(pendingRequest!!.url, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ユーザー名・パスワードを Watch へ送信", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("ユーザー名 / メールアドレス") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("パスワード") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "表示切替"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = autoSubmit, onCheckedChange = { autoSubmit = it })
                        Text("入力後にログインボタンを自動押下")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = saveToVault, onCheckedChange = { saveToVault = it })
                        Text("この端末に暗号化して保存")
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val ok = MobileWearClient.sendCredentials(context, username, password, autoSubmit)
                                if (ok && saveToVault && username.isNotBlank()) {
                                    CredentialVault.saveCredential(
                                        context = context,
                                        label = pendingRequest?.title ?: username,
                                        url = pendingRequest?.url ?: "",
                                        username = username,
                                        password = password
                                    )
                                }
                                Toast.makeText(
                                    context,
                                    if (ok) "Watch へ送信しました" else "Watch に送信できませんでした",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text("Watch へログイン情報を送信")
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("汎用テキスト入力（検索語・2FAコード等）", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = remoteText,
                        onValueChange = { remoteText = it },
                        label = { Text("Watch の入力欄に送る文字") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val ok = MobileWearClient.sendText(context, remoteText)
                                Toast.makeText(
                                    context,
                                    if (ok) "文字を送信しました" else "送信失敗",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("文字を Watch へ送信")
                    }
                }
            }
        }

        item {
            Text("保存済みログイン情報 (${savedCredentials.size})", style = MaterialTheme.typography.titleMedium)
        }

        items(savedCredentials, key = { it.id }) { cred ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cred.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(cred.username, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            val ok = MobileWearClient.sendCredentials(context, cred.username, cred.password, autoSubmit)
                            Toast.makeText(
                                context,
                                if (ok) "Watch へ送信しました" else "Watch に送信できませんでした",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }) {
                        Icon(Icons.Default.Send, contentDescription = "送信")
                    }
                    IconButton(onClick = { CredentialVault.deleteCredential(context, cred.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "削除")
                    }
                }
            }
        }
    }
}
