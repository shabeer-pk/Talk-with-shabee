# Talk with Shebi – project notes

Free link-based calling app (no login, no server cost). Owner: Shabeer PK.

## Where things are
- Live site: https://shabeer-pk.github.io/Talk-with-shabee/ (GitHub Pages, main branch)
- Repo: https://github.com/shabeer-pk/Talk-with-shabee
- Web app: `index.html` (single file) + `sw.js`, `manifest.webmanifest`, icons
- Android app: `android/` (Kotlin WebView + ntfy listener). APK is built by GitHub Actions
  (Actions tab -> "Build Android APK" -> Artifacts -> TalkWithShebi-debug-apk)

## How it works
- WebRTC via PeerJS; 1:1 and group calls (up to 4, host + guests mesh)
- Incoming-call alerts through ntfy.sh topic `tws-n-...`; Android app listens in the background and rings like a phone call
- Themes (default Spatial, 6 more + pick-any-colour), ring sounds (chime default), call connect/end/join/leave sounds

## Versions
- v1.6 group-call robustness, v1.7 UI features, v1.8 permissions, v1.9 native hooks + android/
- v1.10 spatial look + custom colour, v1.11 ring sounds + call sounds, CI APK build

## To do
- TURN server (Metered ICE list -> `CUSTOM_TURN` in index.html) for mobile-data / one-way-audio problems
- Test native app on more phones; fix anything found
- Maybe later: custom domain, iOS app (needs Apple Developer account + Mac)
- Ideas: hold, noise suppression toggle, connection-quality indicator, photo in chat, scheduled calls
