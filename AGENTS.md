# Agent Instructions

## Skill & Instruction Drift

When making any change to the application that **differs from or contradicts** the content in `.opencode/instructions/` or `.opencode/skills/database.md`, you **must** ask the user
via the `question` tool whether to:

1. Update the relevant instruction/skill file to reflect the new reality, or
2. Revert the change to stay consistent with the documented conventions.

This ensures documentation and code never silently diverge.

## Tool Calls

**Batch independent tool calls in a single turn** instead of issuing them one by one.

- **Batch** when you already know multiple calls are needed and they have no data dependencies between them
- **Sequential** only when a call depends on the result of the previous one

**Example:**

```
❌ read auth.ts → wait → read user.ts → wait → read db.ts
✅ read auth.ts + user.ts + db.ts simultaneously
```

> Before each tool call, ask: *"Do I know other calls I'll need that don't depend on this result?"* If yes, batch them.

Batching reduces latency and cost significantly.
