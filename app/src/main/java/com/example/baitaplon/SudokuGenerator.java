package com.example.baitaplon;

import java.util.Random;

/** Sinh một ván Sudoku 9x9 có đúng một lời giải, từ một hạt giống (cùng hạt giống cho cùng ván). */
public class SudokuGenerator {
    public static final int N = 9;

    /** Một ván: lời giải đầy đủ và đề bài (0 = ô trống).
     * Puzzle: hộp đựng 2 mảng 9x9  solution(đáp án), givens(đề bài)
     * */
    public static class Puzzle {
        public final int[][] solution;
        public final int[][] givens;

        Puzzle(int[][] solution, int[][] givens) {
            this.solution = solution;
            this.givens = givens;
        }
    }

    /** Tạo ván từ seed, bỏ đi tối đa blanks ô (vẫn giữ lời giải duy nhất). */
    public static Puzzle generate(long seed, int blanks) {
        // Bước 1: Dùng seed cố định -> cùng seed (như ngày hôm nay ở Daily) luôn ra đúng 1 đề giống nhau
        Random rnd = new Random(seed);
        int[][] solution = new int[N][N];
        // Điền kín 81 ô đúng luật Sudoku bằng đệ quy quay lui
        fill(solution, 0, rnd);

        // Bước 2: Copy toàn bộ lời giải sang bảng đề bài (givens) trước khi lấy tẩy xóa bớt số
        int[][] givens = new int[N][N];
        for (int r = 0; r < N; r++) givens[r] = solution[r].clone();

        // Bước 3: Tạo danh sách thứ tự 81 ô (0..80) rồi xáo ngẫu nhiên để không xóa theo kiểu từ trên xuống dưới
        int[] order = new int[N * N];
        for (int i = 0; i < order.length; i++) order[i] = i;
        for (int i = order.length - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int t = order[i]; order[i] = order[j]; order[j] = t;
        }

        // Bước 4: Lần lượt thử xóa từng ô, mỗi lần xóa đều kiểm tra xem bảng còn đúng 1 đáp án duy nhất không
        int removed = 0;
        for (int idx : order) {
            if (removed >= blanks) break;           // xóa đủ 45 (thường) hoặc 54 (khó) ô rồi thì dừng
            int r = idx / N, c = idx % N;           // đổi số thứ tự 1 chiều (0..80) sang tọa độ (hàng, cột)
            int keep = givens[r][c];                // nhớ tạm số cũ, lỡ xóa xong bị 2 đáp án thì còn trả lại
            givens[r][c] = 0;                       // thử xóa thành 0 (ô trống)
            if (countSolutions(givens, 2) == 1) removed++; // vẫn chỉ có đúng 1 cách giải -> xóa được!
            else givens[r][c] = keep;                      // bị 2 cách giải -> trả lại số cũ!
        }
        return new Puzzle(solution, givens);
    }

    /** Điền đầy bảng bằng quay lui với thứ tự chữ số ngẫu nhiên.
     * Điền kín 81 ô đúng luật bằng cách thử từng số 1..9 đã xáo ngẫu nhiên; gặp ngõ cụt thì xóa đi quay lui thử số khác.
     * */
    private static boolean fill(int[][] g, int pos, Random rnd) {
        if (pos == N * N) return true;              // đã điền xong cả 81 ô (pos từ 0..80) -> thành công!
        int r = pos / N, c = pos % N;               // đổi vị trí pos sang (hàng r, cột c)

        // Xáo ngẫu nhiên dãy số 1..9 để mỗi ván sinh ra một bảng khác nhau
        int[] digits = {1, 2, 3, 4, 5, 6, 7, 8, 9};
        for (int i = N - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int t = digits[i]; digits[i] = digits[j]; digits[j] = t;
        }

        // Thử đặt từng số vào ô (r, c): hợp lệ thì đi tiếp ô sau, gặp ngõ cụt thì xóa đi thử số khác
        for (int d : digits) {
            if (canPlace(g, r, c, d)) {
                g[r][c] = d;                        // thử đặt số d
                if (fill(g, pos + 1, rnd)) return true; // đi tiếp ô kế tiếp, xong hết thì báo thành công
                g[r][c] = 0;                        // ngõ cụt -> quay lui: xóa số vừa thử
            }
        }
        return false;                               // không số nào đặt được ở ô này -> báo quay lui cho ô trước
    }

    /** Đếm số lời giải của bảng (dừng khi đạt limit).
     * luôn tìm ô trống có ít số điền được nhất để thử trước, và hễ đếm tới limit = 2 (tức là phát hiện có ít nhất 2 cách giải) thì dừng ngay!
     * */
    private static int countSolutions(int[][] src, int limit) {
        // Tạo bản nháp để giải thử, tránh làm hỏng bảng givens gốc
        int[][] g = new int[N][N];
        for (int r = 0; r < N; r++) g[r] = src[r].clone();
        return count(g, limit);
    }

    private static int count(int[][] g, int limit) {
        // Mẹo tối ưu: tìm ô trống nào có ÍT số điền được nhất để điền trước (dễ cắt nhánh sớm)
        int bestR = -1, bestC = -1, bestCount = 10;
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                if (g[r][c] != 0) continue;         // bỏ qua ô đã có số
                int n = 0;                          // đếm xem ô (r, c) điền hợp lệ được bao nhiêu số từ 1..9
                for (int d = 1; d <= N; d++) if (canPlace(g, r, c, d)) n++;
                if (n < bestCount) { bestCount = n; bestR = r; bestC = c; }
            }
        }
        if (bestR < 0) return 1;                    // không còn ô trống nào -> tìm được 1 lời giải hoàn chỉnh!
        if (bestCount == 0) return 0;               // có ô trống không điền được số nào -> nhánh này vô nghiệm

        // Thử các số hợp lệ cho ô ít ứng viên nhất; hễ đếm đủ limit (= 2) là dừng ngay!
        int total = 0;
        for (int d = 1; d <= N && total < limit; d++) {
            if (canPlace(g, bestR, bestC, d)) {
                g[bestR][bestC] = d;
                total += count(g, limit - total);   // cộng dồn số lời giải tìm được ở nhánh này
                g[bestR][bestC] = 0;                // hoàn tác để thử số tiếp theo
            }
        }
        return total;
    }

    /** Kiểm tra số d có bị trùng ở hàng r, cột c, hoặc khối 3×3 chứa (r, c) không (br = r / 3 * 3, bc = c / 3 * 3). */
    private static boolean canPlace(int[][] g, int r, int c, int d) {
        // Kiểm tra trùng trên cùng hàng r hoặc cùng cột c
        for (int i = 0; i < N; i++) {
            if (g[r][i] == d || g[i][c] == d) return false;
        }
        // Tìm góc trên-trái (br, bc) của khối 3x3 chứa ô (r, c), ví dụ r=4 -> 4/3*3 = 3
        int br = r / 3 * 3, bc = c / 3 * 3;
        // Kiểm tra trùng trong cả 9 ô của khối 3x3 đó
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 3; j++)
                if (g[br + i][bc + j] == d) return false;
        return true;                                // không trùng ở đâu cả -> đặt được!
    }
}
