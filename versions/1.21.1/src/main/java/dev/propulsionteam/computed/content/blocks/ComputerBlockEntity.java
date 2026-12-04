package dev.propulsionteam.computed.content.blocks;

import dev.propulsionteam.computed.content.ComputedRegistries;
import dev.propulsionteam.computed.graph.CompiledGraph;
import dev.propulsionteam.computed.graph.GraphCodec;
import java.io.IOException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class ComputerBlockEntity extends BlockEntity {
    private static final String GRAPH_TAG = "graph";

    private final int[] outputs = new int[6];
    private byte[] graphData = new byte[0];
    private final int[] signalsIn = new int[CompiledGraph.SIDES];
    private final int[] lastSignalsIn = new int[CompiledGraph.SIDES];
    private final int[] signalsOut = new int[CompiledGraph.SIDES];
    private final int[] worldOutputs = new int[CompiledGraph.SIDES];
    private Direction lastFacing;
    private CompiledGraph compiled;
    private boolean faulted;
    private boolean dirty = true;

    public ComputerBlockEntity(BlockPos pos, BlockState state) {
        super(ComputedRegistries.COMPUTER_BLOCK_ENTITY.get(), pos, state);
    }

    public byte[] graphData() {
        return graphData;
    }

    public void setGraphData(byte[] data) {
        graphData = data.clone();
        compiled = null;
        faulted = false;
        dirty = true;
        setChanged();
    }

    public void serverTick(ServerLevel serverLevel) {
        if (faulted) {
            return;
        }
        Direction facing = getBlockState().getValue(ComputerBlock.FACING);
        boolean inputsChanged = facing != lastFacing;
        lastFacing = facing;
        for (int face = 0; face < CompiledGraph.SIDES; face++) {
            Direction side = faceDirection(face, facing);
            int level = serverLevel.getSignal(worldPosition.relative(side), side);
            signalsIn[face] = level;
            if (level != lastSignalsIn[face]) {
                lastSignalsIn[face] = level;
                inputsChanged = true;
            }
        }
        if (!dirty && !inputsChanged) {
            return;
        }
        dirty = false;
        try {
            if (compiled == null) {
                compiled = CompiledGraph.compile(GraphCodec.decode(graphData), true);
            }
            compiled.run(signalsIn, signalsOut);
        } catch (IOException | RuntimeException e) {
            faulted = true;
            java.util.Arrays.fill(signalsOut, 0);
        }
        java.util.Arrays.fill(worldOutputs, 0);
        for (int face = 0; face < CompiledGraph.SIDES; face++) {
            worldOutputs[faceDirection(face, facing).get3DDataValue()] = signalsOut[face];
        }
        applyOutputs(worldOutputs);
    }

    private static Direction faceDirection(int face, Direction facing) {
        return switch (face) {
            case 0 -> Direction.UP;
            case 1 -> Direction.DOWN;
            case 2 -> facing;
            case 3 -> facing.getOpposite();
            case 4 -> facing.getCounterClockWise();
            default -> facing.getClockWise();
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putByteArray(GRAPH_TAG, graphData);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        graphData = tag.getByteArray(GRAPH_TAG);
    }

    public void applyOutputs(int[] next) {
        boolean changed = false;
        for (int i = 0; i < outputs.length; i++) {
            if (outputs[i] != next[i]) {
                outputs[i] = next[i];
                changed = true;
            }
        }
        if (changed && level != null) {
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    public int output(Direction side) {
        return outputs[side.get3DDataValue()];
    }

    public boolean isCreative() {
        return getBlockState().is(ComputedRegistries.CREATIVE_COMPUTER_BLOCK.get());
    }

    public void runCommand(String text) {
        if (!isCreative() || text == null || text.isBlank() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        String command = text.startsWith("/") ? text.substring(1) : text;
        if (command.isBlank()) {
            return;
        }
        MinecraftServer server = serverLevel.getServer();
        var source = server.createCommandSourceStack()
                .withLevel(serverLevel)
                .withPosition(Vec3.atCenterOf(worldPosition))
                .withPermission(4)
                .withSuppressedOutput();
        server.getCommands().performPrefixedCommand(source, command);
    }
}
