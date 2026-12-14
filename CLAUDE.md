# CLAUDE.md

The project's instructions live in `AGENTS.md`. Follow it; this file adds nothing of its own.

@AGENTS.md

Skills are in `.agents/skills/` (canonical). Claude Code reads `.claude/skills/`, which is git-ignored here
because it may hold your personal skills. To expose the project skills, link each one once on your machine:

```bash
mkdir -p .claude/skills && for d in .agents/skills/*/; do ln -sfn "../../$d" ".claude/skills/$(basename "$d")"; done
```
