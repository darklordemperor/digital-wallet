# GEMINI.md

Read and follow [AGENTS.md](./AGENTS.md) and [PROGRESS.md](./PROGRESS.md) before making any changes in this repository.

## Quick Reference for Gemini / Antigravity
- **Language**: Explain in Thai; keep code identifiers, file paths, SQL, and technical terms in English.
- **Plan first**: Show a concise plan and wait for user OK before starting the next build-order step.
- **Windows PowerShell 5.1**: Use `;` (not `&&`), `.\mvnw.cmd`, and `npm.cmd` when running commands on Windows.
- **Verification**:
  - Backend: `.\mvnw.cmd spotless:apply checkstyle:check verify`
  - Frontend: `npm.cmd run lint; npm.cmd run format:check; npm.cmd test -- --watch=false; npm.cmd run build`
- **Handoff**: Update `PROGRESS.md` after finishing each step so sibling or future agents can continue seamlessly.
