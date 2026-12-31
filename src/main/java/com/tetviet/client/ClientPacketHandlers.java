package com.tetviet.client;

import com.tetviet.client.screen.*;
import com.tetviet.network.*;
import net.minecraft.client.Minecraft;

public class ClientPacketHandlers {

    public static void handleCardState(CardStateS2CPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof CardTableScreen existing && existing.getTablePos().equals(pkt.pos())) {
            existing.updateState(pkt);
        } else if (pkt.openScreen()) {
            mc.setScreen(new CardTableScreen(pkt));
        }
    }

    public static void handleBauCuaState(BauCuaStateS2CPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof BauCuaScreen existing && existing.getTablePos().equals(pkt.pos())) {
            existing.updateState(pkt);
        } else if (pkt.openScreen()) {
            mc.setScreen(new BauCuaScreen(pkt));
        }
    }

    public static void handleOAnQuanState(OAnQuanStateS2CPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof OAnQuanScreen existing && existing.getTablePos().equals(pkt.pos())) {
            existing.updateState(pkt);
        } else if (pkt.openScreen()) {
            mc.setScreen(new OAnQuanScreen(pkt));
        }
    }

    public static void handleXocDiaState(XocDiaStateS2CPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof XocDiaScreen existing && existing.getTablePos().equals(pkt.pos())) {
            existing.updateState(pkt);
        } else if (pkt.openScreen()) {
            mc.setScreen(new XocDiaScreen(pkt));
        }
    }

    public static void handleVongQuayState(VongQuayStateS2CPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof VongQuayScreen existing && existing.getTablePos().equals(pkt.pos())) {
            existing.updateState(pkt);
        } else if (pkt.openScreen()) {
            mc.setScreen(new VongQuayScreen(pkt));
        }
    }

    public static void handleChessState(ChessStateS2CPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ChessScreen existing && existing.getTablePos().equals(pkt.pos())) {
            existing.updateState(pkt);
        } else if (pkt.openScreen()) {
            mc.setScreen(new ChessScreen(pkt));
        }
    }

    public static void handleXiangqiState(XiangqiStateS2CPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof XiangqiScreen existing && existing.getTablePos().equals(pkt.pos())) {
            existing.updateState(pkt);
        } else if (pkt.openScreen()) {
            mc.setScreen(new XiangqiScreen(pkt));
        }
    }

    public static void handleUnoState(UnoStateS2CPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof UnoScreen existing && existing.getTablePos().equals(pkt.pos())) {
            existing.updateState(pkt);
        } else if (pkt.openScreen()) {
            mc.setScreen(new UnoScreen(pkt));
        }
    }
}
