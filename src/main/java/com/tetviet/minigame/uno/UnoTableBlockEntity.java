package com.tetviet.minigame.uno;

import com.tetviet.network.ModNetwork;
import com.tetviet.network.UnoStateS2CPacket;
import com.tetviet.registry.ModBlockEntities;
import com.tetviet.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;

/**
 * Server-authoritative UNO Table supporting 2-4 players & AI Villager Bots,
 * optional Draw Stacking (+2/+4), and optional wagering (Fun / Xu Tết / Emerald).
 */
public class UnoTableBlockEntity extends BlockEntity {
    public static final int BET_FUN = 0;
    public static final int BET_XU_TET = 1;
    public static final int BET_EMERALD = 2;

    private static final String[] BOT_NAMES = {"Ông Đồ AI", "Bác Hàng Xóm", "Chú Ba Làng", "Cô Tư Tết"};

    public static class Seat {
        public UUID playerId;
        public String name;
        public boolean isBot;

        public Seat(UUID playerId, String name, boolean isBot) {
            this.playerId = playerId;
            this.name = name;
            this.isBot = isBot;
        }
    }

    private final List<Seat> seats = new ArrayList<>();
    private final Set<UUID> viewers = new HashSet<>();

    private boolean allowStacking = true;
    private int betMode = BET_FUN;
    private boolean inRound = false;
    private int potAmount = 0;
    private int botDelayTicks = 0;

    private final UnoGameEngine engine = new UnoGameEngine();
    private final Random random = new Random();
    private String lobbyStatus = "Mời bạn bè hoặc Bot Dân Làng (2-4 người) rồi bấm Bắt Đầu UNO!";

    public UnoTableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.UNO_TABLE.get(), pos, state);
    }

    public void joinAndOpen(ServerPlayer player) {
        viewers.add(player.getUUID());
        if (findSeat(player.getUUID()) < 0 && !inRound && seats.size() < 4) {
            seats.add(new Seat(player.getUUID(), player.getName().getString(), false));
            if (seats.size() == 1) {
                // Auto-invite 2 Villager Bots so a 3-player UNO game (Reverse shines!) is ready right away!
                seats.add(new Seat(null, BOT_NAMES[0], true));
                seats.add(new Seat(null, BOT_NAMES[1], true));
            }
        }
        syncAll(true);
    }

    public int findSeat(UUID id) {
        for (int i = 0; i < seats.size(); i++) {
            if (!seats.get(i).isBot && id.equals(seats.get(i).playerId)) return i;
        }
        return -1;
    }

    private String[] seatNames() {
        String[] arr = new String[seats.size()];
        for (int i = 0; i < seats.size(); i++) arr[i] = seats.get(i).name;
        return arr;
    }

    private boolean[] botFlags() {
        boolean[] arr = new boolean[seats.size()];
        for (int i = 0; i < seats.size(); i++) arr[i] = seats.get(i).isBot;
        return arr;
    }

    /**
     * Actions:
     * 0 = Leave / close
     * 1 = Toggle Stacking (+2/+4)
     * 2 = Cycle Bet Mode
     * 3 = Add Bot
     * 4 = Remove Bot
     * 5 = Start New Round
     * 6 = Play Card (arg1 = cardUid, arg2 = chosenColor 0..3)
     * 7 = Draw Card / Accept Penalty
     * 8 = Pass after drawing a playable card
     * 9 = Call UNO!
     * 10 = Catch forgotten UNO!
     * 11 = Return to Lobby
     */
    public void handleAction(ServerPlayer player, int actionType, int arg1, int arg2) {
        viewers.add(player.getUUID());
        int seatIdx = findSeat(player.getUUID());

        switch (actionType) {
            case 0 -> {
                viewers.remove(player.getUUID());
                if (!inRound && seatIdx >= 0) {
                    seats.remove(seatIdx);
                    if (seats.stream().allMatch(s -> s.isBot)) seats.clear();
                }
                syncAll(false);
            }
            case 1 -> {
                if (!inRound) {
                    allowStacking = !allowStacking;
                    lobbyStatus = allowStacking ? "Luật Cộng Dồn +2 / +4: BẬT" : "Luật Cộng Dồn +2 / +4: TẮT";
                    syncAll(false);
                }
            }
            case 2 -> {
                if (!inRound) {
                    betMode = (betMode + 1) % 3;
                    lobbyStatus = switch (betMode) {
                        case BET_XU_TET -> "Cược vui: 2 Xu Tết / người";
                        case BET_EMERALD -> "Cược vui: 1 Ngọc Lục Bảo / người";
                        default -> "Chế độ: Chơi Vui (Không cược)";
                    };
                    syncAll(false);
                }
            }
            case 3 -> {
                if (!inRound && seats.size() < 4) {
                    String bName = BOT_NAMES[seats.size() % BOT_NAMES.length];
                    seats.add(new Seat(null, bName, true));
                    lobbyStatus = "Đã mời " + bName + " ngồi vào bàn UNO!";
                    syncAll(false);
                }
            }
            case 4 -> {
                if (!inRound) {
                    for (int i = seats.size() - 1; i >= 0; i--) {
                        if (seats.get(i).isBot) {
                            seats.remove(i);
                            lobbyStatus = "Đã cho 1 Bot Dân Làng nghỉ giải lao.";
                            break;
                        }
                    }
                    syncAll(false);
                }
            }
            case 5 -> startNewRound();
            case 6 -> {
                if (!inRound || seatIdx < 0) return;
                if (engine.playCard(seatIdx, arg1, arg2, seatNames())) {
                    botDelayTicks = 22;
                    playSoundForEvent(engine.lastEventCode);
                    checkRoundFinished();
                }
                syncAll(false);
            }
            case 7 -> {
                if (!inRound || seatIdx < 0) return;
                if (engine.drawAction(seatIdx, seatNames())) {
                    botDelayTicks = 22;
                    playSound(SoundEvents.BOOK_PAGE_TURN, 0.9F);
                }
                syncAll(false);
            }
            case 8 -> {
                if (!inRound || seatIdx < 0) return;
                if (engine.passAfterDraw(seatIdx, seatNames())) {
                    botDelayTicks = 18;
                    playSound(SoundEvents.UI_BUTTON_CLICK.get(), 0.85F);
                }
                syncAll(false);
            }
            case 9 -> {
                if (!inRound || seatIdx < 0) return;
                if (engine.callUno(seatIdx, seatNames())) {
                    playSound(SoundEvents.NOTE_BLOCK_BELL.get(), 1.5F);
                }
                syncAll(false);
            }
            case 10 -> {
                if (!inRound || seatIdx < 0) return;
                if (engine.catchUno(seatIdx, seatNames())) {
                    playSound(SoundEvents.ANVIL_LAND, 1.3F);
                }
                syncAll(false);
            }
            case 11 -> {
                inRound = false;
                lobbyStatus = "Đã quay về sảnh bàn UNO.";
                syncAll(false);
            }
        }
    }

    private void startNewRound() {
        if (seats.size() < 2) {
            seats.add(new Seat(null, BOT_NAMES[0], true));
        }

        potAmount = 0;
        if (betMode != BET_FUN && level instanceof ServerLevel serverLevel) {
            Item betItem = betMode == BET_XU_TET ? ModItems.XU_TET.get() : Items.EMERALD;
            int cost = betMode == BET_XU_TET ? 2 : 1;
            for (Seat s : seats) {
                if (!s.isBot) {
                    ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(s.playerId);
                    if (sp == null || (!sp.getAbilities().instabuild && countItem(sp, betItem) < cost)) {
                        lobbyStatus = "Người chơi " + s.name + " chưa đủ vật phẩm cược! Hãy chuyển Chơi Vui hoặc thêm đồ.";
                        syncAll(false);
                        return;
                    }
                }
            }
            for (Seat s : seats) {
                if (!s.isBot) {
                    ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(s.playerId);
                    if (sp != null && !sp.getAbilities().instabuild) {
                        consumeItem(sp, betItem, cost);
                    }
                }
                potAmount += cost;
            }
        }

        inRound = true;
        botDelayTicks = 28;
        engine.startRound(seats.size(), allowStacking, random, seatNames());
        playSound(SoundEvents.BOOK_PAGE_TURN, 1.3F);
        syncAll(false);
    }

    private void checkRoundFinished() {
        if (engine.phase != UnoGameEngine.Phase.FINISHED) return;
        playSound(SoundEvents.PLAYER_LEVELUP, 1.15F);
        int winSeat = engine.winnerSeat;
        if (potAmount > 0 && winSeat >= 0 && winSeat < seats.size() && level instanceof ServerLevel serverLevel) {
            Seat winner = seats.get(winSeat);
            if (!winner.isBot) {
                ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(winner.playerId);
                if (sp != null) {
                    Item betItem = betMode == BET_XU_TET ? ModItems.XU_TET.get() : Items.EMERALD;
                    ItemStack reward = new ItemStack(betItem, potAmount);
                    if (!sp.getInventory().add(reward)) sp.drop(reward, false);
                }
            }
            potAmount = 0;
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, UnoTableBlockEntity be) {
        if (!be.inRound || be.seats.isEmpty() || be.engine.phase != UnoGameEngine.Phase.PLAYING) return;

        if (be.botDelayTicks > 0) {
            be.botDelayTicks--;
            return;
        }

        boolean acted = be.engine.stepBot(be.botFlags(), be.seatNames());
        if (acted) {
            be.botDelayTicks = 24; // ~1.2s readable tempo
            be.playSoundForEvent(be.engine.lastEventCode);
            be.checkRoundFinished();
            be.syncAll(false);
        }
    }

    private void playSoundForEvent(int evt) {
        switch (evt) {
            case UnoGameEngine.EVT_REVERSE -> playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.3F);
            case UnoGameEngine.EVT_SKIP -> playSound(SoundEvents.NOTE_BLOCK_BASS.get(), 0.7F);
            case UnoGameEngine.EVT_DRAW_PENALTY -> playSound(SoundEvents.NOTE_BLOCK_PLING.get(), 0.85F);
            case UnoGameEngine.EVT_WILD -> playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F);
            case UnoGameEngine.EVT_UNO_CALL -> playSound(SoundEvents.NOTE_BLOCK_BELL.get(), 1.5F);
            case UnoGameEngine.EVT_UNO_CATCH -> playSound(SoundEvents.ANVIL_LAND, 1.25F);
            case UnoGameEngine.EVT_WIN -> playSound(SoundEvents.PLAYER_LEVELUP, 1.2F);
            default -> playSound(SoundEvents.BOOK_PAGE_TURN, 1.05F);
        }
    }

    private void syncAll(boolean openScreen) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        Iterator<UUID> it = viewers.iterator();
        while (it.hasNext()) {
            UUID uid = it.next();
            ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(uid);
            if (sp == null || sp.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) > 256.0D) {
                it.remove();
                continue;
            }
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), buildSnapshotFor(sp.getUUID(), openScreen));
        }
    }

    private UnoStateS2CPacket buildSnapshotFor(UUID viewerId, boolean openScreen) {
        int mySeat = findSeat(viewerId);
        List<String> names = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        List<Boolean> bots = new ArrayList<>();
        List<Boolean> unoFlags = new ArrayList<>();

        for (int i = 0; i < seats.size(); i++) {
            names.add(seats.get(i).name);
            bots.add(seats.get(i).isBot);
            if (!inRound || i >= engine.hands.size()) {
                counts.add(0);
                unoFlags.add(false);
            } else {
                counts.add(engine.hands.get(i).size());
                unoFlags.add(i < engine.calledUno.length && engine.calledUno[i]);
            }
        }

        List<Integer> myHand = new ArrayList<>();
        List<Integer> playable = new ArrayList<>();
        if (inRound && mySeat >= 0 && mySeat < engine.hands.size()) {
            for (UnoCard c : engine.hands.get(mySeat)) myHand.add(c.uid());
            playable.addAll(engine.getPlayableCardUids(mySeat));
        }

        int phaseId = !inRound ? 0 : (engine.phase == UnoGameEngine.Phase.PLAYING ? 1 : 2);
        int topDiscardUid = (inRound && !engine.discardPile.isEmpty()) ? engine.topDiscard().uid() : -1;
        int prevDiscardUid = (inRound && engine.discardPile.size() >= 2) ? engine.discardPile.get(engine.discardPile.size() - 2).uid() : -1;
        int catchableSeat = inRound ? engine.findCatchableUnoSeat(mySeat) : -1;
        boolean canCallUno = inRound && engine.canCallUno(mySeat);

        return new UnoStateS2CPacket(
                worldPosition, openScreen, allowStacking, betMode, phaseId,
                mySeat, inRound ? engine.currentTurn : -1, inRound ? engine.direction : 1,
                inRound ? engine.activeColor : 0, topDiscardUid, prevDiscardUid,
                inRound ? engine.drawPile.size() : 0, inRound ? engine.pendingDraw : 0,
                inRound ? engine.drawnPlayableCardId : -1, canCallUno, catchableSeat,
                inRound ? engine.winnerSeat : -1,
                inRound ? engine.lastEventCode : 0, inRound ? engine.lastActorSeat : -1,
                inRound ? engine.lastEventValue : 0, inRound ? engine.eventSeq : 0,
                names, counts, bots, unoFlags, myHand, playable,
                inRound ? engine.statusMessage : lobbyStatus
        );
    }

    private void playSound(net.minecraft.sounds.SoundEvent sound, float pitch) {
        if (level != null) {
            level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.75F, pitch);
        }
    }

    private static int countItem(ServerPlayer player, Item item) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(item)) total += st.getCount();
        }
        return total;
    }

    private static void consumeItem(ServerPlayer player, Item item, int amount) {
        int rem = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && rem > 0; i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(item)) {
                int take = Math.min(rem, st.getCount());
                st.shrink(take);
                rem -= take;
            }
        }
    }
}
