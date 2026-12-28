# 发布与维护清单

面向接手维护、或想让 AI 代理自动完成「构建 → 发版 → 上传数据包」的维护者。只是使用 App 的话，看根目录的 [README](../README.md) 即可。

## 准备

- 确认 `app/src/main/assets/update_config.json` 中的 `web_url`、`data_url` 指向自己的仓库（用户名 / 仓库名不能留占位符）。
- 仓库必须是 **Public**（App 要从 raw 地址拉取 `web/index.html` 自动更新）。
- 保留 `keystore/debug.keystore` 与 `applicationId com.doubao.arksim` 才能覆盖安装旧版；若改了包名，需在发布说明中告知用户卸载重装。

## 发布 APK

1. 推送到 `main`，等待 Actions `Build Android APK` 成功；失败时按日志修复后重新推送。
2. 打 tag 并发版：

   ```bash
   git tag v3.0.0
   git push origin v3.0.0
   ```

   工作流会自动创建 Release 并上传 `app-release.apk`、`app-debug.apk`。
3. 校验 Release 里的 APK 可正常下载。

## 发布离线数据包（data-latest）

- `akdata_base.zip`（约 1.27 GB）**不要**提交进 Git（GitHub 单文件限制 100 MB），作为 tag 为 `data-latest` 的 Release 附件上传，文件名必须是 `akdata_base.zip`。
- 数据包内容可自行整理（官方客户端数据表 / PRTS Wiki），再用 `python3 tools/pack_data_zip.py <资源目录> akdata_base.zip` 打包。
- 上传完成后确认 `update_config.json` 里的 `data_url` 可访问、文件名一致。

## 验证清单

- [ ] `app-release.apk` 可下载、可安装
- [ ] 首次启动能自动下载数据包，或从本地导入 `akdata_base.zip`
- [ ] `web_url` 返回最新的 `index.html`
- [ ] `data-latest` Release 中有 `akdata_base.zip` 且大小（1,273,454,612 字节）与 SHA-256 无误

## 日常更新网页（无需发 APK）

- 只修改并提交 `app/src/main/assets/web/index.html`。已安装用户在 App 下次检查更新时会自动拉取新版网页。