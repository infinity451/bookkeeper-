// 直连 DeepSeek 使用的 system prompt（模式 B 专用）——**逐字复制**服务端冻结实现
// `app/services/llm.py`（`_SYSTEM_TEMPLATE` + `_SCOPE_HINT.format(scope=…)`）。
//
// 纪律：这里是文本复制，不修改服务端任何文件；`AiCrossEndTests` 会从服务端源文件里
// 抽出同样的文本并逐字比对，不一致即测试失败（防止两条 AI 路径对模型的约束悄悄分叉）。
import Foundation

public enum AiPrompt {

    /// `llm.py::_SYSTEM_TEMPLATE`（相邻字符串字面量拼接后的完整文本）。
    public static let systemTemplate =
        "你是本地记账助手。给定用户的一句记账口语，输出 JSON（不要输出任何其他内容），格式："
        + "{\"direction\":\"expense|income|unknown\",\"merchant\":\"商户或收款方\",\"scene\":\"一句话场景\","
        + "\"suggestions\":[\"一级·二级\",...]}。"
        + "约束：suggestions 至多 3 个；严禁输出金额、日期、账单号等字段；不确定时 suggestions 给空数组。"

    /// `llm.py::_SCOPE_HINT` 中 `{scope}` 之前的部分（含首尾换行）。
    public static let scopeHintPrefix =
        "\n可选类目清单（若给出，suggestions 必须只从该清单中选择，格式与名称一字不差，形如“一级·二级”；"
        + "清单内无合适项时 suggestions 给空数组）：\n"

    /// 等价于服务端 `_build_system_prompt(scope)`。
    public static func system(scope: String) -> String {
        scope.isEmpty ? systemTemplate : systemTemplate + scopeHintPrefix + scope
    }

    /// `llm.py::_BUDGET_ADVICE_TEMPLATE`（相邻字符串字面量拼接后的完整文本；预算建议通道专用）。
    ///
    /// 模式 B 直连时作为 system prompt；模式 A 由服务端使用同一模板。硬约束：只用摘要里的数字、
    /// 不得声称已改预算/账务、只输出 JSON。
    public static let budgetAdviceTemplate =
        "你是本地记账助手的预算建议助手。用户会给你一段**当月预算摘要**（由系统计算，只含聚合数字，"
        + "不含交易明细/备注/商户）。请基于该摘要给出简短、具体、可执行的中文调整建议，最多 5 条，每条一句话。"
        + "硬性约束：① 只能使用摘要中已给出的数字，严禁编造摘要中不存在的数字或事实；"
        + "② 不得声称已修改预算/账务，也不得要求系统自动修改；调整须由用户自行在预算页操作；"
        + "③ 不输出表格、代码或任何非建议内容；只输出 JSON：{\"advice\": \"建议文本\"}。"

    /// 等价于服务端 `_category_scope` / `gateway.build_category_scope`：
    /// 按 kind 从**冻结预置树**生成叶子清单（"一级·二级"以「、」连接，不含账本数据）。
    public static func categoryScope(kind: CategoryKind) -> String {
        var parts: [String] = []
        for top in CategorySeed.tops where top.kind == kind {
            for leaf in top.leaves {
                parts.append("\(top.name)·\(leaf.name)")
            }
        }
        return parts.joined(separator: "、")
    }
}
