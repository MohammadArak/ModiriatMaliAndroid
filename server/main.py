from __future__ import annotations

from security_hardening import install_security_hardening
import os
import secrets
import sqlite3
import time
from contextlib import asynccontextmanager, closing, contextmanager
from pathlib import Path
from typing import Annotated, Literal

from fastapi import Depends, FastAPI, Header, HTTPException
from pydantic import BaseModel, Field

BASE_DIR = Path(__file__).resolve().parent
DATA_DIR = Path(os.getenv("FINANCE_DATA_DIR", BASE_DIR / "data"))
DB_PATH = Path(os.getenv("FINANCE_DB_PATH", DATA_DIR / "finance.db"))
BACKUP_DIR = Path(os.getenv("FINANCE_BACKUP_DIR", BASE_DIR / "backups"))
API_KEY = os.getenv("FINANCE_API_KEY", "").strip()
ADMIN_API_KEY = os.getenv("FINANCE_ADMIN_API_KEY", "").strip()
BACKUP_RETENTION = max(1, int(os.getenv("FINANCE_BACKUP_RETENTION", "10")))

DATA_DIR.mkdir(parents=True, exist_ok=True)
BACKUP_DIR.mkdir(parents=True, exist_ok=True)

@asynccontextmanager
async def lifespan(_app: FastAPI):
    init_db()
    yield


API_VERSION = "1.5.2"
app = FastAPI(title="Modiriat Mali Sync API", version=API_VERSION, lifespan=lifespan)

install_security_hardening(app)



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


def _ensure_column(conn: sqlite3.Connection, table: str, column: str, definition: str) -> None:
    columns = {row["name"] for row in conn.execute(f"PRAGMA table_info({table})")}
    if column not in columns:
        conn.execute(f"ALTER TABLE {table} ADD COLUMN {column} {definition}")


def init_db() -> None:
    with db() as conn:
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS transactions (
                id TEXT PRIMARY KEY, dedupe_key TEXT, type TEXT NOT NULL, amount INTEGER NOT NULL,
                amount_unit TEXT NOT NULL, balance_after INTEGER, balance_unit TEXT, bank_name TEXT,
                account_hint TEXT, sender TEXT NOT NULL, raw_sms TEXT NOT NULL, transaction_at INTEGER NOT NULL,
                received_at INTEGER NOT NULL, category TEXT, subcategory TEXT, note TEXT, status TEXT NOT NULL,
                source TEXT NOT NULL, confidence REAL NOT NULL, merchant_name TEXT, counterparty_hint TEXT,
                context_kind TEXT, context_amount INTEGER, context_amount_unit TEXT, fee_amount INTEGER,
                suggested_category TEXT, suggested_reason TEXT, suggestion_confidence REAL,
                created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, deleted_at INTEGER
            )
            """
        )
        # Backward-compatible migration for databases created by <= 1.2.0.
        _ensure_column(conn, "transactions", "dedupe_key", "TEXT")
        # 1.5.0: tags and category splits.
        _ensure_column(conn, "transactions", "tags", "TEXT")
        _ensure_column(conn, "transactions", "splits", "TEXT")
        conn.execute(
            "CREATE UNIQUE INDEX IF NOT EXISTS idx_transactions_dedupe "
            "ON transactions(dedupe_key) WHERE dedupe_key IS NOT NULL"
        )
        conn.execute("CREATE INDEX IF NOT EXISTS idx_transactions_updated ON transactions(updated_at, id)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_transactions_time ON transactions(transaction_at)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_transactions_bank ON transactions(bank_name)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_transactions_status ON transactions(status)")

        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS learning_rules (
                id TEXT PRIMARY KEY, match_type TEXT NOT NULL, match_value TEXT NOT NULL, display_value TEXT NOT NULL,
                category TEXT NOT NULL, reason TEXT, confirmations INTEGER NOT NULL, corrections INTEGER NOT NULL,
                confidence REAL NOT NULL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, deleted_at INTEGER
            )
            """
        )
        conn.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_learning_match ON learning_rules(match_type, match_value)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_learning_updated ON learning_rules(updated_at, id)")

        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS budgets (
                category TEXT PRIMARY KEY, monthly_limit_toman INTEGER NOT NULL, enabled INTEGER NOT NULL,
                created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, deleted_at INTEGER
            )
            """
        )
        conn.execute("CREATE INDEX IF NOT EXISTS idx_budgets_updated ON budgets(updated_at)")

        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS wealth_items (
                id TEXT PRIMARY KEY, kind TEXT NOT NULL, title TEXT NOT NULL, category TEXT NOT NULL,
                amount_toman INTEGER NOT NULL, note TEXT, include_in_net_worth INTEGER NOT NULL,
                created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, deleted_at INTEGER
            )
            """
        )
        conn.execute("CREATE INDEX IF NOT EXISTS idx_wealth_updated ON wealth_items(updated_at, id)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_wealth_kind ON wealth_items(kind)")

        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS financial_goals (
                id TEXT PRIMARY KEY, title TEXT NOT NULL, category TEXT NOT NULL, target_amount_toman INTEGER NOT NULL,
                target_date_at INTEGER, priority TEXT NOT NULL, status TEXT NOT NULL, created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL, deleted_at INTEGER
            )
            """
        )
        conn.execute("CREATE INDEX IF NOT EXISTS idx_goals_updated ON financial_goals(updated_at, id)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_goals_status ON financial_goals(status)")

        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS goal_movements (
                id TEXT PRIMARY KEY, goal_id TEXT NOT NULL, amount_toman INTEGER NOT NULL, note TEXT,
                occurred_at INTEGER NOT NULL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """
        )
        conn.execute("CREATE INDEX IF NOT EXISTS idx_goal_movements_goal ON goal_movements(goal_id)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_goal_movements_updated ON goal_movements(updated_at, id)")


def require_key(x_api_key: Annotated[str | None, Header()] = None) -> None:
    if not API_KEY:
        raise HTTPException(503, "FINANCE_API_KEY is not configured on the server")
    if not x_api_key or not secrets.compare_digest(x_api_key.encode("utf-8"), API_KEY.encode("utf-8")):
        raise HTTPException(401, "invalid API key")


def require_admin_key(x_admin_api_key: Annotated[str | None, Header()] = None) -> None:
    if not ADMIN_API_KEY:
        raise HTTPException(503, "FINANCE_ADMIN_API_KEY is not configured on the server")
    if not x_admin_api_key or not secrets.compare_digest(x_admin_api_key.encode("utf-8"), ADMIN_API_KEY.encode("utf-8")):
        raise HTTPException(401, "invalid admin API key")


class TransactionIn(BaseModel):
    id: str
    dedupe_key: str | None = None
    type: Literal["EXPENSE", "INCOME", "TRANSFER"]
    amount: int = Field(ge=0)
    amount_unit: Literal["RIAL", "TOMAN", "UNKNOWN"]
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
    confidence: float = Field(ge=0.0, le=1.0)
    merchant_name: str | None = None
    counterparty_hint: str | None = None
    context_kind: str | None = None
    context_amount: int | None = None
    context_amount_unit: str | None = None
    fee_amount: int | None = None
    suggested_category: str | None = None
    suggested_reason: str | None = None
    suggestion_confidence: float | None = Field(default=None, ge=0.0, le=1.0)
    created_at: int
    updated_at: int
    deleted_at: int | None = None
    # 1.5.0: user tags ("a,b") and category splits ("category|toman;...").
    tags: str | None = Field(default=None, max_length=300)
    splits: str | None = Field(default=None, max_length=1000)


class LearningRuleIn(BaseModel):
    id: str
    match_type: str
    match_value: str
    display_value: str
    category: str
    reason: str | None = None
    confirmations: int = Field(ge=0)
    corrections: int = Field(ge=0)
    confidence: float = Field(ge=0.0, le=1.0)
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


class WealthItemIn(BaseModel):
    id: str
    kind: Literal["ASSET", "LIABILITY", "RECEIVABLE"]
    title: str
    category: str
    amount_toman: int = Field(gt=0)
    note: str | None = None
    include_in_net_worth: bool = True
    created_at: int
    updated_at: int
    deleted_at: int | None = None


class FinancialGoalIn(BaseModel):
    id: str
    title: str
    category: str
    target_amount_toman: int = Field(gt=0)
    target_date_at: int | None = None
    priority: str
    status: str
    created_at: int
    updated_at: int
    deleted_at: int | None = None


class GoalMovementIn(BaseModel):
    id: str
    goal_id: str
    amount_toman: int
    note: str | None = None
    occurred_at: int
    created_at: int
    updated_at: int
    deleted_at: int | None = None


class PushBody(BaseModel):
    transactions: list[TransactionIn] = Field(max_length=500)


class ProfilePushBody(BaseModel):
    learning_rules: list[LearningRuleIn] = Field(default_factory=list, max_length=500)
    budgets: list[BudgetIn] = Field(default_factory=list, max_length=500)
    wealth_items: list[WealthItemIn] = Field(default_factory=list, max_length=500)
    financial_goals: list[FinancialGoalIn] = Field(default_factory=list, max_length=500)
    goal_movements: list[GoalMovementIn] = Field(default_factory=list, max_length=500)


TRANSACTION_COLUMNS = [
    "id", "dedupe_key", "type", "amount", "amount_unit", "balance_after", "balance_unit", "bank_name",
    "account_hint", "sender", "raw_sms", "transaction_at", "received_at", "category", "subcategory", "note",
    "status", "source", "confidence", "merchant_name", "counterparty_hint", "context_kind", "context_amount",
    "context_amount_unit", "fee_amount", "suggested_category", "suggested_reason", "suggestion_confidence",
    "created_at", "updated_at", "deleted_at", "tags", "splits",
]
RULE_COLUMNS = ["id", "match_type", "match_value", "display_value", "category", "reason", "confirmations", "corrections", "confidence", "created_at", "updated_at", "deleted_at"]
BUDGET_COLUMNS = ["category", "monthly_limit_toman", "enabled", "created_at", "updated_at", "deleted_at"]
WEALTH_COLUMNS = ["id", "kind", "title", "category", "amount_toman", "note", "include_in_net_worth", "created_at", "updated_at", "deleted_at"]
GOAL_COLUMNS = ["id", "title", "category", "target_amount_toman", "target_date_at", "priority", "status", "created_at", "updated_at", "deleted_at"]
GOAL_MOVEMENT_COLUMNS = ["id", "goal_id", "amount_toman", "note", "occurred_at", "created_at", "updated_at", "deleted_at"]


def upsert_sql(table: str, columns: list[str], primary: str) -> str:
    placeholders = ",".join("?" for _ in columns)
    updates = ",".join(f"{column}=excluded.{column}" for column in columns if column not in {primary, "created_at"})
    return (
        f"INSERT INTO {table} ({','.join(columns)}) VALUES ({placeholders}) "
        f"ON CONFLICT({primary}) DO UPDATE SET {updates} "
        f"WHERE excluded.updated_at >= {table}.updated_at"
    )


def _upsert_transaction(conn: sqlite3.Connection, tx: TransactionIn) -> tuple[str, str]:
    data = tx.model_dump()
    incoming_id = data["id"]
    canonical_id = incoming_id

    # Cross-device dedupe: older clients used random UUIDs, so the same SMS can arrive
    # with two IDs. Keep one canonical ID per dedupe key and apply newest data to it.
    dedupe_key = data.get("dedupe_key")
    if dedupe_key:
        existing = conn.execute(
            "SELECT id, created_at, updated_at FROM transactions WHERE dedupe_key = ? LIMIT 1",
            (dedupe_key,),
        ).fetchone()
        if existing is not None and existing["id"] != incoming_id:
            canonical_id = existing["id"]
            data["id"] = canonical_id
            data["created_at"] = min(int(existing["created_at"]), int(data["created_at"]))
            # If an older server already stored this same SMS under the incoming random UUID
            # (before dedupe_key existed), retire that stale duplicate as a tombstone rather
            # than deleting it: devices that already pulled it learn about the deletion on
            # their next pull. Its dedupe key is freed for the canonical row.
            stale = conn.execute(
                "SELECT updated_at FROM transactions WHERE id = ? AND id <> ? AND deleted_at IS NULL",
                (incoming_id, canonical_id),
            ).fetchone()
            if stale is not None:
                # Above every stored timestamp, so no client cursor can already be past it.
                newest = conn.execute("SELECT COALESCE(MAX(updated_at), 0) m FROM transactions").fetchone()["m"]
                stamp = max(int(time.time() * 1000), int(stale["updated_at"]) + 1, int(newest) + 1)
                conn.execute(
                    "UPDATE transactions SET deleted_at = ?, updated_at = ?, dedupe_key = ? WHERE id = ?",
                    (stamp, stamp, f"tombstone:{incoming_id}", incoming_id),
                )

    sql = upsert_sql("transactions", TRANSACTION_COLUMNS, "id")
    conn.execute(sql, [data.get(column) for column in TRANSACTION_COLUMNS])
    return incoming_id, canonical_id


def _upsert_learning_rule(conn: sqlite3.Connection, rule: LearningRuleIn) -> tuple[str, str]:
    data = rule.model_dump()
    incoming_id = data["id"]
    canonical_id = incoming_id
    existing = conn.execute(
        "SELECT id, created_at FROM learning_rules WHERE match_type = ? AND match_value = ? LIMIT 1",
        (data["match_type"], data["match_value"]),
    ).fetchone()
    if existing is not None and existing["id"] != incoming_id:
        canonical_id = existing["id"]
        data["id"] = canonical_id
        data["created_at"] = min(int(existing["created_at"]), int(data["created_at"]))
    conn.execute(upsert_sql("learning_rules", RULE_COLUMNS, "id"), [data.get(c) for c in RULE_COLUMNS])
    return incoming_id, canonical_id


@app.get("/health")
def health() -> dict:
    return {"ok": True, "service": "modiriat-mali", "version": API_VERSION, "time": int(time.time() * 1000)}


@app.get("/api/v1/auth/check", dependencies=[Depends(require_key)])
def auth_check() -> dict:
    return {"ok": True}


@app.post("/api/v1/sync/push", dependencies=[Depends(require_key)])
def push(body: PushBody) -> dict:
    aliases: dict[str, str] = {}
    with db() as conn:
        for tx in body.transactions:
            incoming_id, canonical_id = _upsert_transaction(conn, tx)
            if incoming_id != canonical_id:
                aliases[incoming_id] = canonical_id
    return {"accepted": len(body.transactions), "id_aliases": aliases}


@app.get("/api/v1/sync/pull", dependencies=[Depends(require_key)])
def pull(updated_after: int = 0, after_id: str = "", limit: int = 500) -> dict:
    """Stable keyset pagination using (updated_at, id).

    `after_id` is optional for backward compatibility. New clients must persist both
    cursor fields; this prevents rows with an identical updated_at from being skipped.
    """
    limit = max(1, min(limit, 1000))
    with db() as conn:
        rows = conn.execute(
            """
            SELECT * FROM transactions
            WHERE updated_at > ? OR (updated_at = ? AND id > ?)
            ORDER BY updated_at ASC, id ASC
            LIMIT ?
            """,
            (updated_after, updated_after, after_id, limit),
        ).fetchall()
    items = [dict(row) for row in rows]
    if rows:
        next_updated_at = int(rows[-1]["updated_at"])
        next_id = str(rows[-1]["id"])
    else:
        next_updated_at = updated_after
        next_id = after_id
    return {"transactions": items, "next_cursor": next_updated_at, "next_id": next_id}


@app.post("/api/v1/profile/push", dependencies=[Depends(require_key)])
def push_profile(body: ProfilePushBody) -> dict:
    sqls = {
        "budgets": upsert_sql("budgets", BUDGET_COLUMNS, "category"),
        "wealth": upsert_sql("wealth_items", WEALTH_COLUMNS, "id"),
        "goals": upsert_sql("financial_goals", GOAL_COLUMNS, "id"),
        "moves": upsert_sql("goal_movements", GOAL_MOVEMENT_COLUMNS, "id"),
    }
    rule_aliases: dict[str, str] = {}
    with db() as conn:
        for item in body.learning_rules:
            incoming_id, canonical_id = _upsert_learning_rule(conn, item)
            if incoming_id != canonical_id:
                rule_aliases[incoming_id] = canonical_id
        for item in body.budgets:
            data = item.model_dump()
            data["enabled"] = 1 if data["enabled"] else 0
            conn.execute(sqls["budgets"], [data.get(c) for c in BUDGET_COLUMNS])
        for item in body.wealth_items:
            data = item.model_dump()
            data["include_in_net_worth"] = 1 if data["include_in_net_worth"] else 0
            conn.execute(sqls["wealth"], [data.get(c) for c in WEALTH_COLUMNS])
        for item in body.financial_goals:
            data = item.model_dump()
            conn.execute(sqls["goals"], [data.get(c) for c in GOAL_COLUMNS])
        for item in body.goal_movements:
            data = item.model_dump()
            if data["amount_toman"] == 0:
                raise HTTPException(422, f"goal movement {data['id']} has zero amount")
            goal = conn.execute("SELECT deleted_at FROM financial_goals WHERE id = ? LIMIT 1", (data["goal_id"],)).fetchone()
            if goal is None:
                raise HTTPException(422, f"goal movement {data['id']} references a missing goal")
            if goal["deleted_at"] is not None and data["deleted_at"] is None:
                raise HTTPException(422, f"goal movement {data['id']} cannot be active for a deleted goal")
            conn.execute(sqls["moves"], [data.get(c) for c in GOAL_MOVEMENT_COLUMNS])
    return {
        "accepted_rules": len(body.learning_rules),
        "accepted_budgets": len(body.budgets),
        "accepted_wealth_items": len(body.wealth_items),
        "accepted_financial_goals": len(body.financial_goals),
        "accepted_goal_movements": len(body.goal_movements),
        "rule_id_aliases": rule_aliases,
    }


@app.get("/api/v1/profile/pull", dependencies=[Depends(require_key)])
def pull_profile() -> dict:
    with db() as conn:
        rules = conn.execute("SELECT * FROM learning_rules ORDER BY updated_at ASC, id ASC").fetchall()
        budgets = conn.execute("SELECT * FROM budgets ORDER BY updated_at ASC, category ASC").fetchall()
        wealth = conn.execute("SELECT * FROM wealth_items ORDER BY updated_at ASC, id ASC").fetchall()
        goals = conn.execute("SELECT * FROM financial_goals ORDER BY updated_at ASC, id ASC").fetchall()
        moves = conn.execute("SELECT * FROM goal_movements ORDER BY updated_at ASC, id ASC").fetchall()
    return {
        "learning_rules": [dict(row) for row in rules],
        "budgets": [dict(row) for row in budgets],
        "wealth_items": [dict(row) for row in wealth],
        "financial_goals": [dict(row) for row in goals],
        "goal_movements": [dict(row) for row in moves],
    }


@app.get("/api/v1/stats", dependencies=[Depends(require_key)])
def stats() -> dict:
    with db() as conn:
        tx = conn.execute(
            "SELECT COUNT(*) total, COALESCE(MAX(updated_at),0) last_update "
            "FROM transactions WHERE deleted_at IS NULL"
        ).fetchone()
        counts = {
            key: conn.execute(f"SELECT COUNT(*) total FROM {table} WHERE deleted_at IS NULL").fetchone()["total"]
            for key, table in [
                ("learning_rules", "learning_rules"),
                ("budgets", "budgets"),
                ("wealth_items", "wealth_items"),
                ("financial_goals", "financial_goals"),
                ("goal_movements", "goal_movements"),
            ]
        }
    return {"transactions": tx["total"], **counts, "last_update": tx["last_update"], "database": str(DB_PATH.name)}


@app.post("/api/v1/admin/backup", dependencies=[Depends(require_admin_key)])
def backup() -> dict:
    stamp = time.strftime("%Y%m%d-%H%M%S")
    suffix = f"{time.time_ns() % 1_000_000_000:09d}"
    destination = BACKUP_DIR / f"finance-{stamp}-{suffix}.db"
    with db() as source, closing(sqlite3.connect(destination)) as target:
        source.backup(target)

    backups = sorted(BACKUP_DIR.glob("finance-*.db"), key=lambda path: path.stat().st_mtime, reverse=True)
    for old in backups[BACKUP_RETENTION:]:
        old.unlink(missing_ok=True)

    return {"ok": True, "file": destination.name, "size": destination.stat().st_size}
