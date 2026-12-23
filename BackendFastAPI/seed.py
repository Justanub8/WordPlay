"""Tạo dữ liệu mẫu: 100 người chơi ảo, mỗi người một điểm cho mỗi (trò, chế độ).

Chạy:  ./.venv/bin/python seed.py            (thêm hoặc làm mới dữ liệu mẫu)
       ./.venv/bin/python seed.py --clear    (chỉ xóa dữ liệu mẫu)

Người chơi ảo không đăng nhập được. Tài khoản thật không bị đụng tới.
"""
import random
import sys
import time

from main import GAMES, MODES, db

PLAYERS = 100
MARKER = "seeded"  # ghi vào password_hash: không khớp được mật khẩu nào


def score_for(game: str, mode: str) -> int:
    if game == "wordle":
        return random.randint(1, 6) * 100
    if game == "sudoku":  # số ô trống x 10
        return 540 if mode == "hardmode" else 450
    return random.randint(5, 200)


def main():
    now = int(time.time())
    with db() as c:
        # Điểm của người chơi ảo tự bị xóa theo (ON DELETE CASCADE)
        c.execute("DELETE FROM users WHERE password_hash = ?", (MARKER,))
        if "--clear" in sys.argv:
            print("Đã xóa dữ liệu mẫu.")
            return
        for i in range(1, PLAYERS + 1):
            user_id = c.execute(
                """INSERT INTO users(username, password_hash, salt, created_at)
                   VALUES (?,?,?,?)""",
                (f"seed_{i:03}", MARKER, "00", now),
            ).lastrowid
            for game in sorted(GAMES):
                for mode in sorted(MODES):
                    created = now - random.randint(0, 7 * 86400)
                    day = created // 86400 if mode == "daily" else None
                    c.execute(
                        """INSERT INTO scores(user_id, game, mode, score, day,
                                              created_at)
                           VALUES (?,?,?,?,?,?)""",
                        (user_id, game, mode, score_for(game, mode), day,
                         created),
                    )
    print(f"Đã tạo {PLAYERS} người chơi ảo, "
          f"{PLAYERS * len(GAMES) * len(MODES)} dòng điểm.")


if __name__ == "__main__":
    main()
