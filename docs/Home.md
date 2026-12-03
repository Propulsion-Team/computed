# Computed Wiki

Computed is a NeoForge mod with a node-based program editor. This wiki documents the **node API**: how nodes are
defined, how they are evaluated, wired and saved, and how to add a new one.

| Page | What it covers |
| --- | --- |
| [Project Layout](Project-Layout.md) | Where node code lives (`common/` vs `versions/<mc>/`) |
| [Node API](Node-API.md) | `NodeType`, `NodeIO`, `PortType`, `Category` reference |
| [Adding a Node](Adding-a-Node.md) | Step-by-step guide with examples |
| [Built-in Nodes](Built-in-Nodes.md) | Every node that ships today |
| [Graph Model](Graph-Model.md) | `Graph`, `NodeData`, wiring rules, evaluation |
| [Saving and Networking](Saving-and-Networking.md) | Binary format, limits, chunked client/server flow |
| [Editor Guide](Editor-Guide.md) | Controls, clipboard, undo/redo, toasts API and visuals of the editor screen |

Nodes are **Java-native and fixed**: the set of node types is defined in code and listed in `NodeRegistry`.
Players place and wire them but cannot define or change node types.
