package com.tetviet.minigame.oanquan;

import java.util.*;

/**
 * Authentic Vietnamese Ô Ăn Quan (Mandarin Square Capturing) Engine!
 * Board layout (12 cells, counter-clockwise indices 0..11):
 *   Top row (Player 1 / Bot):   [0: Quan Trái]  [11] [10] [9] [8] [7]  [6: Quan Phải]
 *   Bottom row (Player 0):                       [1]  [2] [3] [4] [5]
 *
 * - Each regular cell starts with 5 Dân (1 pt each).
 * - Each Quan cell (0 and 6) starts with 1 Quan (10 pts) + 0 Dân.
 * - Picking a cell on your side + direction (+1 or -1) sows stones, continues sowing if next cell is non-empty (non-Quan),
 *   and captures (including multi-capture Ăn Liên Hoàn!) when landing before an empty cell followed by a non-empty cell!
 * - If all 5 cells on a player's side are empty at start of turn, automatically redistributes 5 stones (Rải quân).
 * - Game ends when BOTH Quan cells (0 & 6) are empty. Remaining stones on each side belong to that side's owner!
 */
public class OAnQuanEngine {
    public int[] dan = new int[12];
    public boolean[] hasQuan = new boolean[12]; // true at 0 and 6 initially
    public int[] score = new int[2];
    public int currentTurn = 0; // 0 = bottom player, 1 = top player/bot
    public boolean finished = false;
    public int winner = -1; // 0, 1, or 2 (draw)
    public int lastHighlightCell = -1;
    public int lastEatenPoints = 0;
    public List<Integer> lastTrail = new ArrayList<>();
    public String statusMessage = "";

    public OAnQuanEngine() {
        reset("Người chơi", "Bot Dân Làng");
    }

    public OAnQuanEngine copy() {
        OAnQuanEngine c = new OAnQuanEngine();
        System.arraycopy(this.dan, 0, c.dan, 0, 12);
        System.arraycopy(this.hasQuan, 0, c.hasQuan, 0, 12);
        System.arraycopy(this.score, 0, c.score, 0, 2);
        c.currentTurn = this.currentTurn;
        c.finished = this.finished;
        c.winner = this.winner;
        return c;
    }

    public void reset(String name0, String name1) {
        Arrays.fill(dan, 0);
        Arrays.fill(hasQuan, false);
        for (int i = 1; i <= 5; i++) dan[i] = 5;
        for (int i = 7; i <= 11; i++) dan[i] = 5;
        hasQuan[0] = true;
        hasQuan[6] = true;
        score[0] = 0;
        score[1] = 0;
        currentTurn = 0;
        finished = false;
        winner = -1;
        lastHighlightCell = -1;
        lastEatenPoints = 0;
        lastTrail.clear();
        statusMessage = "Bắt đầu Ô Ăn Quan! Lượt của " + name0 + " (chọn 1 ô dưới rồi bấm Rải Trái / Rải Phải).";
    }

    public boolean isQuanCell(int idx) {
        return idx == 0 || idx == 6;
    }

    public boolean isCellEmpty(int idx) {
        return dan[idx] == 0 && !hasQuan[idx];
    }

    public int cellValue(int idx) {
        return dan[idx] + (hasQuan[idx] ? 10 : 0);
    }

    public boolean isOwnCell(int player, int idx) {
        return player == 0 ? (idx >= 1 && idx <= 5) : (idx >= 7 && idx <= 11);
    }

    /**
     * Execute move for `player` from `cell` in direction `dir` (+1 or -1).
     * Returns true if legal and executed.
     */
    public boolean makeMove(int player, int cell, int dir, String[] names) {
        if (finished || player != currentTurn) return false;
        if (!isOwnCell(player, cell) || dan[cell] <= 0) {
            statusMessage = "Hãy chọn 1 ô bên mình còn quân để rải!";
            return false;
        }
        int step = dir >= 0 ? 1 : -1;
        int stones = dan[cell];
        dan[cell] = 0;
        int pos = cell;
        int eatenTotal = 0;
        int eatCombo = 0;
        lastTrail.clear();
        lastTrail.add(cell);

        int safety = 0;
        while (safety++ < 120) {
            // Sow held stones one by one
            while (stones > 0) {
                pos = (pos + step + 12) % 12;
                dan[pos]++;
                stones--;
                if (lastTrail.size() < 48) lastTrail.add(pos);
            }

            int next = (pos + step + 12) % 12;
            // Case 1: Next cell is a Quan cell -> stop!
            if (isQuanCell(next)) {
                lastHighlightCell = pos;
                break;
            }
            // Case 2: Next cell has stones -> pick up and continue sowing!
            if (!isCellEmpty(next)) {
                stones = dan[next];
                dan[next] = 0;
                pos = next;
                if (lastTrail.size() < 48) lastTrail.add(pos);
                continue;
            }
            // Case 3: Next cell is EMPTY -> check for Capture (and Chain Capture Ăn Liên Hoàn)!
            int scanEmpty = next;
            while (isCellEmpty(scanEmpty)) {
                int target = (scanEmpty + step + 12) % 12;
                if (isCellEmpty(target)) {
                    // Two consecutive empties -> stop!
                    break;
                }
                int pts = cellValue(target);
                dan[target] = 0;
                hasQuan[target] = false;
                score[player] += pts;
                eatenTotal += pts;
                eatCombo++;
                lastHighlightCell = target;
                if (lastTrail.size() < 56) lastTrail.add(100 + target);

                scanEmpty = (target + step + 12) % 12;
            }
            break;
        }

        lastEatenPoints = eatenTotal;
        String dirLabel = (player == 0 ? (step > 0 ? "Phải" : "Trái") : (step > 0 ? "Trái" : "Phải"));
        if (eatenTotal > 0) {
            statusMessage = names[player] + " rải sang " + dirLabel + " -> ĂN +" + eatenTotal + " điểm"
                    + (eatCombo > 1 ? " (ĂN LIÊN HOÀN x" + eatCombo + "!)" : "!");
        } else {
            statusMessage = names[player] + " rải ô " + cell + " sang " + dirLabel + ".";
        }

        // Check end condition: both Quan cells empty!
        if (isCellEmpty(0) && isCellEmpty(6)) {
            finishGame(names);
            return true;
        }

        // Switch turn & auto-refill (Rải lại 5 quân) if next player's side is empty
        currentTurn = 1 - currentTurn;
        ensureSideHasStones(currentTurn, names);
        return true;
    }

    private void ensureSideHasStones(int player, String[] names) {
        int start = player == 0 ? 1 : 7;
        int sum = 0;
        for (int i = start; i < start + 5; i++) sum += dan[i];
        if (sum > 0) return;

        // Redistribute 5 stones (Rải quân)
        int available = Math.min(5, score[player]);
        score[player] -= available;
        int borrow = 5 - available;
        if (borrow > 0) {
            score[player] -= borrow; // Debt tracked cleanly in score
        }
        for (int i = start; i < start + 5; i++) dan[i] = 1;
        statusMessage += " (" + names[player] + " hết quân -> tự động rải lại 5 ô!)";
    }

    private void finishGame(String[] names) {
        for (int i = 1; i <= 5; i++) { score[0] += dan[i]; dan[i] = 0; }
        for (int i = 7; i <= 11; i++) { score[1] += dan[i]; dan[i] = 0; }
        finished = true;
        if (score[0] > score[1]) {
            winner = 0;
            statusMessage = "Hết ván! " + names[0] + " THẮNG (" + score[0] + " - " + score[1] + ")!";
        } else if (score[1] > score[0]) {
            winner = 1;
            statusMessage = "Hết ván! " + names[1] + " THẮNG (" + score[1] + " - " + score[0] + ")!";
        } else {
            winner = 2;
            statusMessage = "Hết ván! HÒA NHAU (" + score[0] + " - " + score[1] + ")!";
        }
    }

    /** Smart Bot AI chooses the move maximizing immediate gain (and avoiding handing over Quan). */
    public boolean performBotMove(String[] names, Random random) {
        if (finished || currentTurn != 1) return false;
        int bestCell = -1;
        int bestDir = 1;
        int bestEval = Integer.MIN_VALUE;

        for (int cell = 7; cell <= 11; cell++) {
            if (dan[cell] <= 0) continue;
            for (int dir : new int[]{-1, 1}) {
                OAnQuanEngine sim = this.copy();
                int before = sim.score[1];
                sim.makeMove(1, cell, dir, names);
                int gain = sim.score[1] - before;
                // Lookahead 1 ply: check max opponent reply gain
                int oppBest = 0;
                if (!sim.finished) {
                    for (int oc = 1; oc <= 5; oc++) {
                        if (sim.dan[oc] <= 0) continue;
                        for (int od : new int[]{-1, 1}) {
                            OAnQuanEngine sim2 = sim.copy();
                            int ob = sim2.score[0];
                            sim2.makeMove(0, oc, od, names);
                            oppBest = Math.max(oppBest, sim2.score[0] - ob);
                        }
                    }
                }
                int eval = gain * 3 - oppBest * 2 + random.nextInt(2);
                if (eval > bestEval) {
                    bestEval = eval;
                    bestCell = cell;
                    bestDir = dir;
                }
            }
        }
        if (bestCell >= 0) {
            return makeMove(1, bestCell, bestDir, names);
        }
        return false;
    }
}
