# 部署到自己的 GitHub 仓库

本文写给想把这套工程部署到自己账号、对外分发的开发者。只是使用 App 的话，看根目录的 [README](../README.md) 即可。

## 1. 准备仓库

把工程推送（或 Fork）到自己的 GitHub 仓库。仓库必须是 **Public**：App 要从 raw 地址拉取网页更新，数据包下载也依赖公开 Release。

## 2. 修改配置

打开 `app/src/main/assets/update_config.json`，把两处 URL 里的用户名 / 仓库名改成自己的：

```json
{
  "web_url": "https://raw.githubusercontent.com/<你的用户名>/<仓库名>/main/app/src/main/assets/web/index.html",
  "data_url": "https://github.com/<你的用户名>/<仓库名>/releases/download/data-latest/akdata_base.zip",
  "check_hours": 24
}
```

> 本仓库已配置为 `xiangjiaomalou2011/arknights-gacha-sim`；部署到自己的账号时替换成对应值。

## 3. 推送并构建

```bash
git init
git add .
git commit -m "feat: unify Android shell, web UI and offline data workflow (v3.0.0)"
git branch -M main
git remote add origin https://github.com/<用户名>/<仓库名>.git
git push -u origin main
```

推送后 GitHub Actions 会自动运行 `.github/workflows/android.yml`：

- 构建 Debug / Release APK 并上传 Artifacts；
- 打 `v*` tag 时自动创建 GitHub Release 并附上 APK。

首次构建需要下载 Android Gradle Plugin 与 SDK，约 3~6 分钟。

## 4. 发布离线数据 Release

1. 仓库 Releases → Draft a new release；
2. Tag 填 `data-latest`（不要用 `v*`，避免与 APK 发布混淆）；
3. 标题如 `Offline data latest`，上传 `akdata_base.zip`（约 1.27 GB）作为附件；
4. 发布 Release。

App 首次启动的「自动下载离线数据」以及本地重新导入都使用这个地址。

## 5. 发版

```bash
git tag v3.0.0
git push origin v3.0.0
```

Actions 会自动构建并把 `app-release.apk`、`app-debug.apk` 发布到 Releases。

## 注意事项

- `keystore/debug.keystore` 是 `com.doubao.arksim` 的调试签名，用于覆盖安装旧版；如需正式分发，请替换为自己的发布签名。
- `akdata_base.zip` 超过 GitHub 单文件 100 MB 限制，只能放 Release 附件，不要提交进 Git。
- 仓库已包含最新的 `web/index.html`；之后更新网页只需修改这一个文件。
- 若修改 `applicationId`（当前 `com.doubao.arksim`），旧版无法覆盖安装，用户需卸载重装并重新导入数据包。