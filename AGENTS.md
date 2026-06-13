# Agent Instructions

## Skill & Instruction Drift

When making any change to the application that **differs from or contradicts** the content in `.opencode/instructions/` or `.opencode/skills/database.md`, you **must** ask the user via the `question` tool whether to:

1. Update the relevant instruction/skill file to reflect the new reality, or
2. Revert the change to stay consistent with the documented conventions.

This ensures documentation and code never silently diverge.
