# History / Changelog / Commitlog

<https://www.conventionalcommits.org/en/v1.0.0/>
## Unreleased

- Run without OZ plugins and optionally integrate shortcuts, Wallet transfers and event reporting.


## [0.2.1] - 2026-12-01 | Rising World 0.9.4

- Update the bundled Rising World PluginAPI and build configuration to 0.9.4.

## [0.2.0] - 2026-11-27 | Scoped Tools UI registration

- Release the template menu and settings, data and admin providers when the plugin is disabled. Requires OZ Tools 0.30.0.
- The Java 25 template includes Rising World PluginAPI 0.9.3.2.

## [0.1.0] - 2026-09-23 | JSON-only template runtime

- change: new plugins use the JSON-only world-settings lifecycle from OZ Tools and no longer include a legacy Properties reader.

## [0.0.3] - 2026-09-05 | PluginAPI compatibility

- build: update the bundled PluginAPI and Tools baseline for newly created plugins.

## [0.0.2] - 2026-08-05 | Template runtime baseline

- change: provide the synchronized optional Discord bridge with configured bot-language lookup
- refactor: make the plugin entry class a thin, sole Rising World event listener
  and delegate template runtime and event workflows to thematic classes
- docs: require new plugins to adapt and retain the template baseline, including
  the supplied `PluginSettings` configuration structure

## [0.0.1] - 2026-07-21

- change: rename template and shared menu icon keys to their final semantic names
- feat: adopt Plan 04 shortcut visibility and runtime standard conventions
- build: update the OZTools baseline dependency and CI checkout reference to `0.21.0`
- build: update the OZ Tools baseline dependency to `0.23.1`

- feat: add canonical optional WalletBridge scaffold and shared Info/Status radial-menu action
- refactor: route the template status command to the shared Tools Info/Status panel
- feat: scaffold shared Tools UI, indicator, info/status, grouped settings, and logger conventions
- refactor: remove feature-plugin integration helper stubs from the generic template baseline
- build: align template Tools dependency with 0.18.0 shared settings baseline
- feat: add admin-only `PluginSettings` metadata registration example
- feat: default `reloadOnChange` to true in template settings
- docs: add synchronized portfolio `DESIGN.md` baseline
- fix: restore colored one-line plugin welcome message
- docs: standardize agent prompts, PR checklist, and runtime smoke-test guidance
- build: add API verification helper and stricter CI/release validation flow
- build: package only `README.md` and `HISTORY.md` into release artifacts
