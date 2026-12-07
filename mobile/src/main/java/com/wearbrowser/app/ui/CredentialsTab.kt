package com.wearbrowser.app.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wearbrowser.app.data.CredentialVault
import com.wearbrowser.app.data.MobileWearClient
import com.wearbrowser.app.service.MobileEventBus
import com.wearbrowser.app.ui.components.LiveStatusDot
import com.wearbrowser.app.ui.components.MonogramBadge
import com.wearbrowser.app.ui.components.SectionHeader
import com.wearbrowser.app.ui.components.SurfaceCard
import com.wearbrowser.app.ui.components.extractDisplayHost
import com.wearbrowser.app.ui.theme.WearBrowserTheme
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
    val extended = WearBrowserTheme.extendedColors

    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var autoSubmit by remember { mutableStateOf(false) }
    var saveToVault by remember { mutableStateOf(true) }
    var remoteText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (pendingRequest != null) {
            item {
                SurfaceCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiveStatusDot(color = MaterialTheme.colorScheme.primary, pulsing = true)
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Watch から入力リクエストを受信",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = pendingRequest!!.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = extractDisplayHost(pendingRequest!!.url),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // ログイン情報送信カード
        item {
            SurfaceCard {
                SectionHeader(
                    icon = Icons.Default.Password,
                    title = "ログイン情報を Watch へ送信",
                    subtitle = "Watch 上のログインフォームへ安全に自動入力します"
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("ユーザー名 / メールアドレス") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("パスワード") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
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

                // タップしやすいスイッチ行
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { autoSubmit = !autoSubmit }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "入力後にログインボタンを自動押下",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(checked = autoSubmit, onCheckedChange = { autoSubmit = it })
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { saveToVault = !saveToVault }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "この端末に暗号化して保存",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(checked = saveToVault, onCheckedChange = { saveToVault = it })
                    }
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
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Watch へログイン情報を送信", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 汎用テキスト入力カード
        item {
            SurfaceCard {
                SectionHeader(
                    icon = Icons.Default.Keyboard,
                    title = "汎用テキスト入力",
                    subtitle = "検索語や 2FA ワンタイムコードなどを送信",
                    badgeColor = MaterialTheme.colorScheme.secondary
                )
                OutlinedTextField(
                    value = remoteText,
                    onValueChange = { remoteText = it },
                    label = { Text("Watch の入力欄に送る文字") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FilledTonalButton(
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
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("文字を Watch へ送信", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 保存済みログイン情報一覧ヘッダー
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "保存済みログイン情報",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = extended.mutedSurface,
                    border = BorderStroke(1.dp, extended.border)
                ) {
                    Text(
                        text = "${savedCredentials.size} 件",
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.mutedForeground,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (savedCredentials.isEmpty()) {
            item {
                SurfaceCard(containerColor = extended.mutedSurface) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "保存済みの認証情報はありません",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "「この端末に暗号化して保存」を ON にして送信すると保存されます",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.mutedForeground
                        )
                    }
                }
            }
        } else {
            items(savedCredentials, key = { it.id }) { cred ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MonogramBadge(icon = Icons.Default.Key)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cred.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = cred.username,
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.mutedForeground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
                            Icon(
                                imageVector = Icons.Default.Send,
                                contentDescription = "送信",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { CredentialVault.deleteCredential(context, cred.id) }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "削除",
                                tint = extended.mutedForeground
                            )
                        }
                    }
                }
            }
        }
    }
}
