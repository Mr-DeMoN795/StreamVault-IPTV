# Contributing to StreamVault IPTV

## Branching

- Create feature branches from `main`.
- Use clear branch names, for example: `feature/player-retry-fix`.

## Commits

- Keep commits focused and small.
- Use imperative commit messages, for example: `Fix channel sorting bug`.

## Pull Requests

- Describe what changed and why.
- Include screenshots for UI changes.
- Mention any migration or config changes.
- Ensure local build/tests pass before opening PR.

## Development Setup

1. Open `StreamVault IPTV/` in Android Studio.
2. Sync Gradle.
3. Configure Google Cloud OAuth/Drive details if testing backup features.
4. Run app and tests.

## Code Style

- Prefer clear, maintainable Kotlin over clever shortcuts.
- Keep ViewModels/business logic testable.
- Avoid committing generated files, caches, or local configs.
