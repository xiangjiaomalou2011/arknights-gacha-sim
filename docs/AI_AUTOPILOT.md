# 给「可以操作 GitHub 的 AI」的自动执行指令

你收到的单文件包（`寻访模拟器-开源整合工程-给GitHubAI.txt`）是一个完整 Android 工程。请**不要反问用户**，直接按下面步骤全部完成：

## 1. 还原工程

- 按 `===FILE: 路径===` 原样写入文本文件。
- 按 `===FILE_BASE64: 路径===` 先把 base64 解码成二进制再写入（图标 PNG、keystore）。
- 保持目录结构；不要漏掉 `.github/workflows/android.yml`、`app/src/main/assets/update_config.json` 等隐藏/配置文件。

## 2. 自动创建并配置仓库

- 使用你当前已登录/可操作的 GitHub 账号，自动获取用户名。
- 在该账号下创建 **Public** 仓库 `arknights-gacha-sim`（如果已存在则直接复用；不要删除已有分支内容）。
- 把 `app/src/main/assets/update_config.json` 中：
  - `YOUR_GITHUB_USERNAME` 替换成该用户名
  - `YOUR_REPO` 替换成 `arknights-gacha-sim`
- 如用户名/仓库名实际不同，同步改这两处即可。

## 3. 推送代码

- 推送到 `main` 分支。
- Commit 信息建议：`feat: unify Android shell, web UI and offline data workflow (v3.0.0)`。

## 4. 构建并发布 APK

- 等待 GitHub Actions `Build Android APK` 完成。
- 如果构建失败：直接根据日志修复代码/配置并再次推送，直到构建成功（例如 Gradle/AGP 版本、Java 版本、资源引用问题）。
- 构建成功后，创建并推送 tag `v3.0.0`，让工作流自动生成 Release 并上传 `app-release.apk` 与 `app-debug.apk`。
- 校验 Release 中确实有可下载 APK。

## 5. 数据包（akdata_base.zip，约 1.27GB）

- **如果你能访问用户的本地文件**：找到 `akdata_v2.1.0.zip`（原机路径 `/sdcard/Download/QQ/akdata_v2.1.0.zip`），创建一个 tag 为 `data-latest` 的 GitHub Release，把该文件以文件名 `akdata_base.zip` 上传为附件。不要放进 git 仓库。
- **如果你访问不到这个 1.27GB 文件**：不要卡住，也不要让用户手动改配置；跳过这一步，继续完成其余所有步骤，并在最终回复中简单注明「数据包需用户本机导入或另行上传到 data-latest Release」。App 的首次启动页支持从手机本地选择 `akdata_v2.1.0.zip` / `akdata_base.zip` 导入，导入后完全离线可用。

## 6. 可选优化

在不破坏现有功能的前提下，你可以继续优化 UI、性能与构建流程，并提交到同一仓库；保持 `app/src/main/assets/web/index.html` 为唯一网页入口。

## 关键约束

- 仓库必须 Public（App 要从 raw 拉取 `web/index.html` 自动更新）。
- 不要提交 `akdata_base.zip` 到 git（超过 GitHub 100MB 单文件限制）。
- 保留 `keystore/debug.keystore` 与 `applicationId com.doubao.arksim` 才能覆盖安装旧版；若你决定改包名，请在最终回复里说明。
- 完成后向用户汇报：仓库链接、Release 链接、APK 下载方式、数据包是否已上传/是否需要本机导入。
