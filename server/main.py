from __future__ import annotations

import os
import secrets
import sqlite3
import time
from pathlib import Path
from typing import Annotated, Literal

from fastapi import Depends, FastAPI, Header, HTTPException
from pydantic import BaseModel, Field

BASE_DIR = Path(__file__).resolve().parent
DATA_DIR = Path(os.getenv("FINANCE_DATA_DIR", BASE_DIR / "data"))
DB_PATH = Path(os.getenv("FINANCE_DB_PATH", DATA_DIR / "finance.db"))
BACKUP_DIR = Path(os.getenv("FINANCE_BACKUP_DIR", BASE_DIR / "backups"))
API_KEY = os.getenv("FINANCE_API_KEY", "").strip()

DATA_DIR.mkdir(parents=True, exist_ok=True)
BACKUP_DIR.mkdir(parents=True, exist_ok=True)

app = FastAPI(title="Modiriat Mali Sync API", version="0.8.0")


def db() -> sqlite3.Connection:
    conn = sqlite3.connect(DB_PATH, timeout=30)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA journal_mode=WAL")
    conn.execute("PRAGMA synchronous=NORMAL")
    conn.execute("PRAGMA foreign_keys=ON")
    conn.execute("PRAGMA busy_timeout=30000")
    return conn


def init_db() -> None:
    with db() as conn:
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS transactions (
                id TEXT PRIMARY KEY,
                type TEXT NOT NULL,
                amount INTEGER NOT NULL,
                amount_unit TEXT NOT NULL,
                balance_after INTEGER,
                balance_unit TEXT,
                bank_name TEXT,
                account_hint TEXT,
                sender TEXT NOT NULL,
                raw_sms TEXT NOT NULL,
                transaction_at INTEGER NOT NULL,
                received_at INTEGER NOT NULL,
                category TEXT,
                subcategory TEXT,
                note TEXT,
                status TEXT NOT NULL,
                source TEXT NOT NULL,
                confidence REAL NOT NULL,
                merchant_name TEXT,
                counterparty_hint TEXT,
                context_kind TEXT,
                context_amount INTEGER,
                context_amount_unit TEXT,
                fee_amount INTEGER,
                suggested_category TEXT,
                suggested_reason TEXT,
                suggestion_confidence REAL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """
        )
        conn.execute("CREATE INDEX IF NOT EXISTS idx_transactions_updated ON transactions(updated_at)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_transactions_time ON transactions(transaction_at)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_transactions_bank ON transactions(bank_name)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_transactions_status ON transactions(status)")

        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS learning_rules (
                id TEXT PRIMARY KEY,
                match_type TEXT NOT NULL,
                match_value TEXT NOT NULL,
                display_value TEXT NOT NULL,
                category TEXT NOT NULL,
                reason TEXT,
                confirmations INTEGER NOT NULL,
                corrections INTEGER NOT NULL,
                confidence REAL NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """
        )
        conn.execute(
            "CREATE UNIQUE INDEX IF NOT EXISTS idx_learning_match ON learning_rules(match_type, match_value)"
        )
        conn.execute("CREATE INDEX IF NOT EXISTS idx_learning_updated ON learning_rules(updated_at)")

        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS budgets (
                category TEXT PRIMARY KEY,
                monthly_limit_toman INTEGER NOT NULL,
                enabled INTEGER NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """
        )
        conn.execute("CREATE INDEX IF NOT EXISTS idx_budgets_updated ON budgets(updated_at)")


@app.on_event("startup")
def startup() -> None:
    init_db()


def require_key(x_api_key: Annotated[str | None, Header()] = None) -> None:
    if not API_KEY:
        raise HTTPException(503, "FINANCE_API_KEY is not configured on the server")
    if not x_api_key or not secrets.compare_digest(x_api_key, API_KEY):
        raise HTTPException(401, "invalid API key")


class TransactionIn(BaseModel):
    id: str
    type: Literal["EXPENSE", "INCOME", "TRANSFER"] | str
    amount: int = Field(ge=0)
    amount_unit: str
    balance_after: int | None = None
    balance_unit: str | None = None
    bank_name: str | None = None
    account_hint: str | None = None
    sender: str
    raw_sms: str
    transaction_at: int
    received_at: int
    category: str | None = None
    subcategory: str | None = None
    note: str | None = None
    status: str
    source: str
    confidence: float
    merchant_name: str | None = None
    counterparty_hint: str | None = None
    context_kind: str | None = None
    context_amount: int | None = None
    context_amount_unit: str | None = None
    fee_amount: int | None = None
    suggested_category: str | None = None
    suggested_reason: str | None = None
    suggestion_confidence: float | None = None
    created_at: int
    updated_at: int
    deleted_at: int | None = None


class LearningRuleIn(BaseModel):
    id: str
    match_type: str
    match_value: str
    display_value: str
    category: str
    reason: str | None = None
    confirmations: int = Field(ge=0)
    corrections: int = Field(ge=0)
    confidence: float
    created_at: int
    updated_at: int
    deleted_at: int | None = None


class BudgetIn(BaseModel):
    category: str
    monthly_limit_toman: int = Field(gt=0)
    enabled: bool
    created_at: int
    updated_at: int
    deleted_at: int | None = None


class PushBody(BaseModel):
    transactions: list[TransactionIn]


class ProfilePushBody(BaseModel):
    learning_rules: list[LearningRuleIn] = []
    budgets: list[BudgetIn] = []


TRANSACTION_COLUMNS = [
    "id", "type", "amount", "amount_unit", "balance_after", "balance_unit", "bank_name",
    "account_hint", "sender", "raw_sms", "transaction_at", "received_at", "category", "subcategory",
    "note", "status", "source", "confidence", "merchant_name", "counterparty_hint", "context_kind",
    "context_amount", "context_amount_unit", "fee_amount", "suggested_category", "suggested_reason",
    "suggestion_confidence", "created_at", "updated_at", "deleted_at"
]

RULE_COLUMNS = [
    "id", "match_type", "match_value", "display_value", "category", "reason", "confirmations",
    "corrections", "confidence", "created_at", "updated_at", "deleted_at"
]

BUDGET_COLUMNS = [
    "category", "monthly_limit_toman", "enabled", "created_at", "updated_at", "deleted_at"
]


def upsert_sql(table: str, columns: list[str], primary: str) -> str:
    placeholders = ",".join("?" for _ in columns)
    updates = ",".join(
        f"{column}=excluded.{column}"
        for column in columns
        if column not in {primary, "created_at"}
    )
    return f"""
        INSERT INTO {table} ({','.join(columns)}) VALUES ({placeholders})
        ON CONFLICT({primary}) DO UPDATE SET {updates}
        WHERE excluded.updated_at >= {table}.updated_at
    """


@app.get("/health")
def health() -> dict:
    return {
        "ok": True,
        "service": "modiriat-mali",
        "version": "0.8.0",
        "time": int(time.time() * 1000),
    }


@app.post("/api/v1/sync/push", dependencies=[Depends(require_key)])
def push(body: PushBody) -> dict:
    sql = upsert_sql("transactions", TRANSACTION_COLUMNS, "id")
    with db() as conn:
        for tx in body.transactions:
            data = tx.model_dump()
            conn.execute(sql, [data.get(column) for column in TRANSACTION_COLUMNS])
    return {"accepted": len(body.transactions)}


@app.get("/api/v1/sync/pull", dependencies=[Depends(require_key)])
def pull(updated_after: int = 0, limit: int = 500) -> dict:
    limit = max(1, min(limit, 1000))
    with db() as conn:
        rows = conn.execute(
            "SELECT * FROM transactions WHERE updated_at > ? ORDER BY updated_at ASC, id ASC LIMIT ?",
            (updated_after, limit),
        ).fetchall()
    items = [dict(row) for row in rows]
    cursor = max([updated_after, *[int(row["updated_at"]) for row in rows]])
    return {"transactions": items, "next_cursor": cursor}


@app.post("/api/v1/profile/push", dependencies=[Depends(require_key)])
def push_profile(body: ProfilePushBody) -> dict:
    rule_sql = upsert_sql("learning_rules", RULE_COLUMNS, "id")
    budget_sql = upsert_sql("budgets", BUDGET_COLUMNS, "category")
    with db() as conn:
        for rule in body.learning_rules:
            data = rule.model_dump()
            conn.execute(rule_sql, [data.get(column) for column in RULE_COLUMNS])
        for budget in body.budgets:
            data = budget.model_dump()
            data["enabled"] = 1 if data["enabled"] else 0
            conn.execute(budget_sql, [data.get(column) for column in BUDGET_COLUMNS])
    return {
        "accepted_rules": len(body.learning_rules),
        "accepted_budgets": len(body.budgets),
    }


@app.get("/api/v1/profile/pull", dependencies=[Depends(require_key)])
def pull_profile() -> dict:
    with db() as conn:
        rules = conn.execute(
            "SELECT * FROM learning_rules ORDER BY updated_at ASC, id ASC"
        ).fetchall()
        budgets = conn.execute(
            "SELECT * FROM budgets ORDER BY updated_at ASC, category ASC"
        ).fetchall()
    return {
        "learning_rules": [dict(row) for row in rules],
        "budgets": [dict(row) for row in budgets],
    }


@app.get("/api/v1/stats", dependencies=[Depends(require_key)])
def stats() -> dict:
    with db() as conn:
        tx = conn.execute(
            "SELECT COUNT(*) total, COALESCE(MAX(updated_at),0) last_update FROM transactions"
        ).fetchone()
        rules = conn.execute(
            "SELECT COUNT(*) total FROM learning_rules WHERE deleted_at IS NULL"
        ).fetchone()
        budgets = conn.execute(
            "SELECT COUNT(*) total FROM budgets WHERE deleted_at IS NULL"
        ).fetchone()
    return {
        "transactions": tx["total"],
        "learning_rules": rules["total"],
        "budgets": budgets["total"],
        "last_update": tx["last_update"],
        "database": str(DB_PATH.name),
    }


@app.post("/api/v1/admin/backup", dependencies=[Depends(require_key)])
def backup() -> dict:
    stamp = time.strftime("%Y%m%d-%H%M%S")
    destination = BACKUP_DIR / f"finance-{stamp}.db"
    source = db()
    target = sqlite3.connect(destination)
    try:
        source.backup(target)
    finally:
        target.close()
        source.close()
    return {
        "ok": True,
        "file": destination.name,
        "size": destination.stat().st_size,
    }
