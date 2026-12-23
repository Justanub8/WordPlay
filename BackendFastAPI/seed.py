"""Tạo dữ liệu mẫu: 10 người chơi, mỗi trò 50 dòng điểm Rank và một chuỗi thắng Daily. Chạy lại được, không nhân đôi.

    ./.venv/bin/python seed.py
"""
import random
import secrets
import time

from main import GAMES, db, hash_password, today_day

PLAYERS = ["minhanh", "quocbao", "thuha", "ducnam", "linhchi",
           "hoangvu", "ngocmai", "tuankiet", "phuongthao", "giahuy"]
ROWS_PER_PLAYER = 5  # 10 người x 5 = 50 dòng cho mỗi (trò, chế độ)


def random_score(rng, game, mode):
    if game == "wordle":
        return rng.randint(1, 6) * 100
    if game == "sudoku":
        return 540 if mode == "hardmode" else 450
    return rng.randint(4, 60) * 10


def seed_game(c, rng, uid, game, now, today):
    have = c.execute("SELECT COUNT(*) FROM scores WHERE user_id = ? AND game = ? "
                     "AND mode = 'unlimited'", (uid, game)).fetchone()[0]
    for _ in range(ROWS_PER_PLAYER - have):
        c.execute("INSERT INTO scores(user_id, game, mode, score, created_at) "
                  "VALUES (?,?,'unlimited',?,?)",
                  (uid, game, random_score(rng, game, "unlimited"),
                   now - rng.randint(0, 5 * 86400)))
    # Chuỗi thắng dài ngắn khác nhau, tính đến hôm qua (tạo lại mỗi lần chạy)
    c.execute("DELETE FROM scores WHERE user_id = ? AND game = ? AND mode = 'daily'", (uid, game))
    for i in range(rng.randint(1, 15)):
        c.execute("INSERT INTO scores(user_id, game, mode, score, day, created_at) "
                  "VALUES (?,?,'daily',?,?,?)",
                  (uid, game, random_score(rng, game, "daily"), today - 1 - i,
                   now - (i + 1) * 86400))


def main():
    rng = random.Random(2026)
    now = int(time.time())
    today = today_day()
    with db() as c:
        for name in PLAYERS:
            row = c.execute("SELECT id FROM users WHERE username = ?", (name,)).fetchone()
            if row:
                uid = row[0]
            else:
                salt = secrets.token_hex(16)
                # Mật khẩu ngẫu nhiên: tài khoản mẫu không dùng để đăng nhập.
                uid = c.execute(
                    "INSERT INTO users(username, password_hash, salt, created_at) VALUES (?,?,?,?)",
                    (name, hash_password(secrets.token_urlsafe(16), salt), salt, now),
                ).lastrowid
            for game in sorted(GAMES):
                seed_game(c, rng, uid, game, now, today)
        rows = c.execute("SELECT game, mode, COUNT(*) AS n, COUNT(DISTINCT user_id) AS u "
                         "FROM scores GROUP BY game, mode").fetchall()
    for r in rows:
        print(f"{r['game']:9} {r['mode']:10} {r['n']:4} dòng, {r['u']} người")


if __name__ == "__main__":
    main()
