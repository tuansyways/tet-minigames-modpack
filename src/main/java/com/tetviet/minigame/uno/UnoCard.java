package com.tetviet.minigame.uno;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Standard 108-card UNO deck with unique per-card uid (0..107) for silky-smooth GUI card animations.
 *
 * Colors:
 *  0 = RED (Đỏ)
 *  1 = YELLOW (Vàng)
 *  2 = GREEN (Xanh Lá)
 *  3 = BLUE (Xanh Dương)
 *  4 = WILD (Đen / Đổi Màu)
 *
 * Types (matching uno_symbols.png cell index 0..14):
 *  0..9 = Number 0..9
 *  10   = SKIP (Cấm lượt ⊘)
 *  11   = REVERSE (Đổi chiều ⇄)
 *  12   = DRAW_TWO (+2)
 *  13   = WILD (Đổi màu)
 *  14   = WILD_DRAW_FOUR (Đổi màu +4)
 */
public record UnoCard(int uid, int color, int type) {
    public static final int COLOR_RED = 0;
    public static final int COLOR_YELLOW = 1;
    public static final int COLOR_GREEN = 2;
    public static final int COLOR_BLUE = 3;
    public static final int COLOR_WILD = 4;

    public static final int TYPE_SKIP = 10;
    public static final int TYPE_REVERSE = 11;
    public static final int TYPE_DRAW_TWO = 12;
    public static final int TYPE_WILD = 13;
    public static final int TYPE_WILD_DRAW_FOUR = 14;

    public static UnoCard fromUid(int uid) {
        if (uid >= 100 && uid <= 103) {
            return new UnoCard(uid, COLOR_WILD, TYPE_WILD);
        }
        if (uid >= 104 && uid <= 107) {
            return new UnoCard(uid, COLOR_WILD, TYPE_WILD_DRAW_FOUR);
        }
        int clamped = Math.max(0, Math.min(99, uid));
        int color = clamped / 25;
        int offset = clamped % 25;
        int type;
        if (offset == 0) {
            type = 0;
        } else if (offset <= 18) {
            type = 1 + (offset - 1) / 2;
        } else if (offset <= 20) {
            type = TYPE_SKIP;
        } else if (offset <= 22) {
            type = TYPE_REVERSE;
        } else {
            type = TYPE_DRAW_TWO;
        }
        return new UnoCard(clamped, color, type);
    }

    public static List<UnoCard> createShuffledDeck(Random random) {
        List<UnoCard> deck = new ArrayList<>(108);
        for (int uid = 0; uid < 108; uid++) {
            deck.add(fromUid(uid));
        }
        Collections.shuffle(deck, random);
        return deck;
    }

    public boolean isWild() {
        return color == COLOR_WILD;
    }

    public int scorePoints() {
        if (type <= 9) return type;
        if (isWild()) return 50;
        return 20;
    }

    public String cornerLabel() {
        return switch (type) {
            case TYPE_SKIP -> "⊘";
            case TYPE_REVERSE -> "⇄";
            case TYPE_DRAW_TWO -> "+2";
            case TYPE_WILD -> "W";
            case TYPE_WILD_DRAW_FOUR -> "+4";
            default -> String.valueOf(type);
        };
    }

    public String displayVi() {
        if (type == TYPE_WILD) return "Đổi Màu";
        if (type == TYPE_WILD_DRAW_FOUR) return "Đổi Màu +4";
        String typeStr = switch (type) {
            case TYPE_SKIP -> "Cấm Lượt";
            case TYPE_REVERSE -> "Đổi Chiều";
            case TYPE_DRAW_TWO -> "+2";
            default -> String.valueOf(type);
        };
        return colorNameVi(color) + " " + typeStr;
    }

    public static String colorNameVi(int color) {
        return switch (color) {
            case COLOR_RED -> "Đỏ";
            case COLOR_YELLOW -> "Vàng";
            case COLOR_GREEN -> "Xanh Lá";
            case COLOR_BLUE -> "Xanh Dương";
            default -> "Đen";
        };
    }

    public static int colorRgb(int color) {
        return switch (color) {
            case COLOR_RED -> 0xFFDE2226;
            case COLOR_YELLOW -> 0xFFF2C218;
            case COLOR_GREEN -> 0xFF22A648;
            case COLOR_BLUE -> 0xFF1E6CDA;
            default -> 0xFF22222C;
        };
    }

    public static int colorDarkRgb(int color) {
        return switch (color) {
            case COLOR_RED -> 0xFF9E1418;
            case COLOR_YELLOW -> 0xFFB8860B;
            case COLOR_GREEN -> 0xFF146B2E;
            case COLOR_BLUE -> 0xFF124694;
            default -> 0xFF14141C;
        };
    }
}
