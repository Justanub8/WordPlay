# Wordplay backend (FastAPI)

Máy chủ cho ứng dụng Android **Wordplay** (thư mục `app/` cùng repo): đăng ký, đăng nhập, đăng xuất,
gửi điểm và bảng xếp hạng cho từng trò chơi (Wordle, Scramble, Boggle, Sudoku).

Công nghệ: Python 3, FastAPI, Uvicorn, SQLite (tệp `wordplay.db`, tự tạo khi chạy lần đầu). Mật khẩu băm
PBKDF2-SHA256 kèm muối; phiên đăng nhập là token ngẫu nhiên lưu trong bảng `sessions` (đăng xuất sẽ xóa token).

> Ứng dụng vẫn chơi được hoàn toàn ngoại tuyến. Máy chủ chỉ cần cho đăng nhập và bảng xếp hạng.

## Hướng dẫn chạy từng bước

### 1. Yêu cầu
- Python 3.10 trở lên (đã thử với 3.14). Kiểm tra: `python3 --version`.
- Android Studio và một máy ảo (hoặc điện thoại thật) để chạy ứng dụng.

### 2. Cài đặt (làm một lần)
Mở terminal tại thư mục gốc của repo:

```bash
cd BackendFastAPI
python3 -m venv .venv
./.venv/bin/pip install -r requirements.txt
```

Trên Windows dùng `.venv\Scripts\pip` và `.venv\Scripts\uvicorn` thay cho `./.venv/bin/...`.

### 3. Chạy máy chủ
```bash
cd BackendFastAPI
./.venv/bin/uvicorn main:app --host 0.0.0.0 --port 8000
```
Thấy dòng `Uvicorn running on http://0.0.0.0:8000` là máy chủ đã chạy. Dừng bằng `Ctrl + C`.

Kiểm tra nhanh:
- Trình duyệt mở http://localhost:8000/health, kết quả mong đợi `{"status":"ok"}`.
- Trang tài liệu API tương tác (thử trực tiếp từng endpoint): http://localhost:8000/docs

### 4. Chạy ứng dụng Android cùng máy chủ
1. Giữ máy chủ đang chạy (bước 3).
2. Mở thư mục gốc của repo bằng Android Studio, chọn máy ảo rồi bấm **Run**.
3. Ở màn hình chính bấm **nút chữ cái đầu (góc trên bên phải)**, chọn **Log in / Register**, tạo tài khoản.
4. Chơi một ván **Rank Mode** hoặc thắng **Daily**, vào màn hình chọn chế độ của trò đó và bấm **Leaderboard** để xem điểm.

Địa chỉ máy chủ nằm ở `app/src/main/java/com/example/baitaplon/network/ApiClient.java` (`BASE_URL`):

| Chạy ứng dụng trên | `BASE_URL` |
|---|---|
| Máy ảo Android (mặc định) | `http://10.0.2.2:8000/` (`10.0.2.2` là địa chỉ của máy tính nhìn từ máy ảo) |
| Điện thoại thật cùng Wi-Fi | `http://<IP-LAN-của-máy-tính>:8000/`, ví dụ `http://192.168.1.10:8000/` |

Với điện thoại thật cần thêm IP đó vào `app/src/main/res/xml/network_security_config.xml`
(Android chặn HTTP không mã hóa, tệp này chỉ cho phép `10.0.2.2` và `localhost`), và máy tính cần cho phép kết nối
đến cổng 8000 trong tường lửa. Xem IP trên macOS bằng `ipconfig getifaddr en0`.

### 5. Thử API bằng curl (không cần ứng dụng)
```bash
B=http://localhost:8000; J='Content-Type: application/json'

# Đăng ký (trả về token)
curl -s -X POST $B/auth/register -H "$J" -d '{"username":"alice","password":"secret1"}'

# Gửi điểm (thay TOKEN bằng token vừa nhận)
curl -s -X POST $B/scores -H "Authorization: Bearer TOKEN" -H "$J" \
  -d '{"game":"wordle","mode":"unlimited","score":400}'

# Xem bảng xếp hạng Wordle
curl -s $B/leaderboard/wordle
```

### 6. Dữ liệu mẫu và đặt lại dữ liệu
`./.venv/bin/python seed.py` tạo 10 người chơi mẫu (chạy lại không nhân đôi).

Dừng máy chủ rồi xóa `wordplay.db`; máy chủ sẽ tạo lại cơ sở dữ liệu
trống khi chạy lần sau. Có thể dùng cơ sở dữ liệu khác bằng biến môi trường `WORDPLAY_DB=/đường/dẫn/db.sqlite`.

### 7. Lỗi thường gặp
| Hiện tượng | Nguyên nhân và cách xử lý |
|---|---|
| Ứng dụng báo "Can't reach the server" | Máy chủ chưa chạy, hoặc sai `BASE_URL`, hoặc chạy trên điện thoại thật mà vẫn dùng `10.0.2.2`. |
| Logcat có "Cleartext HTTP traffic not permitted" | Địa chỉ máy chủ chưa có trong `network_security_config.xml`. |
| `Address already in use` khi chạy Uvicorn | Cổng 8000 đang bận: tắt tiến trình cũ hoặc đổi `--port`, rồi đổi `BASE_URL` cho khớp. |
| Đăng nhập báo "Invalid or expired token" / về chế độ khách | Phiên đã hết hạn (30 ngày), bị đăng xuất, hoặc cơ sở dữ liệu vừa bị xóa: đăng nhập lại. |
| `ModuleNotFoundError: fastapi` | Chưa cài thư viện hoặc chưa dùng Python trong `.venv`: làm lại bước 2 và chạy bằng `./.venv/bin/uvicorn`. |

## API

| Phương thức | Đường dẫn | Mô tả |
|---|---|---|
| POST | `/auth/register` | `{username, password}` → `{id, username, token}` (tên 3-20 ký tự chữ/số/_, mật khẩu từ 6 ký tự; trùng tên trả 409) |
| POST | `/auth/login` | như trên; sai thông tin trả 401 |
| POST | `/auth/logout` | cần token; xóa phiên |
| GET | `/me?today=` | thông tin cùng tổng điểm Rank, số ván Rank và chuỗi thắng Daily của từng trò |
| POST | `/scores` | `{game, mode, score, day?}`; ván `daily` cần `day`, điểm 0 nghĩa là thua ngày đó |
| GET | `/leaderboard/{game}?mode=&today=&limit=` | `unlimited`: tổng điểm cộng dồn; `daily`: chuỗi thắng hiện tại |
| GET | `/health` | kiểm tra máy chủ còn chạy |

`game` thuộc `wordle`, `scramble`, `boggle`, `sudoku`; `mode` thuộc `unlimited` (Rank Mode) hoặc `daily`. Hard và Timed không xếp hạng.
Các endpoint cần token gửi tiêu đề `Authorization: Bearer <token>`.

## Công thức điểm (do ứng dụng tính)
- **Wordle:** thắng, điểm = (7 − số lượt đã dùng) × 100; thua không gửi điểm.
- **Scramble:** tổng điểm từ đáp án và từ thưởng.
- **Boggle:** tổng điểm theo độ dài các từ đã tìm.
- **Sudoku:** giải xong, điểm = số ô trống × 10 (45 ô = 450 điểm, chế độ Khó 54 ô = 540).

## Điều kiện thắng Daily
Wordle: đoán đúng. Sudoku: giải xong. Scramble: tìm được một nửa số từ. Boggle: tìm được 5 từ.
Hôm nay chưa chơi thì chuỗi vẫn giữ; thua hoặc bỏ một ngày thì về 0.

## Lưu ý bảo mật
Máy chủ này dành cho phát triển và trình diễn: chạy HTTP không mã hóa, SQLite, chưa giới hạn số lần đăng nhập sai và
chưa kiểm chứng điểm ở phía máy chủ. `--host 0.0.0.0` mở máy chủ cho cả mạng LAN, chỉ dùng trong mạng tin cậy.
