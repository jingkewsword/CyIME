package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.model.*
import com.kingzcheung.xime.ui.i18n.Text
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The offline edition shares the normal first-run gate and existing settings destinations. */
@Composable
internal fun OfflineSetupGuideScreen(onDone: () -> Unit, onOpenRoute: ((String) -> Unit)?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var schema by rememberSaveable { mutableStateOf<String?>(null) }
    var bind by rememberSaveable { mutableStateOf(false) }
    var bindNaturalCode by rememberSaveable { mutableStateOf(false) }
    var speech by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var voice by rememberSaveable { mutableStateOf<String?>(null) }
    var sameDirection by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var holdVoice by rememberSaveable { mutableStateOf(false) }
    var available by remember { mutableStateOf<Set<String>?>(null) }
    var candidateStatus by remember { mutableStateOf("正在检查本地模型…") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var applied by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val models = OfflineSetup.availableVoices(context)
            val installed = CandidateModelCatalog.NGRAM_TIERS.firstOrNull { ModelManager.isModelReady(context, it) }
            val packaged = CandidateModelCatalog.NGRAM_TIERS.firstOrNull { id ->
                ModelManager.getModel(id)?.let { BundledModelInstaller.packagedVersion(context, it) } != null
            }
            val status = when {
                installed != null -> "本地整句模型已就绪，兼容的拼音方案会自动使用候选重排。"
                packaged != null -> "安装包内有本地整句模型；若尚未启用，可在本地模型页检查或取回。"
                else -> "未检测到可用的整句增强模型，可在本地模型页导入。"
            }
            models to status
        }.let { (models, status) -> available = models; candidateStatus = status }
    }
    fun open(route: String) {
        // Leave drafts unapplied when opening backup/settings; first-run gating remains the shared one.
        SetupGuide.markShown(context)
        onOpenRoute?.invoke(route)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("个人离线版快速配置", style = MaterialTheme.typography.headlineSmall)
        Text("JKSwordIME 基于 CyIME。本包没有联网权限，打字、候选重排和本地听写在设备上处理。这里的选择不会开启联网。")
        Text("默认保留已有设置；选好后点「应用选择」。不会删除模型或词库。", style = MaterialTheme.typography.bodyMedium)
        if (onOpenRoute != null) {
            OutlinedButton(onClick = { open(SettingsRoutes.Backup) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("先恢复旧版数据")
            }
            Text("从 .5 换签名迁移时，请先在旧版导出备份，再到这里恢复；完成后可从设置首页重新打开快速配置。")
        }
        if (applied) {
            Text("选择已应用。新启用的方案会沿用现有部署流程准备。")
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("完成") }
        } else {
            Text("常用中文键盘", style = MaterialTheme.typography.titleMedium)
            OfflineChoice("保留当前方案", schema == null, !busy) { schema = null; bind = false; bindNaturalCode = false }
            OfflineSetup.schemes.forEach { item ->
                OfflineChoice("${item.title}\n${item.detail}", schema == item.id, !busy) {
                    schema = item.id
                    if (!OfflineSetupChoices(schema = schema, bindLayout = bind).canBindNaturalCode) bindNaturalCode = false
                }
            }
            if (schema != null) {
                OfflineChoice("切到该布局时优先使用所选方案", bind, !busy) {
                    bind = !bind
                    if (!bind) bindNaturalCode = false
                }
                Text("不勾选则保留已有绑定。")
                if (OfflineSetupChoices(schema = schema, bindLayout = bind).canBindNaturalCode) {
                    OfflineChoice("同时将 26 键绑定到自然码", bindNaturalCode, !busy) { bindNaturalCode = !bindNaturalCode }
                    Text("启用自然码方案后，切九键使用所选米旮旯三，切 26 键使用自然码。起始键盘仍为所选九键。")
                }
            }
            Text("本地语音输入", style = MaterialTheme.typography.titleMedium)
            OfflineChoice("保留当前听写设置", speech == null, !busy) { speech = null }
            OfflineChoice("启用本地听写（关闭在线纠错）", speech == true, !busy) { speech = true }
            OfflineChoice("暂不使用听写", speech == false, !busy) { speech = false }
            Text("中文与英文听写模型。只列出本机已有或本包内置的模型，首次取出模型可能需要一些时间。")
            OfflineChoice("保留各语言当前模型", voice == null, !busy) { voice = null }
            OfflineSetup.voices.filter { it.first in available.orEmpty() }.forEach { (id, title) ->
                OfflineChoice(title, voice == id, !busy) { voice = id }
            }
            if (available == null) Text("正在检查本地语音模型…")
            else if (available!!.isEmpty()) Text("本机与安装包内都没有检测到可选语音模型，请先到本地模型页导入。")
            Text("本地候选重排", style = MaterialTheme.typography.titleMedium)
            Text(candidateStatus)
            Text("它沿用 CyIME 的整句选词功能，无需另开联网开关。模型管理沿用原有设置。")
            Text("常用手势（可选）", style = MaterialTheme.typography.titleMedium)
            OfflineChoice("保留当前角标滑动方向", sameDirection == null, !busy) { sameDirection = null }
            OfflineChoice("同向：上滑输入上方字符", sameDirection == true, !busy) { sameDirection = true }
            OfflineChoice("反向：下滑输入上方字符", sameDirection == false, !busy) { sameDirection = false }
            Text("角标方向在启用角标滑动的键盘上生效；不会开启原本关闭的滑动功能。")
            OfflineChoice("长按空格说话，松手结束", holdVoice, !busy) { holdVoice = !holdVoice }
            Text("此选项会替换空格原有长按动作。空格兼 0 只接管等待韵母时的轻点；语音中的取消手势仍由语音设置控制。")
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(enabled = !busy && available != null, modifier = Modifier.fillMaxWidth().testTag("offline-setup-apply"), onClick = {
                busy = true; error = null
                val choice = OfflineSetupChoices(schema, bind, speech, voice, sameDirection, holdVoice, bindNaturalCode)
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { OfflineSetup.apply(context, choice) }
                        SetupGuide.markShown(context)
                        applied = true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = "未能完成配置：${e.message ?: "请重试"}。已完成的设置会保留。"
                    } finally { busy = false }
                }
            }) { Text(if (busy) "正在准备本地配置…" else "应用选择") }
            TextButton(enabled = !busy, onClick = { SetupGuide.markShown(context); onDone() }) { Text("保持当前设置并完成") }
        }
        if (onOpenRoute != null) {
            HorizontalDivider()
            Text("其他常用设置", style = MaterialTheme.typography.titleMedium)
            listOf(
                "本地模型与导入" to SettingsRoutes.ModelLocal,
                "全部输入方案（含 14 键）" to SettingsRoutes.Schema,
                "双拼方案与拼写显示" to SettingsRoutes.DoublePinyin,
                "键盘手势、候选与显示" to SettingsRoutes.LayoutDisplay,
                "听写、取消手势与自定义纠错" to SettingsRoutes.SpeechToText,
            ).forEach { (label, route) ->
                OutlinedButton(enabled = !busy, onClick = { open(route) }, modifier = Modifier.fillMaxWidth()) { Text(label) }
            }
            Text("米旮旯三的读音显示与 26 键双拼显示使用各自现有设置。非官方包提醒可在提醒弹窗中选择「以后不再提醒」；关于页保留来源说明。")
        }
    }
}

@Composable
private fun OfflineChoice(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text((if (selected) "✓ " else "") + label)
    }
}
