# Stage 6.1 · 独立复现测试证据（2026-09）

> 目的：在具备 **JDK 17** 的环境中实际运行 `./gradlew :app:testDebugUnitTest`，
> 归档可复现的测试结果证据。本记录**不修改** 6.1 业务实现、**不修改**任何冻结材料、**不处理** P3 边界问题。

## 一、运行命令与环境

```bash
cd D:/Learn/bookkeeper/android
export JAVA_HOME='/c/Program Files/Java/jdk-17'
export GRADLE_USER_HOME='/d/Learn/bookkeeper/.gradle-home'
./gradlew :app:testDebugUnitTest --rerun-tasks --no-daemon --max-workers=1
```

> `--rerun-tasks` 强制所有任务重新执行（27/27 executed），排除“结果来自缓存/UP-TO-DATE”的可能。

| 项 | 值 |
|---|---|
| JDK | 17.0.16（`C:\Program Files\Java\jdk-17`） |
| Gradle | 8.7（wrapper 固定） |
| AGP | 8.5.2 |
| Kotlin | 1.9.24 |
| Robolectric | 4.12.2 |
| 操作系统 | Windows 11 10.0 amd64 |
| 执行 Shell | Git Bash |

## 二、结果

```
BUILD SUCCESSFUL in 1m 2s
27 actionable tasks: 27 executed
```

- **总计：26 tests / 0 failures / 0 errors。**

## 三、逐套件结果与证据哈希

原始 XML：`evidence/stage6-6.1/test-results/`（11 个文件，与 `android/app/build/test-results/testDebugUnitTest/` 一致）。

| 测试套件 | tests | failures | errors | XML SHA-256 |
|---|---|---|---|---|
| `CrossEndAmountTest` | 2 | 0 | 0 | `1db950902015f3e262edde39da4eb0016d196ba147373050ef5d2b8cb67b11b3` |
| `CrossEndCategoryTreeTest` | 2 | 0 | 0 | `e0b512ddf45c34d17632a7011bf9b0a6b09df32f8f9a81db2ebfcfa31dfd2190` |
| `CrossEndClassifyTest` | 5 | 0 | 0 | `38496c74d507e1c4cbc194aab76f40e1710cdae97360d4b78c5a43e18dc3d34a` |
| `CrossEndDateTest` | 1 | 0 | 0 | `f21b60704f7b93ba70a48cef3e85710c3d1fd521bd4e87b4822928734ef206ad` |
| `CrossEndDedupeTest` | 2 | 0 | 0 | `8c6fb711f008cd8e5940649772ead259c506a7f5d706ee90c9d3845bae02adfd` |
| `CrossEndDeleteProtectionTest` | 1 | 0 | 0 | `1afa2d3f08b1d17da5c3606f11d930300b898642e3b84a319b8fa8f1db51bade` |
| `CrossEndModelSemanticsTest` | 1 | 0 | 0 | `0a65e835e1e855d7eee7a22a4c231b17c442cf70160a8eca41bd1d99f5af752d` |
| `GoldenIntegrityTest` | 2 | 0 | 0 | `dce3f5db27e4849d51b29b80142520967e5fe0180158a8bde6db830b893f57a4` |
| `LedgerSchemaV2Test` | 5 | 0 | 0 | `cba7995bd51e98174947e9fc3d4f8354cca5cbeedc4f097b4444f448f8a5717c` |
| `LedgerDatabaseHelperTest` | 4 | 0 | 0 | `bd6605bfdf423a8201e6424e257e5fbd6447503894d4b4b548aa765577c028aa` |
| `MainActivityLaunchTest` | 1 | 0 | 0 | `b79403d5fd2f6e1b70203498c6a4ab05346fa81c8f207d45ffe661694641accc` |
| **合计** | **26** | **0** | **0** | — |

完整 Gradle 输出：`evidence/stage6-6.1/gradle-test-output.txt`
SHA-256：`381C0D85D75DE49F4DC1D8FC0D8BCC101CDE3962CF53DB8EF083BF3076CA0568`

## 四、复现方式

1. 确认 `JAVA_HOME` 指向 JDK 17（`java -version` 应输出 17.x）；
2. 按 §一 命令执行（`--rerun-tasks` 可省略，但省略时可能命中 UP-TO-DATE 缓存）；
3. 查看 `android/app/build/test-results/testDebugUnitTest/*.xml`：
   `tests` / `failures` / `errors` 应与 §三 一致；
4. 与 `evidence/stage6-6.1/test-results/` 中归档 XML 的 SHA-256 比对（XML 含运行时间戳/主机名，
   哈希可能因重跑时间不同而变化；**判定以 tests/failures/errors 三项为准**，哈希用于证明归档文件未被改动）。

## 五、范围与纪律

- **未修改** 6.1 业务实现（`android/app/src/main/**`）与测试断言；
- **未修改** Stage 1-5 冻结材料（规则库/Gold/BLIND/Baseline/评测样本）；
- **未处理** Reviewer 提出的 P3 边界问题；
- 本次仅新增/更新证据文件与 PROGRESS 记录。
