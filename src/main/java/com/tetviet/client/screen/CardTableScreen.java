package com.tetviet.client.screen;

import com.mojang.math.Axis;
import com.tetviet.TetVietMod;
import com.tetviet.minigame.card.Card;
import com.tetviet.minigame.card.CardTableBlockEntity;
import com.tetviet.minigame.card.TanGameEngine;
import com.tetviet.network.CardActionC2SPacket;
import com.tetviet.network.CardStateS2CPacket;
import com.tetviet.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

import java.util.*;

/**
 * Fully animated Vietnamese Tết Card Table GUI (Sâm Lốc & Bài Tấn):
 * - Staggered card dealing animation from center deck to hand & opponents
 * - Smooth spring hover/select lifting + smooth horizontal hand reflow when sorting/playing
 * - Flying card arc animations from player hand or opponent seat onto table with slap impact ring
 * - Draw / Ôm bài flying-to-hand animations + Báo Sâm / Báo 1 / Victory callouts & confetti!
 */
public class CardTableScreen extends Screen {
    private static final ResourceLocation SUITS_TEX = new ResourceLocation(TetVietMod.MOD_ID, "textures/gui/card_suits.png");
    private static final ResourceLocation CARD_BACK_TEX = new ResourceLocation(TetVietMod.MOD_ID, "textures/gui/card_back.png");

    private static final int CARD_W = 30;
    private static final int CARD_H = 44;

    private CardStateS2CPacket state;
    private final Set<Integer> selectedCardIds = new LinkedHashSet<>();
    private boolean sortBySuit = false;

    // Smooth per-card hand animations
    private final Map<Integer, Float> cardLift = new HashMap<>();
    private final Map<Integer, Float> cardCurrentX = new HashMap<>();
    private final Map<Integer, Float> cardCurrentY = new HashMap<>();
    private final Map<Integer, Integer> dealRevealDelay = new HashMap<>();

    // Flying cards (dealing to opponents, playing to table, drawing from deck)
    private static class FlyingCard {
        int cardId; // -1 = card back
        float startX, startY, endX, endY;
        float startRot, endRot;
        int delay, age, duration;
        boolean slapOnLand;
        boolean isTrump;

        FlyingCard(int cardId, float sx, float sy, float ex, float ey, float sr, float er,
                   int delay, int duration, boolean slapOnLand, boolean isTrump) {
            this.cardId = cardId;
            this.startX = sx; this.startY = sy; this.endX = ex; this.endY = ey;
            this.startRot = sr; this.endRot = er;
            this.delay = delay; this.duration = duration;
            this.slapOnLand = slapOnLand; this.isTrump = isTrump;
        }
    }

    private final List<FlyingCard> flyingCards = new ArrayList<>();
    private final Set<Integer> hiddenTableAttackIndices = new HashSet<>();
    private final Set<Integer> hiddenTableDefenseIndices = new HashSet<>();
    private final Map<FlyingCard, Integer> flyingToTableAttackIdx = new HashMap<>();
    private final Map<FlyingCard, Integer> flyingToTableDefIdx = new HashMap<>();

    private final TetGuiFx fx = new TetGuiFx();
    private int animTick = 0;

    public CardTableScreen(CardStateS2CPacket initialState) {
        super(Component.translatable("screen.tetviet.card_table"));
        this.state = initialState;
    }

    public BlockPos getTablePos() {
        return state.pos();
    }

    private int panelW() { return Math.min(420, Math.max(320, this.width - 16)); }
    private int panelH() { return Math.min(254, Math.max(210, this.height - 14)); }
    private int panelLeft() { return this.width / 2 - panelW() / 2; }
    private int panelTop() { return (this.height - panelH()) / 2; }

    private float[] getSeatBadgeCenter(int seatIdx) {
        int seatCount = Math.max(1, state.seatNames().size());
        int badgeW = Math.min(96, (panelW() - 24) / seatCount - 4);
        int totalW = seatCount * (badgeW + 4) - 4;
        int sx = this.width / 2 - totalW / 2 + seatIdx * (badgeW + 4);
        return new float[]{sx + badgeW / 2.0F, panelTop() + 41.0F};
    }

    private float[] getTableSlotPos(int idx, int total, boolean isDefense) {
        int cx = this.width / 2;
        int tableY = panelTop() + 75;
        if (state.modeId() == 1) {
            int usableW = panelW() - 120;
            int spacing = total <= 1 ? 0 : Math.max(14, Math.min(48, (usableW - CARD_W - 10) / (total - 1)));
            int totalSpan = (total - 1) * spacing + CARD_W + 9;
            int startX = Math.max(panelLeft() + 74, cx - totalSpan / 2 + 26);
            float x = startX + idx * spacing + (isDefense ? 9 : 0);
            float y = tableY + (isDefense ? 13 : 0);
            return new float[]{x, y};
        } else {
            int step = Math.min(32, (panelW() - 60) / Math.max(1, total));
            int startX = cx - ((total - 1) * step + CARD_W) / 2;
            return new float[]{startX + idx * step, tableY + 10};
        }
    }

    public void updateState(CardStateS2CPacket newState) {
        CardStateS2CPacket old = this.state;
        this.state = newState;
        selectedCardIds.retainAll(newState.myHand());

        if (this.width > 0 && this.height > 0) {
            triggerTransitionAnimations(old, newState);
        }

        if (this.minecraft != null) {
            this.rebuildWidgets();
        }
    }

    private void triggerTransitionAnimations(CardStateS2CPacket old, CardStateS2CPacket cur) {
        int cx = this.width / 2;
        int deckX = cx - CARD_W / 2;
        int deckY = panelTop() + 85;
        int trumpSuit = cur.trumpCardId() >= 0 ? Card.fromId(cur.trumpCardId()).suit() : -1;

        // 1. NEW ROUND DEALT (Lobby/Finished -> Báo Sâm or Playing)
        if ((old.phaseId() == 0 || old.phaseId() == 3) && (cur.phaseId() == 1 || cur.phaseId() == 2)) {
            flyingCards.clear();
            hiddenTableAttackIndices.clear();
            hiddenTableDefenseIndices.clear();
            cardCurrentX.clear();
            cardCurrentY.clear();
            dealRevealDelay.clear();

            List<Integer> hand = getSortedHand();
            int hCount = hand.size();
            int step = hCount > 1 ? Math.min(33, (panelW() - 44 - CARD_W) / (hCount - 1)) : 0;
            int startX = cx - ((hCount - 1) * step + CARD_W) / 2;
            int baseY = panelTop() + panelH() - CARD_H - 6;

            for (int i = 0; i < hCount; i++) {
                int cid = hand.get(i);
                int delay = i * 2;
                dealRevealDelay.put(cid, delay + 9);
                cardCurrentX.put(cid, (float) (startX + i * step));
                cardCurrentY.put(cid, (float) baseY);
                Card card = Card.fromId(cid);
                flyingCards.add(new FlyingCard(
                        -1, deckX, deckY, startX + i * step, baseY,
                        (i - hCount / 2.0F) * 5.0F, 0.0F,
                        delay, 9, false, cur.modeId() == 1 && card.suit() == trumpSuit
                ));
            }
            // Also deal decorative backs flying to opponent seat badges!
            for (int s = 0; s < cur.seatNames().size(); s++) {
                if (s == cur.mySeat()) continue;
                float[] pos = getSeatBadgeCenter(s);
                for (int k = 0; k < 4; k++) {
                    flyingCards.add(new FlyingCard(
                            -1, deckX, deckY, pos[0] - 12, pos[1] - 16,
                            0.0F, (k - 2) * 8.0F, k * 3 + s, 9, false, false
                    ));
                }
            }
            fx.spawnPopup(cur.modeId() == 0 ? "CHIA BÀI SÂM LỐC!" : "CHIA BÀI TẤN!", cx, panelTop() + 100, 0xFFFFE555, true);
            playUiSound(SoundEvents.BOOK_PAGE_TURN, 1.25F);
            return;
        }

        // 2. NEW CARDS PLAYED ONTO TABLE (Attacks or Defenses changed!)
        if (cur.phaseId() == 2 || cur.phaseId() == 3) {
            Set<Integer> oldHandSet = new HashSet<>(old.myHand());
            Set<Integer> curHandSet = new HashSet<>(cur.myHand());

            // Detect newly appeared attack cards
            boolean attacksChanged = !cur.tableAttacks().equals(old.tableAttacks());
            if (attacksChanged && !cur.tableAttacks().isEmpty()) {
                int startIdx = (cur.modeId() == 1 && cur.tableAttacks().size() > old.tableAttacks().size())
                        ? old.tableAttacks().size() : 0;
                int total = cur.tableAttacks().size();
                for (int i = startIdx; i < total; i++) {
                    int cid = cur.tableAttacks().get(i);
                    float[] target = getTableSlotPos(i, total, false);
                    float sx, sy;
                    if (oldHandSet.contains(cid) && !curHandSet.contains(cid)) {
                        // Played from MY hand!
                        sx = cardCurrentX.getOrDefault(cid, (float) (cx - CARD_W / 2));
                        sy = cardCurrentY.getOrDefault(cid, (float) (panelTop() + panelH() - CARD_H - 16));
                    } else {
                        // Played by an opponent/Bot!
                        int who = findDecreasedSeat(old, cur);
                        if (who >= 0) {
                            float[] bp = getSeatBadgeCenter(who);
                            sx = bp[0] - CARD_W / 2.0F;
                            sy = bp[1];
                        } else {
                            sx = cx - CARD_W / 2.0F;
                            sy = panelTop() + 45.0F;
                        }
                    }
                    Card c = Card.fromId(cid);
                    FlyingCard fc = new FlyingCard(cid, sx, sy, target[0], target[1],
                            (i - total / 2.0F) * 6.0F, 0.0F, (i - startIdx) * 2, 10, true,
                            cur.modeId() == 1 && c.suit() == trumpSuit);
                    flyingCards.add(fc);
                    hiddenTableAttackIndices.add(i);
                    flyingToTableAttackIdx.put(fc, i);
                }
            }

            // Detect newly appeared defense cards (Bài Tấn!)
            if (cur.modeId() == 1) {
                int total = cur.tableDefenses().size();
                for (int i = 0; i < total; i++) {
                    int defId = cur.tableDefenses().get(i);
                    int oldDef = i < old.tableDefenses().size() ? old.tableDefenses().get(i) : -1;
                    if (defId >= 0 && defId != oldDef) {
                        float[] target = getTableSlotPos(i, total, true);
                        float sx, sy;
                        if (oldHandSet.contains(defId) && !curHandSet.contains(defId)) {
                            sx = cardCurrentX.getOrDefault(defId, (float) (cx - CARD_W / 2));
                            sy = cardCurrentY.getOrDefault(defId, (float) (panelTop() + panelH() - CARD_H - 16));
                        } else {
                            int defSeat = cur.defenderSeat() >= 0 ? cur.defenderSeat() : 0;
                            float[] bp = getSeatBadgeCenter(defSeat);
                            sx = bp[0] - CARD_W / 2.0F;
                            sy = bp[1];
                        }
                        Card c = Card.fromId(defId);
                        FlyingCard fc = new FlyingCard(defId, sx, sy, target[0], target[1],
                                -12.0F, 0.0F, 0, 10, true, c.suit() == trumpSuit);
                        flyingCards.add(fc);
                        hiddenTableDefenseIndices.add(i);
                        flyingToTableDefIdx.put(fc, i);
                    }
                }
            }

            // Detect newly drawn / Ôm bài cards entering my hand -> slide from Nọc / center table!
            int drawOriginX = cur.modeId() == 1 ? panelLeft() + 26 : cx - CARD_W / 2;
            int drawOriginY = panelTop() + 80;
            for (int cid : cur.myHand()) {
                if (!oldHandSet.contains(cid)) {
                    cardCurrentX.put(cid, (float) drawOriginX);
                    cardCurrentY.put(cid, (float) drawOriginY);
                }
            }
        }

        // 3. DRAMATIC CALLOUTS & VICTORY CONFETTI!
        String msg = cur.statusMessage();
        if (!msg.equals(old.statusMessage())) {
            if (cur.phaseId() == 3 && old.phaseId() != 3) {
                fx.spawnConfetti(cx, panelTop() + 100, 56);
                fx.spawnPopup("HẾT VÁN!", cx, panelTop() + 92, 0xFFFFE44D, true);
            } else if (cur.modeId() == 0 && cur.baoMotSeat() >= 0 && cur.baoMotSeat() != old.baoMotSeat()) {
                fx.spawnPopup("CẢNH BÁO: BÁO 1 LÁ!", cx, panelTop() + 95, 0xFFFF4444, true);
                fx.spawnSparks(cx, panelTop() + 95, 16, 0xFFFF4444);
            } else if (msg.contains("BÁO SÂM")) {
                fx.spawnPopup("BÁO SÂM - XIN LÀNG!", cx, panelTop() + 95, 0xFFFFCC33, true);
                fx.spawnConfetti(cx, panelTop() + 95, 24);
            } else if (msg.contains("ÔM BÀI")) {
                fx.spawnPopup("ÔM BÀI!", cx, panelTop() + 95, 0xFFFF9933, true);
            } else if (msg.contains("CHUYỀN")) {
                fx.spawnPopup("CHUYỀN BÀI!", cx, panelTop() + 95, 0xFF66EEFF, true);
            } else if (msg.contains("đổi lá 2 Chủ")) {
                fx.spawnPopup("ĐỔI 2 CHỦ!", cx, panelTop() + 95, 0xFFFFEE55, true);
                fx.spawnSparks(panelLeft() + 30, panelTop() + 95, 18, 0xFFFFDD33);
            }
        }
    }

    private int findDecreasedSeat(CardStateS2CPacket old, CardStateS2CPacket cur) {
        int n = Math.min(old.seatCardCounts().size(), cur.seatCardCounts().size());
        for (int i = 0; i < n; i++) {
            if (cur.seatCardCounts().get(i) < old.seatCardCounts().get(i)) return i;
        }
        return -1;
    }

    private void send(int action, List<Integer> cards) {
        ModNetwork.CHANNEL.sendToServer(new CardActionC2SPacket(state.pos(), action, cards));
    }

    private void send(int action) {
        send(action, List.of());
    }

    private void playUiSound(net.minecraft.sounds.SoundEvent sound, float pitch) {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
        }
    }

    @Override
    protected void init() {
        super.init();
        int cx = this.width / 2;
        int left = panelLeft();
        int top = panelTop();
        int bottom = top + panelH();

        addRenderableWidget(Button.builder(Component.literal("X"), b -> onClose())
                .bounds(left + panelW() - 22, top + 5, 18, 16).build());

        if (state.phaseId() == 0) {
            int btnY = top + 124;
            Component modeLabel = Component.translatable(state.modeId() == 0 ? "gui.tetviet.card.mode_sam" : "gui.tetviet.card.mode_tan");
            addRenderableWidget(Button.builder(modeLabel, b -> send(1)).bounds(cx - 148, btnY, 142, 20).build());

            Component betLabel = switch (state.betMode()) {
                case CardTableBlockEntity.BET_XU_TET -> Component.translatable("gui.tetviet.card.bet_xu_tet");
                case CardTableBlockEntity.BET_EMERALD -> Component.translatable("gui.tetviet.card.bet_emerald");
                default -> Component.translatable("gui.tetviet.card.bet_fun");
            };
            addRenderableWidget(Button.builder(betLabel, b -> send(3)).bounds(cx + 6, btnY, 142, 20).build());

            int row2Y = btnY + 25;
            addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.add_bot"), b -> send(4))
                    .bounds(cx - 148, row2Y, 94, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.remove_bot"), b -> send(5))
                    .bounds(cx - 48, row2Y, 94, 20).build());

            if (state.modeId() == 1) {
                Component passLabel = Component.translatable(state.allowTanPassOn() ? "gui.tetviet.card.pass_on_yes" : "gui.tetviet.card.pass_on_no");
                addRenderableWidget(Button.builder(passLabel, b -> send(2)).bounds(cx + 52, row2Y, 96, 20).build());
            }

            addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.start"), b -> send(6))
                    .bounds(cx - 78, row2Y + 28, 156, 22).build());
        } else if (state.phaseId() == 1) {
            int btnY = bottom - 72;
            addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.bao_sam"), b -> send(9))
                    .bounds(cx - 128, btnY, 122, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.no_bao_sam"), b -> send(10))
                    .bounds(cx + 6, btnY, 122, 20).build());
        } else if (state.phaseId() == 2) {
            int btnY = bottom - 72;
            if (state.modeId() == 0) {
                addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.play"), b -> {
                    if (!selectedCardIds.isEmpty()) {
                        send(7, new ArrayList<>(selectedCardIds));
                        selectedCardIds.clear();
                    }
                }).bounds(cx - 148, btnY, 88, 18).build());

                addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.pass"), b -> {
                    selectedCardIds.clear();
                    send(8);
                }).bounds(cx - 54, btnY, 84, 18).build());

                addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.sort"), b -> {
                    sortBySuit = !sortBySuit;
                    playUiSound(SoundEvents.BOOK_PAGE_TURN, 1.35F);
                }).bounds(cx + 36, btnY, 54, 18).build());

                addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.lobby"), b -> send(13))
                        .bounds(cx + 94, btnY, 54, 18).build());
            } else {
                boolean iAmDef = state.mySeat() == state.defenderSeat();
                Component mainBtn = iAmDef
                        ? Component.translatable("gui.tetviet.card.defend_or_pass")
                        : (state.tableAttacks().isEmpty()
                        ? Component.translatable("gui.tetviet.card.attack")
                        : Component.translatable("gui.tetviet.card.boi"));

                addRenderableWidget(Button.builder(mainBtn, b -> {
                    if (!selectedCardIds.isEmpty()) {
                        send(7, new ArrayList<>(selectedCardIds));
                        selectedCardIds.clear();
                    }
                }).bounds(cx - 186, btnY, 90, 18).build());

                if (iAmDef) {
                    addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.om_bai"), b -> {
                        selectedCardIds.clear();
                        send(11);
                    }).bounds(cx - 92, btnY, 74, 18).build());
                } else {
                    addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.done_boi"), b -> {
                        selectedCardIds.clear();
                        send(8);
                    }).bounds(cx - 92, btnY, 74, 18).build());
                }

                addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.swap_2"), b -> send(12))
                        .bounds(cx - 14, btnY, 78, 18).build());

                addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.sort"), b -> {
                    sortBySuit = !sortBySuit;
                    playUiSound(SoundEvents.BOOK_PAGE_TURN, 1.35F);
                }).bounds(cx + 68, btnY, 56, 18).build());

                addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.lobby"), b -> send(13))
                        .bounds(cx + 128, btnY, 58, 18).build());
            }
        } else {
            int btnY = bottom - 72;
            addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.new_round"), b -> {
                selectedCardIds.clear();
                send(6);
            }).bounds(cx - 106, btnY, 102, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.lobby"), b -> send(13))
                    .bounds(cx + 6, btnY, 100, 20).build());
        }
    }

    @Override
    public void tick() {
        super.tick();
        animTick++;
        fx.tick();

        // Decrement deal reveal delays
        if (!dealRevealDelay.isEmpty()) {
            Iterator<Map.Entry<Integer, Integer>> it = dealRevealDelay.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Integer, Integer> e = it.next();
                int v = e.getValue() - 1;
                if (v <= 0) it.remove();
                else e.setValue(v);
            }
        }

        // Advance flying cards
        Iterator<FlyingCard> fi = flyingCards.iterator();
        while (fi.hasNext()) {
            FlyingCard fc = fi.next();
            if (fc.delay > 0) {
                fc.delay--;
                continue;
            }
            fc.age++;
            if (fc.age >= fc.duration) {
                if (fc.slapOnLand) {
                    fx.spawnRing(fc.endX + CARD_W / 2.0F, fc.endY + CARD_H / 2.0F, 18.0F, 0xFFFFDD44);
                    fx.spawnSparks(fc.endX + CARD_W / 2.0F, fc.endY + CARD_H / 2.0F, 6, 0xFFFFE566);
                    playUiSound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.15F);
                }
                Integer atkIdx = flyingToTableAttackIdx.remove(fc);
                if (atkIdx != null) hiddenTableAttackIndices.remove(atkIdx);
                Integer defIdx = flyingToTableDefIdx.remove(fc);
                if (defIdx != null) hiddenTableDefenseIndices.remove(defIdx);
                fi.remove();
            }
        }
    }

    private List<Integer> getSortedHand() {
        List<Integer> hand = new ArrayList<>(state.myHand());
        int trumpSuit = state.trumpCardId() >= 0 ? Card.fromId(state.trumpCardId()).suit() : -1;
        if (sortBySuit) {
            hand.sort(Comparator.comparingInt((Integer id) -> Card.fromId(id).suit())
                    .thenComparingInt(id -> state.modeId() == 0 ? Card.fromId(id).samPower() : Card.fromId(id).tanPower()));
        } else if (state.modeId() == 0) {
            hand.sort(Comparator.comparingInt((Integer id) -> Card.fromId(id).samPower())
                    .thenComparingInt(id -> Card.fromId(id).suit()));
        } else {
            hand.sort(Comparator.comparingInt((Integer id) -> Card.fromId(id).suit() == trumpSuit ? 1 : 0)
                    .thenComparingInt(id -> Card.fromId(id).suit())
                    .thenComparingInt(id -> Card.fromId(id).tanPower()));
        }
        return hand;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        int cx = this.width / 2;
        int panelW = panelW();
        int panelH = panelH();
        int left = panelLeft();
        int top = panelTop();
        int bottom = top + panelH;

        // Ornate lacquered double frame
        g.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, 0xFF4A0C0C);
        g.fill(left - 2, top - 2, left + panelW + 2, top + panelH + 2, 0xFFF5C832);
        g.fill(left, top, left + panelW, top + panelH, 0xFF7A1414);
        g.fill(left + 6, top + 24, left + panelW - 6, bottom - 6, 0xFF184D2C);
        g.fill(left + 9, top + 27, left + panelW - 9, bottom - 9, 0xFF1E5D35);
        g.renderOutline(left + 6, top + 24, panelW - 12, panelH - 30, 0xFFE5B53A);

        String header = (state.modeId() == 0 ? "CHIẾU BÀI SÂM LỐC (10 LÁ)" : "CHIẾU BÀI TẤN (8 LÁ)") + " - TẾT VIỆT NAM";
        g.drawCenteredString(this.font, header, cx, top + 8, 0xFFFFE566);

        // Seat badges with pulsing active turn highlight
        int seatCount = state.seatNames().size();
        if (seatCount > 0) {
            int badgeW = Math.min(96, (panelW - 24) / seatCount - 4);
            int totalW = seatCount * (badgeW + 4) - 4;
            int sx = cx - totalW / 2;
            int sy = top + 29;
            float pulse = 0.5F + 0.5F * (float) Math.sin((animTick + partialTick) * 0.25F);
            for (int i = 0; i < seatCount; i++) {
                boolean isActive = (state.phaseId() == 2 && i == state.activeSeat());
                boolean isDef = (state.modeId() == 1 && state.phaseId() == 2 && i == state.defenderSeat());
                boolean isBao1 = (state.modeId() == 0 && i == state.baoMotSeat());

                int bg = isBao1 ? (pulse > 0.5F ? 0xFFC81E1E : 0xFF8C1414)
                        : (isActive ? 0xFFA67010 : (isDef ? 0xFF1E4C8A : 0xFF133A22));
                g.fill(sx, sy, sx + badgeW, sy + 24, bg);
                int border = (isActive || isDef) ? (pulse > 0.5F ? 0xFFFFF58A : 0xFFE0A820) : 0xFF7FA88B;
                g.renderOutline(sx, sy, badgeW, 24, border);

                String tag = state.seatNames().get(i);
                if (tag.length() > 11) tag = tag.substring(0, 11);
                g.drawCenteredString(this.font, tag, sx + badgeW / 2, sy + 3, i == state.mySeat() ? 0xFFFFEE77 : 0xFFFFFFFF);

                String sub;
                if (state.phaseId() == 0) {
                    sub = state.seatIsBot().get(i) ? "[Bot Dân Làng]" : "[Người chơi]";
                } else if (state.modeId() == 1) {
                    String role = isActive ? "TẤN" : (isDef ? "ĐỠ" : "");
                    sub = state.seatCardCounts().get(i) + " lá " + role;
                } else {
                    sub = state.seatCardCounts().get(i) + " lá" + (isBao1 ? " BÁO 1!" : "");
                }
                g.drawCenteredString(this.font, sub, sx + badgeW / 2, sy + 14, 0xFFDDFFDD);
                sx += badgeW + 4;
            }
        }

        // Status banner
        int statusY = top + 57;
        g.fill(left + 12, statusY - 2, left + panelW - 12, statusY + 12, 0xC83A0B0B);
        g.renderOutline(left + 12, statusY - 2, panelW - 24, 14, 0xFFD9A62E);
        g.drawCenteredString(this.font, state.statusMessage(), cx, statusY + 1, 0xFFFFE066);

        int trumpSuit = state.trumpCardId() >= 0 ? Card.fromId(state.trumpCardId()).suit() : -1;

        if (state.phaseId() == 0) {
            float bob = (float) Math.sin((animTick + partialTick) * 0.1F) * 3.0F;
            g.blit(CARD_BACK_TEX, left + 22, (int) (top + 84 + bob), 34, 50, 0, 0, 48, 68, 48, 68);
            g.blit(CARD_BACK_TEX, left + panelW - 56, (int) (top + 84 - bob), 34, 50, 0, 0, 48, 68, 48, 68);
            g.drawCenteredString(this.font, Component.translatable("gui.tetviet.card.lobby_tip"), cx, top + 84, 0xFFF5F5F5);
            g.drawCenteredString(this.font, Component.translatable("gui.tetviet.card.lobby_seat_count", seatCount, 4), cx, top + 100, 0xFF99FFAA);
        } else {
            int tableY = top + 75;
            if (state.modeId() == 1) {
                int nocX = left + 16;
                if (state.trumpCardId() >= 0) {
                    Card trump = Card.fromId(state.trumpCardId());
                    drawCard(g, trump, nocX, tableY, false, true, false);
                    if (state.deckLeft() > 1) {
                        g.blit(CARD_BACK_TEX, nocX + 16, tableY + 3, 28, 40, 0, 0, 48, 68, 48, 68);
                    }
                    g.drawString(this.font, "Chủ: " + TanGameEngine.suitNameVi(trump.suit()), nocX, tableY + 48, 0xFFFFDF55, true);
                    g.drawString(this.font, "Nọc: " + state.deckLeft(), nocX, tableY + 58, 0xFFCCFFCC, true);
                }

                int pairs = state.tableAttacks().size();
                if (pairs > 0) {
                    for (int i = 0; i < pairs; i++) {
                        if (!hiddenTableAttackIndices.contains(i)) {
                            float[] pos = getTableSlotPos(i, pairs, false);
                            Card ac = Card.fromId(state.tableAttacks().get(i));
                            drawCard(g, ac, (int) pos[0], (int) pos[1], false, ac.suit() == trumpSuit, false);
                        }
                        int defId = state.tableDefenses().get(i);
                        if (defId >= 0 && !hiddenTableDefenseIndices.contains(i)) {
                            float[] dpos = getTableSlotPos(i, pairs, true);
                            Card dc = Card.fromId(defId);
                            drawCard(g, dc, (int) dpos[0], (int) dpos[1], false, dc.suit() == trumpSuit, false);
                        }
                    }
                }
            } else {
                int n = state.tableAttacks().size();
                if (n > 0) {
                    for (int i = 0; i < n; i++) {
                        if (!hiddenTableAttackIndices.contains(i)) {
                            float[] pos = getTableSlotPos(i, n, false);
                            drawCard(g, Card.fromId(state.tableAttacks().get(i)), (int) pos[0], (int) pos[1], false, false, false);
                        }
                    }
                } else if (flyingCards.isEmpty()) {
                    g.drawCenteredString(this.font, Component.translatable("gui.tetviet.card.table_empty"), cx, tableY + 26, 0xFFAAEEAA);
                }
            }

            // === ANIMATED PLAYER HAND (Smooth hover lift, select spring, horizontal reflow!) ===
            List<Integer> hand = getSortedHand();
            int hCount = hand.size();
            if (hCount > 0) {
                int step = hCount > 1 ? Math.min(33, (panelW - 44 - CARD_W) / (hCount - 1)) : 0;
                int startX = cx - ((hCount - 1) * step + CARD_W) / 2;
                int baseY = bottom - CARD_H - 6;

                // Determine top-most hovered card (right-to-left)
                int hoveredCardId = -1;
                if (state.phaseId() == 2 && state.mySeat() >= 0) {
                    for (int i = hCount - 1; i >= 0; i--) {
                        int cid = hand.get(i);
                        if (dealRevealDelay.containsKey(cid)) continue;
                        float cxPos = cardCurrentX.getOrDefault(cid, (float) (startX + i * step));
                        float lift = cardLift.getOrDefault(cid, 0.0F);
                        float cyPos = cardCurrentY.getOrDefault(cid, (float) baseY) - lift;
                        if (mouseX >= cxPos && mouseX <= cxPos + CARD_W && mouseY >= cyPos && mouseY <= cyPos + CARD_H) {
                            hoveredCardId = cid;
                            break;
                        }
                    }
                }

                for (int i = 0; i < hCount; i++) {
                    int cid = hand.get(i);
                    if (dealRevealDelay.containsKey(cid)) continue; // Still flying in from deck!

                    float targetX = startX + i * step;
                    float curX = cardCurrentX.getOrDefault(cid, targetX);
                    curX = TetGuiFx.lerp(curX, targetX, 0.24F);
                    cardCurrentX.put(cid, curX);

                    float curY = cardCurrentY.getOrDefault(cid, (float) baseY);
                    curY = TetGuiFx.lerp(curY, (float) baseY, 0.22F);
                    cardCurrentY.put(cid, curY);

                    boolean sel = selectedCardIds.contains(cid);
                    boolean hov = (cid == hoveredCardId);
                    float targetLift = sel ? 14.0F : (hov ? 6.0F : 0.0F);
                    float curLift = cardLift.getOrDefault(cid, 0.0F);
                    curLift = TetGuiFx.lerp(curLift, targetLift, 0.28F);
                    cardLift.put(cid, curLift);

                    Card card = Card.fromId(cid);
                    boolean isTrump = state.modeId() == 1 && card.suit() == trumpSuit;
                    drawCard(g, card, Math.round(curX), Math.round(curY - curLift), sel, isTrump, hov);
                }
            }

            // === RENDER FLYING CARDS OVERLAY ===
            for (FlyingCard fc : flyingCards) {
                if (fc.delay > 0) continue;
                float t = Math.min(1.0F, (fc.age + partialTick) / fc.duration);
                float e = TetGuiFx.easeOutCubic(t);
                float x = TetGuiFx.lerp(fc.startX, fc.endX, e);
                float arc = (float) Math.sin(t * Math.PI) * -22.0F;
                float y = TetGuiFx.lerp(fc.startY, fc.endY, e) + arc;
                float rot = TetGuiFx.lerp(fc.startRot, fc.endRot, e);
                float scale = 1.0F + (float) Math.sin(t * Math.PI) * 0.16F;

                g.pose().pushPose();
                g.pose().translate(x + CARD_W / 2.0F, y + CARD_H / 2.0F, 120);
                g.pose().mulPose(Axis.ZP.rotationDegrees(rot));
                g.pose().scale(scale, scale, 1.0F);
                if (fc.cardId < 0) {
                    g.blit(CARD_BACK_TEX, -CARD_W / 2, -CARD_H / 2, CARD_W, CARD_H, 0, 0, 48, 68, 48, 68);
                } else {
                    drawCard(g, Card.fromId(fc.cardId), -CARD_W / 2, -CARD_H / 2, false, fc.isTrump, false);
                }
                g.pose().popPose();
            }
        }

        super.render(g, mouseX, mouseY, partialTick);
        // Render confetti, impact rings & popups on top!
        fx.render(g, this.font, partialTick);
    }

    private void drawCard(GuiGraphics g, Card card, int x, int y, boolean selected, boolean isTrump, boolean hovered) {
        int shadowOff = selected ? 4 : (hovered ? 3 : 2);
        g.fill(x + shadowOff, y + shadowOff, x + CARD_W + shadowOff, y + CARD_H + shadowOff, 0x66000000);
        g.fill(x, y, x + CARD_W, y + CARD_H, isTrump ? 0xFFFFF5D6 : 0xFFFDFBF2);
        g.renderOutline(x + 1, y + 1, CARD_W - 2, CARD_H - 2, isTrump ? 0xFFE5B832 : 0xFFE5DEC8);
        int borderCol = selected ? 0xFFFFCC00 : (hovered ? 0xFFFFEE88 : (isTrump ? 0xFFD9951A : 0xFF3E3632));
        g.renderOutline(x, y, CARD_W, CARD_H, borderCol);
        if (selected) {
            int glow = ((animTick / 4) % 2 == 0) ? 0xFFFFF266 : 0xFFFFBB22;
            g.renderOutline(x - 1, y - 1, CARD_W + 2, CARD_H + 2, glow);
        }

        int textColor = card.isRed() ? 0xFFD41B22 : 0xFF1E1E26;
        g.drawString(this.font, card.rankLabel(), x + 3, y + 3, textColor, false);
        g.blit(SUITS_TEX, x + CARD_W - 11, y + 3, 9, 9, card.suit() * 32.0F, 0.0F, 32, 32, 128, 32);
        g.blit(SUITS_TEX, x + 6, y + 17, 18, 18, card.suit() * 32.0F, 0.0F, 32, 32, 128, 32);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && state.phaseId() == 2 && state.mySeat() >= 0) {
            List<Integer> hand = getSortedHand();
            int hCount = hand.size();
            if (hCount > 0) {
                int cx = this.width / 2;
                int step = hCount > 1 ? Math.min(33, (panelW() - 44 - CARD_W) / (hCount - 1)) : 0;
                int startX = cx - ((hCount - 1) * step + CARD_W) / 2;
                int baseY = panelTop() + panelH() - CARD_H - 6;

                for (int i = hCount - 1; i >= 0; i--) {
                    int cid = hand.get(i);
                    if (dealRevealDelay.containsKey(cid)) continue;
                    float x = cardCurrentX.getOrDefault(cid, (float) (startX + i * step));
                    float lift = cardLift.getOrDefault(cid, 0.0F);
                    float y = cardCurrentY.getOrDefault(cid, (float) baseY) - lift;
                    if (mouseX >= x && mouseX <= x + CARD_W && mouseY >= y && mouseY <= y + CARD_H) {
                        if (selectedCardIds.contains(cid)) {
                            selectedCardIds.remove(cid);
                            playUiSound(SoundEvents.UI_BUTTON_CLICK.get(), 0.9F);
                        } else {
                            selectedCardIds.add(cid);
                            playUiSound(SoundEvents.UI_BUTTON_CLICK.get(), 1.35F);
                            fx.spawnSparks(x + CARD_W / 2.0F, y + 4, 4, 0xFFFFDF55);
                        }
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        send(0);
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
