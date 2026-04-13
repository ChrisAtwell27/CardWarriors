package com.cardwars.game;

import net.minecraft.nbt.CompoundTag;

public class Lane {
    private int blueCreatureId = -1;
    private int cornCreatureId = -1;
    private int blueCreatureHp = 0;
    private int cornCreatureHp = 0;

    public int getCreature(PlayerSide s) {
        return s == PlayerSide.BLUE ? blueCreatureId : cornCreatureId;
    }

    public int getCreatureHp(PlayerSide s) {
        return s == PlayerSide.BLUE ? blueCreatureHp : cornCreatureHp;
    }

    public void setCreature(PlayerSide s, int id, int hp) {
        if (s == PlayerSide.BLUE) {
            blueCreatureId = id;
            blueCreatureHp = hp;
        } else {
            cornCreatureId = id;
            cornCreatureHp = hp;
        }
    }

    public void setCreatureHp(PlayerSide s, int hp) {
        if (s == PlayerSide.BLUE) blueCreatureHp = hp;
        else cornCreatureHp = hp;
    }

    public void clearCreature(PlayerSide s) {
        setCreature(s, -1, 0);
    }

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putInt("BC", blueCreatureId);
        t.putInt("CC", cornCreatureId);
        t.putInt("BH", blueCreatureHp);
        t.putInt("CH", cornCreatureHp);
        return t;
    }

    public void fromTag(CompoundTag t) {
        blueCreatureId = t.getInt("BC");
        cornCreatureId = t.getInt("CC");
        blueCreatureHp = t.getInt("BH");
        cornCreatureHp = t.getInt("CH");
    }
}
