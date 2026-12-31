package com.tetviet.minigame.card;

import java.util.*;

/**
 * Authentic Vietnamese Bài Tấn (Northern 8-card Trump Attack/Defend card game) engine.
 * - 2 to 4 players, 8 cards each, draw pile with face-up bottom card deciding Trump Suit (Chất Chủ).
 * - Rank order: 2 < 3 < ... < K < A (2 is lowest, A is highest).
 * - Swap 2 of Trump with the face-up bottom card of the deck!
 * - Attack -> Defend (same suit higher or Trump) -> Pile-on (Bồi matching ranks on table) -> Optional Pass-on (Chuyền) -> Take cards (Ôm bài) or Finish Bout (Xong lượt + auto-draw to 8).
 */
public class TanGameEngine {
    public enum Phase {
        PLAYING,
        FINISHED
    }

    public static class TablePair {
        public final Card attack;
        public Card defense;

        public TablePair(Card attack, Card defense) {
            this.attack = attack;
            this.defense = defense;
        }
    }

    public int seatCount;
    public Phase phase = Phase.PLAYING;
    public boolean allowPassOn = true; // Luật Chuyền (House rule toggle!)

    public List<List<Card>> hands = new ArrayList<>();
    public List<Card> deck = new ArrayList<>();
    public Card trumpCard;
    public int trumpSuit = 3; // Heart default

    public int attackerSeat = 0;
    public int defenderSeat = 1;
    public List<TablePair> tablePairs = new ArrayList<>();
    public boolean[] doneBoi; // Non-defenders who clicked "Xong lượt"
    public List<Integer> finishOrder = new ArrayList<>();
    public int winnerSeat = -1;
    public int loserSeat = -1;
    public String statusMessage = "";

    public void startRound(int seats, boolean allowPassOn, Random random, String[] names) {
        this.seatCount = Math.max(2, Math.min(4, seats));
        this.allowPassOn = allowPassOn;
        this.hands.clear();
        this.tablePairs.clear();
        this.finishOrder.clear();
        this.winnerSeat = -1;
        this.loserSeat = -1;
        this.doneBoi = new boolean[seatCount];

        this.deck = Card.createShuffledDeck(random);
        for (int i = 0; i < seatCount; i++) {
            List<Card> h = new ArrayList<>();
            for (int k = 0; k < 8; k++) {
                h.add(deck.remove(0));
            }
            hands.add(h);
        }

        // Bottom card of remaining deck sets Chất Chủ (Trump)!
        this.trumpCard = deck.get(deck.size() - 1);
        this.trumpSuit = trumpCard.suit();
        for (List<Card> h : hands) sortHand(h);

        this.attackerSeat = random.nextInt(seatCount);
        this.defenderSeat = nextActiveSeat(attackerSeat);
        this.phase = Phase.PLAYING;
        this.statusMessage = "Chất Chủ: " + suitNameVi(trumpSuit) + " (" + trumpCard.display() + ")! "
                + names[attackerSeat] + " tấn " + names[defenderSeat] + "!";
    }

    public void sortHand(List<Card> hand) {
        hand.sort(Comparator.comparingInt((Card c) -> c.suit() == trumpSuit ? 1 : 0)
                .thenComparingInt(Card::suit)
                .thenComparingInt(Card::tanPower));
    }

    public static String suitNameVi(int suit) {
        return switch (suit) {
            case 0 -> "Bích ♠";
            case 1 -> "Chuồn ♣";
            case 2 -> "Rô ♦";
            default -> "Cơ ♥";
        };
    }

    public boolean canDefend(Card attack, Card defense) {
        if (defense.suit() == attack.suit()) {
            return defense.tanPower() > attack.tanPower();
        }
        return defense.suit() == trumpSuit && attack.suit() != trumpSuit;
    }

    public boolean hasUndefended() {
        for (TablePair p : tablePairs) {
            if (p.defense == null) return true;
        }
        return false;
    }

    public int countUndefended() {
        int c = 0;
        for (TablePair p : tablePairs) if (p.defense == null) c++;
        return c;
    }

    public Set<Integer> ranksOnTable() {
        Set<Integer> s = new HashSet<>();
        for (TablePair p : tablePairs) {
            s.add(p.attack.rank());
            if (p.defense != null) s.add(p.defense.rank());
        }
        return s;
    }

    /** Swap 2 of Trump with the face-up bottom card of the deck! */
    public boolean swapTrumpTwo(int seat, String[] names) {
        if (phase != Phase.PLAYING || deck.isEmpty()) return false;
        Card bottom = deck.get(deck.size() - 1);
        if (bottom.rank() == 2 && bottom.suit() == trumpSuit) return false;

        List<Card> hand = hands.get(seat);
        Card twoTrump = new Card(2, trumpSuit);
        if (!hand.contains(twoTrump)) return false;

        hand.remove(twoTrump);
        hand.add(bottom);
        deck.set(deck.size() - 1, twoTrump);
        this.trumpCard = twoTrump;
        sortHand(hand);
        statusMessage = names[seat] + " đã đổi lá 2 Chủ lấy " + bottom.display() + "!";
        return true;
    }

    /** Attack (lead) or Bồi (pile-on) cards onto the table! */
    public boolean attackOrBoi(int seat, List<Card> selected, String[] names) {
        if (phase != Phase.PLAYING || selected.isEmpty()) return false;
        if (seat == defenderSeat) {
            // Maybe trying to Pass-On (Chuyền)?
            if (allowPassOn && canPassOn(seat, selected)) {
                return passOn(seat, selected, names);
            }
            // Or trying to defend with 1 card!
            if (selected.size() == 1) {
                return defend(seat, selected.get(0), names);
            }
            statusMessage = "Bạn đang là người Đỡ! Hãy chọn 1 lá để đỡ hoặc bấm Ôm bài.";
            return false;
        }
        if (isFinishedSeat(seat)) return false;

        List<Card> hand = hands.get(seat);
        for (Card c : selected) {
            if (!hand.contains(c)) return false;
        }

        int defenderCardsLeft = hands.get(defenderSeat).size();
        if (tablePairs.isEmpty()) {
            // Only attackerSeat can open a bout
            if (seat != attackerSeat) {
                statusMessage = "Đợi " + names[attackerSeat] + " ra lá tấn đầu tiên!";
                return false;
            }
            // All leading cards must share same rank
            int r0 = selected.get(0).rank();
            for (Card c : selected) {
                if (c.rank() != r0) {
                    statusMessage = "Tấn đầu lượt chỉ được đánh 1 lá hoặc nhiều lá cùng số!";
                    return false;
                }
            }
            if (selected.size() > defenderCardsLeft) {
                statusMessage = "Không được tấn quá số bài trên tay người Đỡ!";
                return false;
            }
            for (Card c : selected) {
                hand.remove(c);
                tablePairs.add(new TablePair(c, null));
            }
            Arrays.fill(doneBoi, false);
            statusMessage = names[seat] + " tấn " + SamGameEngine.formatCards(selected) + " vào " + names[defenderSeat] + "!";
            checkEmptyHandExit(seat, names);
            return true;
        } else {
            // Pile-on (Bồi): any non-defender can add cards matching ranks already on table!
            Set<Integer> allowedRanks = ranksOnTable();
            if (countUndefended() + selected.size() > defenderCardsLeft) {
                statusMessage = "Không được bồi quá số bài còn lại trên tay người Đỡ!";
                return false;
            }
            for (Card c : selected) {
                if (!allowedRanks.contains(c.rank())) {
                    statusMessage = "Chỉ được bồi thêm lá có CÙNG SỐ với bài trên chiếu!";
                    return false;
                }
            }
            for (Card c : selected) {
                hand.remove(c);
                tablePairs.add(new TablePair(c, null));
            }
            Arrays.fill(doneBoi, false);
            statusMessage = names[seat] + " bồi thêm " + SamGameEngine.formatCards(selected) + "!";
            checkEmptyHandExit(seat, names);
            return true;
        }
    }

    /** Defender blocks the first undefended attack card with a valid beating card. */
    public boolean defend(int seat, Card defCard, String[] names) {
        if (phase != Phase.PLAYING || seat != defenderSeat) return false;
        List<Card> hand = hands.get(seat);
        if (!hand.contains(defCard)) return false;

        for (TablePair pair : tablePairs) {
            if (pair.defense == null && canDefend(pair.attack, defCard)) {
                hand.remove(defCard);
                pair.defense = defCard;
                Arrays.fill(doneBoi, false);
                statusMessage = names[seat] + " đỡ " + pair.attack.display() + " bằng " + defCard.display() + "!";
                if (hand.isEmpty()) {
                    // Defender has no cards left -> bout ends automatically!
                    endBoutDefended(names);
                }
                return true;
            }
        }
        statusMessage = "Lá " + defCard.display() + " không đỡ được bài trên chiếu!";
        return false;
    }

    public boolean canPassOn(int seat, List<Card> selected) {
        if (!allowPassOn || seat != defenderSeat || tablePairs.isEmpty() || selected.isEmpty()) return false;
        // Must have defended ZERO cards so far
        for (TablePair p : tablePairs) {
            if (p.defense != null) return false;
        }
        int attackRank = tablePairs.get(0).attack.rank();
        for (Card c : selected) {
            if (c.rank() != attackRank || !hands.get(seat).contains(c)) return false;
        }
        int nextDef = nextActiveSeat(defenderSeat);
        if (nextDef == defenderSeat) return false;
        return tablePairs.size() + selected.size() <= hands.get(nextDef).size();
    }

    private boolean passOn(int seat, List<Card> selected, String[] names) {
        List<Card> hand = hands.get(seat);
        for (Card c : selected) {
            hand.remove(c);
            tablePairs.add(new TablePair(c, null));
        }
        int oldDef = defenderSeat;
        attackerSeat = oldDef;
        defenderSeat = nextActiveSeat(oldDef);
        Arrays.fill(doneBoi, false);
        statusMessage = names[oldDef] + " CHUYỀN bài sang cho " + names[defenderSeat] + " đỡ!";
        checkEmptyHandExit(oldDef, names);
        return true;
    }

    /** Defender picks up all cards on the table (Ôm bài). */
    public boolean takeCards(int seat, String[] names) {
        if (phase != Phase.PLAYING || seat != defenderSeat || tablePairs.isEmpty()) return false;
        List<Card> hand = hands.get(seat);
        for (TablePair p : tablePairs) {
            hand.add(p.attack);
            if (p.defense != null) hand.add(p.defense);
        }
        tablePairs.clear();
        sortHand(hand);

        refillHands();
        checkWinnersAndEnd(names);
        if (phase == Phase.PLAYING) {
            // Defender skips attacking -> next active player after defender attacks!
            attackerSeat = nextActiveSeat(defenderSeat);
            defenderSeat = nextActiveSeat(attackerSeat);
            Arrays.fill(doneBoi, false);
            statusMessage = names[seat] + " ÔM BÀI! " + names[attackerSeat] + " tấn " + names[defenderSeat] + "!";
        }
        return true;
    }

    /** Non-defender signals they don't want to bồi further (Xong lượt). */
    public boolean markDoneBoi(int seat, String[] names) {
        if (phase != Phase.PLAYING || seat == defenderSeat || tablePairs.isEmpty()) return false;
        if (hasUndefended()) {
            statusMessage = "Đợi " + names[defenderSeat] + " đỡ xong bài hoặc Ôm bài!";
            return false;
        }
        doneBoi[seat] = true;
        boolean allDone = true;
        for (int i = 0; i < seatCount; i++) {
            if (i == defenderSeat || isFinishedSeat(i)) continue;
            if (!doneBoi[i]) {
                allDone = false;
                break;
            }
        }
        if (allDone) {
            endBoutDefended(names);
        } else {
            statusMessage = names[seat] + " thôi không bồi nữa.";
        }
        return true;
    }

    private void endBoutDefended(String[] names) {
        int oldDef = defenderSeat;
        tablePairs.clear();
        refillHands();
        checkWinnersAndEnd(names);
        if (phase == Phase.PLAYING) {
            attackerSeat = isFinishedSeat(oldDef) ? nextActiveSeat(oldDef) : oldDef;
            defenderSeat = nextActiveSeat(attackerSeat);
            Arrays.fill(doneBoi, false);
            statusMessage = "Đỡ thành công! Lượt mới: " + names[attackerSeat] + " tấn " + names[defenderSeat] + "!";
        }
    }

    private void refillHands() {
        // Attacker draws first, then others clockwise, defender last
        List<Integer> order = new ArrayList<>();
        order.add(attackerSeat);
        for (int i = 1; i < seatCount; i++) {
            int s = (attackerSeat + i) % seatCount;
            if (s != defenderSeat) order.add(s);
        }
        order.add(defenderSeat);

        for (int s : order) {
            if (isFinishedSeat(s)) continue;
            List<Card> h = hands.get(s);
            while (h.size() < 8 && !deck.isEmpty()) {
                h.add(deck.remove(0));
            }
            sortHand(h);
        }
    }

    private void checkEmptyHandExit(int seat, String[] names) {
        if (deck.isEmpty() && hands.get(seat).isEmpty() && !finishOrder.contains(seat)) {
            finishOrder.add(seat);
            if (winnerSeat == -1) winnerSeat = seat;
        }
        checkWinnersAndEnd(names);
    }

    private void checkWinnersAndEnd(String[] names) {
        if (!deck.isEmpty()) return;
        for (int i = 0; i < seatCount; i++) {
            if (hands.get(i).isEmpty() && !finishOrder.contains(i)) {
                finishOrder.add(i);
                if (winnerSeat == -1) winnerSeat = i;
            }
        }
        int active = 0;
        int lastRemaining = -1;
        for (int i = 0; i < seatCount; i++) {
            if (!hands.get(i).isEmpty()) {
                active++;
                lastRemaining = i;
            }
        }
        if (active <= 1) {
            phase = Phase.FINISHED;
            loserSeat = lastRemaining;
            if (winnerSeat == -1 && !finishOrder.isEmpty()) winnerSeat = finishOrder.get(0);
            String winName = winnerSeat >= 0 ? names[winnerSeat] : "Hòa";
            String loseName = loserSeat >= 0 ? names[loserSeat] : "";
            statusMessage = "Hết ván Bài Tấn! " + winName + " thắng!" + (loseName.isEmpty() ? "" : " (" + loseName + " bị Tấn!)");
        }
    }

    public boolean isFinishedSeat(int seat) {
        return finishOrder.contains(seat);
    }

    private int nextActiveSeat(int from) {
        for (int i = 1; i <= seatCount; i++) {
            int s = (from + i) % seatCount;
            if (!isFinishedSeat(s) && (!hands.get(s).isEmpty() || !deck.isEmpty())) {
                return s;
            }
        }
        return from;
    }

    /** Bot AI step: returns true if a bot made an action this tick. */
    public boolean stepBot(boolean[] isBot, String[] names) {
        if (phase != Phase.PLAYING) return false;

        // 0. Check if any bot can swap 2 of Trump for an A/K/Q/J Trump!
        for (int i = 0; i < seatCount; i++) {
            if (isBot[i] && !deck.isEmpty() && deck.get(deck.size() - 1).tanPower() >= 10) {
                if (swapTrumpTwo(i, names)) return true;
            }
        }

        // 1. If table is empty and attacker is a bot -> lead lowest non-trump card!
        if (tablePairs.isEmpty()) {
            if (isBot[attackerSeat] && !hands.get(attackerSeat).isEmpty()) {
                List<Card> h = hands.get(attackerSeat);
                sortHand(h);
                attackOrBoi(attackerSeat, List.of(h.get(0)), names);
                return true;
            }
            return false;
        }

        // 2. If there is an undefended card and defender is a bot -> defend with cheapest valid card or Ôm bài!
        if (hasUndefended()) {
            if (isBot[defenderSeat]) {
                List<Card> h = hands.get(defenderSeat);
                sortHand(h);
                for (TablePair p : tablePairs) {
                    if (p.defense == null) {
                        Card best = null;
                        for (Card c : h) {
                            if (canDefend(p.attack, c)) {
                                best = c;
                                break; // Because hand is sorted non-trump low->high, then trump low->high!
                            }
                        }
                        if (best != null) {
                            defend(defenderSeat, best, names);
                        } else {
                            takeCards(defenderSeat, names);
                        }
                        return true;
                    }
                }
            }
            return false;
        }

        // 3. All cards on table are defended -> check if any non-defender bot wants to Bồi or finish!
        Set<Integer> allowed = ranksOnTable();
        for (int i = 0; i < seatCount; i++) {
            if (i == defenderSeat || isFinishedSeat(i) || !isBot[i] || doneBoi[i]) continue;
            // Try to pile on a matching non-trump card (or trump only if deck is empty)
            if (countUndefended() < hands.get(defenderSeat).size()) {
                Card toBoi = null;
                for (Card c : hands.get(i)) {
                    if (allowed.contains(c.rank()) && (c.suit() != trumpSuit || deck.isEmpty())) {
                        toBoi = c;
                        break;
                    }
                }
                if (toBoi != null) {
                    attackOrBoi(i, List.of(toBoi), names);
                    return true;
                }
            }
            markDoneBoi(i, names);
            return true;
        }
        return false;
    }
}
