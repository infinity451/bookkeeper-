"""交易接口：只读（D3：本版不上传账本数据，表为空表起步）。"""

from __future__ import annotations

from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.orm import Session

from app.core.security import get_current_user
from app.database.connection import get_db
from app.models.user import User
from app.schemas.transaction import TransactionListResponse, TransactionOut
from app.services import transaction_service

router = APIRouter(prefix="/transactions", tags=["transactions"])


@router.get("", response_model=TransactionListResponse)
def list_transactions(
    limit: int = Query(default=50, ge=1, le=200),
    offset: int = Query(default=0, ge=0),
    current: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> TransactionListResponse:
    items, total = transaction_service.list_transactions(db, current, limit=limit, offset=offset)
    return TransactionListResponse(
        items=[TransactionOut.model_validate(item) for item in items],
        total=total,
    )


@router.get("/{transaction_id}", response_model=TransactionOut)
def get_transaction(
    transaction_id: str,
    current: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> TransactionOut:
    item = transaction_service.get_transaction(db, current, transaction_id)
    if item is None:
        raise HTTPException(status_code=404, detail="transaction_not_found")
    return TransactionOut.model_validate(item)
