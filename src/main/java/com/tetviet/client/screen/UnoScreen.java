package com.tetviet.client.screen;

import com.mojang.math.Axis;
import com.tetviet.TetVietMod;
import com.tetviet.minigame.uno.UnoCard;
import com.tetviet.minigame.uno.UnoGameEngine;
import com.tetviet.minigame.uno.UnoTableBlockEntity;
import com.tetviet.network.ModNetwork;
import com.tetviet.network.UnoActionC2SPacket;
import com.tetviet.network.UnoStateS2CPacket;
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
 * Fully animated 60 FPS Vietnamese Tết UNO GUI:
 * - HD 4-color UNO cards with custom 64x64 symbol atlas & glossy UNO back
 * - Dynamic active-color table aura & animated rotating play-direction ring (↻ / ↺)
 * - Staggered dealing, arcing card flights, penalty draw cascades, impact rings & screen shake
 * - Instant visual 4-color Wild Picker modal, Click-to-select / Double-click-to-play, & clickable draw deck
 * - Exciting UNO! callout & Catch UNO (+2) buttons with victory confetti!
 */
public class UnoScreen extends Screen {
    private static final ResourceLocation SYMBOLS_TEX = new ResourceLocation(TetVietMod.MOD_ID, "textures/gui/uno_symbols.png");
    private static final ResourceLocation CARD_BACK_TEX = new ResourceLocation(TetVietMod.MOD_ID, "textures/gui/uno_card_back.png");

    private static final int CARD_W = 32;
    private static final int CARD_H = 48;

    private UnoStateS2CPacket state;
    private int selectedCardUid = -1;
    private int pendingWildCardUid = -1; // If >= 0, shows the 4-color Wild Picker overlay!

    // Smooth per-card hand motion
    private final Map<Integer, Float> cardLift = new HashMap<>();
    private final Map<Integer, Float> cardCurrentX = new HashMap<>();
    private final Map<Integer, Float> cardCurrentY = new HashMap<>();
    private final Map<Integer, Integer> dealRevealDelay = new HashMap<>();

    private static class FlyingCard {
        int cardUid; // -1 = card back
        float startX, startY, endX, endY;
        float startRot, endRot;
        int delay, age, duration;
        boolean slapOnLand;
        int ringColor;
        boolean revealsDiscard;

        FlyingCard(int cardUid, float sx, float sy, float ex, float ey, float sr, float er,
                   int delay, int duration, boolean slapOnLand, int ringColor, boolean revealsDiscard) {
            this.cardUid = cardUid;
            this.startX = sx; this.startY = sy; this.endX = ex; this.endY = ey;
            this.startRot = sr; this.endRot = er;
            this.delay = delay; this.duration = duration;
            this.slapOnLand = slapOnLand; this.ringColor = ringColor;
            this.revealsDiscard = revealsDiscard;
        }
    }

    private final List<FlyingCard> flyingCards = new ArrayList<>();
    private boolean hideTopDiscard = false;

    private final TetGuiFx fx = new TetGuiFx();
    private int animTick = 0;
    private float dirOrbitAngle = 0.0F;
    private int shakeTicks = 0;
    private int reverseFlashTicks = 0;

    public UnoScreen(UnoStateS2CPacket initialState) {
        super(Component.translatable("screen.tetviet.uno"));
        this.state = initialState;
    }

    public BlockPos getTablePos() {
        return state.pos();
    }

    private int panelW() { return Math.min(424, Math.max(330, this.width - 16)); }
    private int panelH() { return Math.min(258, Math.max(216, this.height - 14)); }
    private int panelLeft() { return this.width / 2 - panelW() / 2; }
    private int panelTop() { return (this.height - panelH()) / 2; }

    private int deckX() { return this.width / 2 - 58; }
    private int deckY() { return panelTop() + 80; }
    private int discardX() { return this.width / 2 + 18; }
    private int discardY() { return panelTop() + 80; }

    private float[] getSeatBadgeCenter(int seatIdx) {
        int seatCount = Math.max(1, state.seatNames().size());
        int badgeW = Math.min(96, (panelW() - 24) / seatCount - 4);
        int totalW = seatCount * (badgeW + 4) - 4;
        int sx = this.width / 2 - totalW / 2 + seatIdx * (badgeW + 4);
        return new float[]{sx + badgeW / 2.0F, panelTop() + 41.0F};
    }

    public void updateState(UnoStateS2CPacket newState) {
        UnoStateS2CPacket old = this.state;
        this.state = newState;

        if (!newState.myHand().contains(selectedCardUid)) selectedCardUid = -1;
        if (!newState.myHand().contains(pendingWildCardUid) || newState.phaseId() != 1 || newState.activeSeat() != newState.mySeat()) {
            pendingWildCardUid = -1;
        }

        if (this.width > 0 && this.height > 0 && newState.eventSeq() != old.eventSeq()) {
            triggerTransitionAnimations(old, newState);
        }

        if (this.minecraft != null) {
            this.rebuildWidgets();
        }
    }

    private void triggerTransitionAnimations(UnoStateS2CPacket old, UnoStateS2CPacket cur) {
        int cx = this.width / 2;
        int dx = deckX();
        int dy = deckY();
        int disX = discardX();
        int disY = discardY();

        // 1. NEW ROUND DEALT!
        if (cur.lastEventCode() == UnoGameEngine.EVT_DEAL) {
            flyingCards.clear();
            cardCurrentX.clear();
            cardCurrentY.clear();
            dealRevealDelay.clear();
            hideTopDiscard = false;

            List<Integer> hand = cur.myHand();
            int hCount = hand.size();
            int step = hCount > 1 ? Math.min(34, (panelW() - 44 - CARD_W) / (hCount - 1)) : 0;
            int startX = cx - ((hCount - 1) * step + CARD_W) / 2;
            int baseY = panelTop() + panelH() - CARD_H - 6;

            for (int i = 0; i < hCount; i++) {
                int uid = hand.get(i);
                int delay = i * 2;
                dealRevealDelay.put(uid, delay + 9);
                cardCurrentX.put(uid, (float) (startX + i * step));
                cardCurrentY.put(uid, (float) baseY);
                flyingCards.add(new FlyingCard(-1, dx, dy, startX + i * step, baseY,
                        (i - hCount / 2.0F) * 6.0F, 0.0F, delay, 9, false, 0xFFFFDD44, false));
            }
            for (int s = 0; s < cur.seatNames().size(); s++) {
                if (s == cur.mySeat()) continue;
                float[] bp = getSeatBadgeCenter(s);
                for (int k = 0; k < 4; k++) {
                    flyingCards.add(new FlyingCard(-1, dx, dy, bp[0] - 12, bp[1] - 14,
                            0.0F, (k - 2) * 8.0F, k * 3 + s, 9, false, 0xFFFFDD44, false));
                }
            }
            fx.spawnPopup("CHIA BÀI UNO!", cx, panelTop() + 102, 0xFFFFE555, true);
            playUiSound(SoundEvents.BOOK_PAGE_TURN, 1.25F);
            return;
        }

        // 2. NEW TOP DISCARD PLAYED -> Fly from player's hand or opponent's badge to Discard Pile!
        if (cur.topDiscardUid() >= 0 && cur.topDiscardUid() != old.topDiscardUid()) {
            int playedUid = cur.topDiscardUid();
            Set<Integer> oldHand = new HashSet<>(old.myHand());
            Set<Integer> curHand = new HashSet<>(cur.myHand());
            float sx, sy;
            if (oldHand.contains(playedUid) && !curHand.contains(playedUid)) {
                sx = cardCurrentX.getOrDefault(playedUid, (float) (cx - CARD_W / 2));
                sy = cardCurrentY.getOrDefault(playedUid, (float) (panelTop() + panelH() - CARD_H - 18));
            } else {
                int actor = cur.lastActorSeat();
                if (actor >= 0 && actor < cur.seatNames().size()) {
                    float[] bp = getSeatBadgeCenter(actor);
                    sx = bp[0] - CARD_W / 2.0F;
                    sy = bp[1];
                } else {
                    sx = cx - CARD_W / 2.0F;
                    sy = panelTop() + 45.0F;
                }
            }
            int ringCol = UnoCard.colorRgb(cur.activeColor());
            flyingCards.add(new FlyingCard(playedUid, sx, sy, disX, disY, -14.0F, 3.0F, 0, 10, true, ringCol, true));
            hideTopDiscard = true;
        }

        // 3. CARDS DRAWN INTO MY HAND OR OPPONENT HAND
        Set<Integer> oldHandSet = new HashSet<>(old.myHand());
        int drawnToMe = 0;
        for (int uid : cur.myHand()) {
            if (!oldHandSet.contains(uid)) {
                cardCurrentX.put(uid, (float) dx);
                cardCurrentY.put(uid, (float) dy);
                drawnToMe++;
            }
        }
        if (drawnToMe == 0 && (cur.lastEventCode() == UnoGameEngine.EVT_DRAW_ONE
                || cur.lastEventCode() == UnoGameEngine.EVT_DRAW_PENALTY
                || cur.lastEventCode() == UnoGameEngine.EVT_UNO_CATCH)) {
            int target = cur.lastActorSeat();
            if (target >= 0 && target != cur.mySeat() && target < cur.seatNames().size()) {
                int cnt = Math.min(6, Math.max(1, cur.lastEventValue()));
                float[] bp = getSeatBadgeCenter(target);
                for (int k = 0; k < cnt; k++) {
                    flyingCards.add(new FlyingCard(-1, dx, dy, bp[0] - 12, bp[1] - 14,
                            0.0F, (k - cnt / 2.0F) * 7.0F, k * 2, 9, false, 0xFFFF6644, false));
                }
            }
        }

        // 4. EVENT-DRIVEN DRAMATIC VFX CALLOUTS!
        int actRgb = UnoCard.colorRgb(cur.activeColor());
        switch (cur.lastEventCode()) {
            case UnoGameEngine.EVT_SKIP -> {
                fx.spawnPopup("CẤM LƯỢT ⊘!", cx, panelTop() + 96, 0xFFFF5555, true);
                fx.spawnRing(disX + CARD_W / 2.0F, disY + CARD_H / 2.0F, 26.0F, 0xFFFF5555);
            }
            case UnoGameEngine.EVT_REVERSE -> {
                reverseFlashTicks = 18;
                String txt = cur.lastEventValue() == 1 ? "ĐỔI CHIỀU = CẤM LƯỢT!" : "ĐỔI CHIỀU ⇄!";
                fx.spawnPopup(txt, cx, panelTop() + 96, 0xFF66EEFF, true);
                fx.spawnSparks(cx, panelTop() + 104, 18, 0xFF66EEFF);
            }
            case UnoGameEngine.EVT_DRAW_PENALTY -> {
                shakeTicks = 10;
                fx.spawnPopup("+" + cur.lastEventValue() + " LÁ!", cx, panelTop() + 94, 0xFFFF3B3B, true);
                fx.spawnSparks(disX + CARD_W / 2.0F, disY + CARD_H / 2.0F, 18, actRgb);
            }
            case UnoGameEngine.EVT_WILD -> {
                fx.spawnPopup("ĐỔI MÀU: " + UnoCard.colorNameVi(cur.activeColor()).toUpperCase() + "!", cx, panelTop() + 96, actRgb, true);
                fx.spawnSparks(disX + CARD_W / 2.0F, disY + CARD_H / 2.0F, 22, actRgb);
            }
            case UnoGameEngine.EVT_UNO_CALL -> {
                fx.spawnPopup("UNO!! CÒN 1 LÁ!", cx, panelTop() + 94, 0xFFFFDD33, true);
                fx.spawnConfetti(cx, panelTop() + 98, 22);
            }
            case UnoGameEngine.EVT_UNO_CATCH -> {
                shakeTicks = 12;
                fx.spawnPopup("BẮT UNO! PHẠT +2!", cx, panelTop() + 94, 0xFFFF6622, true);
                fx.spawnSparks(cx, panelTop() + 98, 22, 0xFFFF6622);
            }
            case UnoGameEngine.EVT_WIN -> {
                fx.spawnConfetti(cx, panelTop() + 96, 68);
                fx.spawnPopup("CHIẾN THẮNG UNO!", cx, panelTop() + 90, 0xFFFFE54D, true);
            }
        }
    }

    private void send(int action, int arg1, int arg2) {
        ModNetwork.CHANNEL.sendToServer(new UnoActionC2SPacket(state.pos(), action, arg1, arg2));
    }

    private void send(int action) {
        send(action, 0, 0);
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
            Component stackLbl = Component.translatable(state.allowStacking() ? "gui.tetviet.uno.stack_on" : "gui.tetviet.uno.stack_off");
            addRenderableWidget(Button.builder(stackLbl, b -> send(1)).bounds(cx - 148, btnY, 142, 20).build());

            Component betLabel = switch (state.betMode()) {
                case UnoTableBlockEntity.BET_XU_TET -> Component.translatable("gui.tetviet.card.bet_xu_tet");
                case UnoTableBlockEntity.BET_EMERALD -> Component.translatable("gui.tetviet.card.bet_emerald");
                default -> Component.translatable("gui.tetviet.card.bet_fun");
            };
            addRenderableWidget(Button.builder(betLabel, b -> send(2)).bounds(cx + 6, btnY, 142, 20).build());

            int row2Y = btnY + 25;
            addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.add_bot"), b -> send(3))
                    .bounds(cx - 102, row2Y, 98, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.remove_bot"), b -> send(4))
                    .bounds(cx + 4, row2Y, 98, 20).build());

            addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.uno.start"), b -> send(5))
                    .bounds(cx - 80, row2Y + 28, 160, 22).build());
        } else if (state.phaseId() == 1) {
            int btnY = bottom - 76;
            boolean myTurn = (state.mySeat() >= 0 && state.mySeat() == state.activeSeat());

            // Button 1: Play selected card
            Button playBtn = Button.builder(Component.translatable("gui.tetviet.uno.play"), b -> tryPlaySelected())
                    .bounds(cx - 196, btnY, 76, 18).build();
            playBtn.active = myTurn && selectedCardUid >= 0 && state.playableCardUids().contains(selectedCardUid);
            addRenderableWidget(playBtn);

            // Button 2: Draw card / Draw +N penalty / Pass after draw
            if (myTurn && state.drawnPlayableCardId() >= 0) {
                addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.uno.pass"), b -> {
                    selectedCardUid = -1;
                    pendingWildCardUid = -1;
                    send(8);
                }).bounds(cx - 116, btnY, 80, 18).build());
            } else {
                Component drawLbl = (myTurn && state.pendingDraw() > 0)
                        ? Component.translatable("gui.tetviet.uno.draw_penalty", state.pendingDraw())
                        : Component.translatable("gui.tetviet.uno.draw");
                Button drawBtn = Button.builder(drawLbl, b -> {
                    selectedCardUid = -1;
                    pendingWildCardUid = -1;
                    send(7);
                }).bounds(cx - 116, btnY, 80, 18).build();
                drawBtn.active = myTurn;
                addRenderableWidget(drawBtn);
            }

            // Button 3: HÔ UNO!
            Button unoBtn = Button.builder(Component.translatable("gui.tetviet.uno.call_uno"), b -> send(9))
                    .bounds(cx - 32, btnY, 72, 18).build();
            unoBtn.active = state.canCallUno();
            addRenderableWidget(unoBtn);

            // Button 4: BẮT UNO! (+2)
            Button catchBtn = Button.builder(Component.translatable("gui.tetviet.uno.catch_uno"), b -> send(10))
                    .bounds(cx + 44, btnY, 92, 18).build();
            catchBtn.active = state.catchableSeat() >= 0;
            addRenderableWidget(catchBtn);

            // Button 5: Lobby
            addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.lobby"), b -> send(11))
                    .bounds(cx + 140, btnY, 56, 18).build());
        } else {
            int btnY = bottom - 76;
            addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.new_round"), b -> {
                selectedCardUid = -1;
                pendingWildCardUid = -1;
                send(5);
            }).bounds(cx - 106, btnY, 102, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.card.lobby"), b -> send(11))
                    .bounds(cx + 6, btnY, 100, 20).build());
        }
    }

    private void tryPlaySelected() {
        if (selectedCardUid < 0 || !state.playableCardUids().contains(selectedCardUid)) return;
        UnoCard c = UnoCard.fromUid(selectedCardUid);
        if (c.isWild()) {
            pendingWildCardUid = selectedCardUid;
            playUiSound(SoundEvents.UI_BUTTON_CLICK.get(), 1.25F);
        } else {
            int uid = selectedCardUid;
            selectedCardUid = -1;
            send(6, uid, c.color());
        }
    }

    @Override
    public void tick() {
        super.tick();
        animTick++;
        dirOrbitAngle += state.direction() * 0.065F;
        if (shakeTicks > 0) shakeTicks--;
        if (reverseFlashTicks > 0) reverseFlashTicks--;
        fx.tick();

        if (!dealRevealDelay.isEmpty()) {
            Iterator<Map.Entry<Integer, Integer>> it = dealRevealDelay.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Integer, Integer> e = it.next();
                int v = e.getValue() - 1;
                if (v <= 0) it.remove();
                else e.setValue(v);
            }
        }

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
                    fx.spawnRing(fc.endX + CARD_W / 2.0F, fc.endY + CARD_H / 2.0F, 22.0F, fc.ringColor);
                    fx.spawnSparks(fc.endX + CARD_W / 2.0F, fc.endY + CARD_H / 2.0F, 8, fc.ringColor);
                    playUiSound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.15F);
                }
                if (fc.revealsDiscard) {
                    boolean anotherInFlight = false;
                    for (FlyingCard other : flyingCards) {
                        if (other != fc && other.revealsDiscard) {
                            anotherInFlight = true;
                            break;
                        }
                    }
                    if (!anotherInFlight) hideTopDiscard = false;
                }
                fi.remove();
            }
        }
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

        float shakeX = shakeTicks > 0 ? (float) Math.sin((animTick + partialTick) * 2.4F) * (shakeTicks * 0.45F) : 0.0F;
        float shakeY = shakeTicks > 0 ? (float) Math.cos((animTick + partialTick) * 2.9F) * (shakeTicks * 0.35F) : 0.0F;

        g.pose().pushPose();
        g.pose().translate(shakeX, shakeY, 0);

        // Ornate lacquered frame + dynamic Active-Color inner aura!
        int auraCol = state.phaseId() == 1 ? UnoCard.colorRgb(state.activeColor()) : 0xFFE5B53A;
        g.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, 0xFF4A0C0C);
        g.fill(left - 2, top - 2, left + panelW + 2, top + panelH + 2, 0xFFF5C832);
        g.fill(left, top, left + panelW, top + panelH, 0xFF7A1414);
        g.fill(left + 6, top + 24, left + panelW - 6, bottom - 6, 0xFF154528);
        g.fill(left + 9, top + 27, left + panelW - 9, bottom - 9, 0xFF1B5532);
        g.renderOutline(left + 6, top + 24, panelW - 12, panelH - 30, auraCol);
        if (state.phaseId() == 1) {
            g.renderOutline(left + 7, top + 25, panelW - 14, panelH - 32, (0x88 << 24) | (auraCol & 0x00FFFFFF));
        }

        g.drawCenteredString(this.font, "BÀN BÀI UNO (108 LÁ) - TẾT VIỆT NAM", cx, top + 8, 0xFFFFE566);

        // Seat badges with pulsing turn glow + UNO! star badge / uncalled warning!
        int seatCount = state.seatNames().size();
        float pulse = 0.5F + 0.5F * (float) Math.sin((animTick + partialTick) * 0.28F);
        if (seatCount > 0) {
            int badgeW = Math.min(96, (panelW - 24) / seatCount - 4);
            int totalW = seatCount * (badgeW + 4) - 4;
            int sx = cx - totalW / 2;
            int sy = top + 29;
            for (int i = 0; i < seatCount; i++) {
                boolean isActive = (state.phaseId() == 1 && i == state.activeSeat());
                boolean isOneCard = (state.phaseId() == 1 && state.seatCardCounts().get(i) == 1);
                boolean hasUno = (i < state.seatCalledUno().size() && state.seatCalledUno().get(i));
                boolean uncalledDanger = isOneCard && !hasUno;

                int bg = uncalledDanger ? (pulse > 0.5F ? 0xFFC81E1E : 0xFF8C1414)
                        : (isActive ? 0xFFA67010 : 0xFF133A22);
                g.fill(sx, sy, sx + badgeW, sy + 24, bg);
                int border = isActive ? (pulse > 0.5F ? 0xFFFFF58A : 0xFFE0A820)
                        : (uncalledDanger ? 0xFFFF4444 : 0xFF7FA88B);
                g.renderOutline(sx, sy, badgeW, 24, border);

                String tag = state.seatNames().get(i);
                if (tag.length() > 11) tag = tag.substring(0, 11);
                g.drawCenteredString(this.font, tag, sx + badgeW / 2, sy + 3, i == state.mySeat() ? 0xFFFFEE77 : 0xFFFFFFFF);

                String sub;
                if (state.phaseId() == 0) {
                    sub = state.seatIsBot().get(i) ? "[Bot Dân Làng]" : "[Người chơi]";
                } else {
                    int cnt = state.seatCardCounts().get(i);
                    sub = cnt + " lá" + (hasUno ? " [UNO!]" : (uncalledDanger ? " QUÊN UNO!" : ""));
                }
                g.drawCenteredString(this.font, sub, sx + badgeW / 2, sy + 14, hasUno ? 0xFFFFE555 : 0xFFDDFFDD);

                if (hasUno && state.phaseId() == 1) {
                    // Miniature UNO starburst emblem on corner!
                    g.blit(SYMBOLS_TEX, sx + badgeW - 14, sy - 4, 16, 16, 7 * 64.0F, 64.0F, 64, 64, 512, 128);
                }
                sx += badgeW + 4;
            }
        }

        // Status banner
        int statusY = top + 57;
        g.fill(left + 12, statusY - 2, left + panelW - 12, statusY + 12, 0xCC3A0B0B);
        g.renderOutline(left + 12, statusY - 2, panelW - 24, 14, 0xFFD9A62E);
        g.drawCenteredString(this.font, state.statusMessage(), cx, statusY + 1, 0xFFFFE066);

        if (state.phaseId() == 0) {
            float bob = (float) Math.sin((animTick + partialTick) * 0.1F) * 3.0F;
            g.blit(CARD_BACK_TEX, left + 22, (int) (top + 84 + bob), 34, 51, 0, 0, 64, 96, 64, 96);
            g.blit(CARD_BACK_TEX, left + panelW - 56, (int) (top + 84 - bob), 34, 51, 0, 0, 64, 96, 64, 96);
            g.drawCenteredString(this.font, Component.translatable("gui.tetviet.uno.lobby_tip"), cx, top + 84, 0xFFF5F5F5);
            g.drawCenteredString(this.font, Component.translatable("gui.tetviet.card.lobby_seat_count", seatCount, 4), cx, top + 100, 0xFF99FFAA);
        } else {
            // === CENTER PLAY ARENA: Orbiting Direction Ring + Draw Deck + Discard Pile + Active Color Badge ===
            int arenaCy = deckY() + CARD_H / 2;
            renderDirectionOrbit(g, cx, arenaCy, partialTick);

            // 1. Draw Deck (left of center — clickable!)
            int dx = deckX();
            int dy = deckY();
            boolean myTurn = (state.phaseId() == 1 && state.mySeat() >= 0 && state.mySeat() == state.activeSeat());
            boolean suggestDraw = myTurn && state.playableCardUids().isEmpty();
            boolean hoverDeck = myTurn && pendingWildCardUid < 0
                    && mouseX >= dx - 2 && mouseX <= dx + CARD_W + 4 && mouseY >= dy - 2 && mouseY <= dy + CARD_H + 4;

            // Stacked 3D thickness
            if (state.drawPileCount() > 8) {
                g.blit(CARD_BACK_TEX, dx - 3, dy + 3, CARD_W, CARD_H, 0, 0, 64, 96, 64, 96);
            }
            if (state.drawPileCount() > 2) {
                g.blit(CARD_BACK_TEX, dx - 1, dy + 1, CARD_W, CARD_H, 0, 0, 64, 96, 64, 96);
            }
            g.blit(CARD_BACK_TEX, dx, dy, CARD_W, CARD_H, 0, 0, 64, 96, 64, 96);
            if (suggestDraw || hoverDeck) {
                int glow = (pulse > 0.5F || hoverDeck) ? 0xFFFFEE55 : 0xFFFF9922;
                g.renderOutline(dx - 2, dy - 2, CARD_W + 4, CARD_H + 4, glow);
            }
            g.drawCenteredString(this.font, "Nọc: " + state.drawPileCount(), dx + CARD_W / 2, dy + CARD_H + 4, 0xFFCCFFCC);

            // 2. Discard Pile (right of center)
            int disX = discardX();
            int disY = discardY();
            if (state.prevDiscardUid() >= 0) {
                g.pose().pushPose();
                g.pose().translate(disX + CARD_W / 2.0F - 3, disY + CARD_H / 2.0F + 2, 0);
                g.pose().mulPose(Axis.ZP.rotationDegrees(-7.0F));
                drawUnoCard(g, UnoCard.fromUid(state.prevDiscardUid()), -CARD_W / 2, -CARD_H / 2, false, false, false, false);
                g.pose().popPose();
            }
            if (state.topDiscardUid() >= 0 && !hideTopDiscard) {
                g.pose().pushPose();
                g.pose().translate(disX + CARD_W / 2.0F, disY + CARD_H / 2.0F, 5);
                g.pose().mulPose(Axis.ZP.rotationDegrees(3.0F));
                drawUnoCard(g, UnoCard.fromUid(state.topDiscardUid()), -CARD_W / 2, -CARD_H / 2, false, false, false, false);
                g.pose().popPose();
            }

            // 3. Active Color & Direction Indicator Pill (Right side of arena)
            int infoX = disX + CARD_W + 18;
            int infoY = dy + 4;
            int colRgb = UnoCard.colorRgb(state.activeColor());
            int colDk = UnoCard.colorDarkRgb(state.activeColor());
            g.fill(infoX, infoY, infoX + 86, infoY + 42, 0xB8102819);
            g.renderOutline(infoX, infoY, 86, 42, colRgb);
            // Color swatch circle/square
            g.fill(infoX + 6, infoY + 6, infoX + 20, infoY + 20, colDk);
            g.fill(infoX + 7, infoY + 7, infoX + 19, infoY + 19, colRgb);
            g.renderOutline(infoX + 6, infoY + 6, 14, 14, 0xFFFFFFFF);
            g.drawString(this.font, UnoCard.colorNameVi(state.activeColor()), infoX + 24, infoY + 9, 0xFFFFFFFF, true);

            String dirStr = state.direction() > 0 ? "Chiều: ↻ Xuôi" : "Chiều: ↺ Ngược";
            g.drawString(this.font, dirStr, infoX + 6, infoY + 27, reverseFlashTicks > 0 ? 0xFF66FFFF : 0xFFCCEECC, true);

            // 4. Stacked Penalty Banner (Left side of arena when pendingDraw > 0!)
            if (state.pendingDraw() > 0) {
                int penX = dx - 94;
                int penY = dy + 8;
                int pBg = pulse > 0.5F ? 0xDDCC1C1C : 0xDD8C1010;
                g.fill(penX, penY, penX + 82, penY + 32, pBg);
                g.renderOutline(penX, penY, 82, 32, 0xFFFFEE55);
                g.drawCenteredString(this.font, "CỘNG DỒN", penX + 41, penY + 5, 0xFFFFEE77);
                g.drawCenteredString(this.font, "+" + state.pendingDraw() + " LÁ!", penX + 41, penY + 18, 0xFFFFFFFF);
            }

            // === ANIMATED PLAYER HAND ===
            List<Integer> hand = state.myHand();
            int hCount = hand.size();
            Set<Integer> playableSet = new HashSet<>(state.playableCardUids());
            if (hCount > 0) {
                int step = hCount > 1 ? Math.min(35, (panelW - 44 - CARD_W) / (hCount - 1)) : 0;
                int startX = cx - ((hCount - 1) * step + CARD_W) / 2;
                int baseY = bottom - CARD_H - 6;

                int hoveredUid = -1;
                if (state.phaseId() == 1 && state.mySeat() >= 0 && pendingWildCardUid < 0) {
                    for (int i = hCount - 1; i >= 0; i--) {
                        int uid = hand.get(i);
                        if (dealRevealDelay.containsKey(uid)) continue;
                        float cxPos = cardCurrentX.getOrDefault(uid, (float) (startX + i * step));
                        float lift = cardLift.getOrDefault(uid, 0.0F);
                        float cyPos = cardCurrentY.getOrDefault(uid, (float) baseY) - lift;
                        if (mouseX >= cxPos && mouseX <= cxPos + CARD_W && mouseY >= cyPos && mouseY <= cyPos + CARD_H) {
                            hoveredUid = uid;
                            break;
                        }
                    }
                }

                for (int i = 0; i < hCount; i++) {
                    int uid = hand.get(i);
                    if (dealRevealDelay.containsKey(uid)) continue;

                    float targetX = startX + i * step;
                    float curX = TetGuiFx.lerp(cardCurrentX.getOrDefault(uid, targetX), targetX, 0.24F);
                    cardCurrentX.put(uid, curX);

                    float curY = TetGuiFx.lerp(cardCurrentY.getOrDefault(uid, (float) baseY), (float) baseY, 0.22F);
                    cardCurrentY.put(uid, curY);

                    boolean isPlayable = myTurn && playableSet.contains(uid);
                    boolean isSel = (uid == selectedCardUid);
                    boolean isHov = (uid == hoveredUid);
                    boolean isDimmed = myTurn && !isPlayable;

                    float targetLift = isSel ? 15.0F : (isHov ? (isPlayable ? 8.0F : 4.0F) : (isPlayable ? 2.5F : 0.0F));
                    float curLift = TetGuiFx.lerp(cardLift.getOrDefault(uid, 0.0F), targetLift, 0.28F);
                    cardLift.put(uid, curLift);

                    drawUnoCard(g, UnoCard.fromUid(uid), Math.round(curX), Math.round(curY - curLift),
                            isSel, isHov, isDimmed, uid == state.drawnPlayableCardId());
                }
            }

            // === FLYING CARDS OVERLAY ===
            for (FlyingCard fc : flyingCards) {
                if (fc.delay > 0) continue;
                float t = Math.min(1.0F, (fc.age + partialTick) / fc.duration);
                float e = TetGuiFx.easeOutCubic(t);
                float x = TetGuiFx.lerp(fc.startX, fc.endX, e);
                float arc = (float) Math.sin(t * Math.PI) * -24.0F;
                float y = TetGuiFx.lerp(fc.startY, fc.endY, e) + arc;
                float rot = TetGuiFx.lerp(fc.startRot, fc.endRot, e);
                float scale = 1.0F + (float) Math.sin(t * Math.PI) * 0.16F;

                g.pose().pushPose();
                g.pose().translate(x + CARD_W / 2.0F, y + CARD_H / 2.0F, 120);
                g.pose().mulPose(Axis.ZP.rotationDegrees(rot));
                g.pose().scale(scale, scale, 1.0F);
                if (fc.cardUid < 0) {
                    g.blit(CARD_BACK_TEX, -CARD_W / 2, -CARD_H / 2, CARD_W, CARD_H, 0, 0, 64, 96, 64, 96);
                } else {
                    drawUnoCard(g, UnoCard.fromUid(fc.cardUid), -CARD_W / 2, -CARD_H / 2, false, false, false, false);
                }
                g.pose().popPose();
            }
        }

        g.pose().popPose();

        // Standard widgets
        super.render(g, mouseX, mouseY, partialTick);

        // === WILD 4-COLOR PICKER MODAL OVERLAY (on top of widgets!) ===
        if (pendingWildCardUid >= 0) {
            renderWildColorPicker(g, mouseX, mouseY);
        }

        // Particles, impact rings & popups on top of everything!
        fx.render(g, this.font, partialTick);
    }

    private void renderDirectionOrbit(GuiGraphics g, int cx, int cy, float partialTick) {
        int count = 12;
        float rx = 74.0F;
        float ry = 31.0F;
        float baseAng = dirOrbitAngle + state.direction() * 0.065F * partialTick;
        int orbCol = reverseFlashTicks > 0 ? 0xFF66FFFF : UnoCard.colorRgb(state.activeColor());
        for (int i = 0; i < count; i++) {
            float a = baseAng + (float) (i * Math.PI * 2.0 / count);
            int px = Math.round(cx + (float) Math.cos(a) * rx);
            int py = Math.round(cy + (float) Math.sin(a) * ry);
            int sz = (i % 3 == 0) ? 3 : 2;
            int alpha = (i % 3 == 0) ? 0xCC : 0x66;
            g.fill(px - sz / 2, py - sz / 2, px + sz / 2 + 1, py + sz / 2 + 1, (alpha << 24) | (orbCol & 0x00FFFFFF));
        }
    }

    private void drawUnoCard(GuiGraphics g, UnoCard card, int x, int y, boolean selected, boolean hovered, boolean dimmed, boolean highlightDrawn) {
        int shadowOff = selected ? 4 : (hovered ? 3 : 2);
        g.fill(x + shadowOff, y + shadowOff, x + CARD_W + shadowOff, y + CARD_H + shadowOff, 0x66000000);

        // White outer frame + colored interior
        g.fill(x, y, x + CARD_W, y + CARD_H, 0xFFFAF9F4);
        int bg = UnoCard.colorRgb(card.color());
        int dk = UnoCard.colorDarkRgb(card.color());
        g.fill(x + 2, y + 2, x + CARD_W - 2, y + CARD_H - 2, bg);
        g.renderOutline(x + 2, y + 2, CARD_W - 4, CARD_H - 4, dk);

        // Subtle inner shine strip
        g.fill(x + 4, y + 12, x + CARD_W - 4, y + CARD_H - 10, 0x26FFFFFF);

        // Corner label (top-left)
        String lbl = card.cornerLabel();
        g.drawString(this.font, lbl, x + 4, y + 4, 0xFF14141A, false);
        g.drawString(this.font, lbl, x + 3, y + 3, 0xFFFFFFFF, false);

        // Center HD symbol from 512x128 uno_symbols.png (8x2 grid of 64x64)
        int symIdx = card.type();
        int u = (symIdx % 8) * 64;
        int v = (symIdx / 8) * 64;
        g.blit(SYMBOLS_TEX, x + 4, y + 14, 24, 24, u, v, 64, 64, 512, 128);

        // Outer crisp border / selection glow
        int borderCol = selected ? 0xFFFFDD22 : (highlightDrawn ? 0xFF44FF88 : (hovered ? 0xFFFFF288 : 0xFF1E1E24));
        g.renderOutline(x, y, CARD_W, CARD_H, borderCol);
        if (selected || highlightDrawn) {
            int glow = ((animTick / 4) % 2 == 0) ? (highlightDrawn ? 0xFF55FF99 : 0xFFFFF566) : 0xFFFFAA11;
            g.renderOutline(x - 1, y - 1, CARD_W + 2, CARD_H + 2, glow);
        }

        if (dimmed) {
            g.fill(x, y, x + CARD_W, y + CARD_H, 0x62000000);
        }
    }

    private int[] wildPickerBounds() {
        int bw = 204;
        int bh = 78;
        int bx = this.width / 2 - bw / 2;
        int by = panelTop() + 72;
        return new int[]{bx, by, bw, bh};
    }

    private void renderWildColorPicker(GuiGraphics g, int mouseX, int mouseY) {
        int[] b = wildPickerBounds();
        int bx = b[0], by = b[1], bw = b[2], bh = b[3];

        g.pose().pushPose();
        g.pose().translate(0, 0, 260);
        g.fill(bx - 4, by - 4, bx + bw + 4, by + bh + 4, 0xCC000000);
        g.fill(bx, by, bx + bw, by + bh, 0xF42B0C0C);
        g.renderOutline(bx, by, bw, bh, 0xFFFFD844);
        g.drawCenteredString(this.font, Component.translatable("gui.tetviet.uno.pick_color"), bx + bw / 2, by + 7, 0xFFFFEE77);

        String[] labels = {"ĐỎ", "VÀNG", "XANH LÁ", "XANH D."};
        int tileW = 44;
        int tileH = 38;
        int gap = 5;
        int startX = bx + (bw - (4 * tileW + 3 * gap)) / 2;
        int tileY = by + 22;

        for (int c = 0; c < 4; c++) {
            int tx = startX + c * (tileW + gap);
            boolean hov = mouseX >= tx && mouseX <= tx + tileW && mouseY >= tileY && mouseY <= tileY + tileH;
            g.fill(tx, tileY, tx + tileW, tileY + tileH, UnoCard.colorDarkRgb(c));
            g.fill(tx + 2, tileY + 2, tx + tileW - 2, tileY + tileH - 2, UnoCard.colorRgb(c));
            g.renderOutline(tx, tileY, tileW, tileH, hov ? 0xFFFFFFFF : 0xFF222222);
            if (hov) g.renderOutline(tx - 1, tileY - 1, tileW + 2, tileH + 2, 0xFFFFEE55);
            g.drawCenteredString(this.font, labels[c], tx + tileW / 2, tileY + 15, c == 1 ? 0xFF1A1408 : 0xFFFFFFFF);
        }

        g.drawCenteredString(this.font, "(Click ngoài hộp để hủy)", bx + bw / 2, by + bh - 12, 0xFFCCCCCC);
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);

        // 1. Handle Wild Color Picker overlay clicks first!
        if (pendingWildCardUid >= 0) {
            int[] b = wildPickerBounds();
            int bx = b[0], by = b[1], bw = b[2];
            int tileW = 44, tileH = 38, gap = 5;
            int startX = bx + (bw - (4 * tileW + 3 * gap)) / 2;
            int tileY = by + 22;
            for (int c = 0; c < 4; c++) {
                int tx = startX + c * (tileW + gap);
                if (mouseX >= tx && mouseX <= tx + tileW && mouseY >= tileY && mouseY <= tileY + tileH) {
                    int uid = pendingWildCardUid;
                    pendingWildCardUid = -1;
                    selectedCardUid = -1;
                    send(6, uid, c);
                    return true;
                }
            }
            // Clicked outside color swatches -> cancel picker
            pendingWildCardUid = -1;
            return true;
        }

        boolean myTurn = (state.phaseId() == 1 && state.mySeat() >= 0 && state.mySeat() == state.activeSeat());

        // 2. Click directly on Draw Pile to draw a card!
        if (myTurn) {
            int dx = deckX();
            int dy = deckY();
            if (mouseX >= dx - 2 && mouseX <= dx + CARD_W + 4 && mouseY >= dy - 2 && mouseY <= dy + CARD_H + 4) {
                selectedCardUid = -1;
                send(7);
                return true;
            }
        }

        // 3. Click card in player's hand (Click once to select; Double-click / click Wild to play immediately!)
        if (state.phaseId() == 1 && state.mySeat() >= 0) {
            List<Integer> hand = state.myHand();
            int hCount = hand.size();
            if (hCount > 0) {
                int cx = this.width / 2;
                int step = hCount > 1 ? Math.min(35, (panelW() - 44 - CARD_W) / (hCount - 1)) : 0;
                int startX = cx - ((hCount - 1) * step + CARD_W) / 2;
                int baseY = panelTop() + panelH() - CARD_H - 6;

                for (int i = hCount - 1; i >= 0; i--) {
                    int uid = hand.get(i);
                    if (dealRevealDelay.containsKey(uid)) continue;
                    float x = cardCurrentX.getOrDefault(uid, (float) (startX + i * step));
                    float lift = cardLift.getOrDefault(uid, 0.0F);
                    float y = cardCurrentY.getOrDefault(uid, (float) baseY) - lift;
                    if (mouseX >= x && mouseX <= x + CARD_W && mouseY >= y && mouseY <= y + CARD_H) {
                        boolean playable = myTurn && state.playableCardUids().contains(uid);
                        if (playable && selectedCardUid == uid) {
                            // Second click on selected playable card -> Play immediately!
                            tryPlaySelected();
                        } else {
                            selectedCardUid = uid;
                            playUiSound(SoundEvents.UI_BUTTON_CLICK.get(), playable ? 1.3F : 0.8F);
                            if (playable) {
                                fx.spawnSparks(x + CARD_W / 2.0F, y + 4, 5, UnoCard.colorRgb(UnoCard.fromUid(uid).color()));
                                // If Wild card and playable -> open color picker immediately on click!
                                if (UnoCard.fromUid(uid).isWild()) {
                                    pendingWildCardUid = uid;
                                }
                            }
                            this.rebuildWidgets();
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
