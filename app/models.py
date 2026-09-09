"""SQLAlchemy 模型：Category / Transaction / UserRule / Budget。

职责：定义账本核心业务对象对应的数据库模型，类名/字段名/类型严格遵循任务书公共契约
（Budget 为阶段 5 经领导裁决新增的契约扩展，见 BLOCKED.md 归档记录）。
依赖边界：依赖 SQLAlchemy；被 app.db（建表）、服务层/页面层（读写）引用。
业务链路位置：数据模型层，账本领域核心实体；多处业务规则（枚举约束、叶子引用、金额整数分）在此落地。
关键设计约束：
- 金额用整数（分）存储：避免浮点累计误差，拒绝而非静默四舍五入，防止账务在用户未察觉时变化。
- 时间字段统一 UTC 存储（naive，去掉 tzinfo），保证跨时区一致。
- 类目 kind 由一级决定、二级继承；交易与用户规则只引用叶子类目（二级）。
- Budget.category_id 采用 FK + ON DELETE SET NULL：类目删除后记录保留并置 NULL（不扩展删除保护）。
"""

from datetime import datetime, timezone
from uuid import uuid4

from sqlalchemy import (
    Boolean,
    Column,
    Date,
    DateTime,
    ForeignKey,
    Index,
    Integer,
    String,
    UniqueConstraint,
)
from sqlalchemy.orm import declarative_base, relationship, validates

# SQLAlchemy 声明式基类，所有模型继承；供 app.db 建表。
Base = declarative_base()

# 契约固定枚举值
PAY_METHODS = {"现金", "微信", "支付宝", "银行卡", "其他"}
KINDS = {"expense", "income"}
TX_TYPES = {"expense", "income"}
CLASSIFICATION_SOURCES = {"manual", "builtin_rule", "user_rule", "unclassified"}

# 预算范围枚举（阶段 5）：total=总预算（全局 1 条）｜category=一级支出类目预算。
BUDGET_SCOPES = {"total", "category"}


def _uuid() -> str:
    """生成 uuid 十六进制字符串作主键（短、本地生成、可排序）。"""
    return uuid4().hex


def _utcnow() -> datetime:
    """返回 UTC 当前时间（naive）。契约要求时间字段统一 UTC 存储，故去掉时区信息。"""
    return datetime.now(timezone.utc).replace(tzinfo=None)


class Category(Base):
    """类目实体。

    代表两级类目体系中的任一级节点（一级=parent_id 为空，二级=叶子，parent_id 指向一级）。
    负责：承载类目名称、层级、排序、归属（expense/income）、是否系统预置。
    不负责：收支平衡计算、类目调用方逻辑。
    关键约束：kind 由一级决定、二级继承；交易/用户规则只引用叶子（二级）。
    """

    __tablename__ = "categories"

    id = Column(String(32), primary_key=True, default=_uuid)
    name = Column(String(50), nullable=False)
    parent_id = Column(String(32), ForeignKey("categories.id"), nullable=True)
    sort_order = Column(Integer, nullable=False, default=0)
    kind = Column(String(10), nullable=False)  # 'expense' | 'income'
    is_system = Column(Boolean, nullable=False, default=False)

    # 自引用两层树：一个一级类目可有多个二级类目；删除一级会级联清理其二级（见删除保护）。
    children = relationship(
        "Category", back_populates="parent", cascade="all, delete-orphan"
    )
    parent = relationship("Category", back_populates="children", remote_side=[id])

    @validates("kind")
    def _validate_kind(self, _key: str, value: str) -> str:
        """校验类目归属枚举；超出契约枚举则拒绝，防止脏数据。"""
        if value not in KINDS:
            raise ValueError("kind 必须为 expense 或 income")
        return value

    def __repr__(self) -> str:
        return f"<Category id={self.id} name={self.name!r} kind={self.kind!r}>"


class Transaction(Base):
    """交易实体（一笔账单）。

    代表一笔支出或收入，只引用叶子类目（二级）。
    负责：记录金额、类型、类目、日期、备注、支付方式、分类来源及时间戳。
    不负责：规则分类计算（在 services.classify）、类目层级判断。
    关键约束：amount 为整数分；category_id 必须指向叶子；pay_method/classification_source 限契约枚举。
    """

    __tablename__ = "transactions"

    id = Column(String(32), primary_key=True, default=_uuid)
    amount = Column(Integer, nullable=False)  # 单位：分，整数存储
    tx_type = Column(String(10), nullable=False)  # 'expense' | 'income'
    category_id = Column(String(32), ForeignKey("categories.id"), nullable=False)
    tx_date = Column(Date, nullable=False)
    remark = Column(String(200), nullable=True)
    pay_method = Column(String(10), nullable=False)  # 固定集：现金/微信/支付宝/银行卡/其他
    classification_source = Column(String(20), nullable=False)  # 契约枚举
    created_at = Column(DateTime, nullable=False, default=_utcnow)
    updated_at = Column(DateTime, nullable=False, default=_utcnow, onupdate=_utcnow)

    __table_args__ = (
        Index("ix_transactions_tx_date", "tx_date"),
        Index("ix_transactions_category_id", "category_id"),
    )

    @validates("pay_method")
    def _validate_pay_method(self, _key: str, value: str) -> str:
        """校验支付方式为契约固定集，防止非法枚举入库。"""
        if value not in PAY_METHODS:
            raise ValueError(f"pay_method 必须在固定集 {sorted(PAY_METHODS)} 内")
        return value

    @validates("tx_type")
    def _validate_tx_type(self, _key: str, value: str) -> str:
        """校验交易类型枚举。"""
        if value not in TX_TYPES:
            raise ValueError("tx_type 必须为 expense 或 income")
        return value

    @validates("classification_source")
    def _validate_classification_source(self, _key: str, value: str) -> str:
        """校验分类来源为契约枚举，保证来源可审计。"""
        if value not in CLASSIFICATION_SOURCES:
            raise ValueError("classification_source 必须在契约枚举内")
        return value

    def __repr__(self) -> str:
        return f"<Transaction id={self.id} amount={self.amount} type={self.tx_type!r}>"


class UserRule(Base):
    """用户纠错规则实体。

    代表一条"商户 → 正确类目"的学习规则，仅在规则分类被用户推翻时写入。
    负责：记录商户标识与目标叶子类目、时间戳。
    不负责：匹配算法（在 services.classify）。
    关键约束：merchant_token 唯一；同一商户再次纠正时覆盖更新（不新增行）；category_id 指向叶子。
    """

    __tablename__ = "user_rules"

    id = Column(String(32), primary_key=True, default=_uuid)
    merchant_token = Column(String(100), nullable=False, unique=True)  # 商户标识，唯一
    category_id = Column(String(32), ForeignKey("categories.id"), nullable=False)
    created_at = Column(DateTime, nullable=False, default=_utcnow)
    updated_at = Column(DateTime, nullable=False, default=_utcnow, onupdate=_utcnow)

    def __repr__(self) -> str:
        return f"<UserRule token={self.merchant_token!r} category_id={self.category_id}>"


class Budget(Base):
    """预算实体（阶段 5，经领导裁决新增的契约扩展）。

    代表一条月度额度：总预算（scope_type='total'）或某一级支出类目预算（scope_type='category'）。
    负责：承载 scope、类目引用、额度（整数分）与时间戳。
    不负责：进度计算/超支判定（在 services.budget）、类目层级判断。
    关键约束：
    - scope_type 限契约枚举 {total, category}；
    - total 预算恒 category_id=NULL 且全局仅 1 条（由服务层 upsert 保证）；
    - category 预算正常状态必须引用现有 expense 一级类目；
    - amount_cents 为整数分且必须 > 0；
    - category_id 外键 ON DELETE SET NULL：被引用类目删除后记录保留、category_id 置 NULL
      （不扩展删除保护；读取时标记"类目已删除"并跳过该分类预算计算）。
    """

    __tablename__ = "budgets"

    id = Column(String(32), primary_key=True, default=_uuid)
    scope_type = Column(String(10), nullable=False)  # 'total' | 'category'
    category_id = Column(
        String(32), ForeignKey("categories.id", ondelete="SET NULL"), nullable=True
    )
    amount_cents = Column(Integer, nullable=False)  # 单位：分，整数存储，必须 > 0
    created_at = Column(DateTime, nullable=False, default=_utcnow)
    updated_at = Column(DateTime, nullable=False, default=_utcnow, onupdate=_utcnow)

    __table_args__ = (
        UniqueConstraint("scope_type", "category_id", name="uq_budgets_scope_category"),
        Index("ix_budgets_category_id", "category_id"),
    )

    @validates("scope_type")
    def _validate_scope_type(self, _key: str, value: str) -> str:
        """校验预算范围枚举；超出契约枚举则拒绝。"""
        if value not in BUDGET_SCOPES:
            raise ValueError("scope_type 必须为 total 或 category")
        return value

    @validates("amount_cents")
    def _validate_amount_cents(self, _key: str, value: int) -> int:
        """校验额度为大于 0 的整数（分），防止 0/负数/浮点入库。"""
        if isinstance(value, bool) or not isinstance(value, int) or value <= 0:
            raise ValueError("amount_cents 必须为大于 0 的整数（分）")
        return value

    def __repr__(self) -> str:
        return (f"<Budget id={self.id} scope={self.scope_type!r} "
                f"category_id={self.category_id} amount={self.amount_cents}>")
