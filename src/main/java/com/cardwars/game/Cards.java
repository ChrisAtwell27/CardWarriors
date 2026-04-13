package com.cardwars.game;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Cards {
    public static final String MODEL_HUMANOID = "humanoid_creature";

    private static final Map<Integer, Card> BY_ID = new HashMap<>();

    public static final Card COOL_DOG = register(new Card(0, "Cool Dog", 1, 2, 3, MODEL_HUMANOID));
    public static final Card HUSKER_KNIGHT = register(new Card(1, "Husker Knight", 2, 3, 5, MODEL_HUMANOID));
    public static final Card CORN_PIG = register(new Card(2, "Corn Pig", 1, 1, 2, MODEL_HUMANOID));
    public static final Card ANCIENT_SCHOLAR = register(new Card(3, "Ancient Scholar", 2, 4, 4, MODEL_HUMANOID));

    private Cards() {}

    private static Card register(Card c) {
        BY_ID.put(c.id(), c);
        return c;
    }

    public static Card get(int id) {
        return BY_ID.get(id);
    }

    public static List<Integer> defaultDeck() {
        List<Integer> deck = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            deck.add(COOL_DOG.id());
            deck.add(HUSKER_KNIGHT.id());
            deck.add(CORN_PIG.id());
            deck.add(ANCIENT_SCHOLAR.id());
        }
        return deck;
    }
}
