package com.cardwars.game;

public enum PlayerSide {
    BLUE,
    CORN;

    public PlayerSide opposite() {
        return this == BLUE ? CORN : BLUE;
    }
}
