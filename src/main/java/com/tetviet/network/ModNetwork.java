package com.tetviet.network;

import com.tetviet.TetVietMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public class ModNetwork {
    private static final String PROTOCOL_VERSION = "5";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(TetVietMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, CardActionC2SPacket.class, CardActionC2SPacket::encode, CardActionC2SPacket::decode, CardActionC2SPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, CardStateS2CPacket.class, CardStateS2CPacket::encode, CardStateS2CPacket::decode, CardStateS2CPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, BauCuaActionC2SPacket.class, BauCuaActionC2SPacket::encode, BauCuaActionC2SPacket::decode, BauCuaActionC2SPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, BauCuaStateS2CPacket.class, BauCuaStateS2CPacket::encode, BauCuaStateS2CPacket::decode, BauCuaStateS2CPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, OAnQuanActionC2SPacket.class, OAnQuanActionC2SPacket::encode, OAnQuanActionC2SPacket::decode, OAnQuanActionC2SPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, OAnQuanStateS2CPacket.class, OAnQuanStateS2CPacket::encode, OAnQuanStateS2CPacket::decode, OAnQuanStateS2CPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, XocDiaActionC2SPacket.class, XocDiaActionC2SPacket::encode, XocDiaActionC2SPacket::decode, XocDiaActionC2SPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, XocDiaStateS2CPacket.class, XocDiaStateS2CPacket::encode, XocDiaStateS2CPacket::decode, XocDiaStateS2CPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, VongQuayActionC2SPacket.class, VongQuayActionC2SPacket::encode, VongQuayActionC2SPacket::decode, VongQuayActionC2SPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, VongQuayStateS2CPacket.class, VongQuayStateS2CPacket::encode, VongQuayStateS2CPacket::decode, VongQuayStateS2CPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, ChessActionC2SPacket.class, ChessActionC2SPacket::encode, ChessActionC2SPacket::decode, ChessActionC2SPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, ChessStateS2CPacket.class, ChessStateS2CPacket::encode, ChessStateS2CPacket::decode, ChessStateS2CPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, XiangqiActionC2SPacket.class, XiangqiActionC2SPacket::encode, XiangqiActionC2SPacket::decode, XiangqiActionC2SPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, XiangqiStateS2CPacket.class, XiangqiStateS2CPacket::encode, XiangqiStateS2CPacket::decode, XiangqiStateS2CPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, UnoActionC2SPacket.class, UnoActionC2SPacket::encode, UnoActionC2SPacket::decode, UnoActionC2SPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, UnoStateS2CPacket.class, UnoStateS2CPacket::encode, UnoStateS2CPacket::decode, UnoStateS2CPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
