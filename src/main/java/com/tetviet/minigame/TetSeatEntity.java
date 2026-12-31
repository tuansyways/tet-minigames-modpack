package com.tetviet.minigame;

import com.tetviet.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

/**
 * Invisible passenger seat for sitting around Chiếu Cói.
 * Because it uses standard vanilla riding (shouldRiderSit = true), Yes Steve Model automatically plays its native sitting animation!
 */
public class TetSeatEntity extends Entity {
    public TetSeatEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public TetSeatEntity(Level level, double x, double y, double z) {
        this(ModEntities.TET_SEAT.get(), level);
        this.setPos(x, y, z);
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.getPassengers().isEmpty()) {
            this.discard();
        }
    }

    @Override
    public double getPassengersRidingOffset() {
        return -0.22D;
    }

    @Override
    public boolean shouldRiderSit() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
