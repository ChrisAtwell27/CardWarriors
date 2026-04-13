package com.cardwars.block;

import com.cardwars.game.Card;
import com.cardwars.game.Cards;
import com.cardwars.game.MatchPhase;
import com.cardwars.game.MatchState;
import com.cardwars.game.PlayerSide;
import com.cardwars.network.ModNetwork;
import com.cardwars.network.SyncMatchStatePacket;
import com.cardwars.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.network.PacketDistributor;

import java.util.List;
import java.util.UUID;

public class PlaymatBlockEntity extends BlockEntity {
    private static final int BOT_ACTION_DELAY_TICKS = 20;

    private final MatchState match = new MatchState();
    private PlayerSide botSide;
    private int botCooldown = BOT_ACTION_DELAY_TICKS;

    public PlaymatBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLAYMAT.get(), pos, state);
    }

    public MatchState getMatch() {
        return match;
    }

    public void onRightClick(ServerPlayer player, PlayerSide clickedSide) {
        if (match.phase() != MatchPhase.WAITING) return;
        UUID uuid = player.getUUID();
        PlayerSide existing = match.sideOf(uuid);
        if (existing == null) {
            match.seatPlayer(uuid, clickedSide);
            setChanged();
            broadcastState();
        } else {
            addBot();
        }
    }

    public void addBot() {
        if (match.phase() != MatchPhase.WAITING) return;
        PlayerSide empty;
        if (match.getPlayer(PlayerSide.BLUE) == null) empty = PlayerSide.BLUE;
        else if (match.getPlayer(PlayerSide.CORN) == null) empty = PlayerSide.CORN;
        else return;

        UUID botUuid = new UUID(0L, worldPosition.asLong() ^ 0xB07L);
        botSide = empty;
        botCooldown = BOT_ACTION_DELAY_TICKS;
        match.seatPlayer(botUuid, empty);
        setChanged();
        broadcastState();
    }

    public void tryPlayCard(ServerPlayer player, int handIndex, int lane) {
        PlayerSide side = match.sideOf(player.getUUID());
        if (side == null) return;
        if (match.playCard(side, handIndex, lane)) {
            setChanged();
            broadcastState();
        }
    }

    public void tryEndTurn(ServerPlayer player) {
        PlayerSide side = match.sideOf(player.getUUID());
        if (side == null) return;
        if (match.endTurn(side)) {
            setChanged();
            broadcastState();
        }
    }

    public void serverTick(ServerLevel level) {
        if (botSide == null) return;
        if (match.phase() != MatchPhase.PLAYING) return;
        if (match.currentTurn() != botSide) return;
        if (--botCooldown > 0) return;
        botCooldown = BOT_ACTION_DELAY_TICKS;
        runBotStep();
    }

    private void runBotStep() {
        List<Integer> hand = match.hand(botSide);
        int ap = match.ap(botSide);

        int bestHandIdx = -1;
        for (int i = 0; i < hand.size(); i++) {
            Card c = Cards.get(hand.get(i));
            if (c == null) continue;
            if (c.cost() <= ap) { bestHandIdx = i; break; }
        }

        if (bestHandIdx < 0) {
            if (match.endTurn(botSide)) {
                setChanged();
                broadcastState();
            }
            return;
        }

        int targetLane = -1;
        for (int i = 0; i < MatchState.LANES; i++) {
            if (match.getLane(i).getCreature(botSide) < 0) { targetLane = i; break; }
        }
        if (targetLane < 0) targetLane = 0;

        if (match.playCard(botSide, bestHandIdx, targetLane)) {
            setChanged();
            broadcastState();
        }
    }

    public void broadcastState() {
        if (!(level instanceof ServerLevel sl)) return;
        for (ServerPlayer p : sl.players()) {
            PlayerSide pSide = match.sideOf(p.getUUID());
            if (pSide == null) continue;
            SyncMatchStatePacket pkt = new SyncMatchStatePacket(worldPosition, match.toTagFor(pSide));
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), pkt);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Match", match.toTag());
        if (botSide != null) tag.putString("BotSide", botSide.name());
        tag.putInt("BotCooldown", botCooldown);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Match")) match.fromTag(tag.getCompound("Match"));
        botSide = tag.contains("BotSide") ? PlayerSide.valueOf(tag.getString("BotSide")) : null;
        botCooldown = tag.contains("BotCooldown") ? tag.getInt("BotCooldown") : BOT_ACTION_DELAY_TICKS;
    }
}
