# AI chat history

The brief asks for every AI session used on this assessment, exactly as the tool saved it. The files in this folder are not summarised, reformatted or edited. The only changes allowed are redactions of credentials and secrets, personal email addresses, and local paths that reveal the Windows user name. Each redaction replaces the text with `[REDACTED]` and leaves the JSON valid. The `noreply` addresses in commit trailers are kept: `noreply@anthropic.com`, and `AI@users.noreply.github.com` where older transcripts quote it. Neither is a personal address (D-18).

On 12 Dec 2026 every commit's trailer was corrected to `noreply@anthropic.com` in one approved history rewrite. Commit hashes in transcripts written before then are the pre-rewrite ones. The same commits keep their subjects, dates and file contents, so match them by subject (D-18).

## Tools used

| Tool | Used for | Where the transcript comes from |
|---|---|---|
| **Claude Code** (Anthropic; model Claude Opus 5.5) | Planning, research, spec, plan, TDD implementation, debugging | Raw session files that Claude Code writes on the developer's machine: `%USERPROFILE%\.claude\projects\<project-folder-slug>\<session-id>.jsonl`, plus `<session-id>\subagents\*.jsonl` for subagents launched in that session (e.g. documentation fetches). |
| Claude Code plugins and skills used inside those sessions | Agent Skills (`/spec`, `/plan`, `/build`, `/test`, `/review`), Karpathy guidelines; Neon and Vercel connectors (read-only documentation and region lookups) | They run inside the Claude Code session, so they appear in the same `.jsonl` files. They have no separate transcript. |
| **Claude on claude.ai** (chat) | Planning and writing the prompts given to Claude Code for each phase | The candidate exports this conversation from claude.ai and adds it here by hand (e.g. `prompts/claude-ai-planning-chat/`). |

## How the files get here

A session's `.jsonl` file is complete only after the session ends, and a session must never copy its own transcript. So the **first task of every phase** copies the **previous** phase's finished session files into this folder unchanged, then redacts with a script:

```
prompts/
  phase-1-2-planning-and-backend/<session-id>.jsonl
  phase-1-2-planning-and-backend/<session-id>/subagents/*.jsonl
  phase-3-.../
```

## Index

| Phases | Session id | Contents | Copied in |
|---|---|---|---|
| 1 Planning and 2 Backend | `f8a40809-09d0-4850-840d-1c3e8e01e71c` | Phase 2 was started in the same session as Phase 1 (see `docs/decisions.md` D-16). Covers environment, setup, research, SPEC.md, PLAN.md, then the whole backend build. | At the start of Phase 3, from a new session |
| claude.ai planning chat | (export) | Prompt planning for every phase | Added by the candidate |
