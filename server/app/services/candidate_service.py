"""候选账单服务（最小 CRUD，用于骨架验证；无导入流水线）。"""

from __future__ import annotations

from sqlalchemy import func, select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.models.candidate import INITIAL_STATUS, Candidate
from app.models.user import User
from app.schemas.candidate import CandidateCreate


class CandidateConflictError(Exception):
    """同一用户的外部交易身份（external_tx_id）已存在 —— D6 幂等冲突。"""


def create_candidate(db: Session, user: User, payload: CandidateCreate) -> Candidate:
    candidate = Candidate(
        user_id=user.id,
        batch_id=payload.batch_id,
        source_type=payload.source_type,
        identity_key=payload.identity_key,
        identity_level=payload.identity_level,
        external_tx_id=payload.external_tx_id,
        merchant_order_id=payload.merchant_order_id,
        amount_cents=payload.amount_cents,
        tx_date=payload.tx_date,
        remark=payload.remark,
        # I-4：初始审核状态由服务端决定，客户端请求体里没有该字段。
        status=INITIAL_STATUS,
    )
    db.add(candidate)
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        raise CandidateConflictError(
            "同一 external_tx_id 的候选已存在（每用户唯一）"
        ) from exc
    db.refresh(candidate)
    return candidate


def list_candidates(
    db: Session,
    user: User,
    status: str | None = None,
    limit: int = 50,
    offset: int = 0,
) -> tuple[list[Candidate], int]:
    base = select(Candidate).where(Candidate.user_id == user.id)
    count_query = select(func.count()).select_from(Candidate).where(Candidate.user_id == user.id)
    if status:
        base = base.where(Candidate.status == status)
        count_query = count_query.where(Candidate.status == status)
    items = list(
        db.scalars(base.order_by(Candidate.created_at.desc()).limit(limit).offset(offset))
    )
    total = db.scalar(count_query) or 0
    return items, total


def get_candidate(db: Session, user: User, candidate_id: str) -> Candidate | None:
    return db.scalar(
        select(Candidate).where(Candidate.id == candidate_id, Candidate.user_id == user.id)
    )
