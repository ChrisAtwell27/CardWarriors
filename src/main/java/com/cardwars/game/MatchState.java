package com.cardwars.game;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

public class MatchState {
    public static final int STARTING_HP = 25;
    public static final int AP_PER_TURN = 2;
    public static final int STARTING_HAND = 7;
    public static final int LANES = 4;

    public enum JoinResult { REJECTED, JOINED, STARTED }

    private UUID bluePlayer;
    private UUID cornPlayer;
    private MatchPhase phase = MatchPhase.WAITING;
    private PlayerSide currentTurn;
    private int hpBlue = STARTING_HP;
    private int hpCorn = STARTING_HP;
    private int apBlue = 0;
    private int apCorn = 0;
    private List<Integer> deckBlue = new ArrayList<>();
    private List<Integer> deckCorn = new ArrayList<>();
    private List<Integer> handBlue = new ArrayList<>();
    private List<Integer> handCorn = new ArrayList<>();
    private final Lane[] lanes = { new Lane(), new Lane(), new Lane(), new Lane() };
    private final Random rng = new Random();

    public JoinResult seatPlayer(UUID uuid, PlayerSide requested) {
        if (phase != MatchPhase.WAITING) {
            if (uuid.equals(bluePlayer) || uuid.equals(cornPlayer)) return JoinResult.JOINED;
            return JoinResult.REJECTED;
        }
        UUID existing = requested == PlayerSide.BLUE ? bluePlayer : cornPlayer;
        if (existing != null) {
            if (existing.equals(uuid)) return JoinResult.JOINED;
            return JoinResult.REJECTED;
        }
        if (requested == PlayerSide.BLUE) bluePlayer = uuid;
        else cornPlayer = uuid;

        if (bluePlayer != null && cornPlayer != null) {
            start();
            return JoinResult.STARTED;
        }
        return JoinResult.JOINED;
    }

    private void start() {
        deckBlue = Cards.defaultDeck();
        deckCorn = Cards.defaultDeck();
        Collections.shuffle(deckBlue, rng);
        Collections.shuffle(deckCorn, rng);
        drawN(PlayerSide.BLUE, STARTING_HAND);
        drawN(PlayerSide.CORN, STARTING_HAND);
        currentTurn = rng.nextBoolean() ? PlayerSide.BLUE : PlayerSide.CORN;
        setAp(currentTurn, AP_PER_TURN);
        phase = MatchPhase.PLAYING;
    }

    private void drawN(PlayerSide side, int n) {
        List<Integer> hand = hand(side);
        List<Integer> deck = deck(side);
        for (int i = 0; i < n && !deck.isEmpty(); i++) {
            hand.add(deck.remove(deck.size() - 1));
        }
    }

    public boolean playCard(PlayerSide side, int handIndex, int laneIndex) {
        if (phase != MatchPhase.PLAYING || side != currentTurn) return false;
        if (handIndex < 0 || handIndex >= hand(side).size()) return false;
        if (laneIndex < 0 || laneIndex >= LANES) return false;
        int cardId = hand(side).get(handIndex);
        Card card = Cards.get(cardId);
        if (card == null) return false;
        int ap = ap(side);
        if (ap < card.cost()) return false;
        Lane lane = lanes[laneIndex];
        lane.setCreature(side, cardId, card.hp());
        hand(side).remove(handIndex);
        setAp(side, ap - card.cost());
        return true;
    }

    public boolean endTurn(PlayerSide side) {
        if (phase != MatchPhase.PLAYING || side != currentTurn) return false;
        PlayerSide opponent = side.opposite();
        for (Lane lane : lanes) {
            int attackerId = lane.getCreature(side);
            if (attackerId < 0) continue;
            Card c = Cards.get(attackerId);
            if (c == null) continue;
            int defenderId = lane.getCreature(opponent);
            if (defenderId < 0) {
                damagePlayer(opponent, c.attack());
            } else {
                int newHp = lane.getCreatureHp(opponent) - c.attack();
                if (newHp <= 0) lane.clearCreature(opponent);
                else lane.setCreatureHp(opponent, newHp);
            }
        }
        if (hp(opponent) <= 0) {
            phase = MatchPhase.ENDED;
            return true;
        }
        currentTurn = opponent;
        setAp(currentTurn, AP_PER_TURN);
        drawN(currentTurn, 1);
        return true;
    }

    public List<Integer> hand(PlayerSide s) { return s == PlayerSide.BLUE ? handBlue : handCorn; }
    public List<Integer> deck(PlayerSide s) { return s == PlayerSide.BLUE ? deckBlue : deckCorn; }
    public int ap(PlayerSide s) { return s == PlayerSide.BLUE ? apBlue : apCorn; }
    public int hp(PlayerSide s) { return s == PlayerSide.BLUE ? hpBlue : hpCorn; }

    public void setAp(PlayerSide s, int v) {
        if (s == PlayerSide.BLUE) apBlue = v;
        else apCorn = v;
    }

    public void setHp(PlayerSide s, int v) {
        if (s == PlayerSide.BLUE) hpBlue = v;
        else hpCorn = v;
    }

    public void damagePlayer(PlayerSide s, int v) {
        setHp(s, Math.max(0, hp(s) - v));
    }

    public UUID getPlayer(PlayerSide s) { return s == PlayerSide.BLUE ? bluePlayer : cornPlayer; }
    public PlayerSide sideOf(UUID uuid) {
        if (uuid == null) return null;
        if (uuid.equals(bluePlayer)) return PlayerSide.BLUE;
        if (uuid.equals(cornPlayer)) return PlayerSide.CORN;
        return null;
    }
    public PlayerSide currentTurn() { return currentTurn; }
    public MatchPhase phase() { return phase; }
    public Lane getLane(int i) { return lanes[i]; }
    public Lane[] getLanes() { return lanes; }

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        if (bluePlayer != null) t.putUUID("BluePlayer", bluePlayer);
        if (cornPlayer != null) t.putUUID("CornPlayer", cornPlayer);
        t.putString("Phase", phase.name());
        if (currentTurn != null) t.putString("Turn", currentTurn.name());
        t.putInt("HpBlue", hpBlue);
        t.putInt("HpCorn", hpCorn);
        t.putInt("ApBlue", apBlue);
        t.putInt("ApCorn", apCorn);
        t.putIntArray("DeckBlue", toIntArray(deckBlue));
        t.putIntArray("DeckCorn", toIntArray(deckCorn));
        t.putIntArray("HandBlue", toIntArray(handBlue));
        t.putIntArray("HandCorn", toIntArray(handCorn));
        ListTag lanesTag = new ListTag();
        for (Lane l : lanes) lanesTag.add(l.toTag());
        t.put("Lanes", lanesTag);
        return t;
    }

    public CompoundTag toTagFor(PlayerSide viewer) {
        CompoundTag t = toTag();
        if (viewer == null) return t;
        PlayerSide opp = viewer.opposite();
        List<Integer> oppHand = hand(opp);
        int[] redacted = new int[oppHand.size()];
        for (int i = 0; i < redacted.length; i++) redacted[i] = -1;
        if (opp == PlayerSide.BLUE) t.putIntArray("HandBlue", redacted);
        else t.putIntArray("HandCorn", redacted);
        return t;
    }

    public void fromTag(CompoundTag t) {
        bluePlayer = t.hasUUID("BluePlayer") ? t.getUUID("BluePlayer") : null;
        cornPlayer = t.hasUUID("CornPlayer") ? t.getUUID("CornPlayer") : null;
        phase = t.contains("Phase") ? MatchPhase.valueOf(t.getString("Phase")) : MatchPhase.WAITING;
        currentTurn = t.contains("Turn") ? PlayerSide.valueOf(t.getString("Turn")) : null;
        hpBlue = t.getInt("HpBlue");
        hpCorn = t.getInt("HpCorn");
        apBlue = t.getInt("ApBlue");
        apCorn = t.getInt("ApCorn");
        deckBlue = fromIntArray(t.getIntArray("DeckBlue"));
        deckCorn = fromIntArray(t.getIntArray("DeckCorn"));
        handBlue = fromIntArray(t.getIntArray("HandBlue"));
        handCorn = fromIntArray(t.getIntArray("HandCorn"));
        ListTag lanesTag = t.getList("Lanes", Tag.TAG_COMPOUND);
        for (int i = 0; i < LANES && i < lanesTag.size(); i++) {
            lanes[i].fromTag(lanesTag.getCompound(i));
        }
    }

    private static int[] toIntArray(List<Integer> list) {
        int[] arr = new int[list.size()];
        for (int i = 0; i < list.size(); i++) arr[i] = list.get(i);
        return arr;
    }

    private static List<Integer> fromIntArray(int[] arr) {
        List<Integer> l = new ArrayList<>(arr.length);
        for (int x : arr) l.add(x);
        return l;
    }
}
