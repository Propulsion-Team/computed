package dev.propulsionteam.computed.network;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import dev.propulsionteam.computed.content.blocks.ComputerBlockEntity;
import dev.propulsionteam.computed.graph.GraphCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ComputedNetworking {
    private static final String PROTOCOL = "3";
    public static final int MAX_GRAPH_BYTES = GraphCodec.MAX_ENCODED_BYTES;
    public static final int CHUNK_SIZE = 24 * 1024;
    public static final int MAX_CHUNKS = (MAX_GRAPH_BYTES + CHUNK_SIZE - 1) / CHUNK_SIZE;
    private static final double MAX_EDIT_DISTANCE_SQ = 8.0 * 8.0;

    private static final class Upload {
        final BlockPos pos;
        final int total;
        final ByteArrayOutputStream data = new ByteArrayOutputStream();
        int next;

        Upload(BlockPos pos, int total) {
            this.pos = pos;
            this.total = total;
        }
    }

    private static final Map<ServerPlayer, Upload> UPLOADS = Collections.synchronizedMap(new WeakHashMap<>());

    private ComputedNetworking() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);
        registrar.playToClient(OpenComputerPayload.TYPE, OpenComputerPayload.CODEC, ClientPayloadHandler::handleOpen);
        registrar.playToServer(SaveGraphChunkPayload.TYPE, SaveGraphChunkPayload.CODEC, ComputedNetworking::handleChunk);
    }

    /** Sends the graph to a player in order-preserved slices; the client reassembles them before opening the editor. */
    public static void sendOpen(ServerPlayer player, BlockPos pos, byte[] graph) {
        int total = Math.max(1, (graph.length + CHUNK_SIZE - 1) / CHUNK_SIZE);
        for (int i = 0; i < total; i++) {
            int from = i * CHUNK_SIZE;
            byte[] slice = java.util.Arrays.copyOfRange(graph, from, Math.min(graph.length, from + CHUNK_SIZE));
            PacketDistributor.sendToPlayer(player, new OpenComputerPayload(pos, i, total, slice));
        }
    }

    private static void handleChunk(SaveGraphChunkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            var level = player.level();
            if (!level.isLoaded(payload.pos())
                    || player.distanceToSqr(payload.pos().getCenter()) > MAX_EDIT_DISTANCE_SQ
                    || !(level.getBlockEntity(payload.pos()) instanceof ComputerBlockEntity computer)) {
                UPLOADS.remove(player);
                return;
            }

            Upload upload = UPLOADS.get(player);
            if (payload.index() == 0) {
                if (payload.total() < 1 || payload.total() > MAX_CHUNKS) {
                    UPLOADS.remove(player);
                    return;
                }
                upload = new Upload(payload.pos().immutable(), payload.total());
                UPLOADS.put(player, upload);
            } else if (upload == null || !upload.pos.equals(payload.pos())
                    || upload.total != payload.total() || upload.next != payload.index()) {
                UPLOADS.remove(player);
                return;
            }

            if (upload.data.size() + payload.data().length > MAX_GRAPH_BYTES) {
                UPLOADS.remove(player);
                return;
            }
            upload.data.writeBytes(payload.data());
            upload.next++;
            if (upload.next < upload.total) {
                return;
            }

            UPLOADS.remove(player);
            byte[] graph = upload.data.toByteArray();
            try {
                GraphCodec.decode(graph);
            } catch (IOException | RuntimeException e) {
                return;
            }
            computer.setGraphData(graph);
        });
    }
}
