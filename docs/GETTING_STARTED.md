# Getting started: from an empty Mac to the first prompt

This is everything you need before running prompt 0 in `PROMPTS.md`. Plan on about 2 hours, most of it waiting for installs and sign-ups.

## What your Mac already has (checked 13 Nov 2026)

| Thing | Status | Note |
|---|---|---|
| Homebrew | ✓ installed | It only has git and curl so far |
| Git | ✓ via Homebrew | |
| IntelliJ IDEA | ✓ installed | Make sure it's Ultimate (free with the JetBrains student pack). Community has no Spring or Next.js support |
| Docker Desktop | ✓ installed | Open it once so the CLI gets installed. Testcontainers needs it running |
| Android Studio | ✓ installed | Needed later, for prompt 17 |
| Figma desktop | ✓ installed | |
| Java 21 (JDK) | ✗ no system JDK | IntelliJ may have downloaded its own. Install one system-wide anyway |
| Node.js + pnpm | ✗ not found | |
| AWS CLI | ✗ not found | There's no `~/.aws` folder either |
| AWS CDK, Firebase CLI, GitHub CLI | ✗ not found | |
| Claude Code CLI | ✗ not found | There's no `~/.claude` folder, so it has never been run |

I could see app and Homebrew folders but not your shell, so run `bash scripts/doctor.sh` after step 1 to confirm everything.

## 1. Install the tools (about 20 min)

Fastest: `bash scripts/setup-mac.sh` from the project folder does all of this, then runs the doctor.
By hand, open Terminal and run:

```bash
brew install --cask temurin@21          # Java 21
brew install fnm awscli gh              # Node version manager, AWS CLI, GitHub CLI
echo 'eval "$(fnm env --use-on-cd)"' >> ~/.zshrc && source ~/.zshrc
fnm install --lts && fnm default lts-latest
npm i -g pnpm
npm i -g aws-cdk firebase-tools   # (pnpm installed on the line above)
curl -fsSL https://claude.ai/install.sh | bash   # Claude Code
open -a Docker                          # first launch finishes the Docker setup
```

Then run `bash scripts/doctor.sh`. Everything should show ✓ apart from the sign-ins, which you do next.

## 2. IntelliJ setup (10 min)

1. Settings › Plugins › Marketplace: install **Claude Code [Beta]**, then restart IntelliJ.
2. Project Structure › SDKs: add Temurin 21 (`/Library/Java/JavaVirtualMachines/temurin-21.jdk`).
3. Settings › Languages › JavaScript: set Node to the fnm one (`~/.local/state/fnm_multishells/...`, or just run `which node` in the terminal).
4. Optional but useful: install the **Tailwind CSS** and **Prettier** plugins.

## 3. AWS accounts (30 min)

You need two accounts. Organizations shares your credits across both.

1. Sign in to the account that holds your credits, as root. Turn on **MFA for root** if it's off.
2. Billing › Credits: check the credits are active and note their expiry date.
3. **AWS Organizations › Create organization.** Then **Add an AWS account › Create**:
   - `burncheck-dev`: this is where BurnCheck itself runs.
   - `burncheck-test-student`: a fake student account for testing scans. Put a few cheap leftovers in it, like an idle EBS volume and an unattached Elastic IP.

   By default, credits on the management account apply to member accounts. Check Billing › Credits › "Credit sharing" after creating them.
4. **Budgets:** create a $25/month budget with alerts at 50% and 80%.
5. **IAM Identity Center:** enable it, create a user for yourself with `AdministratorAccess` on both new accounts, and set up MFA. Don't create IAM access keys.
6. On your Mac:
   ```bash
   aws configure sso      # profile name: burncheck-dev
   aws sts get-caller-identity --profile burncheck-dev
   cd infra && cdk bootstrap --profile burncheck-dev   # infra/ exists since prompt 7; read docs/NOTES.md "First deploy" before running
   ```
7. **Region:** `ap-south-1` (Mumbai). Prompt 7 confirmed Aurora DSQL and Bedrock Nova Lite (`apac.amazon.nova-lite-v1:0`) there; see DECISIONS #31. Use it everywhere.

## 4. Other accounts and keys (20 min)

| What | Where | Why |
|---|---|---|
| Firebase project `burncheck` | console.firebase.google.com | Google sign-in, App Check, push (FCM). Turn on Google sign-in and App Check (reCAPTCHA Enterprise for web) |
| Groq API key | console.groq.com | The AI. Save it in AWS SSM later, never in the repo |
| GitHub | `gh auth login` | Repo and CI. Your account had a suspension in October: check you can create a private repo and run Actions before relying on it. If not, use a fresh account |
| Domain | Namecheap or Cloudflare (~$10-18/year) | Needed only before launch (prompt 16). Buy it once the name is final |
| JetBrains student pack | jetbrains.com/student | Free IntelliJ Ultimate |

## 5. Create the repo (10 min)

```bash
mkdir -p ~/Projects/burncheck && cd ~/Projects/burncheck
git init -b main
# copy in: CLAUDE.md, .mcp.json, docs/ (DESIGN.md, PROMPTS.md, GETTING_STARTED.md), brand/, scripts/
# export the spec doc as Markdown and save it as docs/SPEC.md
git add . && git commit -m "chore: project docs and brand assets"
gh repo create burncheck --private --source . --push
```

Open the folder in IntelliJ, open its terminal, and run `claude`. Then:
1. `/mcp` › figma › Authenticate.
2. `/ide` to confirm IntelliJ is connected.
3. Press Shift+Tab until you're in plan mode, then paste **prompt 0**.

## 6. Daily rhythm

- One prompt from PROMPTS.md per session, using plan mode first. Read the plan before saying yes.
- After each prompt: run the app, check it in both themes, then commit.
- Run `/clear` between prompts. CLAUDE.md reloads on its own.
- Keep a `docs/NOTES.md` of decisions and anything that surprised you. It makes interview stories easy later.

## What's not ready yet, and when you need it

| Item | Needed by |
|---|---|
| Final product name and domain | Prompt 16 (prod) |
| Privacy policy and terms text | Prompt 16 |
| Play Console account ($25 one-time) | Android release, after prompt 17 |
| BurnCheck's real AWS account ID in the setup guide (the designs use 111122223333 as a placeholder). It reaches the UI through `Link.scannerRoleArn` from the API | Prompt 11 |
