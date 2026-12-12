# AI chat history

The brief asks for every AI session used on this assessment, exactly as the tool saved it. The files in this folder are not summarised, reformatted or edited. The only changes allowed are redactions of credentials, personal information (such as email addresses) and local file paths, which the brief permits. Each redaction replaces the text with `[REDACTED]` and leaves the JSON valid.

## Tools used

| Tool | Used for | Where the transcript comes from |
|---|---|---|
| **Claude Code** (Anthropic; model Claude Opus 5.5) | Planning, research, spec, plan, TDD implementation, debugging | Raw session files that Claude Code writes on the developer's machine: `%USERPROFILE%\.claude\projects\<project-folder-slug>\<session-id>.jsonl`, plus `<session-id>\subagents\*.jsonl` for subagents launched in that session (e.g. documentation fetches). |
| Claude Code plugins and skills used inside those sessions | Agent Skills (`/spec`, `/plan`), Karpathy guidelines; Neon and Vercel connectors (read-only documentation and region lookups) | They run inside the Claude Code session, so they appear in the same `.jsonl` files. They have no separate transcript. |

## How the files get here

A session's `.jsonl` file is complete only after the session ends. So the **first task of every phase** copies the previous phase's session files into this folder unchanged:

```
prompts/
  phase-1-planning/<session-id>.jsonl
  phase-1-planning/<session-id>/subagents/*.jsonl
  phase-2-.../
```

After copying, search the files for anything that must be redacted, such as email addresses or any credential.

## Index

| Phase | Session id | Contents |
|---|---|---|
| 1. Planning and research | `f8a40809-09d0-4850-840d-1c3e8e01e71c` | Environment check, repository setup, research, SPEC.md, PLAN.md (copied in at the start of Phase 2) |
