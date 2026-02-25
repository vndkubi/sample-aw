# Subagents (VS Code)

This folder contains worker agents intended to be invoked by the coordinator agent [pbi-implementor](../pbi-implementor.md).

## Invocation Model
- Worker agents are hidden from direct chat selection with `user-invokable: false`.
- Worker agents are protected from general model invocation with `disable-model-invocation: true`.
- Coordinator explicitly whitelists allowed workers via frontmatter `agents:`.

## Why this setup
- Keeps coordinator context focused.
- Enables safe specialization by layer.
- Supports parallel subagent execution for independent subtasks.
