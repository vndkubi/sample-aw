---
name: codebase-research
description: Structured repository exploration skill for finding patterns, entry points, and safe change locations.
---

# Codebase Research Skill

## When to Use
Use before proposing implementation for unfamiliar areas or non-trivial changes.

## Steps
1. Identify entry points (controllers/jobs/events).
2. Locate related logic and dao/client classes.
3. Review existing tests and fixtures.
4. Find naming and error-handling patterns.
5. Summarize findings with impacted files.

## Output Format
- Architecture summary (for the requested feature area)
- Reused patterns
- Candidate files to modify
- Risks/assumptions

## Guardrails
- Do not propose new patterns when an established one exists.
- Prefer minimal diffs and incremental delivery.
