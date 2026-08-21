from __future__ import annotations

import os
import secrets
import sqlite3
import time
from contextlib import closing, contextmanager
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

app = FastAPI(title="Modiriat Mali Sync API", version="1.2.0")


@contextmanager
def db():
    conn = sqlite3.connect(DB_PATH, timeout=30)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA journal_mode=WAL")
    conn.execute("PRAGMA synchronous=NORMAL")
    conn.execute("PRAGMA foreign_keys=ON")
    conn.execute("PRAGMA busy_timeout=30000")
    try:
        yield conn
        conn.commit()
    except BaseException:
        conn.rollback()
        raise
    finally:
        conn.close()


def init_db() -> None:
    with db() as conn:
        conn.execute("""
            CREATE TABLE IF NOT EXISTS transactions (
                id TEXT PRIMARY KEY, type TEXT NOT NULL, amount INTEGER NOT NULL, amount_unit TEXT NOT NULL,
                balance_after INTEGER, balance_unit TEXT, bank_name TEXT, account_hint TEXT, sender TEXT NOT NULL,
                raw_sms TEXT NOT NULL, transaction_at INTEGER NOT NULL, received_at INTEGER NOT NULL, category TEXT,
                subcategory TEXT, note TEXT, status TEXT NOT NULL, source TEXT NOT NULL, confidence REAL NOT NULL,
                merchant_name TEXT, counterparty_hint TEXT, context_kind TEXT, context_amount INTEGER,
                context_amount_unit TEXT, fee_amount INTEGER, suggested_category TEXT, suggested_reason TEXT,
                suggestion_confidence REAL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, deleted_at INTEGER
            )""")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_transactions_updated ON transactions(updated_at)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_transactions_time ON transactions(transaction_at)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_transactions_bank ON transactions(bank_name)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_transactions_status ON transactions(status)")
        conn.execute("""
            CREATE TABLE IF NOT EXISTS learning_rules (
                id TEXT PRIMARY KEY, match_type TEXT NOT NULL, match_value TEXT NOT NULL, display_value TEXT NOT NULL,
                category TEXT NOT NULL, reason TEXT, confirmations INTEGER NOT NULL, corrections INTEGER NOT NULL,
                confidence REAL NOT NULL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, deleted_at INTEGER
            )""")
        conn.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_learning_match ON learning_rules(match_type, match_value)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_learning_updated ON learning_rules(updated_at)")
        conn.execute("""
            CREATE TABLE IF NOT EXISTS budgets (
                category TEXT PRIMARY KEY, monthly_limit_toman INTEGER NOT NULL, enabled INTEGER NOT NULL,
                created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, deleted_at INTEGER
            )""")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_budgets_updated ON budgets(updated_at)")
        conn.execute("""
            CREATE TABLE IF NOT EXISTS wealth_items (
                id TEXT PRIMARY KEY, kind TEXT NOT NULL, title TEXT NOT NULL, category TEXT NOT NULL,
                amount_toman INTEGER NOT NULL, note TEXT, include_in_net_worth INTEGER NOT NULL,
                created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, deleted_at INTEGER
            )""")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_wealth_updated ON wealth_items(updated_at)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_wealth_kind ON wealth_items(kind)")
        conn.execute("""
            CREATE TABLE IF NOT EXISTS financial_goals (
                id TEXT PRIMARY KEY, title TEXT NOT NULL, category TEXT NOT NULL, target_amount_toman INTEGER NOT NULL,
                target_date_at INTEGER, priority TEXT NOT NULL, status TEXT NOT NULL, created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL, deleted_at INTEGER
            )""")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_goals_updated ON financial_goals(updated_at)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_goals_status ON financial_goals(status)")
        conn.execute("""
            CREATE TABLE IF NOT EXISTS goal_movements (
                id TEXT PRIMARY KEY, goal_id TEXT NOT NULL, amount_toman INTEGER NOT NULL, note TEXT,
                occurred_at INTEGER NOT NULL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, deleted_at INTEGER
            )""")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_goal_movements_goal ON goal_movements(goal_id)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_goal_movements_updated ON goal_movements(updated_at)")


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
    id: str; match_type: str; match_value: str; display_value: str; category: str
    reason: str | None = None
    confirmations: int = Field(ge=0); corrections: int = Field(ge=0); confidence: float
    created_at: int; updated_at: int; deleted_at: int | None = None

class BudgetIn(BaseModel):
    category: str; monthly_limit_toman: int = Field(gt=0); enabled: bool
    created_at: int; updated_at: int; deleted_at: int | None = None

class WealthItemIn(BaseModel):
    id: str; kind: Literal["ASSET", "LIABILITY", "RECEIVABLE"] | str; title: str; category: str
    amount_toman: int = Field(gt=0); note: str | None = None; include_in_net_worth: bool = True
    created_at: int; updated_at: int; deleted_at: int | None = None

class FinancialGoalIn(BaseModel):
    id: str; title: str; category: str; target_amount_toman: int = Field(gt=0); target_date_at: int | None = None
    priority: str; status: str; created_at: int; updated_at: int; deleted_at: int | None = None

class GoalMovementIn(BaseModel):
    id: str; goal_id: str; amount_toman: int; note: str | None = None; occurred_at: int
    created_at: int; updated_at: int; deleted_at: int | None = None

class PushBody(BaseModel):
    transactions: list[TransactionIn]

class ProfilePushBody(BaseModel):
    learning_rules: list[LearningRuleIn] = []
    budgets: list[BudgetIn] = []
    wealth_items: list[WealthItemIn] = []
    financial_goals: list[FinancialGoalIn] = []
    goal_movements: list[GoalMovementIn] = []

TRANSACTION_COLUMNS = ["id","type","amount","amount_unit","balance_after","balance_unit","bank_name","account_hint","sender","raw_sms","transaction_at","received_at","category","subcategory","note","status","source","confidence","merchant_name","counterparty_hint","context_kind","context_amount","context_amount_unit","fee_amount","suggested_category","suggested_reason","suggestion_confidence","created_at","updated_at","deleted_at"]
RULE_COLUMNS = ["id","match_type","match_value","display_value","category","reason","confirmations","corrections","confidence","created_at","updated_at","deleted_at"]
BUDGET_COLUMNS = ["category","monthly_limit_toman","enabled","created_at","updated_at","deleted_at"]
WEALTH_COLUMNS = ["id","kind","title","category","amount_toman","note","include_in_net_worth","created_at","updated_at","deleted_at"]
GOAL_COLUMNS = ["id","title","category","target_amount_toman","target_date_at","priority","status","created_at","updated_at","deleted_at"]
GOAL_MOVEMENT_COLUMNS = ["id","goal_id","amount_toman","note","occurred_at","created_at","updated_at","deleted_at"]

def upsert_sql(table: str, columns: list[str], primary: str) -> str:
    placeholders = ",".join("?" for _ in columns)
    updates = ",".join(f"{column}=excluded.{column}" for column in columns if column not in {primary, "created_at"})
    return f"INSERT INTO {table} ({','.join(columns)}) VALUES ({placeholders}) ON CONFLICT({primary}) DO UPDATE SET {updates} WHERE excluded.updated_at >= {table}.updated_at"

@app.get("/health")
def health() -> dict:
    return {"ok": True, "service": "modiriat-mali", "version": "1.2.0", "time": int(time.time() * 1000)}

@app.post("/api/v1/sync/push", dependencies=[Depends(require_key)])
def push(body: PushBody) -> dict:
    sql = upsert_sql("transactions", TRANSACTION_COLUMNS, "id")
    with db() as conn:
        for tx in body.transactions:
            data = tx.model_dump(); conn.execute(sql, [data.get(column) for column in TRANSACTION_COLUMNS])
    return {"accepted": len(body.transactions)}

@app.get("/api/v1/sync/pull", dependencies=[Depends(require_key)])
def pull(updated_after: int = 0, limit: int = 500) -> dict:
    limit = max(1, min(limit, 1000))
    with db() as conn:
        rows = conn.execute("SELECT * FROM transactions WHERE updated_at > ? ORDER BY updated_at ASC, id ASC LIMIT ?", (updated_after, limit)).fetchall()
    items = [dict(row) for row in rows]
    cursor = max([updated_after, *[int(row["updated_at"]) for row in rows]])
    return {"transactions": items, "next_cursor": cursor}

@app.post("/api/v1/profile/push", dependencies=[Depends(require_key)])
def push_profile(body: ProfilePushBody) -> dict:
    sqls = {
        "rules": upsert_sql("learning_rules", RULE_COLUMNS, "id"),
        "budgets": upsert_sql("budgets", BUDGET_COLUMNS, "category"),
        "wealth": upsert_sql("wealth_items", WEALTH_COLUMNS, "id"),
        "goals": upsert_sql("financial_goals", GOAL_COLUMNS, "id"),
        "moves": upsert_sql("goal_movements", GOAL_MOVEMENT_COLUMNS, "id")}
    with db() as conn:
        for item in body.learning_rules:
            d=item.model_dump(); conn.execute(sqls["rules"],[d.get(c) for c in RULE_COLUMNS])
        for item in body.budgets:
            d=item.model_dump(); d["enabled"]=1 if d["enabled"] else 0; conn.execute(sqls["budgets"],[d.get(c) for c in BUDGET_COLUMNS])
        for item in body.wealth_items:
            d=item.model_dump(); d["include_in_net_worth"]=1 if d["include_in_net_worth"] else 0; conn.execute(sqls["wealth"],[d.get(c) for c in WEALTH_COLUMNS])
        for item in body.financial_goals:
            d=item.model_dump(); conn.execute(sqls["goals"],[d.get(c) for c in GOAL_COLUMNS])
        for item in body.goal_movements:
            d=item.model_dump(); conn.execute(sqls["moves"],[d.get(c) for c in GOAL_MOVEMENT_COLUMNS])
    return {"accepted_rules":len(body.learning_rules),"accepted_budgets":len(body.budgets),"accepted_wealth_items":len(body.wealth_items),"accepted_financial_goals":len(body.financial_goals),"accepted_goal_movements":len(body.goal_movements)}

@app.get("/api/v1/profile/pull", dependencies=[Depends(require_key)])
def pull_profile() -> dict:
    with db() as conn:
        rules=conn.execute("SELECT * FROM learning_rules ORDER BY updated_at ASC, id ASC").fetchall()
        budgets=conn.execute("SELECT * FROM budgets ORDER BY updated_at ASC, category ASC").fetchall()
        wealth=conn.execute("SELECT * FROM wealth_items ORDER BY updated_at ASC, id ASC").fetchall()
        goals=conn.execute("SELECT * FROM financial_goals ORDER BY updated_at ASC, id ASC").fetchall()
        moves=conn.execute("SELECT * FROM goal_movements ORDER BY updated_at ASC, id ASC").fetchall()
    return {"learning_rules":[dict(r) for r in rules],"budgets":[dict(r) for r in budgets],"wealth_items":[dict(r) for r in wealth],"financial_goals":[dict(r) for r in goals],"goal_movements":[dict(r) for r in moves]}

@app.get("/api/v1/stats", dependencies=[Depends(require_key)])
def stats() -> dict:
    with db() as conn:
        tx=conn.execute("SELECT COUNT(*) total, COALESCE(MAX(updated_at),0) last_update FROM transactions").fetchone()
        counts={k:conn.execute(f"SELECT COUNT(*) total FROM {t} WHERE deleted_at IS NULL").fetchone()["total"] for k,t in [("learning_rules","learning_rules"),("budgets","budgets"),("wealth_items","wealth_items"),("financial_goals","financial_goals"),("goal_movements","goal_movements")]}
    return {"transactions":tx["total"],**counts,"last_update":tx["last_update"],"database":str(DB_PATH.name)}

@app.post("/api/v1/admin/backup", dependencies=[Depends(require_key)])
def backup() -> dict:
    stamp=time.strftime("%Y%m%d-%H%M%S")
    destination=BACKUP_DIR/f"finance-{stamp}.db"
    with db() as source, closing(sqlite3.connect(destination)) as target:
        source.backup(target)
    return {"ok":True,"file":destination.name,"size":destination.stat().st_size}
