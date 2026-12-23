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

from fastapi import Depends, FastAPI, Header, HTTPException, Query
from pydantic import BaseModel, Field

BASE = Path(__file__).parent
DB_PATH = os.environ.get("WORDPLAY_DB", str(BASE / "wordplay.db"))

GAMES = {"wordle", "scramble", "boggle", "sudoku"}
# Chỉ hai chế độ được xếp hạng: unlimited (Rank Mode, tính điểm) và daily (tính chuỗi thắng)
MODES = {"daily", "unlimited"}
SESSION_TTL = 60 * 60 * 24 * 30          
USERNAME_RE = re.compile(r"^[A-Za-z0-9_]{3,20}$")

app = FastAPI(title="Wordplay API", version="1.0")


# [BUOC 3] Cơ sở dữ liệu SQLite
#khởi tạo cơ sở dữ liệu Sqllite ở phiá thiết bị bên máy chủ 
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
            #users có id làm khoá chính, username là duy nhất, mật khẩu được dùng hash và salt để bảo mật
            #session có token làm khoá chính, tham chiếu qua user_id
            #scores them chiếu đến userid, lưu điểm theo từng trò chơi và mode chơi, luuw ngày nếu mode daily
            """
            CREATE TABLE IF NOT EXISTS users(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                username TEXT NOT NULL UNIQUE COLLATE NOCASE,
                password_hash TEXT NOT NULL,
                salt TEXT NOT NULL,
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
        # Cơ sở dữ liệu tạo từ bản cũ còn cột avatar: xóa đi
        if any(r["name"] == "avatar" for r in c.execute("PRAGMA table_info(users)")):
            c.execute("ALTER TABLE users DROP COLUMN avatar")


init_db()


# [BUOC 4] Băm mật khẩu và xác thực bằng token
#Hash mật khẩu và xác thực bằng token
def hash_password(password: str, salt: str) -> str:
    return hashlib.pbkdf2_hmac(
        "sha256", password.encode(), bytes.fromhex(salt), 200_000
    ).hex()


def current_user(
    authorization: Optional[str] = Header(default=None), #Nhận token từ header 
) -> sqlite3.Row:
    #nếu không có token thì báo lỗi
    if not authorization or not authorization.lower().startswith("bearer "):
        raise HTTPException(401, "Missing token")
    token = authorization.split(" ", 1)[1].strip()
    with db() as c:
        #Trả về user nếu token còn hạn 
        row = c.execute(
            """SELECT u.*, s.created_at AS s_created
               FROM sessions s JOIN users u ON u.id = s.user_id
               WHERE s.token = ?""",
            (token,),
        ).fetchone()
        if row is None or time.time() - row["s_created"] > SESSION_TTL:
            raise HTTPException(401, "Invalid or expired token")
    return row

def today_day() -> int:
    #số ngày tính từ 1970 theo giờ địa phương, giống Utils.getToday() của ứng dụng
    return int((time.time() + time.localtime().tm_gmtoff) // 86400)


def streak_of(results: dict, today: int) -> int:
    """Chuỗi thắng Daily hiện tại. results: {ngày: điểm}, điểm 0 nghĩa là thua.

    Hôm nay chưa chơi thì chuỗi tính đến hôm qua vẫn còn; thua hoặc bỏ một ngày thì về 0.
    """
    day = today if today in results else today - 1
    streak = 0
    while results.get(day, 0) > 0:
        streak += 1
        day -= 1
    return streak


def daily_results(c: sqlite3.Connection, game: str) -> dict:
    #{user_id: {ngày: điểm}} của các ván Daily
    out: dict = {}
    for r in c.execute("SELECT user_id, day, score FROM scores "
                       "WHERE game = ? AND mode = 'daily'", (game,)):
        out.setdefault(r["user_id"], {})[r["day"]] = r["score"]
    return out


# [BUOC 5] Mô hình dữ liệu và hàm hỗ trợ
#interface để nhận username và password từ người dùng
class Credentials(BaseModel):
    username: str
    password: str = Field(min_length=1, max_length=128)

#interface để nhận điểm
class ScoreIn(BaseModel):
    game: str
    mode: str
    score: int = Field(ge=0, le=1_000_000)
    day: Optional[int] = None


def user_json(u: sqlite3.Row, token: Optional[str] = None) -> dict:
    #Trả về thông tin user và token theo định dạng JSON
    out = {"id": u["id"], "username": u["username"]}
    if token:
        out["token"] = token
    return out


def new_session(c: sqlite3.Connection, user_id: int) -> str:
    #Tạo token mới dựa trên user_id
    token = secrets.token_urlsafe(32)
    c.execute(
        "INSERT INTO sessions(token, user_id, created_at) VALUES (?,?,?)",
        (token, user_id, int(time.time())),
    )
    return token


# [BUOC 6] Đăng ký, đăng nhập, đăng xuất
#tạo endpoint đăng kí 
@app.post("/auth/register", status_code=201)
def register(body: Credentials):
    username = body.username.strip() #lấy ra username đã loại bỏ khoảng trắng đầu cuối nếu có 
    #validate username và password
    if not USERNAME_RE.match(username):
        raise HTTPException(
            422, "Username must be 3-20 characters: "
                 "letters, digits or underscore")
    if len(body.password) < 6:
        raise HTTPException(
            422, "Password must be at least 6 characters")
    salt = secrets.token_hex(16) #tạo salt mới để hash mật khẩu
    with db() as c:
        try:
            #thêm user mới vào cơ sở dữ liệu, nếu username đã tồn tại thì báo lỗi
            cur = c.execute(
                """INSERT INTO users(username, password_hash, salt,
                                     created_at) VALUES (?,?,?,?)""",
                (username, hash_password(body.password, salt), salt,
                 int(time.time())),
            )
        except sqlite3.IntegrityError:
            raise HTTPException(409, "Username already taken")
        token = new_session(c, cur.lastrowid) #tạo token mới cho user vừa đăng kí
        user = c.execute("SELECT * FROM users WHERE id = ?",
                         (cur.lastrowid,)).fetchone()
    return user_json(user, token) #trả thông tin user và token theo định dạng JSON

#tạo endpoint đăng nhập
@app.post("/auth/login")
def login(body: Credentials):
    with db() as c:
        #lấy ra user dựa theo username, không có thì báo lỗi 
        user = c.execute("SELECT * FROM users WHERE username = ?",
                         (body.username.strip(),)).fetchone()
        ok = user is not None and hmac.compare_digest(
            #so sánh hash mật khẩu
            hash_password(body.password, user["salt"]),
            user["password_hash"],
        )
        if not ok: #sai username hoặc mật khẩu thì báo lỗi
            raise HTTPException(401, "Wrong username or password")
        token = new_session(c, user["id"]) #tạo token mới cho user vừa đăng nhập
    return user_json(user, token)

#tạo endpoint đăng xuất
@app.post("/auth/logout", status_code=204)
def logout(#tham số đầu vào là token và user hiện tại
    authorization: Optional[str] = Header(default=None),
    user=Depends(current_user),
):
    token = authorization.split(" ", 1)[1].strip()
    with db() as c:
        c.execute("DELETE FROM sessions WHERE token = ?", (token,))
        #xoá token khỏi cơ sở dữ liệu nếu có 


# [BUOC 7] Thông tin tài khoản và thống kê
#endpoint để lấy thông tin tài khoản hiện tại và điểm của tài khoản
@app.get("/me")
def me(today: Optional[int] = Query(default=None), user=Depends(current_user)):
    today = today_day() if today is None else today
    stats = {}
    with db() as c:
        for game in sorted(GAMES):
            #tổng điểm cộng dồn và số ván ở Rank Mode
            r = c.execute(
                """SELECT COALESCE(SUM(score), 0) AS total, COUNT(*) AS plays
                   FROM scores
                   WHERE user_id = ? AND game = ? AND mode = 'unlimited'""",
                (user["id"], game),
            ).fetchone()
            mine = daily_results(c, game).get(user["id"], {})
            stats[game] = {"total": r["total"], "plays": r["plays"],
                           "streak": streak_of(mine, today)}
    out = user_json(user)
    out["stats"] = stats
    return out #trả về user và thống kê của từng trò


# [BUOC 8] Gửi điểm và bảng xếp hạng
#endpoint để gửi điểm của user lên server
@app.post("/scores", status_code=201)
def submit_score(body: ScoreIn, user=Depends(current_user)): #tham số đầu vào là điểm và tài khoản 
    if body.game not in GAMES: #lỗi không ghi game nào 
        raise HTTPException(422, f"game must be one of {sorted(GAMES)}")
    if body.mode not in MODES: #lỗi không ghi chế độ chơi nào 
        raise HTTPException(422, f"mode must be one of {sorted(MODES)}")
    day = body.day if body.mode == "daily" else None 
    if body.mode == "daily" and day is None: #lỗi không có ngày ở mode daily
        raise HTTPException(422, "daily scores need a day")
    with db() as c:
        c.execute( #nếu vượt qua validate thì thực hiện thêm điểm vào bảng 
            """INSERT INTO scores(user_id, game, mode, score, day,
                                  created_at)
               VALUES (?,?,?,?,?,?)
               ON CONFLICT(user_id, game, mode, day)
                   WHERE day IS NOT NULL
               DO UPDATE SET score = MAX(score, excluded.score)""",
            (user["id"], body.game, body.mode, body.score, day,
             int(time.time())),
        )
        best = c.execute(#lấy ra điểm cao nhất của user trong mode chơi hiện tại
            "SELECT MAX(score) AS b FROM scores "
            "WHERE user_id = ? AND game = ?",
            (user["id"], body.game),
        ).fetchone()["b"]
    return {"ok": True, "best": best} #trả về điểm cao nhất của tài khoản trong mode hiện tại 

#endpoint bảng xếp hạng: mode=unlimited xếp theo tổng điểm cộng dồn, mode=daily xếp theo chuỗi thắng
@app.get("/leaderboard/{game}")
def leaderboard(
    game: str,
    mode: str = Query(default="unlimited"),
    today: Optional[int] = Query(default=None),
    limit: int = Query(default=50, ge=1, le=100),
):
    #validate tham số đầu vào
    if game not in GAMES:
        raise HTTPException(404, "Unknown game")
    if mode not in MODES:
        raise HTTPException(422, f"mode must be one of {sorted(MODES)}")
    with db() as c:
        if mode == "daily":
            day = today_day() if today is None else today
            names = {r["id"]: r["username"]
                     for r in c.execute("SELECT id, username FROM users")}
            rows = []
            for uid, results in daily_results(c, game).items():
                streak = streak_of(results, day)
                if streak:
                    won = sum(1 for score in results.values() if score > 0)
                    rows.append({"username": names[uid], "score": streak,
                                 "plays": won})
            #chuỗi dài hơn đứng trước, bằng nhau thì xét tổng số ngày thắng
            rows.sort(key=lambda r: (-r["score"], -r["plays"], r["username"]))
            rows = rows[:limit]
        else:
            rows = [dict(r) for r in c.execute(
                """SELECT u.username, SUM(s.score) AS score, COUNT(*) AS plays
                   FROM scores s JOIN users u ON u.id = s.user_id
                   WHERE s.game = ? AND s.mode = 'unlimited'
                   GROUP BY s.user_id
                   ORDER BY score DESC, MIN(s.created_at) ASC LIMIT ?""",
                (game, limit))]
    return [{"rank": i + 1, **r} for i, r in enumerate(rows)]

#endpoint kiểm tra trạng thái server 
@app.get("/health")
def health():
    return {"status": "ok"}
