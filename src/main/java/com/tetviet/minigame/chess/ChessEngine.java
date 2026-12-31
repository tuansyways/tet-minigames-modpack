package com.tetviet.minigame.chess;

import java.util.*;

/**
 * Complete 8x8 International Chess engine with:
 * - All standard legal moves, check validation, castling (O-O / O-O-O), en passant, pawn promotion to Queen
 * - Check / Checkmate / Stalemate / Draw detection
 * - Fast Depth-2 Alpha-Beta AI Bot!
 *
 * Piece codes: +1..+6 = White (King, Queen, Rook, Bishop, Knight, Pawn), -1..-6 = Black, 0 = Empty.
 * Row 0 = Black back rank (top), Row 7 = White back rank (bottom).
 */
public class ChessEngine {
    public static final int KING = 1, QUEEN = 2, ROOK = 3, BISHOP = 4, KNIGHT = 5, PAWN = 6;

    public int[][] board = new int[8][8];
    public int currentTurn = 0; // 0 = White, 1 = Black
    public boolean[] castleRights = {true, true, true, true}; // WK, WQ, BK, BQ
    public int epRow = -1, epCol = -1;
    public int halfMoves = 0;

    public boolean inCheck = false;
    public boolean finished = false;
    public int winner = -1; // 0=White, 1=Black, 2=Draw

    public int lastFromR = -1, lastFromC = -1, lastToR = -1, lastToC = -1;
    public int lastMovedPiece = 0, lastCapturedPiece = 0;
    public boolean lastWasPromotion = false, lastWasCastle = false;
    public String statusMessage = "";

    public ChessEngine() {
        reset("Trắng", "Bot Đen");
    }

    public ChessEngine copy() {
        ChessEngine c = new ChessEngine();
        for (int r = 0; r < 8; r++) System.arraycopy(this.board[r], 0, c.board[r], 0, 8);
        c.currentTurn = this.currentTurn;
        System.arraycopy(this.castleRights, 0, c.castleRights, 0, 4);
        c.epRow = this.epRow;
        c.epCol = this.epCol;
        c.halfMoves = this.halfMoves;
        c.inCheck = this.inCheck;
        c.finished = this.finished;
        c.winner = this.winner;
        return c;
    }

    public void reset(String whiteName, String blackName) {
        for (int r = 0; r < 8; r++) Arrays.fill(board[r], 0);
        int[] back = {ROOK, KNIGHT, BISHOP, QUEEN, KING, BISHOP, KNIGHT, ROOK};
        for (int col = 0; col < 8; col++) {
            board[0][col] = -back[col];
            board[1][col] = -PAWN;
            board[6][col] = PAWN;
            board[7][col] = back[col];
        }
        currentTurn = 0;
        castleRights = new boolean[]{true, true, true, true};
        epRow = -1; epCol = -1;
        halfMoves = 0;
        inCheck = false;
        finished = false;
        winner = -1;
        lastFromR = lastFromC = lastToR = lastToC = -1;
        lastMovedPiece = lastCapturedPiece = 0;
        lastWasPromotion = lastWasCastle = false;
        statusMessage = "Bắt đầu ván Cờ Vua! Lượt " + whiteName + " (Quân Trắng đi trước).";
    }

    public static int sideOf(int piece) {
        return piece > 0 ? 0 : (piece < 0 ? 1 : -1);
    }

    public static String pieceNameVi(int piece) {
        String side = piece > 0 ? "Trắng" : "Đen";
        return switch (Math.abs(piece)) {
            case KING -> "Vua " + side;
            case QUEEN -> "Hậu " + side;
            case ROOK -> "Xe " + side;
            case BISHOP -> "Tượng " + side;
            case KNIGHT -> "Mã " + side;
            case PAWN -> "Tốt " + side;
            default -> "";
        };
    }

    public List<int[]> getLegalMovesForSquare(int r, int c) {
        List<int[]> res = new ArrayList<>();
        if (r < 0 || r >= 8 || c < 0 || c >= 8) return res;
        int p = board[r][c];
        if (p == 0 || sideOf(p) != currentTurn) return res;
        for (int[] mv : generatePseudoMoves(r, c, currentTurn)) {
            ChessEngine sim = this.copy();
            sim.applyRawMove(mv[0], mv[1], mv[2], mv[3]);
            if (!sim.isKingAttacked(currentTurn)) {
                res.add(mv);
            }
        }
        return res;
    }

    public List<int[]> getAllLegalMoves(int side) {
        List<int[]> all = new ArrayList<>();
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (sideOf(board[r][c]) == side) {
                    for (int[] mv : generatePseudoMoves(r, c, side)) {
                        ChessEngine sim = this.copy();
                        sim.applyRawMove(mv[0], mv[1], mv[2], mv[3]);
                        if (!sim.isKingAttacked(side)) all.add(mv);
                    }
                }
            }
        }
        return all;
    }

    private List<int[]> generatePseudoMoves(int r, int c, int side) {
        List<int[]> out = new ArrayList<>();
        int p = board[r][c];
        int type = Math.abs(p);

        switch (type) {
            case PAWN -> {
                int dir = side == 0 ? -1 : 1;
                int startRow = side == 0 ? 6 : 1;
                int nr = r + dir;
                if (inBounds(nr, c) && board[nr][c] == 0) {
                    out.add(new int[]{r, c, nr, c});
                    int nr2 = r + dir * 2;
                    if (r == startRow && board[nr2][c] == 0) {
                        out.add(new int[]{r, c, nr2, c});
                    }
                }
                for (int dc : new int[]{-1, 1}) {
                    int nc = c + dc;
                    if (!inBounds(nr, nc)) continue;
                    if (board[nr][nc] != 0 && sideOf(board[nr][nc]) != side) {
                        out.add(new int[]{r, c, nr, nc});
                    } else if (nr == epRow && nc == epCol) {
                        out.add(new int[]{r, c, nr, nc});
                    }
                }
            }
            case KNIGHT -> {
                int[][] jumps = {{-2,-1},{-2,1},{-1,-2},{-1,2},{1,-2},{1,2},{2,-1},{2,1}};
                for (int[] j : jumps) {
                    int nr = r + j[0], nc = c + j[1];
                    if (inBounds(nr, nc) && sideOf(board[nr][nc]) != side) out.add(new int[]{r, c, nr, nc});
                }
            }
            case BISHOP -> addSliding(out, r, c, side, new int[][]{{-1,-1},{-1,1},{1,-1},{1,1}});
            case ROOK -> addSliding(out, r, c, side, new int[][]{{-1,0},{1,0},{0,-1},{0,1}});
            case QUEEN -> addSliding(out, r, c, side, new int[][]{{-1,-1},{-1,1},{1,-1},{1,1},{-1,0},{1,0},{0,-1},{0,1}});
            case KING -> {
                for (int dr = -1; dr <= 1; dr++) {
                    for (int dc = -1; dc <= 1; dc++) {
                        if (dr == 0 && dc == 0) continue;
                        int nr = r + dr, nc = c + dc;
                        if (inBounds(nr, nc) && sideOf(board[nr][nc]) != side) out.add(new int[]{r, c, nr, nc});
                    }
                }
                // Castling!
                int homeRow = side == 0 ? 7 : 0;
                int kIdx = side == 0 ? 0 : 2;
                int qIdx = side == 0 ? 1 : 3;
                if (r == homeRow && c == 4 && !isSquareAttacked(homeRow, 4, 1 - side)) {
                    if (castleRights[kIdx] && board[homeRow][5] == 0 && board[homeRow][6] == 0
                            && board[homeRow][7] == (side == 0 ? ROOK : -ROOK)
                            && !isSquareAttacked(homeRow, 5, 1 - side) && !isSquareAttacked(homeRow, 6, 1 - side)) {
                        out.add(new int[]{homeRow, 4, homeRow, 6});
                    }
                    if (castleRights[qIdx] && board[homeRow][3] == 0 && board[homeRow][2] == 0 && board[homeRow][1] == 0
                            && board[homeRow][0] == (side == 0 ? ROOK : -ROOK)
                            && !isSquareAttacked(homeRow, 3, 1 - side) && !isSquareAttacked(homeRow, 2, 1 - side)) {
                        out.add(new int[]{homeRow, 4, homeRow, 2});
                    }
                }
            }
        }
        return out;
    }

    private void addSliding(List<int[]> out, int r, int c, int side, int[][] dirs) {
        for (int[] d : dirs) {
            int nr = r + d[0], nc = c + d[1];
            while (inBounds(nr, nc)) {
                int target = board[nr][nc];
                if (target == 0) {
                    out.add(new int[]{r, c, nr, nc});
                } else {
                    if (sideOf(target) != side) out.add(new int[]{r, c, nr, nc});
                    break;
                }
                nr += d[0]; nc += d[1];
            }
        }
    }

    public boolean isKingAttacked(int side) {
        int kingVal = side == 0 ? KING : -KING;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (board[r][c] == kingVal) return isSquareAttacked(r, c, 1 - side);
            }
        }
        return true;
    }

    public boolean isSquareAttacked(int tr, int tc, int bySide) {
        // Pawn attacks
        int pDir = bySide == 0 ? 1 : -1; // Look backward from target to attacker pawn
        int enemyPawn = bySide == 0 ? PAWN : -PAWN;
        for (int dc : new int[]{-1, 1}) {
            int pr = tr + pDir, pc = tc + dc;
            if (inBounds(pr, pc) && board[pr][pc] == enemyPawn) return true;
        }
        // Knight attacks
        int enemyKnight = bySide == 0 ? KNIGHT : -KNIGHT;
        for (int[] j : new int[][]{{-2,-1},{-2,1},{-1,-2},{-1,2},{1,-2},{1,2},{2,-1},{2,1}}) {
            int nr = tr + j[0], nc = tc + j[1];
            if (inBounds(nr, nc) && board[nr][nc] == enemyKnight) return true;
        }
        // King attacks
        int enemyKing = bySide == 0 ? KING : -KING;
        for (int dr = -1; dr <= 1; dr++) {
            for (int dc = -1; dc <= 1; dc++) {
                if (dr == 0 && dc == 0) continue;
                int nr = tr + dr, nc = tc + dc;
                if (inBounds(nr, nc) && board[nr][nc] == enemyKing) return true;
            }
        }
        // Rook / Queen orthogonal rays
        int eRook = bySide == 0 ? ROOK : -ROOK;
        int eQueen = bySide == 0 ? QUEEN : -QUEEN;
        for (int[] d : new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) {
            int nr = tr + d[0], nc = tc + d[1];
            while (inBounds(nr, nc)) {
                int p = board[nr][nc];
                if (p != 0) {
                    if (p == eRook || p == eQueen) return true;
                    break;
                }
                nr += d[0]; nc += d[1];
            }
        }
        // Bishop / Queen diagonal rays
        int eBishop = bySide == 0 ? BISHOP : -BISHOP;
        for (int[] d : new int[][]{{-1,-1},{-1,1},{1,-1},{1,1}}) {
            int nr = tr + d[0], nc = tc + d[1];
            while (inBounds(nr, nc)) {
                int p = board[nr][nc];
                if (p != 0) {
                    if (p == eBishop || p == eQueen) return true;
                    break;
                }
                nr += d[0]; nc += d[1];
            }
        }
        return false;
    }

    private void applyRawMove(int fr, int fc, int tr, int tc) {
        int piece = board[fr][fc];
        int side = sideOf(piece);
        int type = Math.abs(piece);
        int captured = board[tr][tc];
        boolean promo = false, castle = false;

        // En passant capture
        if (type == PAWN && tr == epRow && tc == epCol && captured == 0) {
            int capR = side == 0 ? tr + 1 : tr - 1;
            captured = board[capR][tc];
            board[capR][tc] = 0;
        }

        board[tr][tc] = piece;
        board[fr][fc] = 0;

        // Castling rook shift
        if (type == KING && Math.abs(tc - fc) == 2) {
            castle = true;
            if (tc == 6) { board[tr][5] = board[tr][7]; board[tr][7] = 0; }
            else if (tc == 2) { board[tr][3] = board[tr][0]; board[tr][0] = 0; }
        }

        // Promotion -> auto Queen!
        if (type == PAWN && (tr == 0 || tr == 7)) {
            board[tr][tc] = side == 0 ? QUEEN : -QUEEN;
            promo = true;
        }

        // Update castling rights
        if (type == KING) {
            if (side == 0) { castleRights[0] = false; castleRights[1] = false; }
            else { castleRights[2] = false; castleRights[3] = false; }
        }
        if ((fr == 7 && fc == 7) || (tr == 7 && tc == 7)) castleRights[0] = false;
        if ((fr == 7 && fc == 0) || (tr == 7 && tc == 0)) castleRights[1] = false;
        if ((fr == 0 && fc == 7) || (tr == 0 && tc == 7)) castleRights[2] = false;
        if ((fr == 0 && fc == 0) || (tr == 0 && tc == 0)) castleRights[3] = false;

        // Update en passant square
        if (type == PAWN && Math.abs(tr - fr) == 2) {
            epRow = (fr + tr) / 2;
            epCol = fc;
        } else {
            epRow = -1; epCol = -1;
        }

        if (type == PAWN || captured != 0) halfMoves = 0;
        else halfMoves++;

        lastFromR = fr; lastFromC = fc; lastToR = tr; lastToC = tc;
        lastMovedPiece = board[tr][tc];
        lastCapturedPiece = captured;
        lastWasPromotion = promo;
        lastWasCastle = castle;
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
        inCheck = isKingAttacked(currentTurn);

        List<int[]> nextMoves = getAllLegalMoves(currentTurn);
        if (nextMoves.isEmpty()) {
            finished = true;
            if (inCheck) {
                winner = side;
                statusMessage = "CHIẾU BÍ!! " + names[side] + " chiến thắng ván Cờ Vua!";
            } else {
                winner = 2;
                statusMessage = "HÒA CỜ (Hết nước đi - Pat)!";
            }
        } else if (halfMoves >= 100 || isInsufficientMaterial()) {
            finished = true;
            winner = 2;
            statusMessage = "HÒA CỜ (Không đủ lực lượng / 50 nước)!";
        } else {
            String extra = lastWasPromotion ? " -> PHONG HẬU!" : (lastWasCastle ? " (Nhập thành!)" : "");
            if (inCheck) {
                statusMessage = "CHIẾU VUA! " + names[side] + " đi " + pieceNameVi(lastMovedPiece) + extra;
            } else if (lastCapturedPiece != 0) {
                statusMessage = names[side] + " ăn " + pieceNameVi(lastCapturedPiece) + "!" + extra;
            } else {
                statusMessage = names[side] + " đi " + pieceNameVi(lastMovedPiece) + extra + ". Tới lượt " + names[currentTurn] + ".";
            }
        }
        return true;
    }

    private boolean isInsufficientMaterial() {
        int count = 0;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                int t = Math.abs(board[r][c]);
                if (t == QUEEN || t == ROOK || t == PAWN) return false;
                if (t != 0) count++;
            }
        }
        return count <= 3;
    }

    private static boolean inBounds(int r, int c) {
        return r >= 0 && r < 8 && c >= 0 && c < 8;
    }

    // === FAST DEPTH-2 ALPHA-BETA AI BOT ===
    private static final int[] PIECE_VAL = {0, 20000, 900, 500, 330, 320, 100};

    private int evaluateForBlack() {
        int score = 0;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                int p = board[r][c];
                if (p == 0) continue;
                int t = Math.abs(p);
                int val = PIECE_VAL[t];
                // Center bonus & pawn advancement
                int centerBonus = (3 - Math.abs(3 - c)) * 5 + (3 - Math.abs(3 - r)) * 4;
                if (t == PAWN) val += (p < 0 ? r * 12 : (7 - r) * 12);
                else if (t != KING) val += centerBonus;
                score += (p < 0 ? val : -val);
            }
        }
        return score;
    }

    public boolean performBotMove(String[] names, Random random) {
        if (finished || currentTurn != 1) return false;
        List<int[]> moves = getAllLegalMoves(1);
        if (moves.isEmpty()) return false;
        Collections.shuffle(moves, random);

        int[] best = moves.get(0);
        int bestScore = Integer.MIN_VALUE;
        int alpha = -999999, beta = 999999;

        for (int[] mv : moves) {
            ChessEngine sim = this.copy();
            sim.applyRawMove(mv[0], mv[1], mv[2], mv[3]);
            int sc = minimax(sim, 1, alpha, beta, false) + random.nextInt(7);
            if (sc > bestScore) {
                bestScore = sc;
                best = mv;
            }
            alpha = Math.max(alpha, bestScore);
        }
        return makeMove(1, best[0], best[1], best[2], best[3], names);
    }

    private int minimax(ChessEngine pos, int depth, int alpha, int beta, boolean maxBlack) {
        int side = maxBlack ? 1 : 0;
        List<int[]> moves = pos.getAllLegalMoves(side);
        if (moves.isEmpty()) {
            if (pos.isKingAttacked(side)) return maxBlack ? -18000 - depth : 18000 + depth;
            return 0;
        }
        if (depth == 0) return pos.evaluateForBlack();

        if (maxBlack) {
            int val = -999999;
            for (int[] mv : moves) {
                ChessEngine next = pos.copy();
                next.applyRawMove(mv[0], mv[1], mv[2], mv[3]);
                val = Math.max(val, minimax(next, depth - 1, alpha, beta, false));
                alpha = Math.max(alpha, val);
                if (beta <= alpha) break;
            }
            return val;
        } else {
            int val = 999999;
            for (int[] mv : moves) {
                ChessEngine next = pos.copy();
                next.applyRawMove(mv[0], mv[1], mv[2], mv[3]);
                val = Math.min(val, minimax(next, depth - 1, alpha, beta, true));
                beta = Math.min(beta, val);
                if (beta <= alpha) break;
            }
            return val;
        }
    }
}
