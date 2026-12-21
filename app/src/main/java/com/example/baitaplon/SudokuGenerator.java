package com.example.baitaplon;

import java.util.Random;

/** Sinh một ván Sudoku 9x9 có đúng một lời giải, từ một hạt giống (cùng hạt giống cho cùng ván). */
public class SudokuGenerator {
    public static final int N = 9;

    /** Một ván: lời giải đầy đủ và đề bài (0 = ô trống). */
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
        Random rnd = new Random(seed);
        int[][] solution = new int[N][N];
        fill(solution, 0, rnd);

        int[][] givens = new int[N][N];
        for (int r = 0; r < N; r++) givens[r] = solution[r].clone();

        int[] order = new int[N * N];
        for (int i = 0; i < order.length; i++) order[i] = i;
        for (int i = order.length - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int t = order[i]; order[i] = order[j]; order[j] = t;
        }
        int removed = 0;
        for (int idx : order) {
            if (removed >= blanks) break;
            int r = idx / N, c = idx % N;
            int keep = givens[r][c];
            givens[r][c] = 0;
            if (countSolutions(givens, 2) == 1) removed++;
            else givens[r][c] = keep;
        }
        return new Puzzle(solution, givens);
    }

    /** Điền đầy bảng bằng quay lui với thứ tự chữ số ngẫu nhiên. */
    private static boolean fill(int[][] g, int pos, Random rnd) {
        if (pos == N * N) return true;
        int r = pos / N, c = pos % N;
        int[] digits = {1, 2, 3, 4, 5, 6, 7, 8, 9};
        for (int i = N - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int t = digits[i]; digits[i] = digits[j]; digits[j] = t;
        }
        for (int d : digits) {
            if (canPlace(g, r, c, d)) {
                g[r][c] = d;
                if (fill(g, pos + 1, rnd)) return true;
                g[r][c] = 0;
            }
        }
        return false;
    }

    /** Đếm số lời giải của bảng (dừng khi đạt limit). */
    private static int countSolutions(int[][] src, int limit) {
        int[][] g = new int[N][N];
        for (int r = 0; r < N; r++) g[r] = src[r].clone();
        return count(g, limit);
    }

    private static int count(int[][] g, int limit) {
        // Chọn ô trống có ít ứng viên nhất
        int bestR = -1, bestC = -1, bestCount = 10;
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                if (g[r][c] != 0) continue;
                int n = 0;
                for (int d = 1; d <= N; d++) if (canPlace(g, r, c, d)) n++;
                if (n < bestCount) { bestCount = n; bestR = r; bestC = c; }
            }
        }
        if (bestR < 0) return 1;
        if (bestCount == 0) return 0;
        int total = 0;
        for (int d = 1; d <= N && total < limit; d++) {
            if (canPlace(g, bestR, bestC, d)) {
                g[bestR][bestC] = d;
                total += count(g, limit - total);
                g[bestR][bestC] = 0;
            }
        }
        return total;
    }

    private static boolean canPlace(int[][] g, int r, int c, int d) {
        for (int i = 0; i < N; i++) {
            if (g[r][i] == d || g[i][c] == d) return false;
        }
        int br = r / 3 * 3, bc = c / 3 * 3;
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 3; j++)
                if (g[br + i][bc + j] == d) return false;
        return true;
    }
}
