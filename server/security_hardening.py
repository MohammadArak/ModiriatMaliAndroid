
from __future__ import annotations

import asyncio
import hashlib
import hmac
import json
import os
import re
import time
from collections import defaultdict, deque
from typing import Any

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

MAX_BODY_BYTES = int(os.getenv("API_MAX_BODY_BYTES", "1048576"))
MAX_BATCH_ITEMS = int(os.getenv("API_MAX_BATCH_ITEMS", "500"))
RATE_LIMIT_PER_MINUTE = int(os.getenv("API_RATE_LIMIT_PER_MINUTE", "120"))
ALLOW_RAW_SMS_SYNC = os.getenv("ALLOW_RAW_SMS_SYNC", "false").lower() in {"1", "true", "yes"}

_SECURITY_RE = re.compile(r"(?:رمز\s*(?:پویا|یک(?:بار|\s*بار)\s*مصرف)?|کد\s*(?:تایید|تأیید|فعال(?:سازی|\s*سازی))|otp|one[ -]?time[ -]?password)", re.I)
_LONG_NUMBER_RE = re.compile(r"(?<![0-9۰-۹٠-٩])[0-9۰-۹٠-٩]{7,}(?![0-9۰-۹٠-٩])")
_AMOUNT_RE = re.compile(r"((?:مبلغ|برداشت|واریز|مانده|موجودی|خرید|انتقال)\s*[:：-]?\s*)([0-9۰-۹٠-٩][0-9۰-۹٠-٩,٬،.\s]{2,})", re.I)


def _redact_text(value: str) -> str:
    value = value.strip()
    if _SECURITY_RE.search(value):
        return "[security message removed]"
    value = _AMOUNT_RE.sub(r"\1[amount removed]", value)
    return _LONG_NUMBER_RE.sub("[identifier removed]", value)[:4000]


def _is_raw_sms_key(key: str) -> bool:
    compact = key.lower().replace("_", "")
    return compact in {"rawsms", "rawmessage", "rawbody", "smsbody", "messageraw"} or (
        "raw" in compact and any(part in compact for part in ("sms", "message", "body"))
    )


def sanitize_payload(value: Any, path: str = "root") -> tuple[Any, bool]:
    changed = False
    if isinstance(value, list):
        if len(value) > MAX_BATCH_ITEMS:
            raise ValueError(f"{path}: batch has more than {MAX_BATCH_ITEMS} items")
        result = []
        for index, item in enumerate(value):
            clean, item_changed = sanitize_payload(item, f"{path}[{index}]")
            result.append(clean)
            changed = changed or item_changed
        return result, changed
    if isinstance(value, dict):
        if len(value) > 200:
            raise ValueError(f"{path}: object has too many fields")
        result: dict[str, Any] = {}
        for key, item in value.items():
            key_text = str(key)
            if len(key_text) > 100:
                raise ValueError(f"{path}: field name is too long")
            if _is_raw_sms_key(key_text):
                source = "" if item is None else str(item)
                result[key_text] = _redact_text(source) if ALLOW_RAW_SMS_SYNC else ""
                changed = changed or bool(source)
                continue
            clean, item_changed = sanitize_payload(item, f"{path}.{key_text}")
            if isinstance(clean, str):
                limit = 10_000
                compact = key_text.lower().replace("_", "")
                if any(token in compact for token in ("name", "title", "category", "bank", "merchant")):
                    limit = 240
                elif any(token in compact for token in ("note", "description", "message")):
                    limit = 4_000
                if len(clean) > limit:
                    raise ValueError(f"{path}.{key_text}: text exceeds {limit} characters")
            result[key_text] = clean
            changed = changed or item_changed
        return result, changed
    if isinstance(value, str):
        if len(value) > 10_000:
            raise ValueError(f"{path}: text exceeds 10000 characters")
        if "\x00" in value:
            raise ValueError(f"{path}: NUL character is not allowed")
    return value, changed


class _SlidingWindowLimiter:
    def __init__(self, limit: int) -> None:
        self.limit = max(10, limit)
        self.events: dict[str, deque[float]] = defaultdict(deque)
        self.lock = asyncio.Lock()

    async def allow(self, key: str) -> bool:
        now = time.monotonic()
        cutoff = now - 60.0
        async with self.lock:
            bucket = self.events[key]
            while bucket and bucket[0] < cutoff:
                bucket.popleft()
            if len(bucket) >= self.limit:
                return False
            bucket.append(now)
            if len(self.events) > 10_000:
                stale = [name for name, values in self.events.items() if not values or values[-1] < cutoff]
                for name in stale[:2_000]:
                    self.events.pop(name, None)
            return True


def _client_key(request: Request) -> str:
    # Only a *valid* key gets its own bucket. Keying on whatever the caller sends would
    # hand every guessed key a fresh allowance and make brute force unlimited.
    api_key = request.headers.get("x-api-key", "")
    configured = os.getenv("FINANCE_API_KEY", "").strip()
    if api_key and configured and hmac.compare_digest(api_key.encode("utf-8"), configured.encode("utf-8")):
        return "key:" + hashlib.sha256(api_key.encode("utf-8")).hexdigest()[:20]
    host = request.client.host if request.client else "unknown"
    return "ip:" + host


def install_security_hardening(app: FastAPI) -> None:
    if getattr(app.state, "security_hardening_installed", False):
        return
    app.state.security_hardening_installed = True
    limiter = _SlidingWindowLimiter(RATE_LIMIT_PER_MINUTE)

    @app.middleware("http")
    async def security_middleware(request: Request, call_next):
        content_length = request.headers.get("content-length")
        if content_length:
            try:
                if int(content_length) > MAX_BODY_BYTES:
                    return JSONResponse(status_code=413, content={"detail": "request body is too large"})
            except ValueError:
                return JSONResponse(status_code=400, content={"detail": "invalid content-length"})

        if request.url.path not in {"/health", "/docs", "/redoc", "/openapi.json"}:
            if not await limiter.allow(_client_key(request)):
                return JSONResponse(status_code=429, content={"detail": "rate limit exceeded"}, headers={"Retry-After": "60"})

        sanitized = False
        if request.method in {"POST", "PUT", "PATCH"} and "application/json" in request.headers.get("content-type", ""):
            body = await request.body()
            if len(body) > MAX_BODY_BYTES:
                return JSONResponse(status_code=413, content={"detail": "request body is too large"})
            if body:
                try:
                    payload = json.loads(body)
                    payload, sanitized = sanitize_payload(payload)
                    encoded = json.dumps(payload, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
                except (json.JSONDecodeError, ValueError) as error:
                    return JSONResponse(status_code=422, content={"detail": str(error)[:500]})
                consumed = False
                async def receive():
                    nonlocal consumed
                    if consumed:
                        return {"type": "http.request", "body": b"", "more_body": False}
                    consumed = True
                    return {"type": "http.request", "body": encoded, "more_body": False}
                # Starlette's BaseHTTPMiddleware wraps Request and may serve the cached
                # body to downstream handlers. Update both the cache and receive channel
                # so Pydantic models see the sanitized payload rather than the original.
                request._body = encoded
                request._receive = receive

        response = await call_next(request)
        response.headers.setdefault("X-Content-Type-Options", "nosniff")
        response.headers.setdefault("X-Frame-Options", "DENY")
        response.headers.setdefault("Referrer-Policy", "no-referrer")
        response.headers.setdefault("Cache-Control", "no-store")
        response.headers.setdefault("Permissions-Policy", "camera=(), microphone=(), geolocation=()")
        if sanitized:
            response.headers["X-Content-Sanitized"] = "1"
        return response
