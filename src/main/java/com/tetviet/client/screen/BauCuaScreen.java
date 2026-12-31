package com.tetviet.client.screen;

import com.mojang.math.Axis;
import com.tetviet.TetVietMod;
import com.tetviet.minigame.baucua.BauCuaBlockEntity;
import com.tetviet.network.BauCuaActionC2SPacket;
import com.tetviet.network.BauCuaStateS2CPacket;
import com.tetviet.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

/**
 * Fully animated Bầu Cua Tôm Cá GUI:
 * - Bát Tràng porcelain bowl slam -> vigorous rotational shake -> dramatic lift reveal
 * - Bouncy dice pop-in + winning mascot tiles pulse gold + bet chip popups + victory confetti!
 */
public class BauCuaScreen extends Screen {
    private static final ResourceLocation ICONS_TEX = new ResourceLocation(TetVietMod.MOD_ID, "textures/gui/bau_cua_icons.png");
    private static final ResourceLocation BOWL_TEX = new ResourceLocation(TetVietMod.MOD_ID, "textures/gui/bat_su.png");

    private BauCuaStateS2CPacket state;
    private int rollAnimTicks = 0;
    private int winFlashTicks = 0;
    private boolean pendingRevealCelebrate = false;
    private int animTick = 0;
    private final TetGuiFx fx = new TetGuiFx();

    public BauCuaScreen(BauCuaStateS2CPacket initial) {
        super(Component.translatable("screen.tetviet.bau_cua"));
        this.state = initial;
    }

    public BlockPos getTablePos() {
        return state.pos();
    }

    public void updateState(BauCuaStateS2CPacket newState) {
        BauCuaStateS2CPacket old = this.state;
        this.state = newState;
        if (newState.statusMessage().startsWith("Mở bát:") && !newState.statusMessage().equals(old.statusMessage())) {
            rollAnimTicks = 28;
            pendingRevealCelebrate = true;
            if (this.width > 0) {
                fx.spawnRing(this.width / 2.0F, (this.height - 240) / 2.0F + 60, 32.0F, 0xFFFFDD55);
            }
        }
        if (this.minecraft != null) this.rebuildWidgets();
    }

    private void send(int action, int mascot) {
        ModNetwork.CHANNEL.sendToServer(new BauCuaActionC2SPacket(state.pos(), action, mascot));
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
        int panelW = 340;
        int panelH = 240;
        int left = cx - panelW / 2;
        int top = (this.height - panelH) / 2;
        int bottom = top + panelH;

        addRenderableWidget(Button.builder(Component.literal("X"), b -> onClose())
                .bounds(left + panelW - 22, top + 5, 18, 16).build());

        int btnY = bottom - 26;
        addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.baucua.roll"), b -> {
            if (rollAnimTicks <= 0) send(4, 0);
        }).bounds(left + 10, btnY, 84, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.baucua.clear"), b -> send(1, 0))
                .bounds(left + 98, btnY, 72, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.baucua.currency"), b -> send(2, 0))
                .bounds(left + 174, btnY, 82, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.baucua.refill"), b -> send(3, 0))
                .bounds(left + 260, btnY, 70, 20).build());
    }

    @Override
    public void tick() {
        super.tick();
        animTick++;
        fx.tick();
        if (winFlashTicks > 0) winFlashTicks--;

        if (rollAnimTicks > 0) {
            if (rollAnimTicks >= 10 && rollAnimTicks <= 23 && rollAnimTicks % 3 == 0) {
                playUiSound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.0F + (rollAnimTicks % 4) * 0.12F);
                fx.spawnSparks(this.width / 2.0F, (this.height - 240) / 2.0F + 62, 4, 0xFFE8F4FF);
            }
            rollAnimTicks--;
            if (rollAnimTicks == 0 && pendingRevealCelebrate) {
                pendingRevealCelebrate = false;
                winFlashTicks = 40;
                int cx = this.width / 2;
                int diceY = (this.height - 240) / 2 + 60;
                fx.spawnRing(cx, diceY, 42.0F, 0xFFFFE044);
                if (state.statusMessage().contains("Trúng thưởng")) {
                    fx.spawnConfetti(cx, diceY, 52);
                    fx.spawnPopup("TRÚNG THƯỞNG!", cx, diceY - 6, 0xFFFFEE44, true);
                }
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        int cx = this.width / 2;
        int panelW = 340;
        int panelH = 240;
        int left = cx - panelW / 2;
        int top = (this.height - panelH) / 2;

        g.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, 0xFF5A0E0E);
        g.fill(left - 2, top - 2, left + panelW + 2, top + panelH + 2, 0xFFF5C832);
        g.fill(left, top, left + panelW, top + panelH, 0xFF8B1414);
        g.fill(left + 6, top + 24, left + panelW - 6, top + panelH - 32, 0xFFF6E7C1);
        g.renderOutline(left + 6, top + 24, panelW - 12, panelH - 56, 0xFFC48B22);

        g.drawCenteredString(this.font, Component.translatable("screen.tetviet.bau_cua"), cx, top + 8, 0xFFFFE866);

        String currText = switch (state.currencyMode()) {
            case 1 -> "Cược: Xu Tết (1/click)";
            case 2 -> "Cược: Ngọc Lục Bảo (1/click)";
            default -> "Điểm Vui: " + state.funPoints() + " (10/click)";
        };
        g.drawString(this.font, currText, left + 12, top + 29, 0xFF7A1414, false);

        // 3 Rolled Dice Tray (with spring pop-in on reveal!)
        int diceY = top + 38;
        int[] dice = state.lastDice();
        float diceScale = (winFlashTicks > 32)
                ? 0.7F + TetGuiFx.easeOutBack((40 - winFlashTicks + partialTick) / 8.0F) * 0.3F : 1.0F;
        for (int i = 0; i < 3; i++) {
            int dx = cx - 72 + i * 50;
            g.pose().pushPose();
            g.pose().translate(dx + 22, diceY + 22, 0);
            g.pose().scale(diceScale, diceScale, 1.0F);
            g.fill(-23, -23, 23, 23, 0xFF9C6621);
            g.fill(-22, -22, 22, 22, 0xFFFDF5DF);
            int face = rollAnimTicks > 8 ? ((rollAnimTicks * 2 + i) % 6) : dice[i];
            g.blit(ICONS_TEX, -20, -20, 40, 40, face * 64.0F, 0.0F, 64, 64, 384, 64);
            g.pose().popPose();
        }

        // Animated Bát Tràng Porcelain Bowl: Slam (28..23) -> Shake (22..9) -> Lift (8..1)
        if (rollAnimTicks > 0) {
            float t = rollAnimTicks - partialTick;
            float bx = cx;
            float by = diceY + 22;
            float rot = 0.0F;
            float scale = 1.0F;

            if (t > 22) {
                // Dropping down slam!
                float dropT = 1.0F - (t - 22) / 6.0F;
                by = TetGuiFx.lerp(diceY - 26, diceY + 22, TetGuiFx.easeOutCubic(dropT));
            } else if (t > 8) {
                // Energetic shake & tilt!
                bx += (float) Math.sin(t * 2.4) * 11.0F;
                by += (float) Math.abs(Math.cos(t * 2.4)) * -5.0F;
                rot = (float) Math.sin(t * 2.4) * 12.0F;
            } else {
                // Smooth dramatic lift off!
                float liftT = 1.0F - t / 8.0F;
                by -= TetGuiFx.easeOutCubic(liftT) * 46.0F;
                scale = 1.0F - liftT * 0.25F;
            }

            g.pose().pushPose();
            g.pose().translate(bx, by, 100);
            g.pose().mulPose(Axis.ZP.rotationDegrees(rot));
            g.pose().scale(scale, scale, 1.0F);
            g.blit(BOWL_TEX, -36, -34, 72, 68, 0.0F, 0.0F, 64, 64, 64, 64);
            g.pose().popPose();
        }

        // Status banner
        g.fill(left + 10, top + 86, left + panelW - 10, top + 99, 0xE6641010);
        g.renderOutline(left + 10, top + 86, panelW - 20, 13, 0xFFE5B53A);
        String msg = rollAnimTicks > 0 ? "Đang lắc bát sứ Bát Tràng..." : state.statusMessage();
        g.drawCenteredString(this.font, msg, cx, top + 89, 0xFFFFEE77);

        // 2x3 Betting Grid (winning tiles flash brightly after reveal!)
        int gridLeft = left + 12;
        int gridTop = top + 103;
        int cellW = 102;
        int cellH = 48;

        for (int i = 0; i < 6; i++) {
            int col = i % 3;
            int row = i / 3;
            int x = gridLeft + col * (cellW + 5);
            int y = gridTop + row * (cellH + 5);
            boolean hover = mouseX >= x && mouseX <= x + cellW && mouseY >= y && mouseY <= y + cellH;
            int bet = state.bets()[i];
            boolean matched = winFlashTicks > 0 && (dice[0] == i || dice[1] == i || dice[2] == i);
            boolean flashOn = matched && ((animTick / 4) % 2 == 0);

            int bg = flashOn ? 0xFFFFDD66 : (hover ? 0xFFFFF3C2 : (bet > 0 ? 0xFFFFE599 : 0xFFFCF3DC));
            g.fill(x, y, x + cellW, y + cellH, bg);
            g.renderOutline(x, y, cellW, cellH, matched ? 0xFFFF2222 : (bet > 0 ? 0xFFD92121 : 0xFFA67332));
            if (bet > 0 || matched) g.renderOutline(x + 1, y + 1, cellW - 2, cellH - 2, 0xFFF5B82E);

            int iconOffY = hover ? -2 : 0;
            g.blit(ICONS_TEX, x + 4, y + 3 + iconOffY, 42, 42, i * 64.0F, 0.0F, 64, 64, 384, 64);
            g.drawString(this.font, BauCuaBlockEntity.MASCOT_NAMES[i], x + 50, y + 10, 0xFF6B1414, false);
            g.drawString(this.font, "Cược: " + bet, x + 50, y + 26, bet > 0 ? 0xFFC41616 : 0xFF6E5C45, false);
        }

        super.render(g, mouseX, mouseY, partialTick);
        fx.render(g, this.font, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && rollAnimTicks <= 0) {
            int cx = this.width / 2;
            int panelW = 340;
            int panelH = 240;
            int gridLeft = cx - panelW / 2 + 12;
            int gridTop = (this.height - panelH) / 2 + 103;
            int cellW = 102;
            int cellH = 48;

            for (int i = 0; i < 6; i++) {
                int x = gridLeft + (i % 3) * (cellW + 5);
                int y = gridTop + (i / 3) * (cellH + 5);
                if (mouseX >= x && mouseX <= x + cellW && mouseY >= y && mouseY <= y + cellH) {
                    send(0, i);
                    String chip = state.currencyMode() == 0 ? "+10đ" : "+1";
                    fx.spawnPopup(chip, x + cellW / 2.0F, y + 14, 0xFFFFCC22, false);
                    fx.spawnSparks(x + cellW / 2.0F, y + cellH / 2.0F, 7, 0xFFFFDD33);
                    playUiSound(SoundEvents.UI_BUTTON_CLICK.get(), 1.35F);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
