# Release checklist

Before every release:

- [ ] The change is merged into **main** and the app builds / works on a phone.
- [ ] If the database changed: `DB_VERSION` bumped, `MIGRATION_x_y` added, new `app/schemas/*.json` committed.
- [ ] Release notes ready (put `[required]` in them only for an emergency update).
- [ ] *Actions → Release preflight → Run workflow* is **green** (it publishes nothing and shows the version it will use).
      Recommended; a red result names exactly what to fix.
- [ ] You know the next version: higher than the last release, `vMAJOR.MINOR.PATCH`.

Release:

- [ ] Either `git tag vX.Y.Z && git push origin vX.Y.Z`, or *Actions → Release Flowly APK → Run workflow* (branch **main**, pick patch / minor / major).
- [ ] Wait for the run to finish green. Never edit the workflow to make a red run pass: read the message.

After:

- [ ] The Releases page shows `Flowly-vX.Y.Z.apk` and `.sha256`, and it is marked **Latest**.
- [ ] On a phone with the previous version: Settings → App updates → the new version is offered and installs; data is still there.

One-time reminders: the three secrets exist, `EXPECTED_CERT_SHA256` is set, the key is backed up in two places.
Details and recovery: [RELEASING.md](RELEASING.md).
