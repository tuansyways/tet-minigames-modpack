package com.tetviet.minigame.uno;

import java.util.*;

/**
 * Full-featured UNO engine (108 cards, 2-4 players + AI Bots):
 * - Matching Color / Number / Action / Wild / Wild +4
 * - Official 2-player Reverse = Skip rule; 3-4 player Reverse flips direction
 * - Optional Draw Stacking (+2 on +2/+4, +4 on +4) — beloved Vietnamese house rule!
 * - Draw 1 playable card -> can play immediately OR pass turn
 * - Call "UNO!" (at 1-2 cards) & Catch forgotten UNO (+2 penalty!)
 * - Automatic discard reshuffle when draw pile empties (never soft-locks)
 */
public class UnoGameEngine {
    public enum Phase {
        PLAYING,
        FINISHED
    }

    // Event codes sent to client for crisp VFX & SFX triggers
    public static final int EVT_NONE = 0;
    public static final int EVT_DEAL = 1;
    public static final int EVT_PLAY = 2;
    public static final int EVT_SKIP = 3;
    public static final int EVT_REVERSE = 4;
    public static final int EVT_DRAW_PENALTY = 5;
    public static final int EVT_WILD = 6;
    public static final int EVT_DRAW_ONE = 7;
    public static final int EVT_UNO_CALL = 8;
    public static final int EVT_UNO_CATCH = 9;
    public static final int EVT_WIN = 10;

    public int seatCount = 2;
    public Phase phase = Phase.PLAYING;
    public boolean allowStacking = true;

    public final List<List<UnoCard>> hands = new ArrayList<>();
    public final List<UnoCard> drawPile = new ArrayList<>();
    public final List<UnoCard> discardPile = new ArrayList<>();

    public int activeColor = UnoCard.COLOR_RED;
    public int direction = 1; // +1 clockwise, -1 counter-clockwise
    public int currentTurn = 0;
    public int pendingDraw = 0;
    public int drawnPlayableCardId = -1;
    public boolean[] calledUno = new boolean[4];

    public int winnerSeat = -1;
    public int lastActorSeat = -1;
    public int lastEventCode = EVT_NONE;
    public int lastEventValue = 0;
    public int eventSeq = 0;
    public String statusMessage = "";

    private Random rng = new Random();

    public void startRound(int seats, boolean allowStacking, Random random, String[] names) {
        this.rng = random;
        this.seatCount = Math.max(2, Math.min(4, seats));
        this.allowStacking = allowStacking;
        this.hands.clear();
        this.drawPile.clear();
        this.discardPile.clear();
        this.calledUno = new boolean[seatCount];
        this.winnerSeat = -1;
        this.pendingDraw = 0;
        this.drawnPlayableCardId = -1;
        this.direction = 1;

        this.drawPile.addAll(UnoCard.createShuffledDeck(random));

        // Deal 7 cards to each seat
        for (int s = 0; s < seatCount; s++) {
            List<UnoCard> hand = new ArrayList<>();
            for (int k = 0; k < 7; k++) {
                hand.add(drawPile.remove(drawPile.size() - 1));
            }
            sortHand(hand);
            hands.add(hand);
        }

        // Pick first non-wild number card to open discard pile cleanly
        int openerIdx = -1;
        for (int i = drawPile.size() - 1; i >= 0; i--) {
            UnoCard c = drawPile.get(i);
            if (!c.isWild() && c.type() <= 9) {
                openerIdx = i;
                break;
            }
        }
        UnoCard opener = drawPile.remove(openerIdx >= 0 ? openerIdx : drawPile.size() - 1);
        discardPile.add(opener);
        activeColor = opener.isWild() ? random.nextInt(4) : opener.color();

        currentTurn = random.nextInt(seatCount);
        phase = Phase.PLAYING;
        recordEvent(EVT_DEAL, currentTurn, 0);
        statusMessage = "Bắt đầu ván UNO! Lá mở: " + opener.displayVi() + " — Lượt " + names[currentTurn] + "!";
    }

    public UnoCard topDiscard() {
        return discardPile.isEmpty() ? UnoCard.fromUid(0) : discardPile.get(discardPile.size() - 1);
    }

    public void sortHand(List<UnoCard> hand) {
        hand.sort(Comparator.comparingInt(UnoCard::color)
                .thenComparingInt(UnoCard::type)
                .thenComparingInt(UnoCard::uid));
    }

    public int advance(int seat, int steps) {
        int next = (seat + direction * steps) % seatCount;
        return next < 0 ? next + seatCount : next;
    }

    public boolean canPlayNormal(UnoCard card) {
        if (card.isWild()) return true;
        UnoCard top = topDiscard();
        return card.color() == activeColor || card.type() == top.type();
    }

    public boolean canPlayCard(int seat, UnoCard card) {
        if (phase != Phase.PLAYING || seat != currentTurn) return false;
        if (drawnPlayableCardId >= 0) {
            return card.uid() == drawnPlayableCardId && canPlayNormal(card);
        }
        if (pendingDraw > 0) {
            if (!allowStacking) return false;
            UnoCard top = topDiscard();
            if (top.type() == UnoCard.TYPE_DRAW_TWO) {
                return card.type() == UnoCard.TYPE_DRAW_TWO || card.type() == UnoCard.TYPE_WILD_DRAW_FOUR;
            }
            if (top.type() == UnoCard.TYPE_WILD_DRAW_FOUR) {
                return card.type() == UnoCard.TYPE_WILD_DRAW_FOUR;
            }
            return false;
        }
        return canPlayNormal(card);
    }

    public List<Integer> getPlayableCardUids(int seat) {
        if (phase != Phase.PLAYING || seat != currentTurn || seat < 0 || seat >= seatCount) {
            return List.of();
        }
        List<Integer> res = new ArrayList<>();
        for (UnoCard c : hands.get(seat)) {
            if (canPlayCard(seat, c)) res.add(c.uid());
        }
        return res;
    }

    public boolean canCallUno(int seat) {
        if (phase != Phase.PLAYING || seat < 0 || seat >= seatCount) return false;
        int sz = hands.get(seat).size();
        return !calledUno[seat] && (sz == 1 || (sz == 2 && seat == currentTurn));
    }

    public int findCatchableUnoSeat(int excludeSeat) {
        if (phase != Phase.PLAYING) return -1;
        for (int i = 0; i < seatCount; i++) {
            if (i != excludeSeat && hands.get(i).size() == 1 && !calledUno[i]) {
                return i;
            }
        }
        return -1;
    }

    private UnoCard pullOneCard() {
        if (drawPile.isEmpty()) {
            if (discardPile.size() <= 1) return null;
            UnoCard top = discardPile.remove(discardPile.size() - 1);
            drawPile.addAll(discardPile);
            discardPile.clear();
            discardPile.add(top);
            Collections.shuffle(drawPile, rng);
        }
        return drawPile.isEmpty() ? null : drawPile.remove(drawPile.size() - 1);
    }

    private int drawMultiple(int seat, int count) {
        List<UnoCard> hand = hands.get(seat);
        int actual = 0;
        for (int i = 0; i < count; i++) {
            UnoCard c = pullOneCard();
            if (c == null) break;
            hand.add(c);
            actual++;
        }
        sortHand(hand);
        if (hand.size() > 1) calledUno[seat] = false;
        return actual;
    }

    public boolean playCard(int seat, int cardUid, int chosenColor, String[] names) {
        if (phase != Phase.PLAYING || seat != currentTurn) return false;
        List<UnoCard> hand = hands.get(seat);
        UnoCard card = null;
        for (UnoCard c : hand) {
            if (c.uid() == cardUid) {
                card = c;
                break;
            }
        }
        if (card == null) return false;
        if (!canPlayCard(seat, card)) {
            if (pendingDraw > 0) {
                statusMessage = allowStacking
                        ? "Đang bị cộng dồn +" + pendingDraw + "! Hãy chồng bài +2/+4 hoặc bấm Rút phạt!"
                        : "Bạn phải rút +" + pendingDraw + " lá phạt!";
            } else {
                statusMessage = "Lá " + card.displayVi() + " không cùng màu (" + UnoCard.colorNameVi(activeColor) + ") hoặc cùng số/ký hiệu!";
            }
            return false;
        }

        int finalColor = card.isWild() ? Math.max(0, Math.min(3, chosenColor)) : card.color();
        hand.remove(card);
        discardPile.add(card);
        activeColor = finalColor;
        drawnPlayableCardId = -1;

        if (hand.size() != 1) {
            calledUno[seat] = false;
        }

        // Check immediate victory!
        if (hand.isEmpty()) {
            phase = Phase.FINISHED;
            winnerSeat = seat;
            int totalPts = 0;
            for (int i = 0; i < seatCount; i++) {
                if (i == seat) continue;
                for (UnoCard c : hands.get(i)) totalPts += c.scorePoints();
            }
            recordEvent(EVT_WIN, seat, totalPts);
            statusMessage = "CHIẾN THẮNG! " + names[seat] + " đánh hết bài UNO (+ " + totalPts + " điểm)!";
            return true;
        }

        // Apply action card rules
        switch (card.type()) {
            case UnoCard.TYPE_SKIP -> {
                int skipped = advance(seat, 1);
                currentTurn = advance(seat, 2);
                recordEvent(EVT_SKIP, seat, skipped);
                statusMessage = names[seat] + " CẤM LƯỢT " + names[skipped] + "! Đến lượt " + names[currentTurn] + ".";
            }
            case UnoCard.TYPE_REVERSE -> {
                direction = -direction;
                if (seatCount == 2) {
                    // Official 2-player UNO rule: Reverse acts like Skip!
                    currentTurn = seat;
                    recordEvent(EVT_REVERSE, seat, 1);
                    statusMessage = names[seat] + " ĐỔI CHIỀU (2 người = Cấm lượt)! " + names[seat] + " đi tiếp!";
                } else {
                    currentTurn = advance(seat, 1);
                    recordEvent(EVT_REVERSE, seat, 0);
                    String dirTxt = direction > 0 ? "Theo kim đồng hồ ↻" : "Ngược kim đồng hồ ↺";
                    statusMessage = names[seat] + " ĐỔI CHIỀU (" + dirTxt + ")! Lượt " + names[currentTurn] + ".";
                }
            }
            case UnoCard.TYPE_DRAW_TWO -> {
                pendingDraw += 2;
                int victim = advance(seat, 1);
                if (allowStacking) {
                    currentTurn = victim;
                    recordEvent(EVT_DRAW_PENALTY, seat, pendingDraw);
                    statusMessage = names[seat] + " tung +2 (tổng phạt +" + pendingDraw + ")! " + names[victim] + " chồng bài hoặc rút!";
                } else {
                    int got = drawMultiple(victim, pendingDraw);
                    int penalty = pendingDraw;
                    pendingDraw = 0;
                    currentTurn = advance(seat, 2);
                    recordEvent(EVT_DRAW_PENALTY, victim, got > 0 ? got : penalty);
                    statusMessage = names[seat] + " tung +2! " + names[victim] + " rút " + got + " lá và mất lượt!";
                }
            }
            case UnoCard.TYPE_WILD_DRAW_FOUR -> {
                pendingDraw += 4;
                int victim = advance(seat, 1);
                if (allowStacking) {
                    currentTurn = victim;
                    recordEvent(EVT_DRAW_PENALTY, seat, pendingDraw);
                    statusMessage = names[seat] + " tung +4 đổi sang màu " + UnoCard.colorNameVi(activeColor)
                            + " (phạt +" + pendingDraw + ")! Lượt " + names[victim] + "!";
                } else {
                    int got = drawMultiple(victim, pendingDraw);
                    int penalty = pendingDraw;
                    pendingDraw = 0;
                    currentTurn = advance(seat, 2);
                    recordEvent(EVT_DRAW_PENALTY, victim, got > 0 ? got : penalty);
                    statusMessage = names[seat] + " tung +4 màu " + UnoCard.colorNameVi(activeColor)
                            + "! " + names[victim] + " rút " + got + " lá và mất lượt!";
                }
            }
            case UnoCard.TYPE_WILD -> {
                currentTurn = advance(seat, 1);
                recordEvent(EVT_WILD, seat, activeColor);
                statusMessage = names[seat] + " ĐỔI MÀU sang " + UnoCard.colorNameVi(activeColor) + "! Lượt " + names[currentTurn] + ".";
            }
            default -> {
                currentTurn = advance(seat, 1);
                recordEvent(EVT_PLAY, seat, card.uid());
                statusMessage = names[seat] + " đánh " + card.displayVi() + ". Lượt " + names[currentTurn] + ".";
            }
        }
        return true;
    }

    /** Draw either pending stacked penalty OR 1 regular card (playable immediately if matching!). */
    public boolean drawAction(int seat, String[] names) {
        if (phase != Phase.PLAYING || seat != currentTurn) return false;
        if (drawnPlayableCardId >= 0) {
            return passAfterDraw(seat, names);
        }

        if (pendingDraw > 0) {
            int want = pendingDraw;
            int got = drawMultiple(seat, want);
            pendingDraw = 0;
            currentTurn = advance(seat, 1);
            recordEvent(EVT_DRAW_PENALTY, seat, got);
            statusMessage = names[seat] + " phải rút phạt +" + got + " lá! Lượt " + names[currentTurn] + ".";
            return true;
        }

        UnoCard drawn = pullOneCard();
        if (drawn == null) {
            // Extreme edge case: all 107 other cards in hands -> simply pass turn
            currentTurn = advance(seat, 1);
            statusMessage = "Hết bài Nọc để rút! Chuyển lượt sang " + names[currentTurn] + ".";
            return true;
        }
        List<UnoCard> hand = hands.get(seat);
        hand.add(drawn);
        sortHand(hand);
        if (hand.size() > 1) calledUno[seat] = false;

        if (canPlayNormal(drawn)) {
            drawnPlayableCardId = drawn.uid();
            recordEvent(EVT_DRAW_ONE, seat, 1);
            statusMessage = names[seat] + " rút 1 lá đánh được ngay! Đánh lá đó hoặc bấm Qua lượt.";
        } else {
            currentTurn = advance(seat, 1);
            recordEvent(EVT_DRAW_ONE, seat, 1);
            statusMessage = names[seat] + " rút 1 lá. Lượt " + names[currentTurn] + ".";
        }
        return true;
    }

    public boolean passAfterDraw(int seat, String[] names) {
        if (phase != Phase.PLAYING || seat != currentTurn || drawnPlayableCardId < 0) return false;
        drawnPlayableCardId = -1;
        currentTurn = advance(seat, 1);
        recordEvent(EVT_NONE, seat, 0);
        statusMessage = names[seat] + " giữ lá vừa rút và qua lượt. Lượt " + names[currentTurn] + ".";
        return true;
    }

    public boolean callUno(int seat, String[] names) {
        if (!canCallUno(seat)) return false;
        calledUno[seat] = true;
        recordEvent(EVT_UNO_CALL, seat, 1);
        statusMessage = names[seat] + " HÔ VANG: UNO!! (Còn 1 lá!)";
        return true;
    }

    public boolean catchUno(int catcherSeat, String[] names) {
        int target = findCatchableUnoSeat(catcherSeat);
        if (target < 0) return false;
        int got = drawMultiple(target, 2);
        recordEvent(EVT_UNO_CATCH, target, got);
        statusMessage = names[catcherSeat] + " BẮT QUẢ TANG " + names[target] + " quên hô UNO! Phạt +" + got + " lá!";
        return true;
    }

    private void recordEvent(int code, int actor, int value) {
        this.lastEventCode = code;
        this.lastActorSeat = actor;
        this.lastEventValue = value;
        this.eventSeq++;
    }

    /** Smart Bot AI step: returns true if a bot performed an action. */
    public boolean stepBot(boolean[] isBot, String[] names) {
        if (phase != Phase.PLAYING) return false;

        // 1. Occasionally catch an uncalled UNO from another seat (gives humans a fun reaction window!)
        for (int i = 0; i < seatCount; i++) {
            if (isBot[i]) {
                int target = findCatchableUnoSeat(i);
                if (target >= 0 && rng.nextInt(100) < 42) {
                    return catchUno(i, names);
                }
            }
        }

        // 2. Act if current turn belongs to a bot
        if (!isBot[currentTurn]) return false;
        int seat = currentTurn;
        List<UnoCard> hand = hands.get(seat);

        // If bot just drew a playable card -> play it right away!
        if (drawnPlayableCardId >= 0) {
            int chosenCol = pickBestColor(hand);
            if (!playCard(seat, drawnPlayableCardId, chosenCol, names)) {
                passAfterDraw(seat, names);
            }
            return true;
        }

        List<UnoCard> playable = new ArrayList<>();
        for (UnoCard c : hand) {
            if (canPlayCard(seat, c)) playable.add(c);
        }

        if (playable.isEmpty()) {
            return drawAction(seat, names);
        }

        // If bot is about to go down to 1 card, 78% remembers to shout UNO, 22% forgets so player can Catch!
        if (hand.size() == 2 && !calledUno[seat] && rng.nextInt(100) < 78) {
            callUno(seat, names);
        }

        int nextSeat = advance(seat, 1);
        boolean nextThreat = hands.get(nextSeat).size() <= 2;

        UnoCard chosen = chooseBestCard(playable, hand, nextThreat);
        int chosenCol = pickBestColor(hand);
        return playCard(seat, chosen.uid(), chosenCol, names);
    }

    private UnoCard chooseBestCard(List<UnoCard> playable, List<UnoCard> hand, boolean nextThreat) {
        // Count cards per color in hand
        int[] colCount = new int[4];
        for (UnoCard c : hand) {
            if (!c.isWild()) colCount[c.color()]++;
        }

        UnoCard best = playable.get(0);
        int bestScore = Integer.MIN_VALUE;
        for (UnoCard c : playable) {
            int sc = 0;
            if (pendingDraw > 0) {
                // Prefer stacking +2 over burning +4!
                sc = (c.type() == UnoCard.TYPE_DRAW_TWO) ? 100 : 60;
            } else if (nextThreat) {
                // Block opponent about to win!
                sc = switch (c.type()) {
                    case UnoCard.TYPE_DRAW_TWO -> 120;
                    case UnoCard.TYPE_WILD_DRAW_FOUR -> 115;
                    case UnoCard.TYPE_SKIP -> 105;
                    case UnoCard.TYPE_REVERSE -> 95;
                    case UnoCard.TYPE_WILD -> 50;
                    default -> 20 + c.type();
                };
            } else {
                // Save Wild / +4 for emergencies; play abundant color & higher point cards first!
                if (c.isWild()) {
                    sc = (c.type() == UnoCard.TYPE_WILD) ? 12 : 5;
                } else {
                    sc = 40 + colCount[c.color()] * 8 + c.scorePoints();
                    if (c.type() >= UnoCard.TYPE_SKIP) sc += 6;
                }
            }
            if (sc > bestScore) {
                bestScore = sc;
                best = c;
            }
        }
        return best;
    }

    private int pickBestColor(List<UnoCard> hand) {
        int[] counts = new int[4];
        for (UnoCard c : hand) {
            if (!c.isWild()) counts[c.color()]++;
        }
        int bestCol = rng.nextInt(4);
        int bestCnt = -1;
        for (int i = 0; i < 4; i++) {
            if (counts[i] > bestCnt) {
                bestCnt = counts[i];
                bestCol = i;
            }
        }
        return bestCol;
    }
}
