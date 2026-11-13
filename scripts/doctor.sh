#!/usr/bin/env bash
# BurnCheck dev setup check. Run: bash scripts/doctor.sh
ok=0; miss=0
check() { # name, command, version-cmd, min-hint
  if command -v "$2" >/dev/null 2>&1; then
    printf "  \033[32m✓\033[0m %-14s %s\n" "$1" "$(eval "$3" 2>&1 | head -1)"; ok=$((ok+1))
  else
    printf "  \033[31m✗\033[0m %-14s missing  ->  %s\n" "$1" "$4"; miss=$((miss+1))
  fi
}
echo "Tools"
check "Homebrew"    brew   "brew --version"            "see https://brew.sh"
check "Git"         git    "git --version"             "brew install git"
check "Java (21)"   java   "java -version"             "brew install --cask temurin@21"
check "Node (LTS)"  node   "node --version"            "brew install fnm && fnm install --lts"
check "pnpm"        pnpm   "pnpm --version"            "npm i -g pnpm"
check "AWS CLI"     aws    "aws --version"             "brew install awscli"
check "AWS CDK"     cdk    "cdk --version"             "npm i -g aws-cdk"
check "Firebase"    firebase "firebase --version"      "npm i -g firebase-tools"
check "GitHub CLI"  gh     "gh --version"              "brew install gh"
check "Docker"      docker "docker --version"          "open -a Docker (first launch installs the CLI)"
check "Claude Code" claude "claude --version"          "curl -fsSL https://claude.ai/install.sh | bash"
echo
echo "Versions that matter"
if command -v java >/dev/null; then
  jv=$(java -version 2>&1 | head -1 | sed -E 's/.*"([0-9]+).*/\1/')
  [ "$jv" = "21" ] && echo "  ✓ Java 21 active" || echo "  ! Java $jv active. Need 21: export JAVA_HOME=\$(/usr/libexec/java_home -v 21)"
fi
if command -v node >/dev/null; then
  nv=$(node --version | sed -E 's/v([0-9]+).*/\1/')
  [ "$nv" -ge 22 ] && echo "  ✓ Node $nv" || echo "  ! Node $nv is old. fnm install --lts && fnm default lts-latest"
fi
echo
echo "Accounts and sign-ins"
if command -v aws >/dev/null; then
  aws sts get-caller-identity --query Account --output text >/dev/null 2>&1 \
    && echo "  ✓ AWS CLI signed in (account $(aws sts get-caller-identity --query Account --output text))" \
    || echo "  ✗ AWS CLI not signed in -> aws configure sso   (see GETTING_STARTED.md step 3)"
fi
command -v gh >/dev/null && { gh auth status >/dev/null 2>&1 && echo "  ✓ GitHub CLI signed in" || echo "  ✗ GitHub CLI not signed in -> gh auth login"; }
command -v firebase >/dev/null && { firebase projects:list >/dev/null 2>&1 && echo "  ✓ Firebase signed in" || echo "  ✗ Firebase not signed in -> firebase login"; }
command -v docker >/dev/null && { docker info >/dev/null 2>&1 && echo "  ✓ Docker running" || echo "  ✗ Docker installed but not running -> open -a Docker"; }
[ -d "/Applications/IntelliJ IDEA.app" ] && echo "  ✓ IntelliJ IDEA installed" || echo "  ✗ IntelliJ IDEA missing"
echo
echo "$ok tools found, $miss missing."
