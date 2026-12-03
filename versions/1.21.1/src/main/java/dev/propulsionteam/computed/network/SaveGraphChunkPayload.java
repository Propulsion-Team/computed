package dev.propulsionteam.computed.network;

import dev.propulsionteam.computed.Computed;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SaveGraphChunkPayload(BlockPos pos, int index, int total, byte[] data) implements CustomPacketPayload {
    public static final Type<SaveGraphChunkPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Computed.MOD_ID, "save_graph_chunk"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SaveGraphChunkPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SaveGraphChunkPayload::pos,
            ByteBufCodecs.VAR_INT, SaveGraphChunkPayload::index,
            ByteBufCodecs.VAR_INT, SaveGraphChunkPayload::total,
            ByteBufCodecs.byteArray(ComputedNetworking.CHUNK_SIZE), SaveGraphChunkPayload::data,
            SaveGraphChunkPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
