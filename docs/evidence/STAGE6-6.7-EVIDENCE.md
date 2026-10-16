# Stage 6.7 · 数据安全与隐私 证据（2026-09）

> 范围：仅 6.7。未做 6.8；**未新增任何依赖**（生物识别用系统指纹能力，零新依赖）；
> 未修改 Stage 1-5 冻结材料与 Web 端代码（本次只改 Android 端与文档）。

## 一、交付内容

- **本地数据边界**：SQLite 仍是唯一账本存储；`allowBackup=false` + `fullBackupContent=false`
  保持不变（禁用系统云备份/设备迁移复制）；App 无任何后台上传、无埋点、无统计/广告 SDK。
- **导出 / 恢复（`core/backup/BackupService`）**：JSON（`format=bookkeeper-backup`, `version=1`）。
  - 导出：用户点击后由系统文件选择器选定本地位置；字段与账务模型一一对应
    （交易：日期/收支/金额分/类目路径/备注/支付方式/分类来源；用户规则；预算）；
    **不含本地 id**（换机后 id 会变，跨端只认"一级·二级"类目路径）。
  - 恢复：先整体校验（格式/版本/字段类型/日期/金额/枚举）→ **任一非法即报错，不写任何数据**；
    再在**单个数据库事务**里合并：中途任何异常 → 整批回滚，原账本不受影响；
    **恢复前必须用户确认**（确认文案含备份时间、条目数、预计跳过数）。
- **生物识别锁（`core/security` + `ui/LockScreenActivity`）**：启用后每次进入 App 都要通过
  系统生物识别验证；验证成功才标记会话解锁；**未通过验证无法进入任何账本页面**（8 个账本页面统一门禁）；
  App 退到后台重新上锁（700ms 延迟以避开页面切换窗口）；锁状态本地持久化，**不引入任何账号**。
- **无账本外传审计**：App 只有一个网络出口（`HttpGatewayClient`），服务端只有一个转发职责；
  审计脚本/测试与结论见 §四。

## 二、导出 / 恢复结果（8 个用例）

| 用例 | 覆盖 | 结果 |
|---|---|---|
| 导出 → 新库恢复 | 3 笔交易（含收入、含无备注）+ 1 条用户规则 + 总/分类预算 | 逐项还原（日期/收支/金额/类目路径/备注/支付方式/分类来源；规则与预算按既有口径写入） |
| 导出文件不含本地 id | 只带 `category_path`，不带 `id`/`category_id` | 通过（换机可移植） |
| 重复恢复（同库再恢复一次） | 冻结去重口径：金额+日期一致且备注归一化相同/互为子串 | 2 笔跳过；**无备注交易按冻结口径"空备注永不判重"被再追加 1 笔**（冻结行为，非缺陷） |
| 未知类目 | 备份里混入不存在类目路径 | 跳过并计数（1 笔），其余不受影响 |
| 空账本 | 空库导出再恢复 | 通过（0 笔，不报错） |
| 非法备份（7 种） | 非 JSON / format 不符 / version 不符 / 非法日期 / 金额 0 / 非法收支类型 / 分类预算缺类目 | 全部**解析阶段报错**，账本零写入 |
| 恢复中途失败 | 注入"第 2 笔写入失败" | 异常抛出且**整批回滚**（0 笔、0 规则落库） |
| 悬空预算往返 | 类目删除后的 SET NULL 预算记录 | 导出保留（`orphan=true`）、恢复时跳过并计数（2 条正常预算正常写入） |

## 三、生物识别结果（8 个用例）

| 路径 | 行为 | 结果 |
|---|---|---|
| 未启用锁 | 账本页正常打开 | 通过 |
| 启用且未验证 | 进入账本页立即被拦截 → 跳锁屏并结束当前页 | 通过（`isFinishing` + 跳转目标为锁屏） |
| 验证成功 | 标记会话解锁 → 进入首页 → 账本页可正常打开 | 通过 |
| 验证失败 | 不解锁、不进入账本、提示"未通过验证"；再次进入仍被拦截 | 通过 |
| 用户取消 | 不解锁、不进入账本、提示"已取消" | 通过 |
| 设备无可用生物识别 | 明示不可用并允许用户**显式关闭锁**（避免把自己锁在门外） | 通过 |
| 退到后台 | 延迟窗口后自动重新上锁（`needsUnlock=true`） | 通过 |
| 锁状态持久化 | 写入本地 SharedPreferences，重读一致 | 通过 |

## 四、无账本外传审计结果

1. **清单边界**：`allowBackup=false`；权限清单只有
   `INTERNET`、`USE_FINGERPRINT`、`USE_BIOMETRIC`（+ AGP 自动加入的动态接收器权限）；
   无定位/通讯录/账号/电话状态/短信/录音/摄像头/存储/AD_ID 等权限（测试断言）。
2. **请求体边界**（本机 HTTP stub 记录实际字节）：
   - AI 记账：`{"text","kind"}` 两个字段；
   - 查账：`{"text"}` 一个字段（就是用户那句话）；
   - 预算建议：`{"summary_text"}` 一个字段（服务端构造的聚合摘要，不含明细）；
   即：**除了用户自己输入的那句话，没有任何账本内容出设备**。
3. **依赖与代码**：运行期依赖只有 `kotlin-stdlib` + `androidx.core-ktx/appcompat/activity-ktx`
   （见 `evidence/stage6-6.7/dependencies-debugRuntimeClasspath.txt`，第三方/广告/统计坐标为零）；
   源码中 `FirebaseAnalytics/MobileAds/SensorsData/Umeng/AppsFlyer/Adjust` 等关键词为空；
   测试用 `Class.forName` 断言这些 SDK 不在 classpath；App 网络调用点只有 `HttpGatewayClient` 一处（3 个端点）。
4. **服务端日志**：`app/services/gateway.py`、`app/services/llm.py`、`app/main.py` 中
   `logging/logger/print(` 命中为 **0** —— 请求正文不会被打印或上报。
5. **导出文件只在主动操作下产生**：打开「数据与安全」页不会产生任何文件；只有点击「导出」才写文件（测试断言）。

### 审计发现并修复的缺陷（P1，真机致命）

审计发现 App **从未声明 `android.permission.INTERNET`**（debug/release 合并清单里都没有；
此前所有 AI 链路只在 JVM/Robolectric 单测与本机服务器联调中验证，测试环境不校验权限，所以一直未被暴露）。
在真机上，AI 记账理解、预算建议、查账意图三处网络调用都会因缺少权限直接失败。
已修复：在源清单显式声明 INTERNET（附注释说明只用于用户主动触发的三处 AI 调用），
并加入测试断言（缺权限即测试失败）。

## 五、测试结果

- **Android 默认全量**：`136 tests / 0 failures / 0 errors / 4 skipped`
  （6.6 为 110；本次新增 `BackupServiceTest` 8、`LockGateTest` 8、`NoLedgerLeakTest` 4、`SecurityUiTest` 6）。
  6.1～6.6 全部用例无回归。
- **Web 基线**：`tests/self` **275 passed**（6.7 未改 Web 端代码，无回归）。
- **构建**：`assembleDebug` 成功，`app-debug.apk` **3.50 MB**。
- **冻结材料零改动**：跨端校验边界登记的 15 个文件哈希 + 22 批 `STAGE2-PARSE-BLIND-*` 拼接哈希
  与 6.0 基线逐项一致。
- **依赖零新增**：运行期依赖集合与 6.6 完全一致（D10 白名单未变）。
- 原始证据：`evidence/stage6-6.7/test-results-default/`（31 个测试类）+ 依赖清单。

## 六、复现方式

Android 全量（JDK 17；预期 136/0/0/4）：

`cd D:/Learn/bookkeeper/android && JAVA_HOME='C:/Program Files/Java/jdk-17' ./gradlew :app:testDebugUnitTest --no-daemon --max-workers=1`

Web 基线（预期 275 passed）：

`cd D:/Learn/bookkeeper && .venv/Scripts/python.exe -m pytest tests/self -q --no-header -p no:cacheprovider`

依赖清单（审计用）：

`cd D:/Learn/bookkeeper/android && ./gradlew :app:dependencies --configuration debugRuntimeClasspath`

## 七、已知限制（非阻塞）

- **真机尚未执行**（本机无设备/模拟器）：锁、导出/恢复的系统文件选择器与真机指纹弹窗需在 6.8 真机上复验。
- **生物识别覆盖**：本阶段用系统指纹能力（零新依赖）。只有人脸/无指纹的设备会显示"没有可用的生物识别"，
  并可显式关闭锁。若要覆盖人脸解锁，需引入 `androidx.biometric`（**新增依赖，须先批准**）——
  已在下方登记为后续候选，不在 6.7 自行引入。
- **恢复为合并口径**（不清空原账本、不做"整库替换"）；重复判定沿用冻结导入去重口径（空备注永不判重）。
- 未做锁屏截图遮罩（`FLAG_SECURE`）与加密存储：不在 6.7 任务范围，登记为后续候选，不自行扩范围。
