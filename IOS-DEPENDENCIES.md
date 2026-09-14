# iOS 依赖登记（IOS-DEPENDENCIES）

> **性质**：iOS 侧依赖白名单的**唯一登记处**（与 `STAGE6-DEPENDENCIES.md` 同纪律）。
> **依据**：`IOS-TASKBOOK.md` §九 前置条件 #5（"新建 `IOS-DEPENDENCIES.md`；零第三方为默认目标，新增走 `BLOCKED.md`"）。
> **当前状态**：**第三方依赖 0 项**（与任务书"零第三方"目标一致）。
>
> ⚠️ **未验证声明**：本机**没有 macOS / Xcode**（见 `BLOCKED.md`），此表是按任务书技术路线与领导已拍板决策做的**计划登记**，
> 尚未经过任何编译验证；实际引入以 iOS-0/iOS-1 落地时的构建结果为准，届时逐项回填"实际版本/验证方式"。

## 一、App 运行时依赖（系统框架 / 系统库，不计第三方）

| # | 依赖 | 类型 | 用途 | 计划引入阶段 | 依据 |
|---|---|---|---|---|---|
| 1 | SwiftUI | 系统框架 | 全部 UI（纯 SwiftUI，不引桥接框架） | iOS-0 起 | 任务书 §二.1 |
| 2 | Foundation | 系统框架 | 日期/数值/文件/JSON/URLSession 基础 | iOS-0 起 | 任务书 §二.4（URLSession + async/await） |
| 3 | SQLite3（系统 C 库，`libsqlite3`） | 系统库 | 本地账本库（schema v4 对齐、每连接外键 ON、显式迁移） | iOS-1 | 任务书 §二.2/§二.3；领导决策：SQLite + 系统 SQLite3 + 薄 DAO |
| 4 | URLSession | 系统框架 | Gateway 三端点 + DeepSeek 直连（仅用户主动触发） | iOS-4 | 任务书 §四 iOS-4 / §五 |
| 5 | Security.framework（Keychain） | 系统框架 | User Key（模式 B）本机安全存储 | iOS-4 | 任务书 §五.2；领导决策：首发保留双模式 |
| 6 | LocalAuthentication | 系统框架 | 生物识别锁（对齐 Android 0.1.0 已交付能力） | iOS-2/iOS-8 之间，按 iOS-8 收口 | 任务书 §三 生物识别锁行 + §十 IOS-D9；领导决策：首发实现 |
| 7 | Swift Charts | 系统框架 | 月报图表（UI 零计算，仅渲染服务层数字） | iOS-5 | 任务书 §二.10/§四 iOS-5（iOS 16+） |
| 8 | Compression | 系统框架 | 微信 XLSX：条目 DEFLATE inflate（优先尝试） | iOS-3 | 任务书 §四 iOS-3 |
| 9 | libz（系统库） | 系统库 | **仅当** `Compression` 无法可靠处理 raw deflate 时的回退（`inflateInit2(-MAX_WBITS)`） | iOS-3（条件触发） | 任务书 §四 iOS-3（"libz 属系统库，不视为新增第三方依赖"）；**触发时仍需按本文第三节登记** |
| 10 | Foundation 文件访问（FileManager / `.fileImporter` / `.fileExporter`） | 系统框架 | 导入选择、导出/恢复（用户主动操作） | iOS-3 / iOS-8 | 任务书 §二.7/§四 iOS-8 |
| 11 | XCTest | 系统框架（测试） | 全部自动化测试、跨端金标比对（无 UI 环境可跑） | iOS-0 起 | 任务书 §九 #9 |

> 说明：以上均为 Apple 平台自带能力，**不产生任何第三方依赖**；版本随 Xcode SDK 提供。

## 二、明确**不使用**（与任务书一致）

| 项 | 结论 | 依据 |
|---|---|---|
| SwiftData / Core Data 作为主库 | 不使用（主库 = SQLite） | 任务书 §二.2；领导决策 |
| KMP / Flutter / 共享内核 | 不做 | 任务书 §二.9、§八 |
| GRDB 等第三方 SQLite 封装 | 不使用（自建薄 DAO） | 任务书 §二.3 |
| Alamofire 等第三方网络库 | 不使用（URLSession） | 任务书 §二.4 |
| 账号 / 云同步 / 多设备 / 统计 / 广告 / 社交 SDK | 不做（非目标） | 任务书 §八；Android D4 同类红线 |
| 通知推送（含本地通知） | 本期不做 | 领导决策：通知暂不做 |
| 语音输入 / OCR / 相机 | 不做 | 任务书 §三、§八 |

## 三、登记纪律（不得自行放宽）

1. **新增任何第三方依赖**（含 SPM/CocoaPods/Carthage、二进制框架、系统库之外的任何库）都必须：
   先写 `BLOCKED.md` 上报理由与替代方案 → 领导批准 → 回填本表（记录名称/版本/用途/引入阶段/批准记录）→ 才能引入。
2. **系统库触发式引入也要登记**：如上表 #9 `libz`，只在 iOS-3 实测触发时登记实际使用情况与原因。
3. **工具链不写入本表**（见第四节），但同样不得自行安装/变更。
4. 本表只增不删；被废弃的依赖改为标注"已废弃 + 原因"，不删除历史行。

## 四、工具链（非 App 依赖，记录用；**本机未安装**）

| 项 | 目标 | 现状 |
|---|---|---|
| macOS | 必需（构建/测试的唯一环境） | ❌ 本机为 Windows 10.0.26200 / AMD64 |
| Xcode | 15+（Swift 5.9+） | ❌ 未安装（`xcodebuild`/`xcrun` 不存在） |
| iOS 部署目标 | **16.0**（领导已拍板） | — （待工程建立后写入 project settings） |
| 模拟器 | iOS 16+ Simulator | ❌ 需要 macOS |
| Apple 签名 / 开发者账号 | 内测分发（TestFlight 或真机调试签名） | ⏸ 待领导提供（IOS-D10） |

> 工具链与真机条件的阻塞与所需条件，见 `BLOCKED.md`「当前阻塞（iOS）」。
