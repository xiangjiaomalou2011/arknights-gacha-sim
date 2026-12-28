# 给 GitHub 操作 AI / 维护者的上传清单

## 需要先改的占位符

打开 `app/src/main/assets/update_config.json`，把两处 URL 中的：
- `YOUR_GITHUB_USERNAME` → 实际 GitHub 用户名
- `YOUR_REPO` → 实际仓库名（例如 `arknights-gacha-sim`）

改完后示例：
```json
{
  "web_url": "https://raw.githubusercontent.com/zhangsan/arknights-gacha-sim/main/app/src/main/assets/web/index.html",
  "data_url": "https://github.com/zhangsan/arknights-gacha-sim/releases/download/data-latest/akdata_base.zip",
  "check_hours": 24
}
```

## 推送步骤

```bash
cd arknights-gacha-sim
git init
git add .
git commit -m "feat: unify Android shell, web UI and offline data workflow (v3.0.0)"
git branch -M main
git remote add origin https://github.com/<用户名>/<仓库名>.git
git push -u origin main
```

仓库必须是 **Public**，否则 App 的 raw 网页自动更新会 401；数据包下载链接也需 Public Release。

## GitHub Actions

推送后自动运行 `.github/workflows/android.yml`：
- Debug / Release APK 构建并上传 Artifacts；
- 打 `v*` tag 时自动创建 GitHub Release 并附上 APK。

第一次构建会自动下载 Android Gradle Plugin 和 SDK，耗时约 3~6 分钟。

## 数据 Release

1. 在仓库 Releases → Draft a new release。
2. Tag 填 `data-latest`（不是 `v*`，避免触发 APK Release workflow 覆盖或混淆）。
3. 标题如 `Offline data latest`，上传 `akdata_base.zip`（约 1.27GB）作为附件。
4. 发布 Release。App 首次启动「自动下载离线数据」以及旧数据重新导入都可使用该链接。

## 发版

```bash
git tag v3.0.0
git push origin v3.0.0
```
GitHub Actions 会自动构建并把 `app-release.apk`、`app-debug.apk` 发布到 Releases。

## 注意事项

- `keystore/debug.keystore` 是旧版 `com.doubao.arksim` 的签名，用于覆盖安装迁移；不兼容旧版时请替换/删除。
- `akdata_base.zip` 超过 GitHub 仓库单文件 100MB 限制，只放 Release 附件，不要提交进 git。
- 仓库内已包含最新的 `web/index.html`（v2.7.1）；以后更新只需要改这一个文件。
- 如果以后修改了 `applicationId`（当前 `com.doubao.arksim`），旧版本无法覆盖安装，需要用户卸载重装并重新导入数据包。
