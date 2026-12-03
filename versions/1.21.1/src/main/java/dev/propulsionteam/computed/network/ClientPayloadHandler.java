package dev.propulsionteam.computed.network;

import java.io.ByteArrayOutputStream;

import dev.propulsionteam.computed.client.ClientScreens;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class ClientPayloadHandler {
    private static BlockPos pendingPos;
    private static int pendingTotal;
    private static int pendingNext;
    private static ByteArrayOutputStream pendingData;

    private ClientPayloadHandler() {}

    public static void handleOpen(OpenComputerPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> receive(payload));
    }

    private static void receive(OpenComputerPayload payload) {
        if (payload.index() == 0) {
            if (payload.total() < 1 || payload.total() > ComputedNetworking.MAX_CHUNKS) {
                reset();
                return;
            }
            pendingPos = payload.pos().immutable();
            pendingTotal = payload.total();
            pendingNext = 0;
            pendingData = new ByteArrayOutputStream();
        } else if (pendingData == null || !pendingPos.equals(payload.pos())
                || pendingTotal != payload.total() || pendingNext != payload.index()) {
            reset();
            return;
        }

        if (pendingData.size() + payload.data().length > ComputedNetworking.MAX_GRAPH_BYTES) {
            reset();
            return;
        }
        pendingData.writeBytes(payload.data());
        pendingNext++;
        if (pendingNext < pendingTotal) {
            return;
        }

        BlockPos pos = pendingPos;
        byte[] graph = pendingData.toByteArray();
        reset();
        ClientScreens.openComputerEditor(pos, graph);
    }

    private static void reset() {
        pendingPos = null;
        pendingData = null;
        pendingTotal = 0;
        pendingNext = 0;
    }
}
