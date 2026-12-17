# CLAUDE.md

Read and follow [AGENTS.md](./AGENTS.md) and [PROGRESS.md](./PROGRESS.md) before making any changes in this repository.

## Quick Reference for Claude Code
- **Language**: Explain in Thai; keep code identifiers, file paths, SQL, and technical terms in English.
- **Plan first**: Show a short plan and wait for user approval before scaffolding or starting a new build-order step.
- **No JPA**: Use Spring `JdbcClient` with hand-written SQL only.
- **Enforced Architecture**: Run `.\mvnw.cmd spotless:apply checkstyle:check verify` in `backend/` (covers Spotless, Checkstyle, ArchUnit, Testcontainers PostgreSQL 18, and JaCoCo).
- **Frontend Verification**: Run `npm run lint && npm run format:check && npm test -- --watch=false && npm run build` in `frontend/` (on Windows PowerShell 5.1, use `;` instead of `&&` and `npm.cmd`).
- **Handoff**: Update `PROGRESS.md` whenever a build-order step is completed so other agents have an accurate snapshot.
