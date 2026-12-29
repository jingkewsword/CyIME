# JKSwordIME 个人版构建与签名控制流程

## 分支和信任边界

个人修改版仍在 [#2](https://github.com/jingkewsword/CyIME/pull/2) 和 `feat/jkswordime-1.16.14`，应用代码不合入默认分支。默认分支只承载这两个独立手动工作流。它们仅在 `jingkewsword/CyIME` 的默认分支、且仓库变量 `JKIME_SIGNING_READY=true` 时运行。

- **JKIME fork unsigned offline APK** 输入经审阅的完整 source SHA，核对 #2 是 jingkewsword 本人的同仓开放 PR，分支与当前 HEAD 完全一致。固定 checkout 该 commit；构建不读取签名 Secrets。输出未签名 ARM64 APK、SHA256SUMS 和来源收据。
- **JKIME fork sign reviewed APK** 输入成功构建的 run ID、artifact ID、source SHA、APK SHA-256、预期版本名/号。核对 #2 当前 HEAD、同仓成功手动 build、artifact 归属、控制工作流 blob 与源产物收据。等待受保护签名环境审批；独立 runner 再复核 #2 HEAD、收据、哈希、包名、版本、无 INTERNET、非 debug、未签名和页对齐。全部通过后才注入签名 Secrets；不 checkout 源码、不执行 Gradle/仓库脚本。
- source SHA 是个人应用源代码的 commit；control SHA 是控制工作流所在默认分支的 commit，二者独立记录。#2 HEAD 变化后须重新审阅并构建新版，不能误签过期产物。哈希绑定审阅对象，不能替代对源码、构建脚本、依赖与工作流的信任判断。

本仓库是公开 fork，未签名和签名后的 Actions artifacts 对有权访问该公开仓库 Actions 的读者可下载。保留 7 天，不自动发布 Release。签名私钥和口令永远不放进产物、源码、日志或普通文档。

## 启用顺序

1. 独立审阅并合入本控制流程；保留 #2 的应用修改，勿再合并 #3 中不同的控制入口。
2. 在仓库 Settings → Environments 建立 `jkime-signing`，限制部署到实际默认分支（branch，不包括 tag），设置必需审批人，禁用管理员绕过；有独立审批人时启用 Prevent self-review。为默认分支设置保护规则和审批，重点保护工作流。能修改信任工作流的账号具有实质签名权限。
3. 先确定长期签名身份及可独立恢复的备份。新密钥须同步 #2 中个人签名识别的公开证书 pin 及离线构建校验 helper，随后重新构建。旧 .5 密钥不在时不能覆盖安装；先保留旧版并导出数据。禁止把不同新密钥称为旧身份备份。
4. 由密钥持有人将 `JKIME_KEYSTORE_BASE64`、`JKIME_STORE_PASSWORD`、`JKIME_KEY_PASSWORD`、`JKIME_KEY_ALIAS` 放入 **Environment Secrets**；公开证书 SHA-256 放入同环境 Variable `JKIME_SIGNING_CERT_SHA256`（64 位小写十六进制，无冒号）。不复用上游发布 Secrets，不把 Secrets 放在仓库级。Base64 不是加密。
5. 配置全部完成后才设置仓库 Variable `JKIME_SIGNING_READY=true`；使用默认分支入口手动构建/签名。审批时对照来源 SHA、run、artifact、APK 摘要与版本。签名结果须通过 apksigner 证书指纹、签名和对齐校验。
6. 独立加密备份必须包含同一签名身份与可恢复口令，存于独立私有位置。Google Drive 可保存强加密的备份文件，恢复秘密由用户独立保管；GitHub Secrets 不是可取回原值的备份。每次签名只传非秘密参数。首次完整签名和手机安装验收仍需人工确认。

本草稿未启用环境/变量/Secrets、未生成密钥、未 dispatch 或签名。工作流只做本地静态和来源判断模拟；启用后还须验证 CI 构建、真实签名及设备更新/迁移。

参考：[GitHub Environments](https://docs.github.com/en/actions/how-tos/deploy/configure-and-manage-deployments/manage-environments) · [Android app signing](https://developer.android.com/studio/publish/app-signing)
