package com.tetviet.client.screen;

import com.mojang.math.Axis;
import com.tetviet.TetVietMod;
import com.tetviet.minigame.xocdia.XocDiaBlockEntity;
import com.tetviet.network.ModNetwork;
import com.tetviet.network.XocDiaActionC2SPacket;
import com.tetviet.network.XocDiaStateS2CPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

/**
 * Fully animated Vietnamese Xóc Đĩa Bát Tràng GUI:
 * - Porcelain bowl slam -> vigorous shake with tilt -> smooth lift reveal
 * - 4 Red/White discs bounce-flip on reveal + winning doors flash gold + confetti!
 */
public class XocDiaScreen extends Screen {
    private static final ResourceLocation BOWL_TEX = new ResourceLocation(TetVietMod.MOD_ID, "textures/gui/bat_su.png");

    private XocDiaStateS2CPacket state;
    private int shakeTicks = 0;
    private int winFlashTicks = 0;
    private boolean pendingCelebrate = false;
    private int animTick = 0;
    private final TetGuiFx fx = new TetGuiFx();

    public XocDiaScreen(XocDiaStateS2CPacket initial) {
        super(Component.translatable("screen.tetviet.xoc_dia"));
        this.state = initial;
    }

    public BlockPos getTablePos() {
        return state.pos();
    }

    public void updateState(XocDiaStateS2CPacket newState) {
        XocDiaStateS2CPacket old = this.state;
        this.state = newState;
        if (newState.statusMessage().startsWith("Mở bát:") && !newState.statusMessage().equals(old.statusMessage())) {
            shakeTicks = 28;
            pendingCelebrate = true;
            if (this.width > 0) {
                fx.spawnRing(this.width / 2.0F, (this.height - 236) / 2.0F + 58, 30.0F, 0xFFFFDD55);
            }
        }
        if (this.minecraft != null) this.rebuildWidgets();
    }

    private void send(int action, int door) {
        ModNetwork.CHANNEL.sendToServer(new XocDiaActionC2SPacket(state.pos(), action, door));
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
        int panelH = 236;
        int left = cx - panelW / 2;
        int top = (this.height - panelH) / 2;
        int bottom = top + panelH;

        addRenderableWidget(Button.builder(Component.literal("X"), b -> onClose())
                .bounds(left + panelW - 22, top + 5, 18, 16).build());

        int btnY = bottom - 26;
        addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.xocdia.shake"), b -> {
            if (shakeTicks <= 0) send(4, 0);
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

        if (shakeTicks > 0) {
            if (shakeTicks >= 10 && shakeTicks <= 23 && shakeTicks % 3 == 0) {
                playUiSound(SoundEvents.DECORATED_POT_STEP, 1.2F + (shakeTicks % 3) * 0.15F);
                fx.spawnSparks(this.width / 2.0F, (this.height - 236) / 2.0F + 58, 4, 0xFFEAF4FF);
            }
            shakeTicks--;
            if (shakeTicks == 0 && pendingCelebrate) {
                pendingCelebrate = false;
                winFlashTicks = 40;
                int cx = this.width / 2;
                int dishY = (this.height - 236) / 2 + 58;
                fx.spawnRing(cx, dishY, 40.0F, 0xFFFFE555);
                if (state.statusMessage().contains("TRÚNG")) {
                    fx.spawnConfetti(cx, dishY, 56);
                    fx.spawnPopup("TRÚNG LỚN!", cx, dishY - 6, 0xFFFFEE44, true);
                }
            }
        }
    }

    private boolean isWinningDoor(int door) {
        if (winFlashTicks <= 0) return false;
        int reds = 0;
        for (int d : state.lastDiscs()) reds += d;
        int whites = 4 - reds;
        return switch (door) {
            case 0 -> reds % 2 == 0;
            case 1 -> reds % 2 == 1;
            case 2 -> reds == 4;
            case 3 -> whites == 4;
            case 4 -> reds == 3;
            case 5 -> whites == 3;
            default -> false;
        };
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        int cx = this.width / 2;
        int panelW = 340;
        int panelH = 236;
        int left = cx - panelW / 2;
        int top = (this.height - panelH) / 2;

        g.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, 0xFF4A0B0B);
        g.fill(left - 2, top - 2, left + panelW + 2, top + panelH + 2, 0xFFF5C832);
        g.fill(left, top, left + panelW, top + panelH, 0xFF841313);
        g.fill(left + 6, top + 24, left + panelW - 6, top + panelH - 32, 0xFF1A4B2E);
        g.renderOutline(left + 6, top + 24, panelW - 12, panelH - 56, 0xFFE5B53A);

        g.drawCenteredString(this.font, Component.translatable("screen.tetviet.xoc_dia"), cx, top + 8, 0xFFFFE566);

        String currText = switch (state.currencyMode()) {
            case 1 -> "Cược: Xu Tết (1/click)";
            case 2 -> "Cược: Ngọc Lục Bảo (1/click)";
            default -> "Điểm Vui: " + state.funPoints() + " (10/click)";
        };
        g.drawString(this.font, currText, left + 12, top + 29, 0xFFFFEE88, true);

        // Porcelain Saucer Dish holding 4 bouncy Red/White tokens
        int dishY = top + 36;
        g.fill(cx - 56, dishY, cx + 56, dishY + 46, 0xFFD9E3EE);
        g.fill(cx - 52, dishY + 3, cx + 52, dishY + 43, 0xFFF7FAFC);
        g.renderOutline(cx - 56, dishY, 112, 46, 0xFF335FA8);

        int[] discs = state.lastDiscs();
        int[][] offsets = {{-26, 8}, {10, 8}, {-26, 25}, {10, 25}};
        float discScale = (winFlashTicks > 32)
                ? 0.5F + TetGuiFx.easeOutBack((40 - winFlashTicks + partialTick) / 8.0F) * 0.5F : 1.0F;
        for (int i = 0; i < 4; i++) {
            int dx = cx + offsets[i][0];
            int dy = dishY + offsets[i][1];
            boolean isRed = (shakeTicks > 8 ? ((shakeTicks + i) % 2 == 0) : (discs[i] == 1));
            g.pose().pushPose();
            g.pose().translate(dx + 8, dy + 6.5F, 0);
            g.pose().scale(discScale, discScale, 1.0F);
            g.fill(-8, -6, 8, 7, isRed ? 0xFFD61E24 : 0xFFF0EFEA);
            g.renderOutline(-8, -6, 16, 13, isRed ? 0xFF7A0D10 : 0xFF8C8C94);
            g.fill(-5, -4, -1, -1, isRed ? 0xFFFF7A7A : 0xFFFFFFFF);
            g.pose().popPose();
        }

        // 3-phase Porcelain Bowl Slam -> Rotational Shake -> Lift Reveal!
        if (shakeTicks > 0) {
            float t = shakeTicks - partialTick;
            float bx = cx;
            float by = dishY + 23;
            float rot = 0.0F;
            float scale = 1.0F;

            if (t > 22) {
                float dropT = 1.0F - (t - 22) / 6.0F;
                by = TetGuiFx.lerp(dishY - 24, dishY + 23, TetGuiFx.easeOutCubic(dropT));
            } else if (t > 8) {
                bx += (float) Math.sin(t * 2.5) * 12.0F;
                by += (float) Math.abs(Math.cos(t * 2.5)) * -5.0F;
                rot = (float) Math.sin(t * 2.5) * 13.0F;
            } else {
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
        g.fill(left + 10, top + 86, left + panelW - 10, top + 99, 0xD84E0D0D);
        g.renderOutline(left + 10, top + 86, panelW - 20, 13, 0xFFE5B53A);
        String msg = shakeTicks > 0 ? "Đang xóc đĩa Bát Tràng..." : state.statusMessage();
        g.drawCenteredString(this.font, msg, cx, top + 89, 0xFFFFEE77);

        int topRowY = top + 104;
        for (int i = 0; i < 2; i++) {
            drawDoor(g, i, left + 12 + i * 160, topRowY, 154, 38, mouseX, mouseY);
        }

        int botRowY = top + 148;
        for (int i = 0; i < 4; i++) {
            drawDoor(g, 2 + i, left + 12 + i * 80, botRowY, 76, 48, mouseX, mouseY);
        }

        super.render(g, mouseX, mouseY, partialTick);
        fx.render(g, this.font, partialTick);
    }

    private void drawDoor(GuiGraphics g, int door, int x, int y, int w, int h, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
        int bet = state.bets()[door];
        boolean win = isWinningDoor(door);
        boolean flash = win && ((animTick / 4) % 2 == 0);

        int bg = flash ? 0xFFC47A14 : (hover ? 0xFF9C2525 : (bet > 0 ? 0xFF8C1D1D : 0xFF143C24));
        g.fill(x, y, x + w, y + h, bg);
        g.renderOutline(x, y, w, h, win ? 0xFFFFF566 : (bet > 0 ? 0xFFFFD84D : 0xFF9CC2A6));
        if (win) g.renderOutline(x + 1, y + 1, w - 2, h - 2, 0xFFFFDD33);

        if (door < 2) {
            g.drawCenteredString(this.font, XocDiaBlockEntity.DOOR_NAMES[door], x + w / 2, y + 7, 0xFFFFE566);
            g.drawCenteredString(this.font, "Cược: " + bet, x + w / 2, y + 22, bet > 0 ? 0xFFFFFFFF : 0xFFBBCCBB);
        } else {
            String shortTitle = switch (door) {
                case 2 -> "4 Đỏ (x10)";
                case 3 -> "4 Trắng (x10)";
                case 4 -> "3Đ 1T (x4)";
                default -> "3T 1Đ (x4)";
            };
            g.drawCenteredString(this.font, shortTitle, x + w / 2, y + 6, 0xFFFFE066);
            int reds = switch (door) { case 2 -> 4; case 3 -> 0; case 4 -> 3; default -> 1; };
            for (int k = 0; k < 4; k++) {
                int dx = x + w / 2 - 22 + k * 12;
                int dy = y + 20;
                g.fill(dx, dy, dx + 8, dy + 8, k < reds ? 0xFFE6262E : 0xFFF5F5F0);
                g.renderOutline(dx, dy, 8, 8, 0xFF2A2A2A);
            }
            g.drawCenteredString(this.font, "Cược: " + bet, x + w / 2, y + 34, bet > 0 ? 0xFFFFFFFF : 0xFFBBCCBB);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && shakeTicks <= 0) {
            int cx = this.width / 2;
            int panelW = 340;
            int panelH = 236;
            int left = cx - panelW / 2;
            int top = (this.height - panelH) / 2;
            String chip = state.currencyMode() == 0 ? "+10đ" : "+1";

            for (int i = 0; i < 2; i++) {
                int x = left + 12 + i * 160;
                int y = top + 104;
                if (mouseX >= x && mouseX <= x + 154 && mouseY >= y && mouseY <= y + 38) {
                    send(0, i);
                    fx.spawnPopup(chip, x + 77, y + 12, 0xFFFFDD33, false);
                    fx.spawnSparks(x + 77, y + 19, 7, 0xFFFFDD33);
                    playUiSound(SoundEvents.UI_BUTTON_CLICK.get(), 1.35F);
                    return true;
                }
            }
            for (int i = 0; i < 4; i++) {
                int x = left + 12 + i * 80;
                int y = top + 148;
                if (mouseX >= x && mouseX <= x + 76 && mouseY >= y && mouseY <= y + 48) {
                    send(0, 2 + i);
                    fx.spawnPopup(chip, x + 38, y + 14, 0xFFFFDD33, false);
                    fx.spawnSparks(x + 38, y + 24, 7, 0xFFFFDD33);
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
