package com.tetviet.client.screen;

import com.tetviet.TetVietMod;
import com.tetviet.minigame.xiangqi.XiangqiEngine;
import com.tetviet.network.ModNetwork;
import com.tetviet.network.XiangqiActionC2SPacket;
import com.tetviet.network.XiangqiStateS2CPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/**
 * Fully animated Traditional Vietnamese Cờ Tướng (9x10 Xiangqi) GUI:
 * - Authentic wooden grid with Palace X-diagonals & "SỞ HÀ — HÁN GIỚI" river
 * - 14 4x-supersampled carved boxwood tokens with Ming/Song calligraphy + Vietnamese piece inspector
 * - Smooth gliding move animation, legal move dots/capture rings, CHIẾU TƯỚNG alarm & victory confetti!
 */
public class XiangqiScreen extends Screen {
    private static final ResourceLocation PIECES_TEX = new ResourceLocation(TetVietMod.MOD_ID, "textures/gui/xiangqi_pieces.png");
    private static final int STEP = 19; // Grid intersection spacing (8*19=152 wide, 9*19=171 tall)
    private static final int PIECE_SZ = 18;

    private XiangqiStateS2CPacket state;
    private int selR = -1, selC = -1;
    private final List<int[]> legalMoves = new ArrayList<>();

    private boolean animatingMove = false;
    private int animAge = 0;
    private static final int ANIM_DUR = 9;
    private int animFromR, animFromC, animToR, animToC, animPiece, animCaptured;

    private int tickCount = 0;
    private final TetGuiFx fx = new TetGuiFx();

    public XiangqiScreen(XiangqiStateS2CPacket initial) {
        super(Component.translatable("screen.tetviet.xiangqi"));
        this.state = initial;
    }

    public BlockPos getTablePos() {
        return state.pos();
    }

    private boolean isFlipped() {
        return state.mySeat() == 1;
    }

    private int gridOriginX() { return this.width / 2 - 118; }
    private int gridOriginY() { return (this.height - 244) / 2 + 52; }

    private int ix(int col) {
        int dc = isFlipped() ? (8 - col) : col;
        return gridOriginX() + dc * STEP;
    }

    private int iy(int row) {
        int dr = isFlipped() ? (9 - row) : row;
        return gridOriginY() + dr * STEP;
    }

    public void updateState(XiangqiStateS2CPacket newState) {
        XiangqiStateS2CPacket old = this.state;
        this.state = newState;
        selR = selC = -1;
        legalMoves.clear();

        if (newState.lastFromR() >= 0 && !newState.statusMessage().equals(old.statusMessage()) && this.width > 0) {
            animatingMove = true;
            animAge = 0;
            animFromR = newState.lastFromR();
            animFromC = newState.lastFromC();
            animToR = newState.lastToR();
            animToC = newState.lastToC();
            animPiece = newState.lastMovedPiece();
            animCaptured = newState.lastCapturedPiece();
        }
        if (this.minecraft != null) this.rebuildWidgets();
    }

    private void send(int action, int fr, int fc, int tr, int tc) {
        ModNetwork.CHANNEL.sendToServer(new XiangqiActionC2SPacket(state.pos(), action, fr, fc, tr, tc));
    }

    private void playUiSound(net.minecraft.sounds.SoundEvent s, float pitch) {
        if (this.minecraft != null) this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch));
    }

    private XiangqiEngine buildClientReplica() {
        XiangqiEngine e = new XiangqiEngine();
        for (int r = 0; r < 10; r++) for (int c = 0; c < 9; c++) e.board[r][c] = state.board()[r * 9 + c];
        e.currentTurn = state.currentTurn();
        e.finished = state.finished();
        return e;
    }

    @Override
    protected void init() {
        super.init();
        int cx = this.width / 2;
        int panelW = 344;
        int panelH = 244;
        int left = cx - panelW / 2;
        int top = (this.height - panelH) / 2;

        addRenderableWidget(Button.builder(Component.literal("X"), b -> onClose())
                .bounds(left + panelW - 22, top + 5, 18, 16).build());

        int sideX = gridOriginX() + 8 * STEP + 22;
        int sideW = left + panelW - sideX - 10;

        Component modeBtn = Component.translatable(state.vsBot() ? "gui.tetviet.oanquan.mode_bot" : "gui.tetviet.oanquan.mode_pvp");
        addRenderableWidget(Button.builder(modeBtn, b -> {
            selR = selC = -1; legalMoves.clear(); animatingMove = false;
            send(2, 0, 0, 0, 0);
        }).bounds(sideX, top + 174, sideW, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.oanquan.reset"), b -> {
            selR = selC = -1; legalMoves.clear(); animatingMove = false;
            send(1, 0, 0, 0, 0);
        }).bounds(sideX, top + 200, sideW, 20).build());
    }

    @Override
    public void tick() {
        super.tick();
        tickCount++;
        fx.tick();

        if (animatingMove) {
            animAge++;
            if (animAge >= ANIM_DUR) {
                animatingMove = false;
                float lx = ix(animToC);
                float ly = iy(animToR);
                fx.spawnRing(lx, ly, 16.0F, animCaptured != 0 ? 0xFFFF3333 : 0xFFFFDD55);
                if (animCaptured != 0) {
                    fx.spawnSparks(lx, ly, 16, 0xFFFF5522);
                    fx.spawnPopup("ĂN " + XiangqiEngine.pieceNameVi(animCaptured).toUpperCase() + "!", lx, ly - 12, 0xFFFFBB44, false);
                    playUiSound(SoundEvents.WOOD_BREAK, 1.15F);
                } else {
                    playUiSound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.05F);
                }
                if (state.finished()) {
                    fx.spawnConfetti(gridOriginX() + 4 * STEP, gridOriginY() + 4.5F * STEP, 68);
                    fx.spawnPopup("CHIẾU BÍ!!", gridOriginX() + 4 * STEP, gridOriginY() + 4.5F * STEP, 0xFFFFE555, true);
                } else if (state.inCheck()) {
                    fx.spawnPopup("CHIẾU TƯỚNG!!", gridOriginX() + 4 * STEP, gridOriginY() + 4.5F * STEP, 0xFFFF3333, true);
                    playUiSound(SoundEvents.NOTE_BLOCK_BELL.get(), 1.15F);
                }
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        int cx = this.width / 2;
        int panelW = 344;
        int panelH = 244;
        int left = cx - panelW / 2;
        int top = (this.height - panelH) / 2;

        // Carved Crimson-Mahogany & Gold Frame
        g.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, 0xFF3A120A);
        g.fill(left - 2, top - 2, left + panelW + 2, top + panelH + 2, 0xFFE8BA38);
        g.fill(left, top, left + panelW, top + panelH, 0xFF6B1E14);
        g.fill(left + 6, top + 24, left + panelW - 6, top + panelH - 8, 0xFF47150E);
        g.renderOutline(left + 6, top + 24, panelW - 12, panelH - 32, 0xFFD9A630);

        g.drawCenteredString(this.font, Component.translatable("screen.tetviet.xiangqi"), cx, top + 8, 0xFFFFE566);

        // Status banner
        g.fill(left + 10, top + 27, left + panelW - 10, top + 39, 0xCC7A1414);
        g.drawCenteredString(this.font, state.statusMessage(), cx, top + 29, 0xFFFFEE77);

        // Warm Honey-Bamboo Xiangqi Board Surface
        int ox = gridOriginX();
        int oy = gridOriginY();
        int bw = 8 * STEP;
        int bh = 9 * STEP;
        g.fill(ox - 12, oy - 11, ox + bw + 12, oy + bh + 11, 0xFFD9A630);
        g.fill(ox - 10, oy - 9, ox + bw + 10, oy + bh + 9, 0xFFEAC782);
        g.renderOutline(ox - 2, oy - 2, bw + 5, bh + 5, 0xFF7A3818);

        int lineCol = 0xFF6E3216;
        // 10 Horizontal grid lines
        for (int r = 0; r < 10; r++) {
            int y = oy + r * STEP;
            g.fill(ox, y, ox + bw + 1, y + 1, lineCol);
        }
        // 9 Vertical grid lines (outer two full, inner 7 broken at the River between row 4 & 5!)
        for (int c = 0; c < 9; c++) {
            int x = ox + c * STEP;
            if (c == 0 || c == 8) {
                g.fill(x, oy, x + 1, oy + bh + 1, lineCol);
            } else {
                g.fill(x, oy, x + 1, oy + 4 * STEP + 1, lineCol);
                g.fill(x, oy + 5 * STEP, x + 1, oy + bh + 1, lineCol);
            }
        }
        // River Calligraphy Banner ("SỞ HÀ   —   HÁN GIỚI")
        int riverY = oy + 4 * STEP + 5;
        g.drawCenteredString(this.font, "SỞ HÀ     —     HÁN GIỚI", ox + bw / 2, riverY, 0xFF8C3A16);

        // Both Palace 3x3 X-diagonals (cols 3..5, rows 0..2 and rows 7..9)
        drawDiagLine(g, ox + 3 * STEP, oy, ox + 5 * STEP, oy + 2 * STEP, lineCol);
        drawDiagLine(g, ox + 5 * STEP, oy, ox + 3 * STEP, oy + 2 * STEP, lineCol);
        drawDiagLine(g, ox + 3 * STEP, oy + 7 * STEP, ox + 5 * STEP, oy + 9 * STEP, lineCol);
        drawDiagLine(g, ox + 5 * STEP, oy + 7 * STEP, ox + 3 * STEP, oy + 9 * STEP, lineCol);

        // Last-move source/target warm markers
        if (state.lastFromR() >= 0) {
            int fx0 = ix(state.lastFromC()), fy0 = iy(state.lastFromR());
            g.renderOutline(fx0 - 9, fy0 - 9, 18, 18, 0xCCFFAA22);
            int tx0 = ix(state.lastToC()), ty0 = iy(state.lastToR());
            g.renderOutline(tx0 - 9, ty0 - 9, 18, 18, 0xFFFFDD33);
        }

        // Draw all 90 intersections & tokens
        int hoveredPiece = 0;
        for (int r = 0; r < 10; r++) {
            for (int c = 0; c < 9; c++) {
                int px = ix(c);
                int py = iy(r);
                int p = state.board()[r * 9 + c];

                if (Math.abs(mouseX - px) <= 9 && Math.abs(mouseY - py) <= 9) {
                    g.renderOutline(px - 9, py - 9, 18, 18, 0xAAFFFFFF);
                    if (p != 0) hoveredPiece = p;
                }

                // Threatened General pulsing crimson aura!
                if (state.inCheck() && Math.abs(p) == XiangqiEngine.GENERAL && XiangqiEngine.sideOf(p) == state.currentTurn()) {
                    int aura = ((tickCount / 4) % 2 == 0) ? 0xFFE62020 : 0xFF991414;
                    g.fill(px - 10, py - 10, px + 10, py + 10, aura);
                }

                // Selected ring
                if (r == selR && c == selC) {
                    int glow = ((tickCount / 4) % 2 == 0) ? 0xFFFFF566 : 0xFFFFB822;
                    g.fill(px - 10, py - 10, px + 10, py + 10, 0x55FFDD33);
                    g.renderOutline(px - 10, py - 10, 20, 20, glow);
                }

                if (p != 0 && !(animatingMove && r == animToR && c == animToC)) {
                    drawPiece(g, p, px, py);
                }
            }
        }

        // Legal move indicators (emerald dots / pulsing crimson capture rings)
        for (int[] mv : legalMoves) {
            int tx = ix(mv[3]);
            int ty = iy(mv[2]);
            boolean isCap = state.board()[mv[2] * 9 + mv[3]] != 0;
            if (isCap) {
                int col = ((tickCount / 4) % 2 == 0) ? 0xFFFF2A2A : 0xFFFFDD33;
                g.renderOutline(tx - 10, ty - 10, 20, 20, col);
                g.renderOutline(tx - 9, ty - 9, 18, 18, col);
            } else {
                g.fill(tx - 3, ty - 3, tx + 3, ty + 3, 0xDD2BE055);
                g.renderOutline(tx - 3, ty - 3, 6, 6, 0xFF146B28);
            }
        }

        // Gliding Moving Token!
        if (animatingMove && animPiece != 0) {
            float t = Math.min(1.0F, (animAge + partialTick) / (float) ANIM_DUR);
            float e = TetGuiFx.easeOutCubic(t);
            float gx = TetGuiFx.lerp(ix(animFromC), ix(animToC), e);
            float baseY = TetGuiFx.lerp(iy(animFromR), iy(animToR), e);
            float arc = (float) Math.sin(t * Math.PI) * -10.0F;
            g.fill((int) gx - 7, (int) baseY + 4, (int) gx + 7, (int) baseY + 9, 0x66000000);
            drawPiece(g, animPiece, Math.round(gx), Math.round(baseY + arc));
        }

        // Right-side info panel
        int sideX = ox + bw + 22;
        int sideW = left + panelW - sideX - 10;
        g.fill(sideX - 2, oy - 9, sideX + sideW + 2, oy + 114, 0xFF541910);
        g.renderOutline(sideX - 2, oy - 9, sideW + 4, 123, 0xFFD9A630);

        boolean blackTurn = !state.finished() && state.currentTurn() == 1;
        boolean redTurn = !state.finished() && state.currentTurn() == 0;
        g.drawString(this.font, "ĐEN: " + trim(state.blackName(), 10), sideX + 3, oy - 3, blackTurn ? 0xFFFFDF55 : 0xFFCCCCCC, true);
        if (blackTurn) g.drawString(this.font, "▶ Đang đi...", sideX + 3, oy + 8, 0xFF88FF99, false);

        g.fill(sideX + 2, oy + 23, sideX + sideW - 2, oy + 24, 0x88E5B53A);

        g.drawString(this.font, "ĐỎ: " + trim(state.redName(), 11), sideX + 3, oy + 30, redTurn ? 0xFFFF6666 : 0xFFFFBBBB, true);
        if (redTurn) g.drawString(this.font, "▶ Đang đi...", sideX + 3, oy + 41, 0xFF88FF99, false);

        g.fill(sideX + 2, oy + 57, sideX + sideW - 2, oy + 58, 0x88E5B53A);

        int infoP = (selR >= 0 && state.board()[selR * 9 + selC] != 0) ? state.board()[selR * 9 + selC] : hoveredPiece;
        if (infoP != 0) {
            g.drawString(this.font, "Quân đang chỉ:", sideX + 3, oy + 65, 0xFFEEDDC0, false);
            g.drawString(this.font, XiangqiEngine.pieceNameVi(infoP), sideX + 3, oy + 78, infoP > 0 ? 0xFFFF7766 : 0xFFCCEEFF, true);
            // Preview zoomed carved token!
            int pCol = Math.abs(infoP) - 1;
            int pRow = infoP > 0 ? 0 : 1;
            g.blit(PIECES_TEX, sideX + sideW / 2 - 12, oy + 90, 22, 22, pCol * 64.0F, pRow * 64.0F, 64, 64, 448, 128);
        } else {
            g.drawString(this.font, "Thắng: +5 Xu Tết!", sideX + 3, oy + 68, 0xFFFFDD55, false);
            g.drawString(this.font, "Đưa chuột vào quân", sideX + 3, oy + 83, 0xFFCCBB99, false);
            g.drawString(this.font, "để xem tên Việt!", sideX + 3, oy + 95, 0xFFCCBB99, false);
        }

        super.render(g, mouseX, mouseY, partialTick);
        fx.render(g, this.font, partialTick);
    }

    private void drawPiece(GuiGraphics g, int piece, int cx, int cy) {
        int col = Math.abs(piece) - 1; // 0..6 = General..Soldier
        int row = piece > 0 ? 0 : 1;   // 0=Red, 1=Black
        g.blit(PIECES_TEX, cx - PIECE_SZ / 2, cy - PIECE_SZ / 2, PIECE_SZ, PIECE_SZ, col * 64.0F, row * 64.0F, 64, 64, 448, 128);
    }

    private static void drawDiagLine(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            int x = x0 + (x1 - x0) * i / steps;
            int y = y0 + (y1 - y0) * i / steps;
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    private static String trim(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && !state.finished() && !animatingMove && state.currentTurn() == state.mySeat()) {
            int ox = gridOriginX();
            int oy = gridOriginY();
            int dc = (int) Math.round((mouseX - ox) / STEP);
            int dr = (int) Math.round((mouseY - oy) / STEP);
            if (dc >= 0 && dc < 9 && dr >= 0 && dr < 10
                    && Math.abs(mouseX - (ox + dc * STEP)) <= 9 && Math.abs(mouseY - (oy + dr * STEP)) <= 9) {
                int c = isFlipped() ? (8 - dc) : dc;
                int r = isFlipped() ? (9 - dr) : dr;

                if (selR >= 0) {
                    for (int[] mv : legalMoves) {
                        if (mv[2] == r && mv[3] == c) {
                            send(0, selR, selC, r, c);
                            selR = selC = -1;
                            legalMoves.clear();
                            return true;
                        }
                    }
                }

                int p = state.board()[r * 9 + c];
                if (p != 0 && XiangqiEngine.sideOf(p) == state.mySeat()) {
                    selR = r; selC = c;
                    legalMoves.clear();
                    legalMoves.addAll(buildClientReplica().getLegalMovesForSquare(r, c));
                    playUiSound(SoundEvents.UI_BUTTON_CLICK.get(), 1.3F);
                    fx.spawnSparks(ix(c), iy(r), 5, 0xFFFFEE55);
                    return true;
                } else {
                    selR = selC = -1;
                    legalMoves.clear();
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        send(3, 0, 0, 0, 0);
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
