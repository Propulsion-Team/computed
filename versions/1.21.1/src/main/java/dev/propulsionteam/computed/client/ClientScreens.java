package dev.propulsionteam.computed.client;

import dev.propulsionteam.computed.client.editor.ComputerEditorScreen;
import dev.propulsionteam.computed.network.ComputedNetworking;
import dev.propulsionteam.computed.network.SaveGraphChunkPayload;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ClientScreens {
    private ClientScreens() {}

    public static void openComputerEditor(BlockPos pos, byte[] graph) {
        Minecraft.getInstance().setScreen(new ComputerEditorScreen(graph, data -> sendGraph(pos, data)));
    }

    private static void sendGraph(BlockPos pos, byte[] data) {
        int size = ComputedNetworking.CHUNK_SIZE;
        int total = Math.max(1, (data.length + size - 1) / size);
        for (int i = 0; i < total; i++) {
            int from = i * size;
            byte[] slice = Arrays.copyOfRange(data, from, Math.min(data.length, from + size));
            PacketDistributor.sendToServer(new SaveGraphChunkPayload(pos, i, total, slice));
        }
    }
}
