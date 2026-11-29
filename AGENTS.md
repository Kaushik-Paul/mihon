# Mihon

## Code

- Android app in Kotlin and Jetpack Compose, split into Gradle modules (`app`, `domain`, `data`,
  `presentation-core`, `source-api`, ...).
- Comment only a non-obvious why: a constraint, a workaround or a decision the code can't show, as short as it can
  be. Short KDoc is fine on any declaration whose purpose its name doesn't make clear. No comments that restate the
  code, no section banners, no TODOs without an issue.
- No speculative abstractions, settings or "just in case" error handling.
- Every file holding substantial code copied from elsewhere names its source, copyright holders and licence in
  its header, wherever the code lands: `// From <repo url>` for a verbatim copy or `// Adapted from <repo url>` for
  code that was modified, split or taken partially, followed by `// Copyright <holders>, <licence>`. A source file
  that already has such a header keeps it. Licence texts reach users through the app's licences screen, not the
  repo.

## Scope

- Stay on the task and match the surrounding code. Report unrelated issues instead of fixing them.
- Don't touch `gradle/` unless asked.

## Verification

Run `./gradlew check` before committing and fix what fails; never skip or disable a check. If you can't run it,
stop and tell the user.

## Commits

- One concern per commit; each compiles on its own.
- Imperative title in the style of the history, e.g. `Restore the window size on launch`. Body only for context
  the title can't carry.

## Pull requests

When asked to open a PR, end its description with a collapsed summary of the prompt: what the user asked for and
the decisions they made along the way.

```markdown
<details>
<summary>Prompt summary</summary>

...
</details>
```

## AI disclosure

Attribute every commit by where its ideas came from, not who typed or reviewed it. A change has four elements:

- **Cause**: what is wrong, or the concrete behavior needed. Restating the request doesn't count.
- **Approach**: how the change solves it.
- **Design**: structure and where code lives.
- **Correctness**: bugs, edge cases or constraints caught before the change was final.

The user supplied an element only if they gave its content or the reason that decides it, e.g. "put it in the
cache, not the provider". Requests, approvals, rejections without a reason, and naming or style nits don't count.

| Tier | When | Author | Trailer |
| --- | --- | --- | --- |
| 1 | User supplied the cause or the approach | User | none |
| 2 | Agent supplied both; user supplied another element | Agent | `Co-authored-by: <user> <email>` |
| 3 | User supplied no element | Agent | none |

- Agent author: `git commit --author="<agent name> <agent noreply email>"`, with your own name and no-reply
  address. Never use the user's identity as author for tiers 2 and 3.
- Decide the tier yourself and apply it; don't announce it or ask the user to confirm it. If unsure, use the lower
  one. Re-check it when amending. Never amend pushed commits.

## This fork

`Kaushik-Paul/mihon` is a personal fork, released as "Mihon K" (`app.mihon.kaushik`). It adds deleting local source
chapters and manga folders, and rebuilds itself on every upstream release.

- `main` mirrors upstream `main`; never commit to it. `local-delete`, the default branch, holds the fork's commits on
  top of the upstream release tag it's built on.
- Changes go as one small PR per concern into `local-delete`, rebase-merged so commits and authors stay as they are.
  A task touching several concerns opens several PRs, not one combined PR. Pass `-R Kaushik-Paul/mihon` to `gh`: in a
  fork it defaults to upstream.
- A task ends with its changes released. Once `fork_check.yml` passes, rebase-merge the PRs without waiting to be
  asked, then follow the `fork_release.yml` run they start until it publishes the APK, and fix it if it fails.
- `./gradlew check` can't run locally (JDK 8 only). `fork_check.yml` runs it on every pull request, which stands in
  for running it before committing.
- Don't reference upstream issues or PRs in commit messages: every automatic rebase recreates the commits, so each one
  would show up in that issue's timeline again.

### Releases

`fork_release.yml` runs daily, on pushes to `local-delete` and on demand. It mirrors `main`, rebases `local-delete`
from its upstream tag onto upstream's latest published release. When anything outside `.github/` and Markdown files
changed since the last fork release, it publishes `<upstream tag>-k<n>` with the arm64-v8a APK.

- `n` restarts at 1 for each upstream version; the in-app updater compares the tag's numbers in order.
- The build passes `-PversionNameSuffix=-k<n>` so the installed version matches the tag, and
  `-Pinclude-telemetry=false` because the Firebase config only knows `app.mihon`.
- Secrets: `SIGNING_KEY`, `KEY_STORE_PASSWORD`, `KEY_PASSWORD` and `ALIAS` are the release key (see Signing key).
  `SYNC_TOKEN` is a fine-grained PAT with contents and workflows write access, because
  `GITHUB_TOKEN` can't push upstream's workflow changes. A run failing to push usually means it expired.
- Upstream's `build.yml`, `release.yml` and `update_website.yml` are disabled in the fork's Actions settings; leave
  the files unchanged so they don't conflict.

### Signing key

Android only installs an update signed with the same key, so losing it means reinstalling Mihon K. GitHub secrets
can't be read back; the owner's copy is the Bitwarden secure note "Mihon K signing key". It holds the PKCS12 keystore
as one base64 line, its password (also the key password), the alias `mihon-k` and the certificate's SHA-256
fingerprint, `4B:1F:A4:13:AC:71:CE:8D:AA:16:77:B2:CD:49:45:DC:F5:45:4F:2F:9D:74:49:59:2E:C6:D6:A0:0F:86:CF:C6`.

To restore it, save the base64 line as `key.txt`, run `base64 -d key.txt > mihon-k-release.p12`, compare the
fingerprint from `keytool -list -storetype PKCS12 -keystore mihon-k-release.p12`, then set the secrets again:
`base64 -w0 mihon-k-release.p12 | gh secret set SIGNING_KEY -R Kaushik-Paul/mihon`, the note's password as
`KEY_STORE_PASSWORD` and `KEY_PASSWORD`, and `mihon-k` as `ALIAS`. Pass the password on stdin, never on the command
line, and never commit the keystore.

### Fixing a failed sync

A rebase conflict fails the release run and keeps the last release. Expect one whenever upstream reworks code the fork
touches, such as v0.22.0, whose library and manga screens changed after v0.21.3.

1. `git fetch origin` and `git fetch --tags upstream`, then find the tags:
   `latest=$(gh api repos/mihonapp/mihon/releases/latest --jq .tag_name)` and
   `base=$(git tag --merged origin/local-delete --list 'v*' --sort=-v:refname | grep -v -- -k | head -n 1)`.
2. `git switch -c sync-$latest origin/local-delete && git rebase --onto $latest $base`. Resolve each conflict so
   every commit still compiles and keeps its author. Commits whose change upstream already made become empty and drop
   out.
3. Push `$latest` as a temporary base with `git push origin "$latest^{commit}:refs/heads/base-$latest"`, push the
   branch and open a PR from `sync-$latest` into `base-$latest`. Its diff is just the fork's commits, and
   `fork_check.yml` checks them.
4. Once it passes and the owner agrees, run `git push --force-with-lease origin sync-$latest:local-delete`, close the
   PR and delete both branches. That push starts the release.
