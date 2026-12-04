# AURA
Phase 1: design system, navigation, Home, Library, permissions.
Phase 2: Media3 playback service (background, notification, lock screen, Bluetooth, audio focus), Now Playing, mini-player.
Phase 3: Room database, favorites, playlists (+ smart lists), queue management + restore, global search + history, listening history on Home.
Phase 4: Equalizer with real system audio effects (EQ bands, bass boost, stereo widening, preamp, limiter), balance processor, presets (built-in + custom), settings persisted in DataStore.
Phase 5: lyrics (embedded MP3/FLAC, imported .lrc, synced scrolling, sync offset, edit, export), live visualizer (3 styles, no mic permission), full-screen mode, drag-and-drop reorder for queue and playlists.
Phase 6: themes + accent + fonts + artwork shapes, settings (persisted), sleep timer + fade, playback speed, track fade, statistics + history, metadata + cover editing (stored in AURA), folder exclusion, duplicate finder, backup/restore.

Phase 7: release build (R8 shrink + resource shrink, signed with the bundled key, version 1.0.0), ProGuard rules, lint relaxed for release, backup flag fixed, unused placeholder removed, unit tests for the LRC parser, CI builds release + debug APKs.

Build without installing anything: push this folder to a GitHub repo -> Actions tab -> "Build APK" -> download AURA-release-apk (or AURA-debug-apk if the release one misbehaves) and install it on your Android phone.
