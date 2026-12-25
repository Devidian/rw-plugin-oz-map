# AGENTS.md

## Ownership

OZ Map owns terrain presentation, viewport transforms and per-world exploration.
Read PLANS.md for the active milestone and backlog. Preserve server-side
masking, per-player isolation, bounded tile work and shared erasure.
The renderer owns tile publication. OZ Tools owns shared UI and settings.
Keep this checkout independently buildable.

## Mandatory Workflow Rules
- Preserve the Java 25 baseline.
- Preserve Maven-based build and packaging behavior.
- Preserve GitHub tag-release compatibility.
- Keep generated plugin repositories autonomous.
- Route shared UI, i18n, settings, persistence, file-watching, and logger
  conventions through `rw-plugin-oz-tools` unless a repository-local need is
  explicitly documented.
- Follow `.codex/agents/*.toml` for local agent roles, task classes, context loading, and escalation.
- Follow `docs/policies/repository-policy.md` for reusable governance rules.
- Keep `README.md`, `HISTORY.md`, and `PLANS.md` aligned with structural changes.
- The `plugin.yml` entry class is the sole Rising World `Listener` and the only
  object passed to `registerEventListener(...)`.
- Keep the entry class thin: lifecycle wiring, listener registration, and
  delegation only. Event methods may only dispatch to focused handler/service
  classes; feature workflows, persistence, UI construction, integration code,
  and non-trivial event handling belong in thematic subpackages.
- Do not let delegated classes implement `net.risingworld.api.events.Listener`.
- New plugins must be created by adapting rw-plugin-maven-template, not by recreating a
  separate skeleton. Rename template packages, classes, assets, descriptor
  metadata, documentation, and player-facing labels to match the feature.
- Preserve the supplied template classes and their responsibilities. Do not
  remove them or replace their logic with a parallel implementation without a
  documented technical reason.
- Keep configuration in the supplied `PluginSettings` class and settings-file
  structure. Do not replace plugin settings with a `record` or a second
  configuration model.

## Validation
- Run `mvn -B -DskipTests package` for build-impacting changes.
- Run `mvn -B test` when tests exist.
- Review `.github/workflows/*` when release behavior or artifact names change.
- Coordinate reusable conventions with the Maven template owner.

## CodeMap

For unfamiliar modules and cross-repository impact, start at [the local CodeMap](.codemap/README.md) and use the [CodeMap skill](.agents/skills/codemap/SKILL.md). Verify relevant source and update and validate affected entries when indexed information changes.

## Temporary resources — definition of done

- Every agent owns its scratch files, processes and delegated work. Pass these
  rules to every delegate. Use a private `mktemp -d` run under an absolute
  `RW_TEMP_ROOT` (default `${XDG_CACHE_HOME:-$HOME/.cache}/risingworld/runs`)
  outside Git or explicitly ignored. Record task, owner and state in RUN,
  assign unique subdirectories and track shared users until the last exits.
- Reuse safe persistent Maven, Yarn and npm caches. Serialize conflicting
  installs or isolate divergent artifacts, SNAPSHOTs and clean verification.
  Never routinely copy whole caches. Remove temporary stores after use.
- At last use, including failure or cancellation, stop owned services and
  remove disposable outputs. Use teardown where safe. Automate deletion only
  inside verified owned scratch areas. Never sweep TMPDIR, shared caches,
  active or foreign runs, or delete by age. Before removing clones or worktrees
  verify delivery, dirty files, local-only history and other users. Preserve
  needed work and branches. Use `git worktree remove`, never recursive deletion
  of registered trees. Review stale registrations before pruning.
- Verify delegates finished, cleanup and Git registrations before closing.
  Report cleanup even if empty. List each required recovery item or blocker
  with absolute path, task, owner, reason, approximate size and cleanup date
  or trigger. Recheck at that point. Unresolved cleanup stays open.
