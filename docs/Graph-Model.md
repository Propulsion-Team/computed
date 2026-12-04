# Graph Model

## Data

| Class | Role |
| --- | --- |
| `Graph` | A list of nodes and a list of connections. Plain data. |
| `NodeData` | A placed node: unique `id`, its `NodeType`, position `x`/`y`, and `fields[]` values. |
| `Connection` | A wire: `fromNode`, `fromPort` (output index), `toNode`, `toPort` (input index). |
| `NodeValues` | Result of evaluating one node: resolved `inputs[]` and computed `outputs[]`. |

Node ids are positive integers unique within a graph and are never reused after a node is removed. Removing a node
removes its wires.

## Wiring rules (`Wiring`)

`Wiring.canConnect(...)` is true only when:

1. both nodes exist and are different,
2. both port indexes are valid,
3. the output and input have the **same `PortType`**,
4. the new wire would **not create a cycle**.

`Wiring.connect(...)` checks the above, then replaces any wire already feeding that input (an input takes at most
one wire; an output can feed many). `Wiring.disconnect(...)` removes a wire.

Because cycles are impossible, the graph is always a directed acyclic graph.

## Evaluation

`GraphEvaluator.evaluate(graph)` returns `Map<Integer, NodeValues>` for every node. It is a thin wrapper over
`CompiledGraph`, which is what both the editor and the server use.

`CompiledGraph.compile(graph, pruneUnreachable)`:

1. Resolves wires to array indexes and sorts the nodes topologically (iterative Kahn, no recursion).
2. With `pruneUnreachable`, keeps only nodes that feed a sink node (a node declared with `sink()`, such as Redstone
   Output). The editor compiles with pruning off so every View still shows a value.

`run(...)` is one pass over the sorted nodes: each input takes the wired output or the type default, outputs reset to
type defaults, then `NodeType.evaluate(NodeIO)` runs once. Cost is linear in nodes plus connections and allocates
nothing per run.

## Server ticking

`ComputerBlockEntity.serverTick` (registered through `ComputerBlock.getTicker`, server side only) runs the saved graph:

1. Reads the six neighbour redstone signals.
2. Does nothing unless a signal changed or the graph was just saved or loaded.
3. Otherwise compiles lazily (`GraphCodec.decode`, pruned), runs it with the signals, and passes the six output
   levels to `applyOutputs`, which updates neighbours only when a level changed.

Several Redstone Output nodes on the same side combine with `max`. Any decode or evaluation failure marks the
computer faulted: outputs go to 0 and it stays inert until a new graph is saved. Evaluation is reactive only; a graph
re-runs when its inputs change, so nodes must stay pure.

Sides are faces relative to the computer's `FACING`, in index order Top, Bottom, Front, Back, Left, Right. Left is `facing.getCounterClockWise()` and Right is `getClockWise()`. The block entity maps each face to a world direction every tick, so rotating the block re-runs the graph.

## Fields

`NodeData.fields[i]` holds the value of the i-th declared field, as `Double`, `Boolean` or `String` matching its
`PortType`. The editor changes them; `NodeType.evaluate` does not read them directly. Constants pass the field to
their output through `constant(...)`.
