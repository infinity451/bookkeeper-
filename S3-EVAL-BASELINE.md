# S3-P3 正式评测基线记录（REAL mode 待 key）

> 生成：2026-09 · 用途：记录正式跑分的冻结基线与待执行前提，供 Reviewer 复核。

## 一、冻结基线

- **评测集冻结**：`tests/self/nl_eval_data.py`（50 条）+ `NL-EVAL-50.md`（口径）——冻结后不得依跑分结果修改 prompt/代码/规则库/expected。
- **基线 commit**：`895da94`（工作区仅评测运行器 `tests/self/eval_runner.py` 与报告文件已入库，无任何业务/规则改动；Stage 1 冻结规则、Gold、BLIND、Baseline 均未触碰）。
- 本文件落库后若仍需记录更精确基线，以当时 `git rev-parse HEAD` 为准更新。

## 二、正式跑分协议（REAL mode）

1. 运行：`eval_runner.run_all(50 samples, session, llm_call=llm.chat_for_suggestions, today=2026-09-07)`——与 `/api/ai/parse` 同一 `parse_natural_language` 主流程；只读内存库、不写正式账本。
2. LLM 段：真实 DeepSeek API（`.env` 提供 `DEEPSEEK_API_KEY`）；`llm_fixture` 仅管线回归用，**不计入正式 LLM/overall**。
3. 金额/日期：本地确定性解析权威；LLM 不得覆盖（服务端已丢弃其 amount/date 字段）。
4. today 口径：固定注入 `2026-09-07`；报告记录实际评测时间、运行环境、commit。
5. 指标：按 NL-EVAL-50.md 第六节（overall / amount(必须100%) / date / type / category Top-3 / 正确澄清 / 错误强行分类率 / 正确保持未分类 / rule-hit 子集 / llm-hit 子集——子集按"实际是否调用 LLM"划分）。
6. 报告中单独标明：实际调用 LLM 的样本 / 规则直接完成的样本 / 进入 confirm 的样本 / 出现 error 的样本 / 50 行逐条。
7. 跑分期间不调优；完成后提交正式报告与原始结果，交 Reviewer 独立复核。

## 三、当前阻塞（BLOCKED，非代码问题）

- 真实 DeepSeek key 未配置：`.env` 不存在、环境变量无 `DEEPSEEK_API_KEY` → LLM 段无法真调。
- **需要的动作（领导/用户）**：在项目根创建 `.env` 并写入 `DEEPSEEK_API_KEY=sk-...`（.gitignore 已排除，不入库）；或告知其它配置方式。
- key 就绪后：执行 REAL 模式 50 条真调 → 生成 `S3-EVAL-REPORT-2.md`（LLM 段 + 整体 overall 正式结果）。
- 说明：rule/确定性段（无需 LLM 的 27 条）在第 1 期已正式执行 27/27=100%（S3-EVAL-REPORT-1.md），不受 key 阻塞。
