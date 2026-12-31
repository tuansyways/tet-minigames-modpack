package com.tetviet.minigame.xiangqi;

import java.util.*;

/**
 * Complete Authentic Vietnamese Cờ Tướng (9x10 Xiangqi) Engine!
 * - 10 rows (0..9) x 9 cols (0..8). Row 0..4 = Black (Đen), Row 5..9 = Red (Đỏ, moves first!).
 * - Pieces: +1..+7 = Red (1=Tướng, 2=Sĩ, 3=Tượng, 4=Xe, 5=Mã, 6=Pháo, 7=Tốt), -1..-7 = Black.
 * - Full authentic rules: Palace bounds, River bounds for Elephant & Soldier, Elephant-eye blocking,
 *   Horse-leg blocking, Cannon screen-jumping capture, Flying General (Lộ Mặt Tướng) forbidden,
 *   full Check & Checkmate / Bí nước detection + Smart Depth-2 Alpha-Beta AI Bot!
 */
public class XiangqiEngine {
    public static final int GENERAL = 1, ADVISOR = 2, ELEPHANT = 3, CHARIOT = 4, HORSE = 5, CANNON = 6, SOLDIER = 7;

    public int[][] board = new int[10][9];
    public int currentTurn = 0; // 0 = Red (Đỏ), 1 = Black (Đen)
    public boolean inCheck = false;
    public boolean finished = false;
    public int winner = -1; // 0=Red, 1=Black

    public int lastFromR = -1, lastFromC = -1, lastToR = -1, lastToC = -1;
    public int lastMovedPiece = 0, lastCapturedPiece = 0;
    public String statusMessage = "";

    public XiangqiEngine() {
        reset("Đỏ", "Bot Cờ Tướng AI");
    }

    public XiangqiEngine copy() {
        XiangqiEngine c = new XiangqiEngine();
        for (int r = 0; r < 10; r++) System.arraycopy(this.board[r], 0, c.board[r], 0, 9);
        c.currentTurn = this.currentTurn;
        c.inCheck = this.inCheck;
        c.finished = this.finished;
        c.winner = this.winner;
        return c;
    }

    public void reset(String redName, String blackName) {
        for (int r = 0; r < 10; r++) Arrays.fill(board[r], 0);
        int[] back = {CHARIOT, HORSE, ELEPHANT, ADVISOR, GENERAL, ADVISOR, ELEPHANT, HORSE, CHARIOT};
        for (int c = 0; c < 9; c++) {
            board[0][c] = -back[c];
            board[9][c] = back[c];
        }
        board[2][1] = -CANNON; board[2][7] = -CANNON;
        board[7][1] = CANNON;  board[7][7] = CANNON;
        for (int c = 0; c < 9; c += 2) {
            board[3][c] = -SOLDIER;
            board[6][c] = SOLDIER;
        }
        currentTurn = 0;
        inCheck = false;
        finished = false;
        winner = -1;
        lastFromR = lastFromC = lastToR = lastToC = -1;
        lastMovedPiece = lastCapturedPiece = 0;
        statusMessage = "Khai cuộc Cờ Tướng! Lượt " + redName + " (Quân Đỏ đi trước).";
    }

    public static int sideOf(int p) {
        return p > 0 ? 0 : (p < 0 ? 1 : -1);
    }

    public static String pieceNameVi(int piece) {
        String side = piece > 0 ? "Đỏ" : "Đen";
        return switch (Math.abs(piece)) {
            case GENERAL -> "Tướng " + side;
            case ADVISOR -> "Sĩ " + side;
            case ELEPHANT -> "Tượng " + side;
            case CHARIOT -> "Xe " + side;
            case HORSE -> "Mã " + side;
            case CANNON -> "Pháo " + side;
            case SOLDIER -> "Tốt " + side;
            default -> "";
        };
    }

    private static boolean inBounds(int r, int c) {
        return r >= 0 && r < 10 && c >= 0 && c < 9;
    }

    private static boolean inPalace(int r, int c, int side) {
        if (c < 3 || c > 5) return false;
        return side == 0 ? (r >= 7 && r <= 9) : (r >= 0 && r <= 2);
    }

    public List<int[]> getLegalMovesForSquare(int r, int c) {
        List<int[]> res = new ArrayList<>();
        if (!inBounds(r, c)) return res;
        int p = board[r][c];
        if (p == 0 || sideOf(p) != currentTurn) return res;
        for (int[] mv : generatePseudoMoves(r, c, currentTurn)) {
            XiangqiEngine sim = this.copy();
            sim.applyRawMove(mv[0], mv[1], mv[2], mv[3]);
            if (!sim.isGeneralThreatened(currentTurn)) res.add(mv);
        }
        return res;
    }

    public List<int[]> getAllLegalMoves(int side) {
        List<int[]> all = new ArrayList<>();
        for (int r = 0; r < 10; r++) {
            for (int c = 0; c < 9; c++) {
                if (sideOf(board[r][c]) == side) {
                    for (int[] mv : generatePseudoMoves(r, c, side)) {
                        XiangqiEngine sim = this.copy();
                        sim.applyRawMove(mv[0], mv[1], mv[2], mv[3]);
                        if (!sim.isGeneralThreatened(side)) all.add(mv);
                    }
                }
            }
        }
        return all;
    }

    private List<int[]> generatePseudoMoves(int r, int c, int side) {
        List<int[]> out = new ArrayList<>();
        int type = Math.abs(board[r][c]);
        switch (type) {
            case GENERAL -> {
                for (int[] d : new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) {
                    int nr = r + d[0], nc = c + d[1];
                    if (inPalace(nr, nc, side) && sideOf(board[nr][nc]) != side) out.add(new int[]{r, c, nr, nc});
                }
            }
            case ADVISOR -> {
                for (int[] d : new int[][]{{-1,-1},{-1,1},{1,-1},{1,1}}) {
                    int nr = r + d[0], nc = c + d[1];
                    if (inPalace(nr, nc, side) && sideOf(board[nr][nc]) != side) out.add(new int[]{r, c, nr, nc});
                }
            }
            case ELEPHANT -> {
                for (int[] d : new int[][]{{-2,-2},{-2,2},{2,-2},{2,2}}) {
                    int nr = r + d[0], nc = c + d[1];
                    int eyeR = r + d[0] / 2, eyeC = c + d[1] / 2;
                    boolean ownRiver = side == 0 ? (nr >= 5) : (nr <= 4);
                    if (inBounds(nr, nc) && ownRiver && board[eyeR][eyeC] == 0 && sideOf(board[nr][nc]) != side) {
                        out.add(new int[]{r, c, nr, nc});
                    }
                }
            }
            case CHARIOT -> {
                for (int[] d : new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) {
                    int nr = r + d[0], nc = c + d[1];
                    while (inBounds(nr, nc)) {
                        int t = board[nr][nc];
                        if (t == 0) out.add(new int[]{r, c, nr, nc});
                        else {
                            if (sideOf(t) != side) out.add(new int[]{r, c, nr, nc});
                            break;
                        }
                        nr += d[0]; nc += d[1];
                    }
                }
            }
            case HORSE -> {
                int[][] moves = {{-2,-1,-1,0},{-2,1,-1,0},{2,-1,1,0},{2,1,1,0},{-1,-2,0,-1},{1,-2,0,-1},{-1,2,0,1},{1,2,0,1}};
                for (int[] m : moves) {
                    int nr = r + m[0], nc = c + m[1];
                    int legR = r + m[2], legC = c + m[3];
                    if (inBounds(nr, nc) && board[legR][legC] == 0 && sideOf(board[nr][nc]) != side) {
                        out.add(new int[]{r, c, nr, nc});
                    }
                }
            }
            case CANNON -> {
                for (int[] d : new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) {
                    int nr = r + d[0], nc = c + d[1];
                    boolean jumped = false;
                    while (inBounds(nr, nc)) {
                        int t = board[nr][nc];
                        if (!jumped) {
                            if (t == 0) out.add(new int[]{r, c, nr, nc});
                            else jumped = true; // Found screen piece (ngòi pháo)
                        } else {
                            if (t != 0) {
                                if (sideOf(t) != side) out.add(new int[]{r, c, nr, nc});
                                break;
                            }
                        }
                        nr += d[0]; nc += d[1];
                    }
                }
            }
            case SOLDIER -> {
                int forward = side == 0 ? -1 : 1;
                boolean crossed = side == 0 ? (r <= 4) : (r >= 5);
                if (inBounds(r + forward, c) && sideOf(board[r + forward][c]) != side) {
                    out.add(new int[]{r, c, r + forward, c});
                }
                if (crossed) {
                    for (int dc : new int[]{-1, 1}) {
                        if (inBounds(r, c + dc) && sideOf(board[r][c + dc]) != side) {
                            out.add(new int[]{r, c, r, c + dc});
                        }
                    }
                }
            }
        }
        return out;
    }

    /** True if `side`'s General is in check OR the two Generals face each other directly (Lộ Mặt Tướng)! */
    public boolean isGeneralThreatened(int side) {
        int myGen = side == 0 ? GENERAL : -GENERAL;
        int enemyGen = -myGen;
        int gr = -1, gc = -1, egr = -1, egc = -1;
        for (int r = 0; r < 10; r++) {
            for (int c = 3; c <= 5; c++) {
                if (board[r][c] == myGen) { gr = r; gc = c; }
                else if (board[r][c] == enemyGen) { egr = r; egc = c; }
            }
        }
        if (gr < 0) return true;

        // 1. Flying General check (Lộ Mặt Tướng)
        if (egr >= 0 && gc == egc) {
            boolean blocked = false;
            int minR = Math.min(gr, egr), maxR = Math.max(gr, egr);
            for (int r = minR + 1; r < maxR; r++) {
                if (board[r][gc] != 0) { blocked = true; break; }
            }
            if (!blocked) return true;
        }

        // 2. Orthogonal rays: Enemy Chariot (0 blockers) or Enemy Cannon (1 blocker)
        int enemySide = 1 - side;
        int eChariot = enemySide == 0 ? CHARIOT : -CHARIOT;
        int eCannon = enemySide == 0 ? CANNON : -CANNON;
        for (int[] d : new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) {
            int nr = gr + d[0], nc = gc + d[1];
            int blockers = 0;
            while (inBounds(nr, nc)) {
                int p = board[nr][nc];
                if (p != 0) {
                    if (blockers == 0 && p == eChariot) return true;
                    if (blockers == 1 && p == eCannon) return true;
                    blockers++;
                    if (blockers >= 2) break;
                }
                nr += d[0]; nc += d[1];
            }
        }

        // 3. Enemy Horse attacks (remember leg is adjacent to the horse, NOT the general!)
        int eHorse = enemySide == 0 ? HORSE : -HORSE;
        int[][] hCheck = {{-2,-1,-1,-1},{-2,1,-1,1},{2,-1,1,-1},{2,1,1,1},{-1,-2,-1,-1},{1,-2,1,-1},{-1,2,-1,1},{1,2,1,1}};
        for (int[] hc : hCheck) {
            int hr = gr + hc[0], hcCol = gc + hc[1];
            int legR = gr + hc[2], legC = gc + hc[3];
            if (inBounds(hr, hcCol) && board[hr][hcCol] == eHorse && board[legR][legC] == 0) return true;
        }

        // 4. Enemy Soldier attacks
        int eSoldier = enemySide == 0 ? SOLDIER : -SOLDIER;
        int fromDir = side == 0 ? -1 : 1; // Enemy soldier comes from enemy side
        if (inBounds(gr + fromDir, gc) && board[gr + fromDir][gc] == eSoldier) return true;
        if (inBounds(gr, gc - 1) && board[gr][gc - 1] == eSoldier) return true;
        if (inBounds(gr, gc + 1) && board[gr][gc + 1] == eSoldier) return true;

        return false;
    }

    private void applyRawMove(int fr, int fc, int tr, int tc) {
        int piece = board[fr][fc];
        int cap = board[tr][tc];
        board[tr][tc] = piece;
        board[fr][fc] = 0;
        lastFromR = fr; lastFromC = fc; lastToR = tr; lastToC = tc;
        lastMovedPiece = piece;
        lastCapturedPiece = cap;
    }

    public boolean makeMove(int side, int fr, int fc, int tr, int tc, String[] names) {
        if (finished || side != currentTurn) return false;
        List<int[]> legal = getLegalMovesForSquare(fr, fc);
        boolean ok = false;
        for (int[] mv : legal) {
            if (mv[2] == tr && mv[3] == tc) { ok = true; break; }
        }
        if (!ok) return false;

        applyRawMove(fr, fc, tr, tc);
        currentTurn = 1 - currentTurn;
        inCheck = isGeneralThreatened(currentTurn);

        List<int[]> nextMoves = getAllLegalMoves(currentTurn);
        if (nextMoves.isEmpty()) {
            finished = true;
            winner = side;
            statusMessage = (inCheck ? "CHIẾU BÍ!! " : "BÍ NƯỚC!! ") + names[side] + " chiến thắng ván Cờ Tướng!";
        } else if (inCheck) {
            statusMessage = "CHIẾU TƯỚNG!! " + names[side] + " đi " + pieceNameVi(lastMovedPiece) + "!";
        } else if (lastCapturedPiece != 0) {
            statusMessage = names[side] + " ăn " + pieceNameVi(lastCapturedPiece) + "! Tới lượt " + names[currentTurn] + ".";
        } else {
            statusMessage = names[side] + " đi " + pieceNameVi(lastMovedPiece) + ". Tới lượt " + names[currentTurn] + ".";
        }
        return true;
    }

    // === FAST DEPTH-2 ALPHA-BETA AI BOT FOR XIANGQI ===
    private static final int[] PIECE_VAL = {0, 20000, 200, 200, 900, 400, 450, 100};

    private int evaluateForBlack() {
        int score = 0;
        for (int r = 0; r < 10; r++) {
            for (int c = 0; c < 9; c++) {
                int p = board[r][c];
                if (p == 0) continue;
                int t = Math.abs(p);
                int val = PIECE_VAL[t];
                if (t == SOLDIER) {
                    boolean crossed = p < 0 ? (r >= 5) : (r <= 4);
                    if (crossed) val += 110 + (4 - Math.abs(4 - c)) * 12;
                } else if (t == CANNON || t == HORSE) {
                    val += (4 - Math.abs(4 - c)) * 8;
                } else if (t == CHARIOT) {
                    val += (p < 0 ? r * 6 : (9 - r) * 6);
                }
                score += (p < 0 ? val : -val);
            }
        }
        return score;
    }

    public boolean performBotMove(String[] names, Random random) {
        if (finished || currentTurn != 1) return false;
        List<int[]> moves = getAllLegalMoves(1);
        if (moves.isEmpty()) return false;
        // Order captures first for fast alpha-beta pruning!
        moves.sort((a, b) -> Integer.compare(Math.abs(board[b[2]][b[3]]), Math.abs(board[a[2]][a[3]])));

        int[] best = moves.get(0);
        int bestScore = Integer.MIN_VALUE;
        int alpha = -999999, beta = 999999;

        for (int[] mv : moves) {
            XiangqiEngine sim = this.copy();
            sim.applyRawMove(mv[0], mv[1], mv[2], mv[3]);
            int sc = minimax(sim, 1, alpha, beta, false) + random.nextInt(8);
            if (sc > bestScore) {
                bestScore = sc;
                best = mv;
            }
            alpha = Math.max(alpha, bestScore);
        }
        return makeMove(1, best[0], best[1], best[2], best[3], names);
    }

    private int minimax(XiangqiEngine pos, int depth, int alpha, int beta, boolean maxBlack) {
        int side = maxBlack ? 1 : 0;
        List<int[]> moves = pos.getAllLegalMoves(side);
        if (moves.isEmpty()) return maxBlack ? -18000 - depth : 18000 + depth;
        if (depth == 0) return pos.evaluateForBlack();

        if (maxBlack) {
            int val = -999999;
            for (int[] mv : moves) {
                XiangqiEngine next = pos.copy();
                next.applyRawMove(mv[0], mv[1], mv[2], mv[3]);
                val = Math.max(val, minimax(next, depth - 1, alpha, beta, false));
                alpha = Math.max(alpha, val);
                if (beta <= alpha) break;
            }
            return val;
        } else {
            int val = 999999;
            for (int[] mv : moves) {
                XiangqiEngine next = pos.copy();
                next.applyRawMove(mv[0], mv[1], mv[2], mv[3]);
                val = Math.min(val, minimax(next, depth - 1, alpha, beta, true));
                beta = Math.min(beta, val);
                if (beta <= alpha) break;
            }
            return val;
        }
    }
}
