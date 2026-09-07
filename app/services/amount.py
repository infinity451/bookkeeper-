"""金额解析工具：把用户输入的金额（元）安全转换为整数分。

职责：将金额文本/数字解析为整数分，并执行契约规定的输入校验。
依赖边界：无外部依赖，纯 Python；被记账页/导入流程等入库前置调用。
业务链路位置：金额入库前的规范化步骤，保证金额以分存储且不静默舍入。
关键约束（死规矩）：最多两位小数、必须大于 0；超出直接拒绝（raise ValueError），
不自动四舍五入——避免浮点累计误差，防止账务在用户未察觉时变化。
"""

import re

# 仅允许"非负整数 + 可选最多两位小数"（金额以元为单位输入）。
_AMOUNT_PATTERN = re.compile(r"^\d+(\.\d{1,2})?$")

# 全角 → 半角映射（0-9、小数点、空格等），保证中文/英文输入一致。
_FULL_TO_HALF = str.maketrans(
    "０１２３４５６７８９．，　", "0123456789., "
)


def _normalize(text: str) -> str:
    """归一化金额文本：去首尾空白、全角转半角、去千分位逗号。"""
    text = text.translate(_FULL_TO_HALF).strip()
    return text.replace(",", "")


def parse_amount_to_cents(value) -> int:
    """把金额（元）解析为整数（分）。

    参数：value——str/int/float，表示元的金额。
    返回：int，单位分。
    异常：ValueError——输入含正负号、超两位小数、含非法字符、或结果 <= 0。
    """
    text = _normalize(str(value or ""))
    if not text:
        raise ValueError("金额不能为空")
    if text.startswith(("-", "+")) or "+" in text:
        raise ValueError("金额必须为不含正负号的非负小数值")
    if not _AMOUNT_PATTERN.match(text):
        raise ValueError("金额格式非法：最多两位小数，且不能为负")
    if "." in text:
        whole, frac = text.split(".")
        cents = int(whole) * 100 + int(frac.ljust(2, "0") if frac else "0")
    else:
        cents = int(text) * 100
    if cents <= 0:
        raise ValueError("金额必须大于 0")
    return cents
