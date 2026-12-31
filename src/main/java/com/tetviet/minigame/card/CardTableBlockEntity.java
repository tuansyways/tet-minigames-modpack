package com.tetviet.minigame.card;

import com.tetviet.network.CardStateS2CPacket;
import com.tetviet.network.ModNetwork;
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
 * Server-authoritative Card Table (Chiếu Cói Tết) supporting both Sâm Lốc and Bài Tấn
 * with 2-4 real players and/or AI Villager Bots + optional item wagering (Hạt Dưa / Emerald / Fun mode)!
 */
public class CardTableBlockEntity extends BlockEntity {
    public static final int BET_FUN = 0;
    public static final int BET_XU_TET = 1;
    public static final int BET_EMERALD = 2;

    private static final String[] BOT_NAMES = {"Ông Đồ AI", "Bác Hàng Xóm", "Chú Ba Làng", "Cô Tư Tết"};

    private final List<Seat> seats = new ArrayList<>();
    private final Set<UUID> viewers = new HashSet<>();

    private CardGameMode mode = CardGameMode.SAM_LOC;
    private boolean allowTanPassOn = true;
    private int betMode = BET_FUN;
    private boolean inRound = false;
    private int potAmount = 0;
    private int botDelayTicks = 0;

    private final SamGameEngine sam = new SamGameEngine();
    private final TanGameEngine tan = new TanGameEngine();
    private final Random random = new Random();
    private String lobbyStatus = "Chọn Sâm Lốc hoặc Bài Tấn, thêm Bot Dân Làng rồi bấm Bắt Đầu!";

    public static class Seat {
        public UUID playerId; // null if bot
        public String name;
        public boolean isBot;

        public Seat(UUID playerId, String name, boolean isBot) {
            this.playerId = playerId;
            this.name = name;
            this.isBot = isBot;
        }
    }

    public CardTableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CARD_TABLE.get(), pos, state);
    }

    public void joinAndOpen(ServerPlayer player) {
        viewers.add(player.getUUID());
        if (findSeat(player.getUUID()) < 0 && !inRound && seats.size() < 4) {
            seats.add(new Seat(player.getUUID(), player.getName().getString(), false));
            // Auto-add 1 Villager Bot when first player sits down so they can click Start right away!
            if (seats.size() == 1) {
                seats.add(new Seat(null, BOT_NAMES[0], true));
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

    public void handleAction(ServerPlayer player, int actionType, List<Integer> cardIds) {
        viewers.add(player.getUUID());
        int seatIdx = findSeat(player.getUUID());

        switch (actionType) {
            case 0 -> { // Leave seat / close
                viewers.remove(player.getUUID());
                if (!inRound && seatIdx >= 0) {
                    seats.remove(seatIdx);
                    if (seats.stream().allMatch(s -> s.isBot)) seats.clear();
                }
                syncAll(false);
            }
            case 1 -> { // Switch mode Sam <-> Tan
                if (!inRound) {
                    mode = (mode == CardGameMode.SAM_LOC) ? CardGameMode.BAI_TAN : CardGameMode.SAM_LOC;
                    lobbyStatus = mode == CardGameMode.SAM_LOC ? "Đã chọn chế độ: Sâm Lốc (10 lá)" : "Đã chọn chế độ: Bài Tấn (8 lá)";
                    syncAll(false);
                }
            }
            case 2 -> { // Toggle Tan pass-on rule (Luật Chuyền)
                if (!inRound) {
                    allowTanPassOn = !allowTanPassOn;
                    lobbyStatus = allowTanPassOn ? "Luật Chuyền Bài Tấn: BẬT" : "Luật Chuyền Bài Tấn: TẮT";
                    syncAll(false);
                }
            }
            case 3 -> { // Cycle Bet Mode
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
            case 4 -> { // Add Bot
                if (!inRound && seats.size() < 4) {
                    String bName = BOT_NAMES[seats.size() % BOT_NAMES.length];
                    seats.add(new Seat(null, bName, true));
                    lobbyStatus = "Đã mời " + bName + " ngồi vào chiếu!";
                    syncAll(false);
                }
            }
            case 5 -> { // Remove last Bot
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
            case 6 -> { // Start new round
                startNewRound(player);
            }
            case 7 -> { // Play selected cards (Sam: play combo; Tan: attack / bồi / defend / chuyền)
                if (!inRound || seatIdx < 0) return;
                List<Card> chosen = cardIds.stream().map(Card::fromId).toList();
                boolean ok;
                if (mode == CardGameMode.SAM_LOC) {
                    ok = sam.playCards(seatIdx, chosen, seatNames());
                } else {
                    ok = tan.attackOrBoi(seatIdx, chosen, seatNames());
                }
                if (ok) {
                    playSound(SoundEvents.BOOK_PAGE_TURN, 1.0F);
                    checkRoundFinished();
                }
                syncAll(false);
            }
            case 8 -> { // Pass turn (Sam: Bỏ lượt; Tan: Xong lượt / thôi bồi)
                if (!inRound || seatIdx < 0) return;
                boolean ok = (mode == CardGameMode.SAM_LOC)
                        ? sam.passTurn(seatIdx, seatNames())
                        : tan.markDoneBoi(seatIdx, seatNames());
                if (ok) {
                    playSound(SoundEvents.UI_BUTTON_CLICK.get(), 0.7F);
                    checkRoundFinished();
                }
                syncAll(false);
            }
            case 9 -> { // Sam: Báo Sâm = YES
                if (!inRound || seatIdx < 0 || mode != CardGameMode.SAM_LOC) return;
                sam.decideBaoSam(seatIdx, true, seatNames());
                playSound(SoundEvents.NOTE_BLOCK_BELL.get(), 1.2F);
                syncAll(false);
            }
            case 10 -> { // Sam: Báo Sâm = NO
                if (!inRound || seatIdx < 0 || mode != CardGameMode.SAM_LOC) return;
                sam.decideBaoSam(seatIdx, false, seatNames());
                syncAll(false);
            }
            case 11 -> { // Tan: Ôm bài (Take cards)
                if (!inRound || seatIdx < 0 || mode != CardGameMode.BAI_TAN) return;
                if (tan.takeCards(seatIdx, seatNames())) {
                    playSound(SoundEvents.ITEM_PICKUP, 0.9F);
                    checkRoundFinished();
                }
                syncAll(false);
            }
            case 12 -> { // Tan: Đổi lá 2 Chủ
                if (!inRound || seatIdx < 0 || mode != CardGameMode.BAI_TAN) return;
                if (tan.swapTrumpTwo(seatIdx, seatNames())) {
                    playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2F);
                }
                syncAll(false);
            }
            case 13 -> { // Return to lobby
                inRound = false;
                lobbyStatus = "Đã quay về sảnh chiếu bài.";
                syncAll(false);
            }
        }
    }

    private void startNewRound(ServerPlayer initiator) {
        if (seats.size() < 2) {
            // Auto add a bot if alone
            seats.add(new Seat(null, BOT_NAMES[0], true));
        }

        // Collect optional item wager from real players (only if betMode != BET_FUN)
        potAmount = 0;
        if (betMode != BET_FUN && level instanceof ServerLevel serverLevel) {
            Item betItem = betMode == BET_XU_TET ? ModItems.XU_TET.get() : Items.EMERALD;
            int cost = betMode == BET_XU_TET ? 2 : 1;
            for (Seat s : seats) {
                if (!s.isBot) {
                    ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(s.playerId);
                    if (sp == null || (!sp.getAbilities().instabuild && countItem(sp, betItem) < cost)) {
                        lobbyStatus = "Người chơi " + s.name + " chưa đủ vật phẩm cược! Hãy chuyển về Chơi Vui hoặc thêm đồ.";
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
        botDelayTicks = 24;
        if (mode == CardGameMode.SAM_LOC) {
            sam.startRound(seats.size(), random, seatNames());
        } else {
            tan.startRound(seats.size(), allowTanPassOn, random, seatNames());
        }
        playSound(SoundEvents.BOOK_PAGE_TURN, 1.3F);
        syncAll(false);
    }

    private void checkRoundFinished() {
        boolean finished = (mode == CardGameMode.SAM_LOC && sam.phase == SamGameEngine.Phase.FINISHED)
                || (mode == CardGameMode.BAI_TAN && tan.phase == TanGameEngine.Phase.FINISHED);
        if (!finished) return;

        int winSeat = mode == CardGameMode.SAM_LOC ? sam.winnerSeat : tan.winnerSeat;
        playSound(SoundEvents.PLAYER_LEVELUP, 1.1F);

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

    public static void serverTick(Level level, BlockPos pos, BlockState state, CardTableBlockEntity be) {
        if (!be.inRound || be.seats.isEmpty()) return;

        if (be.botDelayTicks > 0) {
            be.botDelayTicks--;
            return;
        }

        boolean acted = false;
        if (be.mode == CardGameMode.SAM_LOC) {
            if (be.sam.phase == SamGameEngine.Phase.BAO_SAM) {
                for (int i = 0; i < be.seats.size(); i++) {
                    if (be.seats.get(i).isBot && !be.sam.baoSamDecided[i]) {
                        be.sam.performBotTurn(i, be.seatNames());
                        acted = true;
                        break;
                    }
                }
            } else if (be.sam.phase == SamGameEngine.Phase.PLAYING) {
                int cur = be.sam.currentTurn;
                if (cur >= 0 && cur < be.seats.size() && be.seats.get(cur).isBot) {
                    be.sam.performBotTurn(cur, be.seatNames());
                    acted = true;
                }
            }
        } else if (be.mode == CardGameMode.BAI_TAN && be.tan.phase == TanGameEngine.Phase.PLAYING) {
            acted = be.tan.stepBot(be.botFlags(), be.seatNames());
        }

        if (acted) {
            be.botDelayTicks = 24; // Smooth 1.2s pace so players can follow bot moves!
            be.playSound(SoundEvents.BOOK_PAGE_TURN, 0.9F);
            be.checkRoundFinished();
            be.syncAll(false);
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
            CardStateS2CPacket pkt = buildSnapshotFor(sp.getUUID(), openScreen);
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), pkt);
        }
    }

    private CardStateS2CPacket buildSnapshotFor(UUID viewerId, boolean openScreen) {
        int mySeat = findSeat(viewerId);
        List<String> names = new ArrayList<>();
        List<Integer> cardCounts = new ArrayList<>();
        List<Boolean> botList = new ArrayList<>();
        for (int i = 0; i < seats.size(); i++) {
            names.add(seats.get(i).name);
            botList.add(seats.get(i).isBot);
            if (!inRound) {
                cardCounts.add(0);
            } else if (mode == CardGameMode.SAM_LOC) {
                cardCounts.add(i < sam.hands.size() ? sam.hands.get(i).size() : 0);
            } else {
                cardCounts.add(i < tan.hands.size() ? tan.hands.get(i).size() : 0);
            }
        }

        List<Integer> myHand = new ArrayList<>();
        if (inRound && mySeat >= 0) {
            List<Card> h = (mode == CardGameMode.SAM_LOC) ? sam.hands.get(mySeat) : tan.hands.get(mySeat);
            for (Card c : h) myHand.add(c.id());
        }

        List<Integer> tableAttacks = new ArrayList<>();
        List<Integer> tableDefenses = new ArrayList<>();
        int phaseId = 0; // 0=lobby, 1=bao_sam, 2=playing, 3=finished
        int activeSeat = -1;
        int defenderSeat = -1;
        int trumpCardId = -1;
        int deckLeft = 0;
        int baoMotSeat = -1;
        String status = lobbyStatus;

        if (inRound) {
            if (mode == CardGameMode.SAM_LOC) {
                phaseId = sam.phase == SamGameEngine.Phase.BAO_SAM ? 1 : (sam.phase == SamGameEngine.Phase.PLAYING ? 2 : 3);
                activeSeat = sam.currentTurn;
                baoMotSeat = sam.baoMotSeat;
                status = sam.statusMessage;
                for (Card c : sam.tableCards) {
                    tableAttacks.add(c.id());
                    tableDefenses.add(-1);
                }
            } else {
                phaseId = tan.phase == TanGameEngine.Phase.PLAYING ? 2 : 3;
                activeSeat = tan.attackerSeat;
                defenderSeat = tan.defenderSeat;
                trumpCardId = tan.trumpCard != null ? tan.trumpCard.id() : -1;
                deckLeft = tan.deck.size();
                status = tan.statusMessage;
                for (TanGameEngine.TablePair p : tan.tablePairs) {
                    tableAttacks.add(p.attack.id());
                    tableDefenses.add(p.defense != null ? p.defense.id() : -1);
                }
            }
        }

        return new CardStateS2CPacket(
                worldPosition, openScreen, mode.id, allowTanPassOn, betMode, phaseId,
                mySeat, activeSeat, defenderSeat, trumpCardId, deckLeft, baoMotSeat,
                names, cardCounts, botList, myHand, tableAttacks, tableDefenses, status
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
