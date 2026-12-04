package dev.propulsionteam.computed.graph;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

public final class GraphCodec {
    private static final int VERSION = 2;
    public static final int MAX_NODES = 4096;
    public static final int MAX_CONNECTIONS = 16384;
    public static final int MAX_BODY_BYTES = 4 * 1024 * 1024;
    public static final int MAX_ENCODED_BYTES = 512 * 1024;

    private GraphCodec() {}

    public static byte[] encode(Graph graph) {
        return encode(graph, graph.nodes());
    }

    public static byte[] encodeCanonical(Graph graph) {
        List<NodeData> ordered = new ArrayList<>(graph.nodes());
        ordered.sort(java.util.Comparator.comparingInt(n -> n.id));
        return encode(graph, ordered);
    }

    private static byte[] encode(Graph graph, List<NodeData> nodes) {
        try {
            Map<NodeType, Integer> palette = new LinkedHashMap<>();
            for (NodeData n : nodes) {
                palette.putIfAbsent(n.type, palette.size());
            }

            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            writeVarInt(out, palette.size());
            for (NodeType type : palette.keySet()) {
                out.writeUTF(type.id());
            }
            writeVarInt(out, nodes.size());
            for (NodeData n : nodes) {
                writeVarInt(out, n.id);
                writeVarInt(out, palette.get(n.type));
                out.writeFloat(n.x);
                out.writeFloat(n.y);
                for (int i = 0; i < n.fields.length; i++) {
                    switch (n.type.fields().get(i).type()) {
                        case NUMBER -> out.writeDouble((Double) n.fields[i]);
                        case BOOL -> out.writeBoolean((Boolean) n.fields[i]);
                        case TEXT -> out.writeUTF((String) n.fields[i]);
                    }
                }
            }
            writeVarInt(out, graph.connections().size());
            for (Connection c : graph.connections()) {
                writeVarInt(out, c.fromNode());
                writeVarInt(out, c.fromPort());
                writeVarInt(out, c.toNode());
                writeVarInt(out, c.toPort());
            }
            out.flush();
            return compress(bytes.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Graph decode(byte[] data) throws IOException {
        Graph graph = new Graph();
        if (data == null || data.length == 0) {
            return graph;
        }
        if (data.length > MAX_ENCODED_BYTES) {
            throw new IOException("Graph too large");
        }
        if (data[0] != VERSION) {
            throw new IOException("Unsupported graph version");
        }
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(decompress(data)));

        int paletteSize = readVarInt(in);
        if (paletteSize < 0 || paletteSize > MAX_NODES) {
            throw new IOException("Invalid palette");
        }
        List<NodeType> palette = new ArrayList<>(paletteSize);
        for (int i = 0; i < paletteSize; i++) {
            NodeType type = NodeRegistry.get(in.readUTF());
            if (type == null) {
                throw new IOException("Unknown node type");
            }
            palette.add(type);
        }

        int nodeCount = readVarInt(in);
        if (nodeCount < 0 || nodeCount > MAX_NODES) {
            throw new IOException("Too many nodes");
        }
        for (int i = 0; i < nodeCount; i++) {
            int id = readVarInt(in);
            int typeIndex = readVarInt(in);
            if (typeIndex < 0 || typeIndex >= palette.size()) {
                throw new IOException("Invalid node type index");
            }
            NodeType type = palette.get(typeIndex);
            if (id <= 0 || graph.node(id) != null) {
                throw new IOException("Invalid node");
            }
            float x = in.readFloat();
            float y = in.readFloat();
            if (!Float.isFinite(x) || !Float.isFinite(y)) {
                throw new IOException("Invalid position");
            }
            NodeData node = graph.add(id, type, x, y);
            for (int f = 0; f < node.fields.length; f++) {
                node.fields[f] = switch (type.fields().get(f).type()) {
                    case NUMBER -> {
                        double d = in.readDouble();
                        if (Double.isNaN(d) || Double.isInfinite(d)) {
                            throw new IOException("Invalid number");
                        }
                        NodeType.Field declared = type.fields().get(f);
                        yield declared.isChoice() ? (double) declared.clampChoice(d) : d;
                    }
                    case BOOL -> in.readBoolean();
                    case TEXT -> {
                        String s = in.readUTF();
                        if (s.length() > PortType.MAX_TEXT) {
                            throw new IOException("Text too long");
                        }
                        yield s;
                    }
                };
            }
        }

        int connectionCount = readVarInt(in);
        if (connectionCount < 0 || connectionCount > MAX_CONNECTIONS) {
            throw new IOException("Too many connections");
        }
        for (int i = 0; i < connectionCount; i++) {
            if (!Wiring.connect(graph, readVarInt(in), readVarInt(in), readVarInt(in), readVarInt(in))) {
                throw new IOException("Invalid connection");
            }
        }
        return graph;
    }

    private static byte[] compress(byte[] body) {
        Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
        try {
            deflater.setInput(body);
            deflater.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream(body.length / 2 + 16);
            out.write(VERSION);
            byte[] buffer = new byte[8192];
            while (!deflater.finished()) {
                out.write(buffer, 0, deflater.deflate(buffer));
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }

    private static byte[] decompress(byte[] data) throws IOException {
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(data, 1, data.length - 1);
            ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(data.length * 4, MAX_BODY_BYTES));
            byte[] buffer = new byte[8192];
            while (!inflater.finished()) {
                int n = inflater.inflate(buffer);
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
                    throw new IOException("Truncated graph data");
                }
                if (out.size() + n > MAX_BODY_BYTES) {
                    throw new IOException("Graph body too large");
                }
                out.write(buffer, 0, n);
            }
            return out.toByteArray();
        } catch (DataFormatException e) {
            throw new IOException("Corrupt graph data", e);
        } finally {
            inflater.end();
        }
    }

    private static void writeVarInt(DataOutputStream out, int value) throws IOException {
        while ((value & ~0x7F) != 0) {
            out.writeByte((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.writeByte(value);
    }

    private static int readVarInt(DataInputStream in) throws IOException {
        int result = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            int b = in.readUnsignedByte();
            result |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) {
                return result;
            }
        }
        throw new IOException("VarInt too long");
    }
}
