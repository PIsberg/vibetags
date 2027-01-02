# VibeTags: Supported output files

Part of the `vibetags-usage` skill; [SKILL.md](../SKILL.md) holds setup and the element cheat sheet.

## Supported Output Files

| File(s) | Platform |
|---|---|
| `CLAUDE.md` | Claude / Claude Code |
| `CLAUDE.local.md` | Claude Code (local override) |
| `.claude/rules/*.md` | Claude Code (granular per-class rules) |
| `.claude/skills/vibetags-guardrails/SKILL.md` | Claude Code (Skill) |
| `.cursorrules`, `.cursorignore` | Cursor (traditional) |
| `.cursor/rules/*.mdc` | Cursor (granular per-class rules) |
| `.windsurfrules` | Devin Desktop, formerly Windsurf (traditional, legacy) |
| `.windsurf/rules/*.md` | Devin Desktop, formerly Windsurf (granular per-class rules, fallback directory) |
| `.devin/rules/*.md` | Devin Desktop (granular per-class rules, preferred directory, `trigger: glob`) |
| `.devin/rules/+vibetags-safety.md`, `.windsurf/rules/+vibetags-safety.md` | Devin Desktop (written with each directory: the always-on safety tier, `trigger: always_on`) |
| `.devinignore` | Devin Desktop (exclusion list) |
| `.trae/rules/*.md` | TraeCode, formerly Trae IDE (granular per-class rules; can also import `AGENTS.md` and `CLAUDE.md` behind a settings toggle) |
| `CONVENTIONS.md`, `.aider.conf.yml`, `.aiderignore` | Aider |
| `.roo/rules/*.md`, `.rooignore` | Zoo Code (fork of the retired Roo Code; reads the same paths) |
| `QWEN.md`, `.qwen/commands/refactor.md`, `.qwenignore` | Qwen |
| `.qwen/rules/*.md` | Qwen Code (granular per-class rules, `paths:` front matter) |
| `GEMINI.md`, `.aiexclude`, `.geminiignore` | Gemini (`.aiexclude` is Gemini Code Assist's, `.geminiignore` Gemini CLI's) |
| `.gemini/styleguide.md` | Gemini Code Assist (GitHub PR reviewer) |
| `.greptile/rules.md` | Greptile (AI PR reviewer) |
| `.greptile/config.json` | Greptile (`@AIIgnore` paths; VibeTags owns only a span inside `ignorePatterns`) |
| `greptile.json` | Greptile (legacy form; VibeTags owns only a span inside `instructions` and `ignorePatterns`) |
| `AGENTS.md`, `.codex/rules/` | Codex CLI |
| `.github/copilot-instructions.md` | GitHub Copilot |
| `.github/instructions/*.instructions.md` | GitHub Copilot (granular per-class rules) |
| `.rules` | Zed Editor |
| `.continue/rules/*.md`, `.continueignore` | Continue. **Deprecated**: the product ended; removed in the next major version |
| `.tabnine/guidelines/*.md` | Tabnine (granular per-class rules) |
| `TABNINE.md`, `.tabnineignore` | Tabnine CLI |
| `llms.txt` | llms.txt standard (a website convention; point a tool at it by hand) |
| `llms-full.txt` | **Deprecated** (#1071): no tool documents reading it; replaced by `llms.txt`, removed in the next major version |
| `.codeiumignore` | Codeium (Devin Desktop reads it under this legacy name) |
| `.clinerules/*.md` | Cline AI assistant (granular per-class rules, `paths:` front matter) |
| `.clinerules/+vibetags-safety.md` | Cline AI assistant (written with the directory: the always-loaded safety tier, no front matter) |
| `.junie/AGENTS.md` | JetBrains Junie (checked first; not the root `AGENTS.md`) |
| `.junie/guidelines.md` | JetBrains Junie (legacy, still supported) |
| `.kiro/steering/*.md`, `.kiroignore` | Amazon Kiro (granular per-class rules, `inclusion: fileMatch`; exclusion list) |
| `CODEBUDDY.md`, `.codebuddy/rules/*.md` | CodeBuddy (aggregate; granular per-class rules) |
| `.qoder/rules/*.md` | Qoder (granular per-class rules, `trigger: glob`) |
| `.openhands/skills/*.md` | OpenHands (granular per-class rules, `paths:` front matter) |
| `.grok/rules/*.md` | Grok Build (granular per-class rules) |
| `.agents/rules/*.md` | Antigravity (granular per-class rules, `trigger: glob`) |
| `+vibetags-safety.md` in `.agents/rules/`, `.kiro/steering/`, `.qoder/rules/`, `.openhands/skills/` | Written with each directory: the always-loaded safety tier, or a pointer to the aggregate that carries it |
| `.aiassistant/rules/*.md` | JetBrains AI Assistant (granular per-class rules) |
| `.augment/rules/*.md` | Augment Code (granular per-class rules) |
| `.goosehints` | goose (Block) |
| `TESTING.md` | No tool reads it by name. Routing target: a round that compiles test code writes its non-safety guardrails here instead of into the always-loaded files, which keep the six safety annotations and gain a pointer |
| `.coderabbit.yaml` | CodeRabbit (AI PR reviewer). Not written into a file that sets `version: 3`; the build warns |
| `.coderabbit/instructions/vibetags.md` | CodeRabbit, `version: 3` or `version: 2`; use it instead of `.coderabbit.yaml`, not beside it. Build before committing it: CodeRabbit stops the review on an empty one. Kept under CodeRabbit's 20,000 characters, and the build warns with the number of guardrails left out |
| `.cursor/BUGBOT.md` | Cursor Bugbot (AI PR reviewer) |
| `.gitlab/duo/mr-review-instructions.yaml` | GitLab Duo Code Review. Not written into a file with an `instructions:` list of its own; the build warns |
| `.pr_agent.toml` | Qodo/Codium PR-Agent (AI PR reviewer) |
| `.roomodes` | Zoo Code (fork of the retired Roo Code; reads the same paths), "VibeTags Architect" custom mode |
| `.repomixignore` | Repomix (context packer) |
| `.gitingestignore` | Gitingest (context packer) |
| `.gptignore` | GPT context packer |
