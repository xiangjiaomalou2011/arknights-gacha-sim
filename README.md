# 寻访模拟器 · 开源整合版 v3.0.0

明日方舟寻访模拟器，Android 优先的离线 WebView 应用。把原来的「壳 APK + akdata 数据包 + akupdate 增量包」三件套整合成一个工程：**以后只改 `app/src/main/assets/web/index.html` 一个文件**，GitHub Actions 自动构建 APK，已安装的旧版 App 也会自动从仓库拉取最新网页，不再需要 `akupdate`。

## 特性

- 单仓库标准 Android Gradle 工程，GitHub Actions 云端自动打包 APK
- 网页界面单文件 `app/src/main/assets/web/index.html`，更新只需改它
- 启动时后台检查仓库里的 `web/index.html`，有新版自动更新并缓存到 App 私有目录
- 离线数据包 `akdata_base.zip` 按需下载/本地导入，保存在 App 外部私有目录，之后完全离线可用
- 自适应矢量图标 + 启动页（深空蓝 + 金色卡牌星标，简洁开源风格，无官方素材）
- 无第三方 SDK、无广告、无统计，纯原生 WebView 壳

## 目录结构

```
app/src/main/
├── AndroidManifest.xml
├── java/com/doubao/arksim/MainActivity.java   # WebView 壳 + 数据包导入 + 网页自动更新
├── assets/
│   ├── web/index.html                          # ★ 唯一需要日常修改的文件
│   ├── setup.html                              # 首次启动的数据准备页
│   └── update_config.json                      # ★ 需替换成你的 GitHub 用户名/仓库名
└── res/
    ├── drawable/ic_launcher_foreground.xml     # 自适应图标前景（矢量）
    ├── drawable/ic_launcher_background.xml
    ├── drawable/splash_background.xml          # 启动页
    ├── mipmap-*/ic_launcher*.png               # 旧版 Android 图标
    └── values*/themes.xml
.github/workflows/android.yml                   # push 自动构建 APK；打 v* tag 自动发 Release
keystore/debug.keystore                         # 旧壳签名（密码 android），用于覆盖安装
tools/pack_data_zip.py                          # 把数据目录打成 akdata_base.zip
docs/GITHUB_SETUP.md                            # 上传 GitHub 的详细步骤
```

## 上传到 GitHub 的步骤

1. 把 `app/src/main/assets/update_config.json` 里的 `YOUR_GITHUB_USERNAME` / `YOUR_REPO` 换成你的 GitHub 用户名和仓库名。
2. 在 GitHub 建一个 **Public** 空仓库（建议名 `arknights-gacha-sim`），把本目录推到 `main` 分支。
3. 仓库 → Actions 会自动运行 `Build Android APK`，在 Artifacts 里下载 `app-release.apk`（或打 `v3.0.0` tag 自动发 Release）。
4. 新建一个 Release，Tag 填 **`data-latest`**，把 1.27GB 的 `akdata_base.zip` 上传为附件。这样 App 的「自动下载离线数据」和已有用户都能直接下载。
5. （可选）再打一个 `v3.0.0` tag，让 Actions 自动发布新版 APK 到 Releases。

详细说明见 `docs/GITHUB_SETUP.md`。

## 数据包说明

- 数据包文件名：`akdata_base.zip`（约 1.27GB，包含 `images/`、`levels/` 等资源，根目录可带或不带 `index.html`，App 会忽略包里的 `index.html`，统一使用仓库里的 `web/index.html`）。
- 仓库 **不包含** 这个大数据包（GitHub 单文件限制 100MB），需要作为 Release 附件上传。
- 生成方式：把 `akdata_v2.1.0.zip` 解压后的 `assets/` 目录内容准备好，执行：
  ```bash
  python3 tools/pack_data_zip.py <解压后的资源目录> akdata_base.zip
  ```
- App 内路径：`Android/data/com.doubao.arksim/files/akdata_base.zip`，首次启动在 `setup.html` 点「自动下载离线数据」即可下载到本机。

## 更新流程（不再需要 akupdate）

- 改网页：只编辑并提交 `app/src/main/assets/web/index.html`。
- 已安装用户：下次打开 App 时自动请求 `update_config.json` 里的 `web_url`（raw GitHub 地址），发现新版就覆盖本地缓存并刷新，无需重新下载 APK。
- 也可以点 App 里原来的「更新」按钮手动触发检查网页更新。
- 改壳/图标/依赖：提交后 GitHub Actions 自动构建新 APK。

## 签名与升级

`keystore/debug.keystore` 是旧壳 APK 使用的调试签名（storePassword/keyPassword `android`，别名 `androiddebugkey`），保留它是为了让已安装旧版 `com.doubao.arksim` 的用户可以直接覆盖安装且不丢数据。如果你不需要兼容旧版，请务必换成自己的 release keystore 并从公开仓库移除 debug.keystore。公开仓库使用调试签名只适合学习/个人分发。

## 版权与免责声明

- 本项目代码以 MIT 协议开源。
- 《明日方舟》游戏数据、角色、图片、图标等版权归上海鹰角网络科技有限公司及/或相关权利人所有，**不在本仓库中分发**；App 在用户本机下载与缓存。
- ArkDPS（ark-dps.com）站点的数据与条款归其作者所有，使用条款禁止未经许可的再分发/商业使用；本仓库不内置其数据，相关数据仅在用户本机、非商业场景下按需获取与缓存。请遵守对应站点的使用条款。
- 本项目仅供学习交流，请勿用于商业用途。
