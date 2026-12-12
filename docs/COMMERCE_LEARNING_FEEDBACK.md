# Commerce Evolution editor and deterministic feedback

Base: PR #47, stability commit 748b9df. Do not merge Main or accept this follow-up until both #47 and this branch have passed their full CI.
 
## Editor
- Reuse existing CodeMirror and Java language support, no new package or external AI call. Syntax highlighting, indentation, editor history and basic completion; no Java language server, semantic type checking or IDE-grade completion. Plain textarea fallback remains.
- UTF-8 byte counts match the server limits (1–30 files, 16KB/file, 120KB total, no blank file). Invalid source disables submission. Compiler/test results remain authoritative.
- Explicit local draft save/restore preserved. Warn on browser unload with unsaved changes; in-app navigation may still lose unsaved changes, so save before closing the workspace. No automatic overwrite.
- Select a server attempt to compare added, deleted, modified and unchanged files with the current working copy. Read-only before/after panels; not a line-level diff or proof of authorship.

## Failure feedback
- A deterministic map covers all 18 existing contract IDs, divided into V1 (5), V2 (6), V3 (7).
- Only failed/error cases expose optional diagnostic prompts, reproduction checks and links to existing Spring course concepts. Prior-version failures are labeled as regression contracts. Unknown case IDs are displayed without invented hints.
- Guidance describes possible checks rather than proven root causes and never generates a solution automatically. No changes to contract tests or passing gates. No AI tokens.
- React tests cover file switching, explicit submit, non-destructive comparisons, optional hints and limits. Built Chromium smoke exercises the actual editor with mocked API. Real server/Docker tests remain separate.

## Remaining
- Full #47 and follow-up CI, actual user H2 file backup/migration and Windows environment still need confirmation as appropriate.
- V4 orders/inventory, recurring failure recommendations and long-term curriculum automation remain separate future work. This change does not add DB tables or modify existing user data.
