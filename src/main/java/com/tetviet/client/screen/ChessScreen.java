package com.tetviet.client.screen;

import com.tetviet.TetVietMod;
import com.tetviet.minigame.chess.ChessEngine;
import com.tetviet.network.ChessActionC2SPacket;
import com.tetviet.network.ChessStateS2CPacket;
import com.tetviet.network.ModNetwork;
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
 * Fully animated Vietnamese Carved Rosewood Chess GUI (8x8):
 * - Smooth arc gliding piece animation on player & AI Bot moves
 * - Legal move emerald dots + pulsing crimson capture rings
 * - Check alarm flashing on threatened King + Promotion / Checkmate confetti & popups!
 */
public class ChessScreen extends Screen {
    private static final ResourceLocation PIECES_TEX = new ResourceLocation(TetVietMod.MOD_ID, "textures/gui/chess_pieces.png");
    private static final int CELL = 21;

    private ChessStateS2CPacket state;
    private int selR = -1, selC = -1;
    private final List<int[]> legalMoves = new ArrayList<>();

    // Glide animation state
    private boolean animatingMove = false;
    private int animAge = 0;
    private static final int ANIM_DUR = 9;
    private int animFromR, animFromC, animToR, animToC, animPiece, animCaptured;
    private boolean animPromo;

    private int tickCount = 0;
    private final TetGuiFx fx = new TetGuiFx();

    public ChessScreen(ChessStateS2CPacket initial) {
        super(Component.translatable("screen.tetviet.chess"));
        this.state = initial;
    }

    public BlockPos getTablePos() {
        return state.pos();
    }

    private boolean isFlipped() {
        return state.mySeat() == 1;
    }

    private int boardLeft() { return this.width / 2 - (CELL * 8) / 2 - 42; }
    private int boardTop() { return (this.height - 236) / 2 + 46; }

    private int screenX(int col) {
        int dc = isFlipped() ? (7 - col) : col;
        return boardLeft() + dc * CELL;
    }

    private int screenY(int row) {
        int dr = isFlipped() ? (7 - row) : row;
        return boardTop() + dr * CELL;
    }

    public void updateState(ChessStateS2CPacket newState) {
        ChessStateS2CPacket old = this.state;
        this.state = newState;
        selR = -1; selC = -1;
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
            animPromo = newState.lastWasPromotion();
        }

        if (this.minecraft != null) this.rebuildWidgets();
    }

    private void send(int action, int fr, int fc, int tr, int tc) {
        ModNetwork.CHANNEL.sendToServer(new ChessActionC2SPacket(state.pos(), action, fr, fc, tr, tc));
    }

    private void playUiSound(net.minecraft.sounds.SoundEvent s, float pitch) {
        if (this.minecraft != null) this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch));
    }

    private ChessEngine buildClientReplica() {
        ChessEngine e = new ChessEngine();
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) e.board[r][c] = state.board()[r * 8 + c];
        e.currentTurn = state.currentTurn();
        e.castleRights[0] = (state.castleMask() & 1) != 0;
        e.castleRights[1] = (state.castleMask() & 2) != 0;
        e.castleRights[2] = (state.castleMask() & 4) != 0;
        e.castleRights[3] = (state.castleMask() & 8) != 0;
        e.epRow = state.epRow();
        e.epCol = state.epCol();
        e.finished = state.finished();
        return e;
    }

    @Override
    protected void init() {
        super.init();
        int cx = this.width / 2;
        int panelW = 340;
        int panelH = 236;
        int left = cx - panelW / 2;
        int top = (this.height - panelH) / 2;

        addRenderableWidget(Button.builder(Component.literal("X"), b -> onClose())
                .bounds(left + panelW - 22, top + 5, 18, 16).build());

        int sideX = boardLeft() + CELL * 8 + 12;
        int sideW = left + panelW - sideX - 10;

        Component modeBtn = Component.translatable(state.vsBot() ? "gui.tetviet.oanquan.mode_bot" : "gui.tetviet.oanquan.mode_pvp");
        addRenderableWidget(Button.builder(modeBtn, b -> {
            selR = selC = -1; legalMoves.clear(); animatingMove = false;
            send(2, 0, 0, 0, 0);
        }).bounds(sideX, top + 162, sideW, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.tetviet.oanquan.reset"), b -> {
            selR = selC = -1; legalMoves.clear(); animatingMove = false;
            send(1, 0, 0, 0, 0);
        }).bounds(sideX, top + 188, sideW, 20).build());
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
                float lx = screenX(animToC) + CELL / 2.0F;
                float ly = screenY(animToR) + CELL / 2.0F;
                fx.spawnRing(lx, ly, 16.0F, animCaptured != 0 ? 0xFFFF4444 : 0xFFFFDD55);
                if (animCaptured != 0) {
                    fx.spawnSparks(lx, ly, 16, 0xFFFF5533);
                    fx.spawnPopup("ĂN QUÂN!", lx, ly - 10, 0xFFFFAA44, false);
                    playUiSound(SoundEvents.WOOD_BREAK, 1.2F);
                } else {
                    playUiSound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.1F);
                }
                if (animPromo) {
                    fx.spawnSparks(lx, ly, 22, 0xFFFFEE44);
                    fx.spawnPopup("PHONG HẬU!", lx, ly - 14, 0xFFFFEE44, true);
                }
                if (state.finished()) {
                    fx.spawnConfetti(boardLeft() + CELL * 4.0F, boardTop() + CELL * 4.0F, 64);
                    fx.spawnPopup(state.winner() == 2 ? "HÒA CỜ!" : "CHIẾU BÍ!!", boardLeft() + CELL * 4.0F, boardTop() + CELL * 4.0F, 0xFFFFE555, true);
                } else if (state.inCheck()) {
                    fx.spawnPopup("CHIẾU VUA!", boardLeft() + CELL * 4.0F, boardTop() + CELL * 4.0F, 0xFFFF3333, true);
                    playUiSound(SoundEvents.NOTE_BLOCK_BELL.get(), 1.2F);
                }
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        int cx = this.width / 2;
        int panelW = 340;
        int panelH = 236;
        int left = cx - panelW / 2;
        int top = (this.height - panelH) / 2;

        // Carved Mahogany & Gold Frame
        g.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, 0xFF33140A);
        g.fill(left - 2, top - 2, left + panelW + 2, top + panelH + 2, 0xFFE8BA38);
        g.fill(left, top, left + panelW, top + panelH, 0xFF5A2414);
        g.fill(left + 6, top + 24, left + panelW - 6, top + panelH - 8, 0xFF3E180D);
        g.renderOutline(left + 6, top + 24, panelW - 12, panelH - 32, 0xFFD9A630);

        g.drawCenteredString(this.font, Component.translatable("screen.tetviet.chess"), cx, top + 8, 0xFFFFE566);

        // Status bar
        g.fill(left + 10, top + 28, left + panelW - 10, top + 41, 0xCC701414);
        g.drawCenteredString(this.font, state.statusMessage(), cx, top + 31, 0xFFFFEE77);

        // Board outer gold rim
        int bx = boardLeft();
        int by = boardTop();
        int bSize = CELL * 8;
        g.fill(bx - 3, by - 3, bx + bSize + 3, by + bSize + 3, 0xFFE5B53A);
        g.fill(bx - 1, by - 1, bx + bSize + 1, by + bSize + 1, 0xFF3D190C);

        // Draw 8x8 wooden squares + highlights
        int hoveredPiece = 0;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                int sx = screenX(c);
                int sy = screenY(r);
                boolean light = ((r + c) % 2 == 0);
                int sqCol = light ? 0xFFF0D9B5 : 0xFF9C663B;

                // Last move golden amber trail
                if ((r == state.lastFromR() && c == state.lastFromC()) || (r == state.lastToR() && c == state.lastToC())) {
                    sqCol = light ? 0xFFF5E078 : 0xFFC29A30;
                }
                // Selected square bright gold
                if (r == selR && c == selC) {
                    sqCol = 0xFFFFCC33;
                }
                // Threatened King flashing crimson!
                int p = state.board()[r * 8 + c];
                if (state.inCheck() && Math.abs(p) == ChessEngine.KING && ChessEngine.sideOf(p) == state.currentTurn()) {
                    sqCol = ((tickCount / 4) % 2 == 0) ? 0xFFE62828 : 0xFFA81818;
                }

                g.fill(sx, sy, sx + CELL, sy + CELL, sqCol);

                // Hover cursor track
                if (mouseX >= sx && mouseX < sx + CELL && mouseY >= sy && mouseY < sy + CELL) {
                    g.renderOutline(sx, sy, CELL, CELL, 0xAAFFFFFF);
                    if (p != 0) hoveredPiece = p;
                }

                // Draw piece (skip destination square while gliding into it!)
                if (p != 0 && !(animatingMove && r == animToR && c == animToC)) {
                    drawPiece(g, p, sx + 1, sy + 1, CELL - 2);
                }
            }
        }

        // Legal move indicators (emerald dot for move, pulsing crimson ring for capture!)
        for (int[] mv : legalMoves) {
            int tx = screenX(mv[3]);
            int ty = screenY(mv[2]);
            boolean isCap = state.board()[mv[2] * 8 + mv[3]] != 0 || (mv[2] == state.epRow() && mv[3] == state.epCol() && Math.abs(state.board()[selR * 8 + selC]) == ChessEngine.PAWN);
            if (isCap) {
                int col = ((tickCount / 4) % 2 == 0) ? 0xFFFF3333 : 0xFFFFCC33;
                g.renderOutline(tx + 1, ty + 1, CELL - 2, CELL - 2, col);
                g.renderOutline(tx + 2, ty + 2, CELL - 4, CELL - 4, col);
            } else {
                g.fill(tx + CELL / 2 - 3, ty + CELL / 2 - 3, tx + CELL / 2 + 3, ty + CELL / 2 + 3, 0xCC2BE055);
                g.renderOutline(tx + CELL / 2 - 3, ty + CELL / 2 - 3, 6, 6, 0xFF146B28);
            }
        }

        // Gliding Moving Piece!
        if (animatingMove && animPiece != 0) {
            float t = Math.min(1.0F, (animAge + partialTick) / (float) ANIM_DUR);
            float e = TetGuiFx.easeOutCubic(t);
            float gx = TetGuiFx.lerp(screenX(animFromC), screenX(animToC), e);
            float arc = (float) Math.sin(t * Math.PI) * -10.0F;
            float gy = TetGuiFx.lerp(screenY(animFromR), screenY(animToR), e) + arc;
            // Drop shadow under lifted piece
            g.fill((int) gx + 4, (int) (TetGuiFx.lerp(screenY(animFromR), screenY(animToR), e) + CELL - 5),
                    (int) gx + CELL - 4, (int) (TetGuiFx.lerp(screenY(animFromR), screenY(animToR), e) + CELL - 1), 0x66000000);
            drawPiece(g, animPiece, Math.round(gx) + 1, Math.round(gy) + 1, CELL - 2);
        }

        // Right-side info panel
        int sideX = bx + bSize + 12;
        int sideW = left + panelW - sideX - 10;
        g.fill(sideX - 2, by, sideX + sideW + 2, by + 110, 0xFF4A1D10);
        g.renderOutline(sideX - 2, by, sideW + 4, 110, 0xFFD9A630);

        boolean blackTurn = !state.finished() && state.currentTurn() == 1;
        boolean whiteTurn = !state.finished() && state.currentTurn() == 0;
        g.drawString(this.font, "ĐEN: " + trim(state.blackName(), 11), sideX + 3, by + 6, blackTurn ? 0xFFFFDF55 : 0xFFCCCCCC, true);
        if (blackTurn) g.drawString(this.font, "▶ Đang đi...", sideX + 3, by + 17, 0xFF88FF99, false);

        g.fill(sideX + 2, by + 32, sideX + sideW - 2, by + 33, 0x88E5B53A);

        g.drawString(this.font, "TRẮNG: " + trim(state.whiteName(), 10), sideX + 3, by + 39, whiteTurn ? 0xFFFFDF55 : 0xFFFFFFFF, true);
        if (whiteTurn) g.drawString(this.font, "▶ Đang đi...", sideX + 3, by + 50, 0xFF88FF99, false);

        g.fill(sideX + 2, by + 66, sideX + sideW - 2, by + 67, 0x88E5B53A);

        int infoPiece = (selR >= 0 && state.board()[selR * 8 + selC] != 0) ? state.board()[selR * 8 + selC] : hoveredPiece;
        if (infoPiece != 0) {
            g.drawString(this.font, "Quân cờ:", sideX + 3, by + 74, 0xFFDDCCA8, false);
            g.drawString(this.font, ChessEngine.pieceNameVi(infoPiece), sideX + 3, by + 87, 0xFFFFE566, true);
        } else {
            g.drawString(this.font, "Thắng: +5 Xu Tết!", sideX + 3, by + 78, 0xFFFFDD55, false);
            g.drawString(this.font, "Shift+Chuột phải", sideX + 3, by + 92, 0xFFCCBB99, false);
        }

        super.render(g, mouseX, mouseY, partialTick);
        fx.render(g, this.font, partialTick);
    }

    private void drawPiece(GuiGraphics g, int piece, int x, int y, int size) {
        int col = Math.abs(piece) - 1; // 0..5 = King..Pawn
        int row = piece > 0 ? 0 : 1;   // 0=White, 1=Black
        g.blit(PIECES_TEX, x, y, size, size, col * 64.0F, row * 64.0F, 64, 64, 384, 128);
    }

    private static String trim(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && !state.finished() && !animatingMove && state.currentTurn() == state.mySeat()) {
            int bx = boardLeft();
            int by = boardTop();
            if (mouseX >= bx && mouseX < bx + CELL * 8 && mouseY >= by && mouseY < by + CELL * 8) {
                int dc = (int) ((mouseX - bx) / CELL);
                int dr = (int) ((mouseY - by) / CELL);
                int c = isFlipped() ? (7 - dc) : dc;
                int r = isFlipped() ? (7 - dr) : dr;

                // Check if clicking a legal move destination for currently selected piece!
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

                // Otherwise try selecting own piece
                int p = state.board()[r * 8 + c];
                if (p != 0 && ChessEngine.sideOf(p) == state.mySeat()) {
                    selR = r; selC = c;
                    legalMoves.clear();
                    legalMoves.addAll(buildClientReplica().getLegalMovesForSquare(r, c));
                    playUiSound(SoundEvents.UI_BUTTON_CLICK.get(), 1.3F);
                    fx.spawnSparks(screenX(c) + CELL / 2.0F, screenY(r) + CELL / 2.0F, 5, 0xFFFFEE55);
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
