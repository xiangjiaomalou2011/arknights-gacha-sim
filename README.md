# 明日方舟 · 寻访模拟器（开源整合版）

**在 Android 上离线运行的《明日方舟》寻访（抽卡）模拟器。**

原生 WebView 外壳承载单文件网页版模拟器：一次安装，之后网页界面可自动更新；干员图鉴、卡池、关卡地图等资源以离线数据包形式按需下载，准备完成后完全离线可用。无广告、无统计、无第三方 SDK，代码全部开源。

[![License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Release](https://img.shields.io/github/v/release/xiangjiaomalou2011/arknights-gacha-sim)](https://github.com/xiangjiaomalou2011/arknights-gacha-sim/releases)

## 下载安装

前往 [Releases](https://github.com/xiangjiaomalou2011/arknights-gacha-sim/releases) 页面下载最新版本：

| 文件 | 大小 | 说明 |
| --- | --- | --- |
| `app-release.apk` | ≈ 4.2 MB | 推荐安装 |
| `app-debug.apk` | ≈ 4.4 MB | 调试版，功能一致 |
| `akdata_base.zip` | ≈ 1.27 GB | 离线数据包，位于 [`data-latest`](https://github.com/xiangjiaomalou2011/arknights-gacha-sim/releases/tag/data-latest) Release |

**环境要求**：Android 7.0（API 24）及以上。

**首次使用**

1. 下载并安装 `app-release.apk`（如提示，请允许「安装未知来源应用」）。
2. 首次启动进入「准备离线数据」页面，三选一：
   - **自动下载离线数据**：从 `data-latest` Release 下载约 1.2 GB 数据包并解压；
   - **从本地选择**：选择已下载好的 `akdata_base.zip`（或 `akdata_v2.1.0.zip`）导入；
   - **暂时跳过**：先进入 App，稍后再准备数据。
3. 数据准备完成后即可正常使用，之后**完全离线**。

> 手机端下载 1.2 GB 若速度不理想，可以先用电脑下载 `akdata_base.zip` 再传到手机，用「从本地选择」导入。

## 功能特点

- **寻访模拟**：卡池选择、十连寻访、概率与保底、寻访记录统计等；
- **离线数据**：干员图鉴与头像、敌人、关卡地图、藏品等资源保存在手机本地，断网可用；
- **强度参考**：干员总伤 / DPS 强度榜；
- **网页热更新**：无需重装 APK，启动时自动检查并拉取新版网页；
- **轻量原生外壳**：WebView 实现，无第三方 SDK、无广告、无统计。

## 自动更新是怎么工作的

- **网页更新**：`app/src/main/assets/update_config.json` 里配置了
  - `web_url`：本仓库 `main` 分支上 `app/src/main/assets/web/index.html` 的 raw 地址；
  - `data_url`：`data-latest` Release 的 `akdata_base.zip` 地址；
  - `check_hours`：检查间隔（默认 24 小时）。

  App 启动时若距上次检查超过间隔，会在后台拉取 `web_url`，发现内容有变化就覆盖本地缓存，下次启动生效。
- **APK 更新**：新版本通过 [Releases](https://github.com/xiangjiaomalou2011/arknights-gacha-sim/releases) 发布，下载后覆盖安装即可，本地数据保留。

## 目录结构

```
app/src/main/
├── AndroidManifest.xml
├── java/com/doubao/arksim/MainActivity.java   # WebView 外壳 + 数据包导入 + 网页自动更新
├── assets/
│   ├── web/index.html                          # 模拟器网页（单文件，日常更新只需改这里）
│   ├── setup.html                              # 首次启动的数据准备页
│   └── update_config.json                      # 更新地址与检查间隔配置
└── res/                                        # 图标、启动页、主题
.github/workflows/android.yml                   # push 自动构建 APK；打 v* tag 自动发 Release
keystore/debug.keystore                         # 兼容旧版的调试签名
tools/pack_data_zip.py                          # 把数据目录打包成 akdata_base.zip
docs/GITHUB_SETUP.md                            # 部署到自己的 GitHub 仓库
docs/AI_AUTOPILOT.md                            # 维护者发布清单
```

## 自行构建

需要 JDK 17、Gradle 8.9、Android SDK 35，也可以直接用 Android Studio 打开工程。

```bash
git clone https://github.com/xiangjiaomalou2011/arknights-gacha-sim.git
cd arknights-gacha-sim
gradle :app:assembleDebug :app:assembleRelease
```

产物位于 `app/build/outputs/apk/`。推送到 `main` 后 GitHub Actions 会自动构建并上传 Artifacts；打 `v*` tag 会自动创建 Release 并附上 APK。

## 部署到自己的账号（自建分发）

如果想把这个工程部署到自己的 GitHub 账号对外分发：

1. Fork 本仓库（或把工程复制到自己的仓库）；
2. 把 `app/src/main/assets/update_config.json` 里的 `web_url`、`data_url` 中的用户名和仓库名改成自己的；
3. 推送 `main`，Actions 自动构建；打 `v*` tag 自动发 Release；
4. 新建 tag 为 `data-latest` 的 Release，把 `akdata_base.zip` 上传为附件（数据包超过 GitHub 单文件 100 MB 限制，只能放 Release）。

详细步骤见 [docs/GITHUB_SETUP.md](docs/GITHUB_SETUP.md)。

## 离线数据包

- 文件名：`akdata_base.zip`（约 1.27 GB），包含 `images/`、`levels/` 等资源；根目录可带或不带 `index.html`，App 会忽略包里的 `index.html`，统一使用仓库中的 `web/index.html`。
- 生成方式：把 `akdata_v2.1.0.zip` 解压后的目录内容准备好，执行：

  ```bash
  python3 tools/pack_data_zip.py <解压后的资源目录> akdata_base.zip
  ```

- App 内保存位置：`Android/data/com.doubao.arksim/files/akdata_base.zip`。

## 签名与覆盖升级

`keystore/debug.keystore` 沿用旧版 `com.doubao.arksim` 的调试签名（storePassword / keyPassword 均为 `android`，别名 `androiddebugkey`），让老用户可以直接覆盖安装而不丢数据。公开仓库使用调试签名只适合学习与个人分发；如需正式分发，请替换为自己的发布签名并从仓库移除该 keystore。

## 版权与免责声明

- 本项目代码以 [MIT](LICENSE) 协议开源。
- 《明日方舟》游戏数据、角色、图片、图标等版权归上海鹰角网络科技有限公司及/或相关权利人所有，**本仓库不包含这些素材**，相关数据仅在用户本机按需下载与缓存。
- ArkDPS（ark-dps.com）站点的数据与条款归其作者所有；本仓库不内置其数据，相关数据仅在用户本机、非商业场景下按需获取与缓存，请遵守对应站点的使用条款。
- 本项目仅供学习交流，请勿用于商业用途。