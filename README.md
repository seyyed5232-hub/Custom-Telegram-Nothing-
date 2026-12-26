# Telegram Dot

A community-maintained, unofficial Telegram X-based Android client with a custom Dot visual identity.

This repository is the **build and customization layer**, not a full copy of Telegram X. The upstream Telegram X source is checked out at a pinned tag during GitHub Actions builds, then project-specific assets and patches are applied.

## Build

- Main workflow: [`.github/workflows/build.yml`](.github/workflows/build.yml)
- Upstream source: [TGX-Android/Telegram-X](https://github.com/TGX-Android/Telegram-X)
- Pinned upstream tag: `v0.28.3.1785`
- Current application ID: `org.telegramx.nothing`
- Display name configured by the build: `Telegram Dot`

Builds are manual-only. A build is started only after explicit user approval and manual dispatch; pushes and commits never trigger a build.

## Repository layout

- `.github/workflows/` — active build and maintenance workflows.
- `assets/fonts/` — font files used by build customization.
- `assets/icons/` — launcher and vector icon assets.
- `overlay/app/src/main/java/` — Java source overlays copied into the upstream Telegram X tree.
- `overlay/app/src/main/other/` — additional upstream app resources, including themes.
- `README.md` and `ROADMAP.md` — project documentation and development status.
- Root-level `debug.keystore` and `google-services.json` remain where the current workflow expects them; review their handling before changing build/signing configuration.

## Development rules

- Work on topic branches; do not commit directly to `main`.
- Keep the upstream Telegram X tag pinned and update it only as a separate, tested task.
- Keep the application ID stable unless an explicit migration plan is approved.
- Never commit API hashes, signing passwords, private keys, or other secrets.
- Record build results and device-test results against the exact commit.

See [ROADMAP.md](ROADMAP.md) for current status and next steps.

Telegram Dot is an unofficial independent project and is not affiliated with or endorsed by Telegram or Nothing Technology Limited.

