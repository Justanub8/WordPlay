"""Wordplay backend (FastAPI + SQLite).

Chạy:  ./.venv/bin/uvicorn main:app --host 0.0.0.0 --port 8000
Tài liệu API tự động: http://localhost:8000/docs
Từ emulator Android, máy chủ này có địa chỉ http://10.0.2.2:8000/
"""
# [BUOC 2] Thư viện, hằng số và khởi tạo ứng dụng
import hashlib
import hmac
import os
import re
import secrets
import sqlite3
import time
from contextlib import contextmanager
from pathlib import Path
from typing import Optional

from fastapi import (Depends, FastAPI, File, Header, HTTPException,
                     Query, UploadFile)
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel, Field

BASE = Path(__file__).parent
DB_PATH = os.environ.get("WORDPLAY_DB", str(BASE / "wordplay.db"))
AVATAR_DIR = BASE / "avatars"
AVATAR_DIR.mkdir(exist_ok=True)

GAMES = {"wordle", "scramble", "boggle", "sudoku"}
MODES = {"daily", "unlimited", "hardmode", "timed"}
SESSION_TTL = 60 * 60 * 24 * 30          # 30 ngày
MAX_AVATAR_BYTES = 2 * 1024 * 1024
AVATAR_TYPES = {"image/png": "png", "image/jpeg": "jpg",
                "image/webp": "webp"}
USERNAME_RE = re.compile(r"^[A-Za-z0-9_]{3,20}$")

app = FastAPI(title="Wordplay API", version="1.0")
app.mount("/avatars", StaticFiles(directory=str(AVATAR_DIR)),
          name="avatars")


# [BUOC 3] Cơ sở dữ liệu SQLite
@contextmanager
def db():
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON")
    try:
        yield conn
        conn.commit()
    finally:
        conn.close()


def init_db():
    with db() as c:
        c.executescript(
            """
            CREATE TABLE IF NOT EXISTS users(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                username TEXT NOT NULL UNIQUE COLLATE NOCASE,
                password_hash TEXT NOT NULL,
                salt TEXT NOT NULL,
                avatar TEXT,
                created_at INTEGER NOT NULL
            );
            CREATE TABLE IF NOT EXISTS sessions(
                token TEXT PRIMARY KEY,
                user_id INTEGER NOT NULL
                    REFERENCES users(id) ON DELETE CASCADE,
                created_at INTEGER NOT NULL
            );
            CREATE TABLE IF NOT EXISTS scores(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                user_id INTEGER NOT NULL
                    REFERENCES users(id) ON DELETE CASCADE,
                game TEXT NOT NULL,
                mode TEXT NOT NULL,
                score INTEGER NOT NULL,
                day INTEGER,
                created_at INTEGER NOT NULL
            );
            -- Ván Hằng ngày: mỗi người một điểm cho mỗi (trò, ngày);
            -- gửi lại thì giữ điểm cao hơn.
            CREATE UNIQUE INDEX IF NOT EXISTS ux_scores_daily
                ON scores(user_id, game, mode, day)
                WHERE day IS NOT NULL;
            CREATE INDEX IF NOT EXISTS ix_scores_game
                ON scores(game, score DESC);
            """
        )


init_db()


# [BUOC 4] Băm mật khẩu và xác thực bằng token
def hash_password(password: str, salt: str) -> str:
    return hashlib.pbkdf2_hmac(
        "sha256", password.encode(), bytes.fromhex(salt), 200_000
    ).hex()


def current_user(
    authorization: Optional[str] = Header(default=None),
) -> sqlite3.Row:
    if not authorization or not authorization.lower().startswith("bearer "):
        raise HTTPException(401, "Missing token")
    token = authorization.split(" ", 1)[1].strip()
    with db() as c:
        row = c.execute(
            """SELECT u.*, s.created_at AS s_created
               FROM sessions s JOIN users u ON u.id = s.user_id
               WHERE s.token = ?""",
            (token,),
        ).fetchone()
        if row is None or time.time() - row["s_created"] > SESSION_TTL:
            raise HTTPException(401, "Invalid or expired token")
    return row


# [BUOC 5] Mô hình dữ liệu và hàm hỗ trợ
class Credentials(BaseModel):
    username: str
    password: str = Field(min_length=1, max_length=128)


class ScoreIn(BaseModel):
    game: str
    mode: str
    score: int = Field(ge=0, le=1_000_000)
    day: Optional[int] = None


def user_json(u: sqlite3.Row, token: Optional[str] = None) -> dict:
    out = {"id": u["id"], "username": u["username"],
           "avatar": u["avatar"]}
    if token:
        out["token"] = token
    return out


def new_session(c: sqlite3.Connection, user_id: int) -> str:
    token = secrets.token_urlsafe(32)
    c.execute(
        "INSERT INTO sessions(token, user_id, created_at) VALUES (?,?,?)",
        (token, user_id, int(time.time())),
    )
    return token


# [BUOC 6] Đăng ký, đăng nhập, đăng xuất
@app.post("/auth/register", status_code=201)
def register(body: Credentials):
    username = body.username.strip()
    if not USERNAME_RE.match(username):
        raise HTTPException(
            422, "Username must be 3-20 characters: "
                 "letters, digits or underscore")
    if len(body.password) < 6:
        raise HTTPException(
            422, "Password must be at least 6 characters")
    salt = secrets.token_hex(16)
    with db() as c:
        try:
            cur = c.execute(
                """INSERT INTO users(username, password_hash, salt,
                                     created_at) VALUES (?,?,?,?)""",
                (username, hash_password(body.password, salt), salt,
                 int(time.time())),
            )
        except sqlite3.IntegrityError:
            raise HTTPException(409, "Username already taken")
        token = new_session(c, cur.lastrowid)
        user = c.execute("SELECT * FROM users WHERE id = ?",
                         (cur.lastrowid,)).fetchone()
    return user_json(user, token)


@app.post("/auth/login")
def login(body: Credentials):
    with db() as c:
        user = c.execute("SELECT * FROM users WHERE username = ?",
                         (body.username.strip(),)).fetchone()
        ok = user is not None and hmac.compare_digest(
            hash_password(body.password, user["salt"]),
            user["password_hash"],
        )
        if not ok:
            raise HTTPException(401, "Wrong username or password")
        token = new_session(c, user["id"])
    return user_json(user, token)


@app.post("/auth/logout", status_code=204)
def logout(
    authorization: Optional[str] = Header(default=None),
    user=Depends(current_user),
):
    token = authorization.split(" ", 1)[1].strip()
    with db() as c:
        c.execute("DELETE FROM sessions WHERE token = ?", (token,))


# [BUOC 7] Thông tin tài khoản và ảnh đại diện
@app.get("/me")
def me(user=Depends(current_user)):
    with db() as c:
        rows = c.execute(
            """SELECT game, MAX(score) AS best, COUNT(*) AS plays
               FROM scores WHERE user_id = ? GROUP BY game""",
            (user["id"],),
        ).fetchall()
    stats = {g: {"best": 0, "plays": 0} for g in sorted(GAMES)}
    for r in rows:
        if r["game"] in stats:
            stats[r["game"]] = {"best": r["best"], "plays": r["plays"]}
    out = user_json(user)
    out["stats"] = stats
    return out


@app.post("/me/avatar")
async def upload_avatar(
    file: UploadFile = File(...), user=Depends(current_user)
):
    ext = AVATAR_TYPES.get(file.content_type or "")
    if ext is None:
        raise HTTPException(415, "Avatar must be PNG, JPEG or WebP")
    data = await file.read(MAX_AVATAR_BYTES + 1)
    if len(data) > MAX_AVATAR_BYTES:
        raise HTTPException(413, "Avatar larger than 2 MB")
    name = f"{user['id']}_{secrets.token_hex(4)}.{ext}"
    (AVATAR_DIR / name).write_bytes(data)
    with db() as c:
        old = user["avatar"]
        c.execute("UPDATE users SET avatar = ? WHERE id = ?",
                  (f"/avatars/{name}", user["id"]))
    if old:
        try:
            (AVATAR_DIR / Path(old).name).unlink()
        except OSError:
            pass
    return {"avatar": f"/avatars/{name}"}


# [BUOC 8] Gửi điểm và bảng xếp hạng
@app.post("/scores", status_code=201)
def submit_score(body: ScoreIn, user=Depends(current_user)):
    if body.game not in GAMES:
        raise HTTPException(422, f"game must be one of {sorted(GAMES)}")
    if body.mode not in MODES:
        raise HTTPException(422, f"mode must be one of {sorted(MODES)}")
    day = body.day if body.mode == "daily" else None
    if body.mode == "daily" and day is None:
        raise HTTPException(422, "daily scores need a day")
    with db() as c:
        c.execute(
            """INSERT INTO scores(user_id, game, mode, score, day,
                                  created_at)
               VALUES (?,?,?,?,?,?)
               ON CONFLICT(user_id, game, mode, day)
                   WHERE day IS NOT NULL
               DO UPDATE SET score = MAX(score, excluded.score)""",
            (user["id"], body.game, body.mode, body.score, day,
             int(time.time())),
        )
        best = c.execute(
            "SELECT MAX(score) AS b FROM scores "
            "WHERE user_id = ? AND game = ?",
            (user["id"], body.game),
        ).fetchone()["b"]
    return {"ok": True, "best": best}


@app.get("/leaderboard/{game}")
def leaderboard(
    game: str,
    mode: Optional[str] = Query(default=None),
    limit: int = Query(default=50, ge=1, le=100),
):
    if game not in GAMES:
        raise HTTPException(404, "Unknown game")
    if mode is not None and mode not in MODES:
        raise HTTPException(422, f"mode must be one of {sorted(MODES)}")
    sql = """SELECT u.username, u.avatar, MAX(s.score) AS score,
                    COUNT(*) AS plays
             FROM scores s JOIN users u ON u.id = s.user_id
             WHERE s.game = ? {mode_clause}
             GROUP BY s.user_id
             ORDER BY score DESC, MIN(s.created_at) ASC LIMIT ?"""
    args = [game]
    clause = ""
    if mode:
        clause = "AND s.mode = ?"
        args.append(mode)
    args.append(limit)
    with db() as c:
        rows = c.execute(sql.format(mode_clause=clause), args).fetchall()
    return [
        {"rank": i + 1, "username": r["username"], "avatar": r["avatar"],
         "score": r["score"], "plays": r["plays"]}
        for i, r in enumerate(rows)
    ]


@app.get("/health")
def health():
    return {"status": "ok"}
