package com.kingzcheung.xime.security

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.window.DialogProperties
import com.kingzcheung.xime.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class WarningMode { HIDDEN, STANDARD, ACKNOWLEDGEABLE }

private fun Context.warningPreferences() =
    getSharedPreferences("jksword_install_warning", Context.MODE_PRIVATE)

/** 仅本分支已知签名允许用户确认后不再提醒，签名检查始终保留。 */
@Composable
fun InstallIntegrityWarning() {
    val context = LocalContext.current.applicationContext
    val isJkswordOffline = BuildConfig.BUILD_TYPE == "offline" &&
        BuildConfig.APPLICATION_ID == "com.cyletix.cyime.jksword.offline"
    val mode by produceState(WarningMode.HIDDEN) {
        value = withContext(Dispatchers.IO) {
            when {
                InstallIntegrity.check(context) != InstallIntegrity.Result.FOREIGN -> WarningMode.HIDDEN
                !isJkswordOffline || !InstallIntegrity.isJkswordSigner(context) -> WarningMode.STANDARD
                context.warningPreferences().getBoolean(InstallIntegrity.JKSWORD_CERT, false) -> WarningMode.HIDDEN
                else -> WarningMode.ACKNOWLEDGEABLE
            }
        }
    }
    var dismissed by rememberSaveable { mutableStateOf(false) }
    if (mode == WarningMode.HIDDEN || dismissed) return
    var doNotRemind by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = { dismissed = true },
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text("非官方安装包") },
        text = {
            Column {
                Text(if (isJkswordOffline) {
                    "这是 jingkewsword 基于 Cyletix/CyIME 制作的个人离线修改版，不是 Cyletix 发布或签名的原版。两者的包名和签名不同，可以同时安装。请核对 APK 的来源和签名证书。"
                } else {
                    "当前安装包未经官方签名，可能已被修改。输入法可读取输入内容，请卸载此版本并从官方下载页重新安装 CyIME。"
                })
                if (mode == WarningMode.ACKNOWLEDGEABLE) {
                    Row(
                        modifier = Modifier.heightIn(min = 48.dp).toggleable(
                            value = doNotRemind,
                            role = Role.Checkbox,
                            onValueChange = { doNotRemind = it },
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = doNotRemind, onCheckedChange = null)
                        Text("以后不再提醒", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                dismissed = true
                val url = if (isJkswordOffline) "https://github.com/jingkewsword/CyIME"
                    else InstallIntegrity.DOWNLOAD_URL
                runCatching { uriHandler.openUri(url) }
            }) { Text(if (isJkswordOffline) "查看本分支" else "去下载") }
        },
        dismissButton = {
            TextButton(onClick = {
                if (mode == WarningMode.ACKNOWLEDGEABLE && doNotRemind) {
                    context.warningPreferences().edit().putBoolean(InstallIntegrity.JKSWORD_CERT, true).apply()
                }
                dismissed = true
            }) { Text("知道了") }
        },
    )
}
