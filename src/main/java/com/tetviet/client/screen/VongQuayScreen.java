package com.tetviet.client.screen;

import com.mojang.math.Axis;
import com.tetviet.TetVietMod;
import com.tetviet.minigame.vongquay.VongQuayBlockEntity;
import com.tetviet.network.ModNetwork;
import com.tetviet.network.VongQuayActionC2SPacket;
import com.tetviet.network.VongQuayStateS2CPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

/**
 * Animated Vòng Quay Khai Xuân:
 * - Smooth cubic-eased wheel spin with physically deflecting golden pointer & progressive tick clicks
 * - 16 chasing festive rim bulbs + confetti burst & popup on stop!
 */
public class VongQuayScreen extends Screen {
    private static final ResourceLocation WHEEL_TEX = new ResourceLocation(TetVietMod.MOD_ID, "textures/gui/vong_quay.png");

    private VongQuayStateS2CPacket state;
    private int spinTicks = 0;
    private static final int SPIN_DURATION = 52;
    private float startAngle = 0.0F;
    private float targetAngle = 0.0F;
    private int lastSpokeIndex = -1;
    private float pointerDeflect = 0.0F;
    private boolean pendingWinCelebrate = false;
    private int animTick = 0;
    private final TetGuiFx fx = new TetGuiFx();

    public VongQuayScreen(VongQuayStateS2CPacket initial) {
        super(Component.translatable("screen.tetviet.vong_quay"));
        this.state = initial;
    }

    public BlockPos getTablePos() {
        return state.pos();
    }

    public void updateState(VongQuayStateS2CPacket newState) {
        this.state = newState;
        if (newState.animateSpin()) {
            this.startAngle = this.targetAngle % 360.0F;
            this.targetAngle = 1440.0F + newState.targetSlice() * 45.0F + 22.5F;
            this.spinTicks = SPIN_DURATION;
            this.lastSpokeIndex = -1;
            this.pendingWinCelebrate = true;
        }
        if (this.minecraft != null) this.rebuildWidgets();
    }

    private void send(int action) {
        ModNetwork.CHANNEL.sendToServer(new VongQuayActionC2SPacket(state.pos(), action));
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
        int panelH = 224;
        int left = cx - panelW / 2;
        int top = (this.height - panelH) / 2;
        int bottom = top + panelH;

        addRenderableWidget(Button.builder(Component.literal("X"), b -> onClose())
                .bounds(left + panelW - 22, top + 5, 18, 16).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.vongquay.spin"), b -> {
            if (spinTicks <= 0) send(0);
        }).bounds(left + 16, bottom - 28, 146, 20).build());

        Component modeBtn = Component.translatable(state.freeMode() ? "gui.tetviet.vongquay.mode_free" : "gui.tetviet.vongquay.mode_xu");
        addRenderableWidget(Button.builder(modeBtn, b -> send(1))
                .bounds(left + 170, bottom - 28, 154, 20).build());
    }

    private float computeAngle(float partialTick) {
        float progress = spinTicks > 0 ? 1.0F - ((spinTicks - partialTick) / (float) SPIN_DURATION) : 1.0F;
        progress = Math.max(0.0F, Math.min(1.0F, progress));
        float eased = 1.0F - (float) Math.pow(1.0 - progress, 3.0);
        return startAngle + (targetAngle - startAngle) * eased;
    }

    @Override
    public void tick() {
        super.tick();
        animTick++;
        fx.tick();
        pointerDeflect *= 0.65F;

        if (spinTicks > 0) {
            float curAngle = computeAngle(0.0F);
            int spoke = (int) (curAngle / 45.0F);
            if (spoke != lastSpokeIndex) {
                lastSpokeIndex = spoke;
                pointerDeflect = -26.0F;
                playUiSound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.35F);
            }
            spinTicks--;
            if (spinTicks == 0 && pendingWinCelebrate) {
                pendingWinCelebrate = false;
                int left = this.width / 2 - 170;
                int top = (this.height - 224) / 2;
                int wheelCx = left + 88;
                int wheelCy = top + 116;
                int slice = state.targetSlice();
                fx.spawnRing(wheelCx, wheelCy, 64.0F, 0xFFFFE555);
                if (slice != 7) {
                    int burst = (slice == 0 || slice == 4) ? 72 : 38;
                    fx.spawnConfetti(wheelCx, wheelCy, burst);
                    fx.spawnPopup(VongQuayBlockEntity.SLICE_LABELS[slice], wheelCx + 40, wheelCy - 20, 0xFFFFEE44, true);
                    playUiSound(SoundEvents.PLAYER_LEVELUP, 1.25F);
                } else {
                    fx.spawnPopup("CHÚC BÌNH AN!", wheelCx + 30, wheelCy - 18, 0xFFFFCC88, false);
                }
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        int cx = this.width / 2;
        int panelW = 340;
        int panelH = 224;
        int left = cx - panelW / 2;
        int top = (this.height - panelH) / 2;

        g.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, 0xFF4F0B0B);
        g.fill(left - 2, top - 2, left + panelW + 2, top + panelH + 2, 0xFFF5C832);
        g.fill(left, top, left + panelW, top + panelH, 0xFF8C1414);
        g.fill(left + 6, top + 24, left + panelW - 6, top + panelH - 34, 0xFF3E0A0A);
        g.renderOutline(left + 6, top + 24, panelW - 12, panelH - 58, 0xFFE5B53A);

        g.drawCenteredString(this.font, Component.translatable("screen.tetviet.vong_quay"), cx, top + 8, 0xFFFFE566);

        g.fill(left + 10, top + 28, left + panelW - 10, top + 41, 0xCC6E1212);
        String displayMsg = spinTicks > 0 ? "Đang quay Vòng Quay Khai Xuân..." : state.statusMessage();
        g.drawCenteredString(this.font, displayMsg, cx, top + 31, 0xFFFFEE77);

        // Rotating 128x128 Wheel
        int wheelCx = left + 88;
        int wheelCy = top + 116;
        float angle = computeAngle(partialTick);

        // 16 Chasing Festive Bulbs around wheel perimeter!
        int bulbSpeed = spinTicks > 0 ? 2 : 6;
        int activeBulb = (animTick / bulbSpeed) % 16;
        for (int b = 0; b < 16; b++) {
            double rad = (Math.PI * 2.0 * b) / 16.0;
            int bx = wheelCx + (int) Math.round(Math.cos(rad) * 61.0);
            int by = wheelCy + (int) Math.round(Math.sin(rad) * 61.0);
            boolean lit = (b == activeBulb || b == (activeBulb + 8) % 16 || (b % 2 == (animTick / (bulbSpeed * 2)) % 2));
            int col = lit ? 0xFFFFF066 : 0xFF9E5A14;
            g.fill(bx - 2, by - 2, bx + 2, by + 2, col);
        }

        g.pose().pushPose();
        g.pose().translate(wheelCx, wheelCy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(angle));
        g.blit(WHEEL_TEX, -58, -58, 116, 116, 0.0F, 0.0F, 128, 128, 128, 128);
        g.pose().popPose();

        // Physically Deflecting Golden Pointer Arrow at top of wheel!
        g.pose().pushPose();
        g.pose().translate(wheelCx, wheelCy - 62, 50);
        g.pose().mulPose(Axis.ZP.rotationDegrees(pointerDeflect));
        g.fill(-5, -4, 5, 5, 0xFFFFDD33);
        g.fill(-3, 5, 3, 10, 0xFFFF3333);
        g.fill(-1, 10, 1, 13, 0xFFFFEE88);
        g.pose().popPose();

        // Right-side 8-Slice Prize Legend (pulses when won!)
        int legX = left + 168;
        int legY = top + 48;
        g.drawString(this.font, "BẢNG LỘC KHAI XUÂN:", legX, legY, 0xFFFFDF55, true);
        for (int i = 0; i < 8; i++) {
            int rowY = legY + 14 + i * 15;
            boolean won = (spinTicks == 0 && i == state.targetSlice());
            boolean pulse = won && ((animTick / 4) % 2 == 0);
            int bg = pulse ? 0xFFD98B14 : (won ? 0xFFAA6F14 : (i % 2 == 0 ? 0xFF5A1212 : 0xFF470D0D));
            g.fill(legX - 2, rowY - 1, legX + 158, rowY + 12, bg);
            if (won) g.renderOutline(legX - 2, rowY - 1, 160, 13, 0xFFFFF577);
            int dotCol = (i % 2 == 0) ? 0xFFE62626 : 0xFFFFC826;
            g.fill(legX + 2, rowY + 2, legX + 8, rowY + 8, dotCol);
            g.drawString(this.font, VongQuayBlockEntity.SLICE_LABELS[i], legX + 13, rowY + 1, won ? 0xFFFFFFFF : 0xFFFAE6B8, false);
        }

        super.render(g, mouseX, mouseY, partialTick);
        fx.render(g, this.font, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
