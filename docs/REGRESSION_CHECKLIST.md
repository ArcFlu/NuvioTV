# Regression checklist (themes, fonts, player controls)

Automated (run before assembling; see below): palette contrast, skip button setting, font mapping, player control set, hard-coded color guard.

## Manual TV checks after installing the APK
1. Themes x screens: Muji, ACNH, Dark Forest, and one original theme (White or Ocean). On each open Home (hero title, row titles, Continue Watching text), Search, Library, Calendar, Details (meta, episodes, comments), Settings (rows, dividers), a dialog, the sidebar, the Player. Text readable, dividers soft, focus visible, skeleton tiles visible while loading.
2. Player control row: every button is visible while controls show (next episode when available, subtitles, audio, chapters when present, sources, episodes, watch party, speed, aspect, swap engine, external player, info). Uniform spacing; first button gets focus.
3. Left/right across the row is instant: no lag when holding or spamming; the label appears only after focus settles and never blocks movement; label stays inside the screen margin.
4. Seek bar: thin at rest, thick on focus, scrubber grows, seek left/right works, times under the bar, bar ends line up with the row margins.
5. Skip intro/outro button: Settings > Playback > Skip button time cycles 5 / 10 / 15 s; default 5 s; the button hides after the chosen time.
6. Font picker: Inter (default), DM Sans, Open Sans, Netflix Sans (local build only), Fira Code, Hack, Inconsolata; whole app switches, no clipped text.
7. After install: login still works, addons are intact, library and continue watching present, settings kept.
8. Playback: start, pause/resume, seek, subtitle switching, audio track switching, next episode, subtitles lift above the control row when controls show.

## Not covered by automated checks
Real D-pad focus traversal, animation smoothness, visual contrast of screens that hard-code colors, account sync, playback.
