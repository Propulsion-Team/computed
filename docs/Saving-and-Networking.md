# Saving and Networking

## Flow

1. The player right-clicks a Computer block. The server sends the saved graph bytes to that player as a sequence of
   `OpenComputerPayload(pos, index, total, data)` chunks. The client reassembles them in order and opens the editor
   (empty bytes give an empty graph; undecodable bytes fall back to an empty graph with an error toast).
2. The player edits a local copy. The status light in the title well is amber whenever the graph differs from the
   last save.
3. **Save** first checks the graph against the limits below (refusing with a toast if it is over), then uploads the
   bytes as `SaveGraphChunkPayload` chunks. The server accepts the upload only if the player is within 8 blocks of
   a loaded computer block, the chunks arrive in order for the same position, and the reassembled bytes decode as a
   valid graph; it then stores them in the block entity NBT (tag `graph`, byte array). **Close** discards unsaved
   edits. With **Auto-save** on, step 3 runs on its own after each finished edit (at most every 300 ms), without a toast,
   and Close saves first.

The saved graph stays in the block entity; it is not yet carried on the item when the block is broken.

## Chunking

Graphs can be larger than a single packet, so both directions split the bytes into chunks of **24 KiB**
(`ComputedNetworking.CHUNK_SIZE`), at most `MAX_CHUNKS` per graph (enough for the 512 KiB limit). Each chunk carries
its `index` and the `total` count.

The receiver starts a new assembly on index 0, and drops it if a chunk arrives out of order, for a different
position, with a different `total`, or would push the size past `MAX_GRAPH_BYTES` (equal to
`GraphCodec.MAX_ENCODED_BYTES`). The server keeps at most one upload in progress per player. Network protocol
version is `3`.

## Binary format (`GraphCodec`, version 2)

The stored bytes are a version byte followed by a Deflate-compressed body:

```
byte    version = 2
...     Deflate (best compression) of the body below
```

Body, using `DataOutputStream` (big-endian) and unsigned LEB128 **VarInts**:

```
VarInt  paletteSize
  per palette entry:
    UTF     node type id
VarInt  nodeCount
  per node (in draw order, back to front):
    VarInt  id
    VarInt  palette index
    float   x
    float   y
    per field, in declared order:
      NUMBER: double
      BOOL:   boolean
      TEXT:   UTF
VarInt  connectionCount
  per connection:
    VarInt fromNode, VarInt fromPort, VarInt toNode, VarInt toPort
```

The palette lists each node type used once, so type ids are not repeated per node.

Empty or null data decodes to an empty graph.

`GraphCodec.encodeCanonical(graph)` produces the same format with nodes in id order instead of draw order. It is not
used for saving; the editor uses it to tell real edits from draw-order changes in its undo history (see
[Editor Guide](Editor-Guide.md#undo-and-redo)).

The same encoding, Base64-encoded behind a `computed-nodes:` prefix, is what the editor puts on the system
clipboard when nodes are copied.

## Limits

| Limit | Value | Constant |
| --- | --- | --- |
| Nodes | 4096 | `GraphCodec.MAX_NODES` |
| Connections | 16384 | `GraphCodec.MAX_CONNECTIONS` |
| Encoded size (compressed) | 512 KiB | `GraphCodec.MAX_ENCODED_BYTES` |
| Decompressed body | 4 MiB | `GraphCodec.MAX_BODY_BYTES` |
| Text field length | 200 characters | `PortType.MAX_TEXT` |

The editor shows node count and encoded size against their limits in the capacity plate, refuses to place, wire or
paste past the node and connection limits, and refuses to save a graph over any limit.

## Validation

`GraphCodec.decode` throws `IOException` for untrusted or corrupt data when any of these hold:

- data longer than the encoded size limit, wrong version, or truncated/corrupt compressed data,
- a decompressed body over 4 MiB,
- a palette larger than the node limit, or an unknown node type id,
- more nodes or connections than the limits, an invalid palette index, a non-positive or duplicate node id,
- a non-finite position or number value,
- text longer than 200 characters,
- a VarInt longer than 5 bytes,
- a connection that `Wiring.connect` refuses (bad ports, type mismatch, cycle).

## Compatibility

Node type ids, port order and port/field types are part of the save format; see
[Adding a Node](Adding-a-Node.md#rules-and-gotchas). Changing the layout of the binary format itself needs a new
`VERSION` and a migration path. Version 1 data is not read by the current codec.
