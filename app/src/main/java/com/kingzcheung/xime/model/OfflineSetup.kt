package com.kingzcheung.xime.model

import android.content.Context
import com.kingzcheung.xime.BuildConfig
import com.kingzcheung.xime.settings.*
import com.kingzcheung.xime.speech.AsrModelManager
import com.kingzcheung.xime.speech.SpeechModelCatalog
import com.kingzcheung.xime.ui.keyboard.CursorChoices
import com.kingzcheung.xime.ui.keyboard.KeyboardInputPreferences
import com.kingzcheung.xime.ui.keyboard.SpaceHoldAction

/** Explicit choices for the personal offline edition; null leaves the saved setting alone. */
internal data class OfflineSetupChoices(
    val schema: String? = null,
    val bindLayout: Boolean = false,
    val speech: Boolean? = null,
    val voiceModel: String? = null,
    val sameDirection: Boolean? = null,
    val holdVoice: Boolean = false,
    val bindNaturalCode: Boolean = false,
    val spaceSwipeZero: Boolean? = null,
    val candidateComments: CandidateCommentMode? = null,
    val symbolRecentFirst: Boolean? = null,
    val voiceSwipeCancel: Boolean? = null,
    val mergeExpandedCandidates: Boolean? = null,
    val symbolReturnAfterPick: Boolean? = null,
) {
    val canBindNaturalCode: Boolean get() = bindLayout && MigalaNineKey.isMigala(schema)
    val pairNaturalCode: Boolean get() = canBindNaturalCode && bindNaturalCode
}

internal object OfflineSetup {
    val enabled: Boolean get() = BuildConfig.BUILD_TYPE == "offline" &&
        BuildConfig.APPLICATION_ID == "com.jingkewsword.jkime.offline"

    data class Scheme(val id: String, val title: String, val detail: String, val layout: String)
    val schemes = listOf(
        Scheme(MigalaNineKey.ID, MigalaNineKey.NAME, "u、ü、ei 使用 8 键", InputLayout.T9.id),
        Scheme(MigalaNineKey.SPACE_ID, MigalaNineKey.SPACE_NAME, "等韵母时轻点空格输入 0，点候选选字", InputLayout.T9.id),
        Scheme(MigalaNineKey.TEN_ID, MigalaNineKey.TEN_NAME, "u、ü、ei 使用独立 0 键", InputLayout.T9.id),
        Scheme("t9_pinyin", "九键全拼", "数字键上的字母组合", InputLayout.T9.id),
        Scheme(DoublePinyinScheme.ZIRANMA_ID, "26 键自然码双拼", "沿用自然码键位", InputLayout.QWERTY.id),
        Scheme("rime_ice", "26 键全拼", "逐字母输入拼音", InputLayout.QWERTY.id),
    )
    val voices = listOf(SpeechModelCatalog.SENSEVOICE to "SenseVoice", SpeechModelCatalog.PARAFORMER to "Paraformer")

    fun availableVoices(context: Context): Set<String> = voices.mapNotNull { (id, _) ->
        val model = ModelManager.getModel(id) ?: return@mapNotNull null
        id.takeIf { ModelManager.isModelReady(context, id) || BundledModelInstaller.packagedVersion(context, model) != null }
    }.toSet()

    /** Uses only a packaged source; failure is reported rather than retried over the network. */
    suspend fun apply(context: Context, choices: OfflineSetupChoices) {
        val app = context.applicationContext
        val scheme = choices.schema?.let { id -> schemes.firstOrNull { it.id == id } ?: error("方案不可用") }
        choices.voiceModel?.let { id ->
            require(voices.any { it.first == id }) { "语音模型不可用" }
            if (!ModelManager.isModelReady(app, id)) {
                val model = ModelManager.getModel(id) ?: error("找不到语音模型")
                val version = BundledModelInstaller.packagedVersion(app, model) ?: error("请先在本地模型页导入模型")
                val install = BundledModelInstaller.packagedSource(app, model, version) ?: error("安装包内没有这个模型")
                install()
                check(ModelManager.isModelReady(app, id)) { "本地模型尚未就绪，请检查存储空间后重试" }
            }
            val manager = AsrModelManager(app)
            val choice = when (id) {
                SpeechModelCatalog.SENSEVOICE -> ":sensevoice"
                SpeechModelCatalog.PARAFORMER -> "paraformer:"
                else -> error("语音模型不可用")
            }
            listOf(InputLanguage.CHINESE, InputLanguage.ENGLISH).forEach { manager.setManualDictation(it, choice) }
        }
        scheme?.let {
            // Enable through the existing deployment path, retaining all other schemes and their order.
            DoublePinyinSchemes.setEnabled(app, it.id, true)
            LanguagePreferences.enableForSchema(app, it.id)
            if (choices.pairNaturalCode) {
                val naturalCode = DoublePinyinScheme.ZIRANMA_ID
                DoublePinyinSchemes.setEnabled(app, naturalCode, true)
                LanguagePreferences.enableForSchema(app, naturalCode)
                LayoutSchemeBindings.save(app, InputLanguage.CHINESE, InputLayout.QWERTY.id, naturalCode)
            }
            SettingsPreferences.setCurrentSchema(app, it.id)
            InputModes.selectProfile(app, it.id, InputLanguage.CHINESE)
            if (choices.bindLayout) LayoutSchemeBindings.save(app, InputLanguage.CHINESE, it.layout, it.id)
        }
        choices.speech?.let { on ->
            SettingsPreferences.setSttEnabled(app, on)
            if (on) {
                SettingsPreferences.setSttUseLocal(app, true)
                SettingsPreferences.setSttOnlineCorrection(app, false)
            }
        }
        if (choices.sameDirection != null || choices.spaceSwipeZero != null || choices.voiceSwipeCancel != null || choices.holdVoice) {
            val current = KeyboardInputPreferences.read(app)
            val gestures = current.copy(
                reverseSymbolSwipe = choices.sameDirection ?: current.reverseSymbolSwipe,
                t9SpaceSwipeUpZero = choices.spaceSwipeZero ?: current.t9SpaceSwipeUpZero,
                voiceSwipeCancel = choices.voiceSwipeCancel ?: current.voiceSwipeCancel,
            )
            (if (choices.holdVoice) CursorChoices.withSpaceHold(gestures, SpaceHoldAction.VOICE_TOGGLE) else gestures).save(app)
        }
        choices.candidateComments?.let { SettingsPreferences.setCandidateCommentMode(app, it) }
        choices.symbolRecentFirst?.let { SettingsPreferences.setSymbolRecentFirstEnabled(app, it) }
        choices.mergeExpandedCandidates?.let { SettingsPreferences.setMergeExpandedCandidateBar(app, it) }
        choices.symbolReturnAfterPick?.let { SettingsPreferences.setSymbolReturnAfterPickEnabled(app, it) }
    }
}
