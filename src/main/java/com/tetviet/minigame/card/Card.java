package com.tetviet.minigame.card;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Standard 52-card Tú Lơ Khơ deck model.
 * rank: 2..14 (2..10, 11=J, 12=Q, 13=K, 14=A)
 * suit: 0=Bích (Spade), 1=Chuồn (Club), 2=Rô (Diamond), 3=Cơ (Heart)
 */
public record Card(int rank, int suit) {
    public int id() {
        return (rank - 2) * 4 + suit;
    }

    public static Card fromId(int id) {
        int r = (id / 4) + 2;
        int s = id % 4;
        return new Card(Math.max(2, Math.min(14, r)), Math.max(0, Math.min(3, s)));
    }

    /** Power in Sâm Lốc: 3..A, then 2 is highest (15). */
    public int samPower() {
        return rank == 2 ? 15 : rank;
    }

    /** Power in Bài Tấn: 2 is lowest (2), Ace is highest (14). */
    public int tanPower() {
        return rank;
    }

    public boolean isRed() {
        return suit == 2 || suit == 3;
    }

    public String rankLabel() {
        return switch (rank) {
            case 11 -> "J";
            case 12 -> "Q";
            case 13 -> "K";
            case 14 -> "A";
            default -> String.valueOf(rank);
        };
    }

    public String suitSymbol() {
        return switch (suit) {
            case 0 -> "♠";
            case 1 -> "♣";
            case 2 -> "♦";
            default -> "♥";
        };
    }

    public String display() {
        return rankLabel() + suitSymbol();
    }

    public static List<Card> createShuffledDeck(Random random) {
        List<Card> deck = new ArrayList<>(52);
        for (int r = 2; r <= 14; r++) {
            for (int s = 0; s < 4; s++) {
                deck.add(new Card(r, s));
            }
        }
        Collections.shuffle(deck, random);
        return deck;
    }
}
