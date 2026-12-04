# Editor Guide

Open the editor by right-clicking a Computer block.

## Layout

The editor is styled as a laptop deck (modern skeuomorphism): brushed-metal panels, recessed wells for read-outs
and text, raised key caps for things you press.

- **Top bar:** a speaker-grill dot grid. In the centre, the title `Computer` sits in a matte recessed well with a
  status light on its left: **amber** (pulsing) while there are unsaved changes, **green** once saved. On the right
  are the **Auto-save** switch, then the **Save** and **Close** keys (label on the left, enter/backspace glyph on
  the right).
- **Sidebar (left):** a search bar pinned at the top (see [Search](#search)), then a compact tree of node categories. Each category header has its icon on the left and a
  collapse chevron on the right; click the header to collapse it. A dashed tree line runs from under the icon to
  every node entry. A scroll bar on the right edge (recessed track, ridged thumb) can be dragged, or clicked on the
  track to jump; the mouse wheel also scrolls. The arrow tab on the sidebar's right edge hides or shows the sidebar.
- **Canvas:** the placement grid, drawn as a screen set into the deck (the bezel shades its top and left edges).
  Cells are 16 units; heavier lines mark every 5 cells and every 25 cells.
- **Capacity plate (bottom left of the canvas):** two read-outs, `N / 4096 Nodes` and `S / 512 KiB` (size of the
  encoded program). Each turns amber at 80% of its limit and red when over it.
- **Toasts (bottom right):** notifications, see [Toasts](#toasts).

## Controls

| Action | How |
| --- | --- |
| Place a node | Drag an entry from the sidebar onto the canvas (snaps to the grid) |
| Pan | Right mouse drag (middle drag also works) |
| Zoom | Mouse wheel over the canvas, towards the cursor |
| Select | Left click a node; Shift+click toggles |
| Box select | Left drag on empty canvas; hold Shift to add to the selection |
| Move | Drag a selected node; all selected nodes move together |
| Delete | `Delete` or `Backspace` removes the selected nodes and their wires |
| Copy | `Ctrl+C` copies the selected nodes and the wires between them |
| Cut | `Ctrl+X` copies, then deletes the selection |
| Paste | `Ctrl+V`, see [Clipboard](#clipboard) |
| Undo | `Ctrl+Z` |
| Redo | `Ctrl+Y` or `Ctrl+Shift+Z` |
| Edit a Number/Text field | Click the field, type, `Enter` to apply, `Esc` to cancel |
| Toggle a Bool field | Click the field |
| Pick from a Selector field | Click it to open a menu below the field, then click an option. `Esc` or a click elsewhere closes it |
| Step a Selector field | Scroll the wheel over the field (or its open menu): up for the previous option, down for the next. No menu opens, and the canvas does not zoom |
| Connect | Drag from an output port (right side) to an input port (left side) of the same colour |
| Rewire | Drag from a connected input port to move or drop the wire; dropping on empty canvas deletes it |
| Search nodes | Click the search bar, or `Ctrl+F` |
| Save / Close | The keys in the top bar |
| Auto-save on/off | The switch left of Save, see [Auto-save](#auto-save) |

On macOS, `Cmd` works in place of `Ctrl`. Shortcuts are ignored mid-gesture (while dragging, wiring or box
selecting).

While a field is being edited, `Left`/`Right`, `Home`/`End`, `Shift` selection and `Ctrl+A` work as in a text box,
and `Ctrl+C`/`Ctrl+X`/`Ctrl+V` copy, cut and paste **text** instead of nodes. Pasted text is reduced to one line,
and for Number fields to the characters a number may contain. The wheel and keys do not delete nodes while editing.

Number fields accept digits, `+ - . e E`; invalid text is discarded on `Enter` and the old value is kept.

### Auto-save

The switch to the left of **Save** is a latching key, like a ThinkPad mute key: while it is on, it stays pressed
in and its small LED glows green.

- While it is on, every finished edit is saved right away and silently, with no toast: a move, a wire, a field
  edit, a paste, a delete, an undo. Saves happen only between gestures (never mid-drag or while a field is being
  edited), at most once every 300 ms.
- A save over the limits still raises its error toast once. Auto-save then waits until the graph changes again.
- **Close** saves any pending change first. If that save is refused, the editor stays open.
- The setting lasts across editors until the game restarts.

### Search

The search bar at the top of the sidebar is a matte recessed well with a magnifier icon. It stays in place
while the tree scrolls beneath it.

- Typing filters the tree as you type. A node is listed when its title contains the query (case-insensitive). If a
  category's own title matches, all of its nodes are listed.
- Categories with no matches are hidden. While searching, every listed category is shown expanded, and its
  header can't be collapsed. The matched part of each title is highlighted.
- If nothing matches, the sidebar shows "No matching nodes".
- `Ctrl+F` opens the sidebar and focuses the search bar, selecting its text. `Enter` or a click elsewhere
  leaves the field and keeps the filter. `Esc` clears the query, and a second `Esc` leaves the field. The cross on
  the right also clears it.
- Editing keys work as in a field: `Left`/`Right`, `Home`/`End`, `Shift` selection, `Ctrl+A` and `Ctrl+C`/`X`/`V` on
  text. While the search bar has focus, keys never act on nodes. Queries are capped at 48 characters.

### Clipboard

Copied nodes go to the **system clipboard** as text: `computed-nodes:` followed by the Base64 of the selection
encoded with `GraphCodec` (see [Saving and Networking](Saving-and-Networking.md)). It can be pasted into another
computer's editor, or shared as text.

- **Ladder paste:** a paste lands one cell down and one cell right of where the nodes were copied from. Pasting the
  same clipboard again steps another cell each time (1, 2, 3, ... cells). A new copy, or different clipboard
  content, restarts the ladder.
- **No key repeat:** holding `Ctrl+V` pastes once. `V` must be released and pressed again to paste again.
- The pasted nodes become the selection.
- Pasting is refused with a toast when the clipboard does not hold copied nodes, or when it would exceed the node
  limit.

### Undo and redo

History keeps up to **64** steps each way. A step is a full encoded snapshot of the graph.

Steps are recorded automatically rather than per operation: every frame in which no gesture is in progress and no
field is being edited, the editor compares the current encoding with the last snapshot and, if they differ, pushes
a step. So each finished gesture (a move, a new wire, a field edit, a paste, a delete) is one step. A change that
only reorders nodes (clicking a node brings it to the front) is folded into the current snapshot without a step;
this is detected by comparing `GraphCodec.encodeCanonical`, which encodes nodes in id order.

Undo and redo clear the selection. Making a new change clears the redo stack.

## Toasts

Short notifications in the bottom-right corner, laid out and animated after [Sonner](https://sonner.emilkowal.ski/):

- The newest toast is in front; up to **3** are visible, older ones peek out above it, each 5% smaller, with their
  content hidden. Further toasts wait, hidden, until there is room.
- Hovering the stack fans it out to full size with gaps, and pauses every timer.
- New toasts slide up from below; a front toast leaves by dropping its own height, a buried one sinks slightly; both
  fade. Animations settle in about 400 ms (exponential easing, frame-rate independent).
- Drag a toast to the right to dismiss it (past ~18 units, or a quick flick). Dragging left is resisted and springs
  back.
- Each toast has an icon tinted by type: success (green), info (blue), warning (amber), error (red), a title, and an
  optional dimmer description. Text that doesn't fit is cut with `...`. Default lifetime is 4 seconds.

The editor raises toasts for: save succeeded, save refused (too many nodes or connections, graph too large), node
or connection limit reached, copy, nothing to paste, an unreadable saved graph, and an unrestorable history step.

### API

`EditorCore.toasts()` returns the editor's `Toasts`. Calls are thread-safe.

```java
Toasts toasts = core.toasts();
toasts.success("Saved");
toasts.error("Couldn't read saved graph", "Started with an empty one");
long id = toasts.show(Toasts.Type.WARNING, "Title", "Description", 6000); // duration in ms
toasts.dismiss(id);
toasts.dismissAll();
```

`success`, `info`, `warning` and `error` each take a title and an optional description and use
`Toasts.DEFAULT_DURATION_MS` (4000).

## Visuals

- **Nodes** are key caps: a face with a soft vertical gradient, a hairline edge and a drop shadow. The title section
  is filled with the category colour. A selected node's face is a little darker (pressed) with a blue outline and a
  soft glow. Shadows and glows are drawn in a pass before any node, so they only fall on the canvas, never on other
  nodes.
- **Fields** and **view boxes** are recessed wells; the field being edited gets an accent outline. A **selector** is a well with its value on the left and a chevron on the right, behind a thin groove.
- **Menu:** clicking the field opens a menu in the sidebar's style: the brushed base, a recessed row well under the
  hovered option, and a green LED beside the current option.
- **Open state:** while the menu is open, the field has an accent outline and its chevron points up in the accent
  colour. Opening and closing are instant.
- **Value change:** when the value changes by click or wheel, the old label slides out and the new one slides in,
  like a drum counter.
- **Ports** are hollow rings that fill when connected, coloured by type.
- **Wires** are translucent curves with a travelling dash pulse; a wire being dragged is drawn solid.

Icons are Material-style 24×24 SVG paths, parsed once by Skija's `Path.makeFromSVGString` and scaled at draw time.

## Code map

All in `common/.../editor/`:

| Class | Responsibility |
| --- | --- |
| `EditorCore` | Top bar, sidebar, grid, capacity plate, input state machine, selection, clipboard, undo/redo history |
| `NodeLayout` | Node geometry, port positions and hit tests |
| `NodeRenderer` | Draws a node (`drawShadow` pass, then `draw`) |
| `WireRenderer` | Draws wires |
| `FieldEditor` | Inline text editing of fields, including text clipboard |
| `ChoiceMenu` | Open state, geometry, animation state and drawing of the selector dropdown |
| `SearchField` | Text input behind the sidebar search bar |
| `Toasts` | Toast notifications: API, stacking, animation, swipe input |
| `Icons` | Vector icons (top bar keys, categories, toasts, capacity read-outs, search, auto-save) |
| `Clipboard` | Clipboard interface; `Clipboard.inMemory()` is the fallback |
| `Draw`, `EditorTheme` | Drawing helpers (gradients, wells, inner shadows, brushed grain, dashed lines) and colours/metrics |

The Minecraft host is `ComputerEditorScreen` in `versions/<mc>/`. It owns the Skia surface, forwards mouse and key
input (including key releases, used to stop `Ctrl+V` repeating), and plugs Minecraft's system clipboard into the
editor with `EditorCore.setClipboard`.
