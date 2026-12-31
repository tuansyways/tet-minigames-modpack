package com.tetviet.client.screen;

import com.tetviet.network.ModNetwork;
import com.tetviet.network.OAnQuanActionC2SPacket;
import com.tetviet.network.OAnQuanStateS2CPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/**
 * Animated Vietnamese Ô Ăn Quan GUI:
 * - Step-by-step hopping glowing stone along the circular sowing trail
 * - Capture impact ring, golden sparks & "+điểm!" popup on Ăn Quân / Ăn Liên Hoàn
 * - Pulsing directional arrows on selected pit + victory confetti!
 */
public class OAnQuanScreen extends Screen {
    private OAnQuanStateS2CPacket state;
    private int selectedCell = -1;

    private final List<Integer> activeTrail = new ArrayList<>();
    private int trailIdx = 0;
    private int hopTick = 0;
    private static final int TICKS_PER_HOP = 3;

    private final TetGuiFx fx = new TetGuiFx();
    private int animTick = 0;

    public OAnQuanScreen(OAnQuanStateS2CPacket initial) {
        super(Component.translatable("screen.tetviet.o_an_quan"));
        this.state = initial;
    }

    public BlockPos getTablePos() {
        return state.pos();
    }

    private float[] getCellCenter(int cell) {
        int cx = this.width / 2;
        int panelH = 222;
        int boardLeft = cx - 170;
        int boardTop = (this.height - panelH) / 2 + 62;

        if (cell == 0) return new float[]{boardLeft + 26.0F, boardTop + 46.0F};
        if (cell == 6) return new float[]{boardLeft + 52 + 5 * 47 + 3 + 26.0F, boardTop + 46.0F};
        if (cell >= 1 && cell <= 5) {
            int col = cell - 1;
            return new float[]{boardLeft + 56 + col * 47 + 22.0F, boardTop + 48 + 22.0F};
        }
        int col = 11 - cell;
        return new float[]{boardLeft + 56 + col * 47 + 22.0F, boardTop + 22.0F};
    }

    public void updateState(OAnQuanStateS2CPacket newState) {
        OAnQuanStateS2CPacket old = this.state;
        this.state = newState;
        if (selectedCell >= 0 && state.dan()[selectedCell] <= 0) selectedCell = -1;

        if (!newState.trail().isEmpty() && !newState.statusMessage().equals(old.statusMessage())) {
            activeTrail.clear();
            activeTrail.addAll(newState.trail());
            trailIdx = 0;
            hopTick = 0;
        }
        if (newState.finished() && !old.finished() && this.width > 0) {
            fx.spawnConfetti(this.width / 2.0F, this.height / 2.0F - 10, 56);
            fx.spawnPopup("HẾT VÁN Ô ĂN QUAN!", this.width / 2.0F, this.height / 2.0F - 20, 0xFFFFE555, true);
        }

        if (this.minecraft != null) this.rebuildWidgets();
    }

    private void send(int action, int cell, int dir) {
        ModNetwork.CHANNEL.sendToServer(new OAnQuanActionC2SPacket(state.pos(), action, cell, dir));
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
        int panelW = 370;
        int panelH = 222;
        int left = cx - panelW / 2;
        int top = (this.height - panelH) / 2;
        int bottom = top + panelH;

        addRenderableWidget(Button.builder(Component.literal("X"), b -> onClose())
                .bounds(left + panelW - 22, top + 5, 18, 16).build());

        int btnY = bottom - 28;
        addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.oanquan.sow_left"), b -> {
            if (selectedCell >= 0) {
                int dir = state.mySeat() == 0 ? -1 : 1;
                send(0, selectedCell, dir);
                selectedCell = -1;
            }
        }).bounds(left + 12, btnY, 82, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.oanquan.sow_right"), b -> {
            if (selectedCell >= 0) {
                int dir = state.mySeat() == 0 ? 1 : -1;
                send(0, selectedCell, dir);
                selectedCell = -1;
            }
        }).bounds(left + 98, btnY, 82, 20).build());

        Component modeBtn = Component.translatable(state.vsBot() ? "gui.tetviet.oanquan.mode_bot" : "gui.tetviet.oanquan.mode_pvp");
        addRenderableWidget(Button.builder(modeBtn, b -> {
            selectedCell = -1;
            activeTrail.clear();
            send(2, 0, 0);
        }).bounds(left + 190, btnY, 94, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.oanquan.reset"), b -> {
            selectedCell = -1;
            activeTrail.clear();
            send(1, 0, 0);
        }).bounds(left + 288, btnY, 70, 20).build());
    }

    @Override
    public void tick() {
        super.tick();
        animTick++;
        fx.tick();

        if (!activeTrail.isEmpty()) {
            hopTick++;
            if (hopTick >= TICKS_PER_HOP) {
                hopTick = 0;
                int raw = activeTrail.get(trailIdx);
                boolean isEat = raw >= 100;
                int cell = isEat ? raw - 100 : raw;
                float[] pos = getCellCenter(cell);

                if (isEat) {
                    fx.spawnRing(pos[0], pos[1], 24.0F, 0xFFFFDD33);
                    fx.spawnSparks(pos[0], pos[1], 14, 0xFFFFDD33);
                    fx.spawnPopup("ĂN QUÂN!", pos[0], pos[1] - 12, 0xFFFFEE55, false);
                    playUiSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.25F);
                } else {
                    fx.spawnSparks(pos[0], pos[1], 3, 0xFFF5E6C4);
                    playUiSound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.15F + (trailIdx % 5) * 0.06F);
                }

                trailIdx++;
                if (trailIdx >= activeTrail.size()) {
                    if (state.lastEatenPoints() > 0) {
                        fx.spawnPopup("+" + state.lastEatenPoints() + " ĐIỂM!", this.width / 2.0F, (this.height - 222) / 2.0F + 98, 0xFFFFE555, true);
                        fx.spawnConfetti(this.width / 2.0F, (this.height - 222) / 2.0F + 100, Math.min(36, 12 + state.lastEatenPoints()));
                    }
                    activeTrail.clear();
                }
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        int cx = this.width / 2;
        int panelW = 370;
        int panelH = 222;
        int left = cx - panelW / 2;
        int top = (this.height - panelH) / 2;

        g.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, 0xFF36170E);
        g.fill(left - 2, top - 2, left + panelW + 2, top + panelH + 2, 0xFFE6B83A);
        g.fill(left, top, left + panelW, top + panelH, 0xFF5C2818);
        g.fill(left + 8, top + 24, left + panelW - 8, top + panelH - 34, 0xFF7B3B24);
        g.renderOutline(left + 8, top + 24, panelW - 16, panelH - 58, 0xFFD9A732);

        g.drawCenteredString(this.font, Component.translatable("screen.tetviet.o_an_quan"), cx, top + 8, 0xFFFFE566);

        int topTurnCol = (!state.finished() && state.currentTurn() == 1) ? 0xFFFFDF4D : 0xFFEED8B8;
        int botTurnCol = (!state.finished() && state.currentTurn() == 0) ? 0xFFFFDF4D : 0xFFEED8B8;
        g.drawString(this.font, state.name1() + ": " + state.score()[1] + " điểm" + (state.currentTurn() == 1 && !state.finished() ? " ◀ LƯỢT" : ""), left + 16, top + 29, topTurnCol, true);
        g.drawString(this.font, state.name0() + ": " + state.score()[0] + " điểm" + (state.currentTurn() == 0 && !state.finished() ? " ◀ LƯỢT" : ""), left + 16, top + 162, botTurnCol, true);

        g.fill(left + 12, top + 42, left + panelW - 12, top + 55, 0xCC3B130B);
        g.drawCenteredString(this.font, state.statusMessage(), cx, top + 45, 0xFFFFE47A);

        int boardLeft = cx - 170;
        int boardTop = top + 62;
        int activeHopCell = (!activeTrail.isEmpty() && trailIdx < activeTrail.size())
                ? (activeTrail.get(trailIdx) % 100) : -1;

        drawQuanPit(g, 0, boardLeft, boardTop, 52, 92, "QUAN", activeHopCell == 0);
        drawQuanPit(g, 6, boardLeft + 52 + 5 * 47 + 3, boardTop, 52, 92, "QUAN", activeHopCell == 6);

        for (int col = 0; col < 5; col++) {
            int cell = 11 - col;
            drawDanPit(g, cell, boardLeft + 56 + col * 47, boardTop, 44, 44, mouseX, mouseY, activeHopCell == cell);
        }
        for (int col = 0; col < 5; col++) {
            int cell = 1 + col;
            drawDanPit(g, cell, boardLeft + 56 + col * 47, boardTop + 48, 44, 44, mouseX, mouseY, activeHopCell == cell);
        }

        // Animated Hopping Glowing Stone along activeTrail!
        if (!activeTrail.isEmpty() && trailIdx < activeTrail.size()) {
            int curRaw = activeTrail.get(trailIdx);
            int curCell = curRaw % 100;
            int prevCell = trailIdx > 0 ? (activeTrail.get(trailIdx - 1) % 100) : curCell;
            float[] p0 = getCellCenter(prevCell);
            float[] p1 = getCellCenter(curCell);
            float t = Math.min(1.0F, (hopTick + partialTick) / TICKS_PER_HOP);
            float ox = TetGuiFx.lerp(p0[0], p1[0], t);
            float arc = (float) Math.sin(t * Math.PI) * -14.0F;
            float oy = TetGuiFx.lerp(p0[1], p1[1], t) + arc;
            int col = curRaw >= 100 ? 0xFFFF4444 : 0xFFFFEE55;
            g.fill((int) ox - 5, (int) oy - 5, (int) ox + 5, (int) oy + 5, col);
            g.renderOutline((int) ox - 6, (int) oy - 6, 12, 12, 0xFFFFFFFF);
        }

        super.render(g, mouseX, mouseY, partialTick);
        fx.render(g, this.font, partialTick);
    }

    private void drawQuanPit(GuiGraphics g, int idx, int x, int y, int w, int h, String label, boolean hoppingHere) {
        boolean hi = hoppingHere || (idx == state.highlightCell() && activeTrail.isEmpty());
        g.fill(x, y, x + w, y + h, hi ? 0xFF9C5D1E : 0xFF4A2013);
        g.renderOutline(x, y, w, h, hi ? 0xFFFFF066 : 0xFFE0AF36);
        g.drawCenteredString(this.font, label, x + w / 2, y + 6, 0xFFFFD85A);

        if (state.hasQuan()[idx]) {
            int pulse = (int) (Math.sin(animTick * 0.15) * 1.5);
            g.fill(x + 15 - pulse, y + 24 - pulse, x + 37 + pulse, y + 46 + pulse, 0xFFFFC826);
            g.fill(x + 18, y + 27, x + 34, y + 43, 0xFFFFF08A);
            g.renderOutline(x + 15 - pulse, y + 24 - pulse, 22 + pulse * 2, 22 + pulse * 2, 0xFF9C5E08);
            g.drawCenteredString(this.font, "10", x + w / 2, y + 31, 0xFF5A2208);
        } else {
            g.drawCenteredString(this.font, "(hết)", x + w / 2, y + 32, 0xFFAA8877);
        }

        int d = state.dan()[idx];
        g.drawCenteredString(this.font, "Dân: " + d, x + w / 2, y + 68, 0xFFEEDDC8);
        int tot = d + (state.hasQuan()[idx] ? 10 : 0);
        g.drawCenteredString(this.font, "(" + tot + "đ)", x + w / 2, y + 79, 0xFFFFE577);
    }

    private void drawDanPit(GuiGraphics g, int cell, int x, int y, int w, int h, int mouseX, int mouseY, boolean hoppingHere) {
        boolean isOwn = (state.mySeat() == 0 && cell >= 1 && cell <= 5) || (state.mySeat() == 1 && cell >= 7 && cell <= 11);
        boolean canClick = isOwn && !state.finished() && state.currentTurn() == state.mySeat() && state.dan()[cell] > 0;
        boolean hover = canClick && mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
        boolean sel = (cell == selectedCell);
        boolean hi = hoppingHere || (cell == state.highlightCell() && activeTrail.isEmpty());

        int bg = hoppingHere ? 0xFFB8781C : (sel ? 0xFF9E621A : (hover ? 0xFF7A4420 : (hi ? 0xFF6B3E1C : 0xFF471F13)));
        g.fill(x, y, x + w, y + h, bg);
        int border = (sel || hoppingHere) ? (((animTick / 4) % 2 == 0) ? 0xFFFFF566 : 0xFFFFBB22)
                : (hover ? 0xFFFFCC55 : 0xFFC28E36);
        g.renderOutline(x, y, w, h, border);

        int count = state.dan()[cell];
        int show = Math.min(count, 10);
        for (int i = 0; i < show; i++) {
            int px = x + 7 + (i % 5) * 6;
            int py = y + 8 + (i / 5) * 8;
            int col = (i % 2 == 0) ? 0xFFF2E6C8 : 0xFFE0A84B;
            g.fill(px, py, px + 4, py + 4, col);
        }

        if (sel) {
            int bob = (animTick / 5) % 2;
            g.drawString(this.font, "◀", x - 1 - bob, y + 17, 0xFFFFEE55, true);
            g.drawString(this.font, "▶", x + w - 5 + bob, y + 17, 0xFFFFEE55, true);
        }

        g.drawCenteredString(this.font, String.valueOf(count), x + w / 2, y + h - 12, count > 0 ? 0xFFFFFFFF : 0xFF887066);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && !state.finished() && state.currentTurn() == state.mySeat()) {
            int cx = this.width / 2;
            int panelH = 222;
            int boardLeft = cx - 170;
            int boardTop = (this.height - panelH) / 2 + 62;

            if (state.mySeat() == 0) {
                for (int col = 0; col < 5; col++) {
                    int cell = 1 + col;
                    int x = boardLeft + 56 + col * 47;
                    int y = boardTop + 48;
                    if (mouseX >= x && mouseX <= x + 44 && mouseY >= y && mouseY <= y + 44 && state.dan()[cell] > 0) {
                        selectedCell = cell;
                        playUiSound(SoundEvents.UI_BUTTON_CLICK.get(), 1.3F);
                        fx.spawnSparks(x + 22, y + 22, 6, 0xFFFFEE55);
                        return true;
                    }
                }
            } else if (state.mySeat() == 1) {
                for (int col = 0; col < 5; col++) {
                    int cell = 11 - col;
                    int x = boardLeft + 56 + col * 47;
                    int y = boardTop;
                    if (mouseX >= x && mouseX <= x + 44 && mouseY >= y && mouseY <= y + 44 && state.dan()[cell] > 0) {
                        selectedCell = cell;
                        playUiSound(SoundEvents.UI_BUTTON_CLICK.get(), 1.3F);
                        fx.spawnSparks(x + 22, y + 22, 6, 0xFFFFEE55);
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        send(3, 0, 0);
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
