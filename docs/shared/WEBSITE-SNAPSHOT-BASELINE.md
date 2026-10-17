# 网站部署快照基线（共享镜像）

| 字段 | 值 |
|---|---|
| 文档路径 | `docs/shared/WEBSITE-SNAPSHOT-BASELINE.md` |
| 来源环境 | VM `DESKTOP-7I6UMLR` / `192.168.5.121` 的 `C:\bookkeeper-site` |
| 来源分支 / commit | `dsh/work@175e81c06a30bc48cab19919ff913236c6653497` |
| 共享镜像位置 | `shared/agent-sync` 的 `website/` |
| 快照文件数 | 20 个 Git 管理文件 |
| 快照总大小 | 4.777 MB（不含未入库 APK） |
| 生成时间 | 2026-10-17 (+08) |

## 性质

这是**网站部署快照**：某一时刻 `C:\bookkeeper-site` 的实际文件集合。

它不是完整的原始开发工程：该站点在 VM 上无 `.git`，快照中也没有构建脚本、源工程配置、依赖清单或发布历史。

## 重要边界

- `downloads/bookkeeper-latest.apk` **不在 Git 中**：仓库根 `.gitignore` 的 `*.apk` 规则有意排除二进制构建产物。
- 该 APK 为站点分发版 `AE43B417E76787A5298B3D0CDA7BECE7DF3F4C554114F18DEB6702DBCC8B4C8D`（3,010,332 B），不含当前账号模块。
- 恢复完整网站 = `website/`（20 文件）+ 独立备份中的 APK；仅从 Git 恢复会缺少下载文件。
- 本镜像不修改、不替换、不删除原快照文件；新增测试页在后续内容提交中单独加入。

## 读取方式

`website/` 不在 DSH 当前的 `sparse-checkout=docs` 范围内。DSH 可以：

```powershell
git fetch origin
git sparse-checkout add website
```

或不扩大稀疏范围，直接按 commit 读取：

```powershell
git show <shared-commit>:website/index.html
git ls-tree -r --name-only <shared-commit> -- website
```

## 原始文件指纹

完整 20 项清单见 `website/SNAPSHOT-MANIFEST.md`。关键文件：

| 文件 | SHA-256 |
|---|---|
| `index.html` | `CCFE8481FAE9D85C259E0B8EFFB8ACCDE1B7EB1B2EEE8F91ADB2B47E75461791` |
| `versions/changelog.md` | `346F1673625277B5268EDDE2B4C307DAC34DD14AAC3E47A5340B46FF38FBCBEC` |
| `assets/logo/bookkeeper-logo.png` | `9FA7D0BC0EEB246FC0E6F8D1A3E2F8DEA3641E3003AEFE1A29996FB886682704` |
| `assets/screenshots/home-light.png` | `3B7163837577A6D1118FE7A6243D6A8939A396937B74C994365DFE8CCE598E4B` |
| `start-server.bat` | `C6334D0C06379DC904D67D44B19E5C7CCC88555B03A69ADC00659839A51F3AAF` |

未入库 APK：`downloads/bookkeeper-latest.apk` / `AE43B417E76787A5298B3D0CDA7BECE7DF3F4C554114F18DEB6702DBCC8B4C8D`。
