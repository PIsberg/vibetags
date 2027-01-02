#!/usr/bin/env bash
# Reset all AI config files to empty (preserves files so processor opt-in stays active).
# Use this before a clean compile to verify the processor regenerates all content.
set -eu

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

AI_FILES=(
  ".cursorrules"
  "CLAUDE.md"
  ".aiexclude"
  # NOTE: AGENTS.md is intentionally NOT reset. Because this example ships other AI config
  # files, VibeTags treats AGENTS.md as a hand-authored pointer (sole-file fallback rule) and
  # never regenerates it — clearing it here would permanently blank the pointer.
  "QWEN.md"
  ".qwenignore"
  ".qwen/commands/refactor.md"
  ".github/copilot-instructions.md"
  "llms.txt"
  "llms-full.txt"
  ".cursorignore"
  "CONVENTIONS.md"
  ".aiderignore"
  ".aider.conf.yml"
  ".gemini/styleguide.md"
  ".greptile/rules.md"
  # NOTE: greptile.json is intentionally NOT reset. It is the example's hand-configured review
  # settings, which is what it exists to demonstrate VibeTags leaving alone; VibeTags owns only a
  # span inside two of its values, and every compile rewrites that span whole.
  # .greptile/config.json is NOT reset for the same reason: hand-set review settings, with
  # VibeTags owning only a span inside its ignorePatterns value (#651).
  ".windsurfrules"
  ".rules"
  # v0.8.0 platforms
  ".rooignore"
  ".continueignore"
  ".augmentignore"
  ".kiroignore"
  ".geminiignore"
  ".tabnineignore"
  "TABNINE.md"
  "CODEBUDDY.md"
  ".cursor/BUGBOT.md"
  ".gitlab/duo/mr-review-instructions.yaml"
  ".coderabbit/instructions/vibetags.md"
  ".devinignore"
  ".codeiumignore"
  # v0.9.6 platforms
  "GEMINI.md"
  # v0.9.7 platforms
  ".junie/guidelines.md"
  ".junie/AGENTS.md"
  # Context-packer ignore files
  ".repomixignore"
  ".gitingestignore"
  ".gptignore"
  # AI pull-request reviewers
  ".coderabbit.yaml"
  ".pr_agent.toml"
  # Modes
  ".roomodes"
  # Claude Code local override and Skill
  "CLAUDE.local.md"
  ".claude/skills/vibetags-guardrails/SKILL.md"
  # 2026-09 platform sweep
  ".goosehints"
  ".agents/skills/vibetags-guardrails/SKILL.md"
  "replit.md"
  # Routing target for test-code guardrails; only a test-compile round writes to it
  "TESTING.md"
)

echo "Resetting AI config files in: $SCRIPT_DIR"
for f in "${AI_FILES[@]}"; do
  path="$SCRIPT_DIR/$f"
  if [ -f "$path" ]; then
    > "$path"
    echo "  cleared: $f"
  fi
done

# Remove the per-file write cache so the next compile is a full cold rebuild.
if [ -f "$SCRIPT_DIR/.vibetags-cache" ]; then
  rm "$SCRIPT_DIR/.vibetags-cache"
  echo "  removed: .vibetags-cache"
fi

# Sweep any stale backup files left over from before 0.5.6's atomic-move switch.
# The current writer never creates these, but old checkouts might.
find "$SCRIPT_DIR" -type f -name "*.bak" -exec rm -v {} + 2>/dev/null || true

# Cleanup granular rules in directories. Kept in step with ServiceRegistry by
# ExampleResetScriptCoverageTest: every directory this example opts into must appear here,
# or a reset silently leaves the last build's rule files in place.
for dir in ".cursor/rules" ".trae/rules" ".roo/rules" ".windsurf/rules" ".continue/rules" ".tabnine/guidelines" ".claude/rules" ".github/instructions" ".kiro/steering" ".grok/rules" ".agents/rules" ".aiassistant/rules" ".augment/rules" ".qwen/rules" ".codebuddy/rules" ".qoder/rules" ".openhands/skills" ".gemini/rules" ".devin/rules" ".clinerules"; do
  if [ -d "$SCRIPT_DIR/$dir" ]; then
    echo "  cleaning granular rules in: $dir"
    find "$SCRIPT_DIR/$dir" -type f \( -name "*.mdc" -o -name "*.md" \) -exec rm {} +
  fi
done

echo "Done. All present AI config files cleared and granular rules removed."
