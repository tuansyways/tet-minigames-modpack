package com.tetviet.minigame.card;

public enum CardGameMode {
    SAM_LOC(0),
    BAI_TAN(1);

    public final int id;

    CardGameMode(int id) {
        this.id = id;
    }

    public static CardGameMode byId(int id) {
        return id == 1 ? BAI_TAN : SAM_LOC;
    }
}
