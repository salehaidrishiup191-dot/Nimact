"""
NIMACT Browser — Optional End-to-End Encrypted Cloud Sync Backend
Stores only scrypt-hashed account credentials and opaque AES-256-GCM encrypted vault blobs.
"""

from __future__ import annotations

import base64
import hashlib
import hmac
import json
import os
import secrets
import sqlite3
import time
from pathlib import Path
from typing import Optional

from fastapi import Depends, FastAPI, Header, HTTPException
from pydantic import BaseModel, Field

DB_PATH = Path(os.environ.get("NIMACT_SYNC_DB", "nimact_sync.sqlite3"))
TOKEN_SECRET = os.environ.get("NIMACT_SYNC_SECRET") or secrets.token_bytes(32).hex()

app = FastAPI(title="NIMACT Browser E2E Sync API", version="1.0.0")


def get_conn() -> sqlite3.Connection:
    conn = sqlite3.connect(str(DB_PATH))
    conn.row_factory = sqlite3.Row
    conn.execute(
        """
        CREATE TABLE IF NOT EXISTS users (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            email TEXT UNIQUE NOT NULL,
            password_hash TEXT NOT NULL,
            salt TEXT NOT NULL,
            created_at INTEGER NOT NULL
        )
        """
    )
    conn.execute(
        """
        CREATE TABLE IF NOT EXISTS sync_vaults (
            user_id INTEGER PRIMARY KEY,
            ciphertext TEXT NOT NULL,
            iv TEXT NOT NULL,
            updated_at INTEGER NOT NULL,
            FOREIGN KEY(user_id) REFERENCES users(id)
        )
        """
    )
    conn.commit()
    return conn


def hash_password(password: str, salt: bytes) -> str:
    derived = hashlib.scrypt(password.encode("utf-8"), salt=salt, n=16384, r=8, p=1, dklen=32)
    return base64.b64encode(derived).decode("ascii")


def issue_token(user_id: int, email: str) -> str:
    payload = json.dumps({"uid": user_id, "email": email, "exp": int(time.time()) + 86400 * 30}).encode("utf-8")
    b64_payload = base64.urlsafe_b64encode(payload).decode("ascii")
    sig = hmac.new(TOKEN_SECRET.encode("utf-8"), b64_payload.encode("ascii"), hashlib.sha256).hexdigest()
    return f"{b64_payload}.{sig}"


def verify_token(authorization: Optional[str] = Header(default=None)) -> dict:
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(status_code=401, detail="Missing Bearer token")
    token = authorization[7:].strip()
    parts = token.split(".", 1)
    if len(parts) != 2:
        raise HTTPException(status_code=401, detail="Malformed token")
    b64_payload, sig = parts
    expected_sig = hmac.new(TOKEN_SECRET.encode("utf-8"), b64_payload.encode("ascii"), hashlib.sha256).hexdigest()
    if not hmac.compare_digest(sig, expected_sig):
        raise HTTPException(status_code=401, detail="Invalid token signature")
    data = json.loads(base64.urlsafe_b64decode(b64_payload).decode("utf-8"))
    if data.get("exp", 0) < time.time():
        raise HTTPException(status_code=401, detail="Token expired")
    return data


class AuthRequest(BaseModel):
    email: str = Field(min_length=3, max_length=254)
    password: str = Field(min_length=8, max_length=128)


class VaultPayload(BaseModel):
    ciphertext: str = Field(min_length=1)
    iv: str = Field(min_length=1)
    updated_at: int


@app.get("/health")
def health() -> dict:
    return {"status": "ok", "service": "nimact-sync", "version": "1.0.0"}


@app.post("/api/auth/register")
def register(req: AuthRequest) -> dict:
    email = req.email.strip().lower()
    salt = os.urandom(16)
    pwd_hash = hash_password(req.password, salt)
    conn = get_conn()
    try:
        cur = conn.execute(
            "INSERT INTO users (email, password_hash, salt, created_at) VALUES (?, ?, ?, ?)",
            (email, pwd_hash, base64.b64encode(salt).decode("ascii"), int(time.time())),
        )
        conn.commit()
        return {"access_token": issue_token(int(cur.lastrowid), email)}
    except sqlite3.IntegrityError:
        raise HTTPException(status_code=409, detail="Account already exists")
    finally:
        conn.close()


@app.post("/api/auth/login")
def login(req: AuthRequest) -> dict:
    email = req.email.strip().lower()
    conn = get_conn()
    try:
        row = conn.execute("SELECT * FROM users WHERE email = ?", (email,)).fetchone()
        if not row:
            raise HTTPException(status_code=401, detail="Invalid credentials")
        salt = base64.b64decode(row["salt"])
        if not hmac.compare_digest(hash_password(req.password, salt), row["password_hash"]):
            raise HTTPException(status_code=401, detail="Invalid credentials")
        return {"access_token": issue_token(row["id"], email)}
    finally:
        conn.close()


@app.get("/api/sync/vault")
def pull_vault(user: dict = Depends(verify_token)) -> dict:
    conn = get_conn()
    try:
        row = conn.execute("SELECT * FROM sync_vaults WHERE user_id = ?", (user["uid"],)).fetchone()
        if not row:
            return {"ciphertext": "", "iv": "", "updated_at": 0}
        return {"ciphertext": row["ciphertext"], "iv": row["iv"], "updated_at": row["updated_at"]}
    finally:
        conn.close()


@app.put("/api/sync/vault")
def push_vault(payload: VaultPayload, user: dict = Depends(verify_token)) -> dict:
    conn = get_conn()
    try:
        existing = conn.execute("SELECT updated_at FROM sync_vaults WHERE user_id = ?", (user["uid"],)).fetchone()
        if existing and existing["updated_at"] > payload.updated_at:
            return {"status": "conflict_server_newer", "server_updated_at": existing["updated_at"]}
        conn.execute(
            """
            INSERT OR REPLACE INTO sync_vaults (user_id, ciphertext, iv, updated_at)
            VALUES (?, ?, ?, ?)
            """,
            (user["uid"], payload.ciphertext, payload.iv, payload.updated_at),
        )
        conn.commit()
        return {"status": "synced", "updated_at": payload.updated_at}
    finally:
        conn.close()
