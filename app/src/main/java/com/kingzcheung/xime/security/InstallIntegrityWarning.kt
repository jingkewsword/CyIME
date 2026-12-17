package com.kingzcheung.xime.security

import androidx.compose.material3.AlertDialog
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

/** 设置每次打开时，装的不是作者签名的包就弹这一框；点哪个按钮都只关这一次。 */
@Composable
fun InstallIntegrityWarning() {
    val context = LocalContext.current.applicationContext
    val result by produceState<InstallIntegrity.Result?>(null) {
        value = withContext(Dispatchers.IO) { InstallIntegrity.check(context) }
    }
    var dismissed by rememberSaveable { mutableStateOf(false) }
    if (result != InstallIntegrity.Result.FOREIGN || dismissed) return
    val uriHandler = LocalUriHandler.current
    val isJkswordOffline = BuildConfig.BUILD_TYPE == "offline" &&
        BuildConfig.APPLICATION_ID == "com.cyletix.cyime.jksword.offline"
    AlertDialog(
        onDismissRequest = { dismissed = true },
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text("非官方安装包") },
        text = {
            Text(if (isJkswordOffline) {
                "JKSwordIME 是基于 Cyletix/CyIME 的非官方离线修改版，不使用 Cyletix 的官方签名。请核对你安装的 APK 的来源和签名证书。"
            } else {
                "当前安装包未经官方签名，可能已被修改。输入法可读取输入内容，请卸载此版本并从官方下载页重新安装 CyIME。"
            })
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
            TextButton(onClick = { dismissed = true }) { Text("知道了") }
        },
    )
}
