#!/usr/bin/env bash
# One-shot dev setup for BurnCheck on macOS (Apple Silicon).
# Run from the project folder:  bash scripts/setup-mac.sh
# Safe to re-run: it skips anything already installed.
set -uo pipefail
cd "$(dirname "$0")/.."
say() { printf "\n\033[1;33m==> %s\033[0m\n" "$1"; }

case "$PWD" in
  "$HOME/Desktop"*|"$HOME/Documents"*)
    echo "Note: this folder is under Desktop/Documents. If iCloud 'Desktop & Documents' sync is on,"
    echo "move it to ~/Projects first (iCloud struggles with node_modules). Continuing in 5s..."; sleep 5;;
esac

if ! command -v brew >/dev/null; then
  say "Installing Homebrew"
  /bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)"
  eval "$(/opt/homebrew/bin/brew shellenv)"
fi

say "Java 21 (Temurin) - macOS may ask for your password"
/usr/libexec/java_home -v 21 >/dev/null 2>&1 || brew install --cask temurin@21

say "fnm, AWS CLI, GitHub CLI"
for f in fnm awscli gh; do brew list "$f" >/dev/null 2>&1 || brew install "$f"; done

say "Node LTS via fnm"
grep -q 'fnm env' ~/.zshrc 2>/dev/null || echo 'eval "$(fnm env --use-on-cd)"' >> ~/.zshrc
eval "$(fnm env)"
fnm install --lts && fnm default lts-latest && fnm use lts-latest
grep -q 'java_home -v 21' ~/.zshrc 2>/dev/null || echo 'export JAVA_HOME=$(/usr/libexec/java_home -v 21)' >> ~/.zshrc
export JAVA_HOME=$(/usr/libexec/java_home -v 21)

say "pnpm, AWS CDK, Firebase CLI"
npm i -g pnpm aws-cdk firebase-tools

say "Claude Code"
command -v claude >/dev/null || curl -fsSL https://claude.ai/install.sh | bash

say "Docker Desktop (first launch finishes its setup)"
open -a Docker || echo "Docker.app not found. Install it from docker.com"

say "Git repo"
if [ ! -d .git ]; then
  git init -b main
  git add . && git commit -m "chore: project docs, brand assets and setup scripts" || true
fi

say "Checking everything"
bash scripts/doctor.sh
echo
echo "Done. Open a NEW terminal tab (so ~/.zshrc reloads), then follow docs/GETTING_STARTED.md step 5."
