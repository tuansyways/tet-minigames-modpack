package com.tetviet.minigame.card;

import java.util.*;

/**
 * Authentic Vietnamese Sâm Lốc (Northern 10-card climbing game) engine.
 * - 2 to 4 players, 10 cards each, suits ignored.
 * - Rank order: 3 < 4 < ... < K < A < 2.
 * - Valid combos: Single, Pair, Triple, Straight (3+ incl. A-2-3 and Q-K-A; K-A-2 invalid), Four-of-a-kind (beats single 2 or lower 4-of-a-kind).
 * - Báo Sâm (Xin Làng) phase at start of round!
 * - Báo 1 alert when a player drops to 1 card; cannot win on a 2 (Thối 2 check).
 */
public class SamGameEngine {
    public enum Phase {
        BAO_SAM,
        PLAYING,
        FINISHED
    }

    public enum ComboType {
        INVALID, SINGLE, PAIR, TRIPLE, STRAIGHT, FOUR_OF_A_KIND
    }

    public record Combo(ComboType type, int highValue, int length) {}

    public int seatCount;
    public Phase phase = Phase.BAO_SAM;
    public List<List<Card>> hands = new ArrayList<>();
    public boolean[] passed;
    public boolean[] everPlayed;
    public boolean[] baoSamDecided;

    public int currentTurn = 0;
    public int lastPlaySeat = -1;
    public List<Card> tableCards = new ArrayList<>();
    public Combo tableCombo = null;

    public int baoSamSeat = -1;
    public int winnerSeat = -1;
    public int baoMotSeat = -1;
    public String statusMessage = "";

    public void startRound(int seats, Random random, String[] names) {
        this.seatCount = Math.max(2, Math.min(4, seats));
        this.hands.clear();
        this.passed = new boolean[seatCount];
        this.everPlayed = new boolean[seatCount];
        this.baoSamDecided = new boolean[seatCount];
        this.tableCards.clear();
        this.tableCombo = null;
        this.lastPlaySeat = -1;
        this.baoSamSeat = -1;
        this.winnerSeat = -1;
        this.baoMotSeat = -1;

        List<Card> deck = Card.createShuffledDeck(random);
        for (int i = 0; i < seatCount; i++) {
            List<Card> h = new ArrayList<>(deck.subList(i * 10, (i + 1) * 10));
            sortHand(h);
            hands.add(h);
        }

        // Starter is the player holding the lowest card (3♠ etc.)
        int starter = 0;
        int bestMin = 999;
        for (int i = 0; i < seatCount; i++) {
            for (Card c : hands.get(i)) {
                int score = c.samPower() * 4 + c.suit();
                if (score < bestMin) {
                    bestMin = score;
                    starter = i;
                }
            }
        }
        this.currentTurn = starter;
        this.phase = Phase.BAO_SAM;
        this.statusMessage = "Pha Báo Sâm! Ai tự tin về nhất không bị chặn hãy bấm Báo Sâm.";
    }

    public static void sortHand(List<Card> hand) {
        hand.sort(Comparator.comparingInt(Card::samPower).thenComparingInt(Card::suit));
    }

    public String decideBaoSam(int seat, boolean wantBaoSam, String[] names) {
        if (phase != Phase.BAO_SAM || seat < 0 || seat >= seatCount) return "";
        if (wantBaoSam) {
            baoSamSeat = seat;
            currentTurn = seat;
            phase = Phase.PLAYING;
            statusMessage = names[seat] + " đã BÁO SÂM (Xin Làng)! Đánh trước toàn bộ!";
            return statusMessage;
        }
        baoSamDecided[seat] = true;
        boolean allDecided = true;
        for (boolean d : baoSamDecided) {
            if (!d) {
                allDecided = false;
                break;
            }
        }
        if (allDecided) {
            phase = Phase.PLAYING;
            statusMessage = "Bắt đầu ván Sâm! Lượt của " + names[currentTurn];
            return statusMessage;
        }
        statusMessage = names[seat] + " không Báo Sâm. Đợi người chơi khác...";
        return statusMessage;
    }

    public static Combo evaluate(List<Card> cards) {
        if (cards == null || cards.isEmpty()) return new Combo(ComboType.INVALID, 0, 0);
        int n = cards.size();
        List<Card> sorted = new ArrayList<>(cards);
        sorted.sort(Comparator.comparingInt(Card::samPower));

        if (n == 1) {
            return new Combo(ComboType.SINGLE, sorted.get(0).samPower(), 1);
        }
        boolean allSameRank = true;
        int firstRank = sorted.get(0).rank();
        for (Card c : sorted) {
            if (c.rank() != firstRank) {
                allSameRank = false;
                break;
            }
        }
        if (allSameRank) {
            if (n == 2) return new Combo(ComboType.PAIR, sorted.get(0).samPower(), 2);
            if (n == 3) return new Combo(ComboType.TRIPLE, sorted.get(0).samPower(), 3);
            if (n == 4) return new Combo(ComboType.FOUR_OF_A_KIND, sorted.get(0).samPower(), 4);
            return new Combo(ComboType.INVALID, 0, 0);
        }

        if (n >= 3) {
            int straightHigh = getStraightHigh(sorted);
            if (straightHigh > 0) {
                return new Combo(ComboType.STRAIGHT, straightHigh, n);
            }
        }
        return new Combo(ComboType.INVALID, 0, 0);
    }

    /**
     * Checks valid Sâm Lốc straight (no duplicate ranks, length >= 3):
     * - Standard: 3..14 (e.g. 3-4-5 up to Q-K-A)
     * - A-2-3.. (Ace low = 1, Two = 2, Three = 3...; K-A-2 is INVALID!)
     */
    private static int getStraightHigh(List<Card> cards) {
        int n = cards.size();
        Set<Integer> ranks = new HashSet<>();
        for (Card c : cards) ranks.add(c.rank());
        if (ranks.size() != n) return -1;

        // Case 1: No '2' -> standard ranks 3..14
        if (!ranks.contains(2)) {
            List<Integer> vals = new ArrayList<>(ranks);
            Collections.sort(vals);
            for (int i = 1; i < vals.size(); i++) {
                if (vals.get(i) != vals.get(i - 1) + 1) return -1;
            }
            return vals.get(vals.size() - 1);
        }

        // Case 2: Contains '2' -> Ace must be 1 (if present), and cannot contain K(13) with A(14) wrap
        List<Integer> vals = new ArrayList<>();
        for (int r : ranks) {
            vals.add(r == 14 ? 1 : r);
        }
        Collections.sort(vals);
        if (vals.get(vals.size() - 1) >= 13) return -1; // Forbids Q-K-A-2 / K-A-2
        for (int i = 1; i < vals.size(); i++) {
            if (vals.get(i) != vals.get(i - 1) + 1) return -1;
        }
        return vals.get(vals.size() - 1);
    }

    public boolean canBeat(Combo challenger, Combo current) {
        if (challenger.type == ComboType.INVALID) return false;
        if (current == null) return true;
        // Tứ quý chặt được 1 lá 2!
        if (challenger.type == ComboType.FOUR_OF_A_KIND && current.type == ComboType.SINGLE && current.highValue == 15) {
            return true;
        }
        if (challenger.type != current.type) return false;
        if (challenger.length != current.length) return false;
        return challenger.highValue > current.highValue;
    }

    public boolean playCards(int seat, List<Card> selected, String[] names) {
        if (phase != Phase.PLAYING || seat != currentTurn || selected.isEmpty()) return false;
        List<Card> hand = hands.get(seat);
        for (Card c : selected) {
            if (!hand.contains(c)) return false;
        }

        Combo combo = evaluate(selected);
        if (!canBeat(combo, tableCombo)) {
            statusMessage = "Bộ bài không hợp lệ hoặc không lớn hơn bài trên chiếu!";
            return false;
        }

        // Thối 2 rule: playing only 2s as your final move triggers Thối 2 penalty (no soft-lock!)
        boolean finishingWithTwo = (selected.size() == hand.size()) && selected.stream().allMatch(c -> c.rank() == 2);

        // Execute play
        hand.removeAll(selected);
        everPlayed[seat] = true;
        tableCards = new ArrayList<>(selected);
        tableCombo = combo;
        lastPlaySeat = seat;

        if (finishingWithTwo) {
            phase = Phase.FINISHED;
            // Award win to another player with fewest cards left
            int bestOther = (seat + 1) % seatCount;
            for (int i = 0; i < seatCount; i++) {
                if (i != seat && hands.get(i).size() < hands.get(bestOther).size()) {
                    bestOther = i;
                }
            }
            winnerSeat = bestOther;
            statusMessage = names[seat] + " đánh lá 2 cuối cùng -> BỊ THỐI 2! " + names[bestOther] + " thắng ván!";
            return true;
        }

        // Check Báo Sâm intercepted!
        if (baoSamSeat != -1 && seat != baoSamSeat) {
            phase = Phase.FINISHED;
            winnerSeat = seat;
            statusMessage = names[seat] + " đã CHẶN SÂM thành công! " + names[baoSamSeat] + " đền làng!";
            return true;
        }

        // Check win!
        if (hand.isEmpty()) {
            phase = Phase.FINISHED;
            winnerSeat = seat;
            StringBuilder sb = new StringBuilder();
            if (seat == baoSamSeat) {
                sb.append(names[seat]).append(" BÁO SÂM THÀNH CÔNG! Ăn lớn cả làng!");
            } else {
                sb.append(names[seat]).append(" về NHẤT ván Sâm!");
            }
            for (int i = 0; i < seatCount; i++) {
                if (i == seat) continue;
                if (!everPlayed[i]) sb.append(" [").append(names[i]).append(" bị CÓNG!]");
                else if (hands.get(i).stream().anyMatch(c -> c.rank() == 2)) sb.append(" [").append(names[i]).append(" Thối 2]");
            }
            statusMessage = sb.toString();
            return true;
        }

        if (hand.size() == 1) {
            baoMotSeat = seat;
            statusMessage = names[seat] + " BÁO 1 LÁ! Cẩn thận chặn bài!";
        } else {
            statusMessage = names[seat] + " đánh " + formatCards(selected);
        }

        advanceTurn(names);
        return true;
    }

    public boolean passTurn(int seat, String[] names) {
        if (phase != Phase.PLAYING || seat != currentTurn) return false;
        if (tableCombo == null) {
            statusMessage = "Bạn đang cầm cái, không thể bỏ lượt!";
            return false;
        }
        passed[seat] = true;
        statusMessage = names[seat] + " bỏ lượt.";
        advanceTurn(names);
        return true;
    }

    private void advanceTurn(String[] names) {
        int next = currentTurn;
        for (int i = 0; i < seatCount; i++) {
            next = (next + 1) % seatCount;
            if (next == lastPlaySeat) {
                // Everyone else passed -> clear table, lastPlaySeat leads fresh!
                Arrays.fill(passed, false);
                tableCards.clear();
                tableCombo = null;
                currentTurn = lastPlaySeat;
                statusMessage += " -> " + names[currentTurn] + " ăn vòng, đánh mới!";
                return;
            }
            if (!passed[next]) {
                currentTurn = next;
                return;
            }
        }
    }

    /** Smart Bot move for both BAO_SAM and PLAYING phases. */
    public void performBotTurn(int seat, String[] names) {
        if (phase == Phase.BAO_SAM) {
            // Bots conservatively pass Báo Sâm unless they have super strong hand (<=2 low cards and >=2 twos)
            long twos = hands.get(seat).stream().filter(c -> c.rank() == 2).count();
            boolean bold = twos >= 3;
            decideBaoSam(seat, bold, names);
            return;
        }
        if (phase != Phase.PLAYING || seat != currentTurn) return;

        List<Card> hand = hands.get(seat);
        sortHand(hand);

        // If leading fresh: prefer lowest straight, triple, pair, or lowest non-2 single
        if (tableCombo == null) {
            List<Card> bestLead = findBestLead(hand);
            if (bestLead != null && playCards(seat, bestLead, names)) return;
            // Fallback single
            for (Card c : hand) {
                if (playCards(seat, List.of(c), names)) return;
            }
            return;
        }

        // Try to beat current tableCombo
        List<Card> beat = findLowestBeating(hand, tableCombo);
        if (beat != null && playCards(seat, beat, names)) return;

        passTurn(seat, names);
    }

    private List<Card> findBestLead(List<Card> hand) {
        // Avoid leaving only a 2 as the last card!
        if (hand.size() == 1) return List.of(hand.get(0));

        // Try straight of length >= 3 first
        List<Card> straight = findStraight(hand, 3, -1);
        if (straight != null && !wouldLeaveOnlyTwo(hand, straight)) return straight;

        // Try lowest pair
        Map<Integer, List<Card>> byRank = groupByRank(hand);
        for (List<Card> grp : byRank.values()) {
            if (grp.size() == 3 && !wouldLeaveOnlyTwo(hand, grp)) return new ArrayList<>(grp);
        }
        for (List<Card> grp : byRank.values()) {
            if (grp.size() == 2 && grp.get(0).rank() != 2 && !wouldLeaveOnlyTwo(hand, grp)) return new ArrayList<>(grp);
        }
        // Play lowest single (or highest single if next player is on Báo 1!)
        int next = (currentTurn + 1) % seatCount;
        if (next == baoMotSeat) {
            for (int i = hand.size() - 1; i >= 0; i--) {
                List<Card> single = List.of(hand.get(i));
                if (!wouldLeaveOnlyTwo(hand, single)) return single;
            }
        }
        for (Card c : hand) {
            List<Card> single = List.of(c);
            if (!wouldLeaveOnlyTwo(hand, single)) return single;
        }
        return List.of(hand.get(0));
    }

    private boolean wouldLeaveOnlyTwo(List<Card> hand, List<Card> play) {
        if (play.size() == hand.size()) return play.stream().allMatch(c -> c.rank() == 2);
        List<Card> rem = new ArrayList<>(hand);
        rem.removeAll(play);
        return rem.stream().allMatch(c -> c.rank() == 2);
    }

    private List<Card> findLowestBeating(List<Card> hand, Combo target) {
        Map<Integer, List<Card>> byRank = groupByRank(hand);
        switch (target.type) {
            case SINGLE -> {
                for (Card c : hand) {
                    if (c.samPower() > target.highValue && !wouldLeaveOnlyTwo(hand, List.of(c))) {
                        return List.of(c);
                    }
                }
                // Check four-of-a-kind to chop a 2!
                if (target.highValue == 15) {
                    for (List<Card> grp : byRank.values()) {
                        if (grp.size() == 4) return new ArrayList<>(grp);
                    }
                }
            }
            case PAIR -> {
                for (List<Card> grp : byRank.values()) {
                    if (grp.size() >= 2 && grp.get(0).samPower() > target.highValue) {
                        List<Card> sub = grp.subList(0, 2);
                        if (!wouldLeaveOnlyTwo(hand, sub)) return new ArrayList<>(sub);
                    }
                }
            }
            case TRIPLE -> {
                for (List<Card> grp : byRank.values()) {
                    if (grp.size() >= 3 && grp.get(0).samPower() > target.highValue) {
                        List<Card> sub = grp.subList(0, 3);
                        if (!wouldLeaveOnlyTwo(hand, sub)) return new ArrayList<>(sub);
                    }
                }
            }
            case FOUR_OF_A_KIND -> {
                for (List<Card> grp : byRank.values()) {
                    if (grp.size() == 4 && grp.get(0).samPower() > target.highValue) {
                        return new ArrayList<>(grp);
                    }
                }
            }
            case STRAIGHT -> {
                return findStraight(hand, target.length, target.highValue);
            }
            default -> {}
        }
        return null;
    }

    private List<Card> findStraight(List<Card> hand, int len, int minHighExclusive) {
        Map<Integer, Card> onePerRank = new HashMap<>();
        for (Card c : hand) {
            onePerRank.putIfAbsent(c.rank(), c);
        }
        for (int start = 3; start <= 14 - len + 1; start++) {
            int high = start + len - 1;
            if (high <= minHighExclusive) continue;
            List<Card> seq = new ArrayList<>();
            boolean ok = true;
            for (int r = start; r <= high; r++) {
                Card c = onePerRank.get(r);
                if (c == null) { ok = false; break; }
                seq.add(c);
            }
            if (ok && !wouldLeaveOnlyTwo(hand, seq)) return seq;
        }
        return null;
    }

    private Map<Integer, List<Card>> groupByRank(List<Card> hand) {
        Map<Integer, List<Card>> map = new LinkedHashMap<>();
        for (Card c : hand) {
            map.computeIfAbsent(c.samPower(), k -> new ArrayList<>()).add(c);
        }
        return map;
    }

    public static String formatCards(List<Card> cards) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cards.size(); i++) {
            if (i > 0) sb.append(" ");
            sb.append(cards.get(i).display());
        }
        return sb.toString();
    }
}
