"""候选账单接口（Phase 5 骨架：可创建/查询测试数据；无导入流水线）。"""

from __future__ import annotations

from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.orm import Session

from app.core.security import get_current_user
from app.database.connection import get_db
from app.models.user import User
from app.schemas.candidate import CandidateCreate, CandidateListResponse, CandidateOut
from app.services import candidate_service
from app.services.candidate_service import CandidateConflictError

router = APIRouter(prefix="/candidates", tags=["candidates"])


@router.post("", status_code=201, response_model=CandidateOut)
def create_candidate(
    payload: CandidateCreate,
    current: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> CandidateOut:
    try:
        candidate = candidate_service.create_candidate(db, current, payload)
    except CandidateConflictError as exc:
        # I-1/I-4：重复的外部交易身份在数据库层被唯一约束拦截，接口给出明确 409。
        raise HTTPException(status_code=409, detail="candidate_identity_conflict") from exc
    return CandidateOut.model_validate(candidate)


@router.get("", response_model=CandidateListResponse)
def list_candidates(
    status: str | None = Query(default=None),
    limit: int = Query(default=50, ge=1, le=200),
    offset: int = Query(default=0, ge=0),
    current: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> CandidateListResponse:
    items, total = candidate_service.list_candidates(
        db, current, status=status, limit=limit, offset=offset
    )
    return CandidateListResponse(
        items=[CandidateOut.model_validate(item) for item in items],
        total=total,
    )


@router.get("/{candidate_id}", response_model=CandidateOut)
def get_candidate(
    candidate_id: str,
    current: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> CandidateOut:
    candidate = candidate_service.get_candidate(db, current, candidate_id)
    if candidate is None:
        raise HTTPException(status_code=404, detail="candidate_not_found")
    return CandidateOut.model_validate(candidate)
