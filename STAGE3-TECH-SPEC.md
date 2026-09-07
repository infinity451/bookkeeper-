# Stage 3 技术方案定稿（STAGE3-TECH-SPEC v1.0 · 2026-09）

> 依据领导技术决策（本轮）：标准库直调 DeepSeek；.env 管理 key（gitignore，禁止入代码/样本/仓库）；
> 单机全局窗口限流（测试期不豁免、参数可配置）；规则优先、规则命中不调 LLM；
> 未命中才 LLM Top-3 + 显式"未分类"候选；语音本期不做（排 Web MVE 后）；
> 宁缺勿错：LLM 提高覆盖/辅助判断，不强制提升分类率。
> 本文为最小实现依据；实现范围仅 S3-P0/P1（文本输入 → LLM 候选 → 用户确认 → 走现有入库链）。

## 一、新增依赖清单

**运行期新增依赖：无。**

- LLM 调用：标准库 `urllib.request` + `json` 直调 DeepSeek `/chat/completions`（OpenAI 兼容），不引入 openai SDK。
- `.env` 读取：自写最小 loader（约 10 行，项目内 `app/services/llm.py` 私有函数；仅 Key/配置项，不通用化）。
- 测试：pytest（已有）；LLM 调用层通过依赖注入/函数参数打桩，**单元测试不发外部请求**；
  端到端"真调 LLM"仅在人工验收时用真实 key 手动跑（限流不豁免）。
- 若实现中必须新增其它运行依赖 → 先写 BLOCKED 单独裁决。

## 二、配置（.env，已 gitignore）

```
DEEPSEEK_API_KEY=sk-xxx            # 必填；仅后端读取；禁止写入代码/测试样本/提交
DEEPSEEK_BASE_URL=https://api.deepseek.com   # 可配置
DEEPSEEK_MODEL=deepseek-chat       # 可配置
AI_RATE_LIMIT_PER_MIN=20           # 限流窗口参数：每分钟最大 /api/ai/parse 请求（单机全局）
AI_REQUEST_TIMEOUT_SEC=10
```

- `.env` 已列入 `.gitignore`（阶段 0 起）；测试样本/自测文件禁止包含任何 key 字面量。
- 启动加载：`app/services/llm.py` 提供 `get_settings()`（读 .env + os.environ，未配 key 时 AI 接口返回
  `503 llm_unconfigured` 可读错误，其余功能不受影响）。

## 三、接口契约（后端）

### POST /api/ai/parse（表单/JSON 均可，body: `{"text": str}`）

只做「理解 → 候选」，**不落库**；入库仍由现有 `/add`（confirm 后跳转或前端带回结构化字段）。

**请求**：`{"text": "明天中午美团外卖点个午餐，30.5 元"}`

**响应（成功，需确认）**：
```json
{
  "ok": true,
  "need_confirm": true,
  "amount_cents": 3050,
  "tx_date": "2026-09-08",
  "tx_type": "expense",
  "remark": "美团外卖点个午餐",
  "candidates": [
    {"category_path": "餐饮·外卖", "source": "builtin"},
    {"category_path": "未分类", "source": "explicit"}
  ]
}
```
- `candidates` 规则：**规则命中（builtin/user 高置信）→ 只给该命中 + 显式"未分类"，不调用 LLM**；
  规则未命中 → LLM 建议 ≤3 个叶子类目候选 + 显式"未分类"（用户可直接选未分类，无需强制分类）。
- 候选类目服务端校验：必须存在于当前两级树且为叶子、kind 与对话/金额方向一致；非法/越界丢弃。
- 响应总是包含 `"未分类"` 显式候选。

**响应（失败/澄清，不记错）**：
```json
{"ok": false, "code": "no_amount|no_date_ambiguous|parse_fail|rate_limited|llm_unconfigured|llm_unavailable|timeout", "error": "可读原因"}
```
- `no_amount`：文本金额缺失/有歧义 → 让用户重述金额（金额宁缺勿错，**LLM 不生成金额**）。
- `no_date_ambiguous`：日期缺失用今天；相对/模糊日期（"过两天"）→ 回显确认日期。
- `rate_limited`（HTTP 429）：超窗口；`llm_*`（HTTP 502/503/504）：降级可读错误，页面提示转手动记账。

### 金额/日期：确定性本地解析（先于任何 LLM 调用）

- 金额：中文（"三十块五"/"30块"/"¥30.5"）+ 数字文本 → 整数分；两位以上小数直接 `parse_fail` 拒绝（复用口径）；
  多种金额/无金额 → `no_amount`（宁可多问）。
- 日期：今天/昨天/明天/周几/M月D日/YYYY-MM-DD → date（本地时区）；今天为默认；模糊 → 候选确认。

## 四、LLM 调用层（services/llm.py）

- 直调：`POST {BASE_URL}/chat/completions`，`Authorization: Bearer {KEY}`；
  body：`{"model": MODEL, "messages": [{role, content}], "temperature": 0, "response_format": {"type": "json_object"}}`。
- Prompt 设计（只发本条 text）：要求输出 JSON：
  `{"direction": "expense|income|unknown", "merchant": "...", "scene": "...", "suggestions": ["一级·二级", ...]}`
  约束：suggestions ≤3、必须来自给定类目清单（prompt 附全量叶子清单或仅支出叶子+收入根提示）、不编造类目。
- 服务端把 suggestions 与树交叉校验后产出 candidates；输出非法 JSON/超类目 → 只保留"未分类"候选（不猜）。
- 日志纪律：不记录请求正文/响应明细，仅计数、耗时、状态；超时/异常按上表返回可读错误。

## 五、限流（单机全局窗口，测试期不豁免）

- 固定窗口计数（进程内，`AI_RATE_LIMIT_PER_MIN` 可配）；超窗 → 429 `rate_limited`；
  不区分用户（无账号系统，全局窗口即可，参数保持可配置）。

## 六、范围边界（本期不做）

- 语音入口（Web Speech API）→ 排 Web MVE 之后；
- 不新增 Merchant / confidence 模型 / 复杂 ML；不改 1.3 冻结规则库；Gold/BLIND 不反哺；
- LLM 输出**不直接覆盖规则命中结果**；不自动入账（任何入库前必须用户确认）。

## 七、验收口径（对齐任务书）

- 自建 50 条自然语言样本（含歧义/缺金额/口语化）→ 金额解析 100% 准确、整体 ≥90%（确定性+候选确认口径）；
  样本冻结、不据样本调 prompt/代码刷分；
- 网络流量无 key：实现即保证（key 仅在 urllib 请求头，前端/页面零 key）；
- 完整闭环手测：文本 → 候选（含未分类）→ 确认 → 走现有记账链入库。

## 八、实现顺序（确认后按序）

1. `services/llm.py`（配置加载 + 确定性金额/日期解析 + DeepSeek 直调 + 候选校验）＋ 自测（打桩不联网）；
2. `POST /api/ai/parse` 路由 + 限流 → HTTP 自测；
3. 对话记账页（候选卡 + 未分类 + 确认 → /add 入库）→ Web 手测；
4. 50 条自然语言样本评测并冻结。
