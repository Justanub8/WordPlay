package com.example.baitaplon.network;

import java.util.Map;

/** Các lớp dữ liệu JSON gửi lên và nhận về từ máy chủ FastAPI (Gson ánh xạ theo tên trường). */
public final class ApiModels {
    private ApiModels() {}

    /** Thân yêu cầu đăng ký / đăng nhập. */
    public static class Credentials {
        public final String username;
        public final String password;

        public Credentials(String username, String password) {
            this.username = username;
            this.password = password;
        }
    }

    /** Kết quả đăng ký / đăng nhập: thông tin người dùng kèm token phiên. */
    public static class AuthResponse {
        public int id;
        public String username;
        public String token;
    }

    /** Thống kê của một trò: tổng điểm Rank, số ván Rank và chuỗi thắng Daily. */
    public static class GameStat {
        public int total;
        public int plays;
        public int streak;   // chuỗi thắng Daily hiện tại
    }

    /** Kết quả GET /me. */
    public static class Me {
        public int id;
        public String username;
        public Map<String, GameStat> stats;
    }

    /** Thân yêu cầu gửi điểm. day chỉ dùng cho ván Hằng ngày. */
    public static class ScoreRequest {
        public final String game;
        public final String mode;
        public final int score;
        public final Long day;

        public ScoreRequest(String game, String mode, int score, Long day) {
            this.game = game;
            this.mode = mode;
            this.score = score;
            this.day = day;
        }
    }

    /** Một dòng của bảng xếp hạng. */
    public static class LeaderboardEntry {
        public int rank;
        public String username;
        public int score;
        public int plays;
    }
}
