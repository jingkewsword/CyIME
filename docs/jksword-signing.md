# JKIME 云端签名

## 两个独立步骤

1. **JKIME unsigned offline APK** 在选定源码分支的精确提交上构建完整 ARM64 离线包，产出 `jkime-unsigned` artifact。这个工作流不引用签名 Secrets。
2. **JKIME sign reviewed APK** 由仓库默认分支手动运行，接收构建 run ID、artifact ID、源码完整 SHA、未签名 APK SHA-256、版本名和版本号。它先核对构建与产物来源，等待 `jkime-signing` 环境审批，再核对 APK 哈希、版本、离线权限和未签名状态；通过后才将 Secrets 注入签名步骤。签名在全新 runner 上完成，不 checkout 源码、不运行 Gradle 或仓库脚本。

签名输入必须来自同仓库成功的手动 unsigned 构建；该构建使用的 workflow 文件必须与签名流程所在默认分支的版本一致。精确哈希用于绑定审阅过的产物，来源检查不能代替源码审阅。

## 管理员首次配置

当前 PR 只提供源码。启用前逐项完成：

1. 审阅并将这两个 workflow 合入仓库**默认分支**。GitHub 只有在默认分支存在 `workflow_dispatch` 文件时才提供手动运行入口；草稿 PR 本身不会启用签名。
2. 在 Settings → Environments 创建 **jkime-signing**。限制 deployment branches 为默认分支的确切名称（只选 branch，不选同名 tag）；配置必需审批人；有独立审批人时启用 Prevent self-review。管理员也应保留审批，不绕过保护规则。
3. 为默认分支设置 Ruleset / branch protection，要求 PR 审阅，重点保护两个 workflow 的修改。环境审批应核对本次来源 SHA、artifact/hash 和版本，而不只是点击通过。
4. 由密钥持有人通过 GitHub 设置页或受信任的本机密钥管理流程，配置以下 **Environment Secrets**。不要配置为 Repository Secrets，也不要复用上游 `release.yml` 中的旧签名 Secret 名称。

| 名称 | 内容 |
| --- | --- |
| `JKIME_KEYSTORE_BASE64` | 密码保护的 JKS/PKCS12 keystore 的 base64 字节；base64 本身不是加密 |
| `JKIME_STORE_PASSWORD` | keystore 密码 |
| `JKIME_KEY_PASSWORD` | 其中私钥的密码 |
| `JKIME_KEY_ALIAS` | 选定私钥条目的 alias |

5. 在同一环境的 **Variables** 设置 `JKIME_SIGNING_CERT_SHA256`：预先核对过的签名证书 DER SHA-256，64 位小写十六进制、不带冒号。它是公开证书指纹，不是私钥。
6. 核对现有手机安装包的证书。沿用旧私钥和兼容的包名/更高版本号才可正常覆盖更新；新建密钥不能恢复旧私钥的升级身份。恢复旧密钥或采用新身份是独立决定。

GitHub 当前为公开仓库提供环境和审批保护；私有仓库的可用功能取决于套餐。没有有效的环境保护时，先不要放入签名密钥。能修改已获信任工作流的人可能改变密钥用途，Secret 日志遮罩不能替代权限控制。

## 每次使用

1. 先审阅源码。在 Actions → **JKIME unsigned offline APK** 选择该分支手动构建，记录 run ID、精确源码 SHA 和 `jkime-unsigned` artifact ID；下载检查 APK，确认摘要中的 SHA-256。
2. 在默认分支运行 **JKIME sign reviewed APK**，填入上述信息和预期版本。此版目标为 `com.cyletix.cyime.jksword.offline`，`1.16.14-jksword.6` / `20261666`。
3. 来源检查通过后，审批人核对 Signing review 摘要并批准环境。签名流程先验证所配置私钥对应的公开证书指纹，再签名，最后运行 `apksigner verify` 和对齐检查。
4. 下载 `jkime-signed-<run ID>` 中的 APK 与 SHA256SUMS。它不会自动发 Release。artifact 保留 7 天；公开仓库中的构建日志和产物不应视为私有存储。
5. 首次启用还需验证一次受控签名及手机覆盖安装；源码审查和静态检查不代表这些步骤已通过。

本地或 Dot 云端已有的 unsigned APK 不会直接成为 Actions artifact。当前流程在 Actions 重新构建同一审阅源码后签名；不要用 debug artifact 替代。若需要直接签现有云端文件，应另行设计经授权、可验证来源的导入入口。

## Agent 调用和备份

Agent 可在获得对应授权后提交上述**非秘密**参数、查询状态并取回签后的 APK。密钥由 GitHub runner 注入固定签名步骤，正常调用无需把私钥、密码发给 Agent 或写进聊天。此 PR 不设置 Secrets、不触发签名、不建立新的签名身份。

Google Drive 的私有加密备份用于灾难恢复：备份密码保护的 keystore（需要额外文件加密时使用独立加密容器），恢复密码交给独立密码管理器。备份目录不能当成默认给 Agents 开放的秘密共享空间；恢复时单独授权把密钥重新配置到受保护的签名环境。GitHub Secret 的值不能作为可下载备份使用。

## 工具和验证边界

官方 GitHub Actions 固定完整提交 SHA；签名固定使用 GitHub Ubuntu 24.04 镜像中的 Android Build Tools **36.0.0**，缺失时停止，不在持有密钥时安装工具。runner 镜像由 GitHub 更新，并非位级固定镜像。无秘密构建安装明确的 SDK/NDK/CMake 包版本，Gradle 分发校验沿用源码中的 SHA-256。

签名步骤使用环境变量传递密码、临时目录存放 keystore，结束时清理；仅上传签名 APK 与 SHA256SUMS。签名 runner 不复用构建缓存。全新云端 runner 和过程隔离降低密钥暴露面，不能替代对 GitHub 账号、仓库管理员、审批者及 runner 供应链的信任。

参考：[手动工作流](https://docs.github.com/en/actions/how-tos/manage-workflow-runs/manually-run-a-workflow) · [环境保护](https://docs.github.com/en/actions/how-tos/deploy/configure-and-manage-deployments/manage-environments) · [Secrets](https://docs.github.com/en/actions/concepts/security/secrets) · [Android 签名](https://developer.android.com/studio/publish/app-signing) · [apksigner](https://developer.android.com/tools/apksigner) · [zipalign](https://developer.android.com/tools/zipalign)
