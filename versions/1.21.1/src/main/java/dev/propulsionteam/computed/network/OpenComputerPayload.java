package dev.propulsionteam.computed.network;

import dev.propulsionteam.computed.Computed;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record OpenComputerPayload(BlockPos pos, int index, int total, byte[] data) implements CustomPacketPayload {
    public static final Type<OpenComputerPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Computed.MOD_ID, "open_computer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenComputerPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OpenComputerPayload::pos,
            ByteBufCodecs.VAR_INT, OpenComputerPayload::index,
            ByteBufCodecs.VAR_INT, OpenComputerPayload::total,
            ByteBufCodecs.byteArray(ComputedNetworking.CHUNK_SIZE), OpenComputerPayload::data,
            OpenComputerPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
