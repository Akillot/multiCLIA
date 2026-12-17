# Architecture

## One action, four front ends

Every tool in MultiCLIA is an `App` (`core/app/App.java`) with a list of `Action`s (`core/app/Action.java`):

```java
record Action(String name, String description, List<Param> params,
              Handler handler, Output output, boolean changes)
```

| Field | Who uses it |
|---|---|
| `name`, `params` | The menu and the shell parse arguments with them; Tab completes them |
| `description` | `help`, the MCP `tools/list` answer, the action catalog the AI model reads |
| `handler` | Every front end: it is the tool's logic |
| `output` | The menu renders `MARKDOWN` answers; the shell prints text as it is |
| `changes` | The MCP server leaves such actions out; the AI assistant asks `[y/N]` before running them |

All apps are kept in one `AppRegistry` (`core/app/AppRegistry.java`), a map from id to app. Four front ends read it:

| Front end | Entry point | What it does with an action |
|---|---|---|
| Menu | `core/commands/CommandHandler` → `ActionRunner` | Parses `crypto.hash abc`, binds the words to `Args`, runs the handler |
| Shell | `core/init/AppLauncher` → `OneShot` | The same `ActionRunner`, then the exit code: `0` done, `1` failed, `2` not an action |
| MCP server | `--mcp` → `core/mcp/McpServer` | Every action that does not change anything becomes an MCP tool |
| AI assistant | `ai.ask` → `core/agent/ActionCatalog` → `StepLoop` | The model picks an action by name, the loop runs the same handler |

External apps go the other way: `core/external/ExternalApp` implements `App`, so the tools of any MCP server become actions, and all four front ends get them without any extra code.

The design choice is that a tool describes itself as data, and each front end is an adapter that reads the data (ports and adapters). Marking an action with `.changing()` is enough to make the menu, the AI assistant and the MCP server treat it safely; no front end keeps its own list of dangerous commands that could fall out of date.

## The AI step loop

`ai.ask` is built for small local models such as `qwen3:8b`, which lose track in long free-form tool use. `core/agent/StepLoop` keeps each step small:

1. The system prompt lists the actions from `ActionCatalog` with their parameters.
2. The model answers with one JSON object, `{"action": "...", "args": {...}}`, or `{"action": "done", "args": {"answer": "..."}}`. A plain question goes straight to `done`.
3. The loop runs the action and sends back its result, cut to 4,000 characters.
4. Before an action that changes something, `DoTask` asks `[y/N]`. Without a terminal to ask in, such steps are not run.

Guards against the typical failures of small models:

| Failure | Guard |
|---|---|
| Repeating a call that failed, or one that already worked | The call is not run; the model is told why |
| Replies that are not JSON, or have wrong arguments | Counted as wasted; the loop stops after 3 |
| Endless tasks | At most 12 calls |
| A long task overflowing the 16k context | Old results are shortened to 300 characters once all results pass about 20,000 characters |

Measured by an eval of 30 tasks, each run 3 times (`src/test/java/eval/PlanEvalTest`): `qwen3:8b` finishes 84% of the runs, 59 of 60 simple ones and 17 of 30 that need three or more steps, in about 6 seconds per task. MultiCLIA warms the model up when the menu opens, so the first answer takes about a second instead of ten.

To run the eval yourself with Ollama:

```bash
mvn test -Dtest=PlanEvalTest -Deval.model=qwen3:8b -Deval.runner=A
```

Without `-Deval.model` the eval is skipped, so a normal build does not need a model.

`ai.ask` works with any connected model. For a model that speaks HTTP (Ollama, or a `/v1` chat completions server) the loop sends real chat messages (`tools/ai/ChatEndpoint`). A command-line model such as `claude -p` gets the whole conversation as one prompt (`core/agent/TextChat`).

## Adding a built-in app

Most new tools should be [external apps](../README.md#external-apps), which need no change to MultiCLIA. To add one inside MultiCLIA, extend `tools/ActionApp`, as `tools/notes/NotesApp` does:

```java
public final class NotesApp extends ActionApp {

    private final Notes notes;

    NotesApp(Notes notes) {
        super("notes", "Notes", "Short notes kept on this computer");
        this.notes = notes;
    }

    @Override
    public List<Action> actions() {
        return List.of(
                new Action("list", "All notes", List.of(), args -> notes.list()),
                new Action("add", "Save a note",
                        List.of(Param.rest("text", "Note text")),
                        args -> notes.add(args.require("text"))).changing());
    }
}
```

| Piece | Choices |
|---|---|
| `Param` | `Param.required`, `Param.optional`, `Param.rest` (the rest of the line, only as the last parameter) |
| `Args` | `require(name)`, `requireInt(name)`, `get(name)` for optional parameters |
| `.changing()` | For an action that writes, deletes, copies or otherwise changes something |
| `Action.Output.MARKDOWN` | For answers with tables or lists that the menu should render |

Then add the app to `TOOLS` in `core/commands/CommandHandler.java`. Its page, `help` entry, Tab completion, shell command, MCP tool and AI action all come from that list.
