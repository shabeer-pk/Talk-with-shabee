# Talk with Shebi – project notes

Free link-based calling app (no login, no server cost). Owner: Shabeer PK.

## Where things are
- Live site: https://shabeer-pk.github.io/Talk-with-shabee/ (GitHub Pages, main branch)
- Repo: https://github.com/shabeer-pk/Talk-with-shabee
- Web app: `index.html` (single file) + `sw.js`, `manifest.webmanifest`, icons
- Android app: `android/` (Kotlin WebView + ntfy listener). Not on Play Store (owner's choice): CI builds a signed APK
  and publishes it on GitHub Releases (tag `android-v<versionCode>`, versionCode = 100 + run number).
  Download: https://github.com/shabeer-pk/Talk-with-shabee/releases/latest/download/TalkWithShebi.apk
  Signing key in GitHub Secrets `SIGN_KEYSTORE_B64` + `SIGN_STORE_PASS` (alias `shebi`); see android/README.md

## How it works
- WebRTC via PeerJS; 1:1 and group calls (up to 4, host + guests mesh)
- Incoming-call alerts through ntfy.sh topic `tws-n-...`; Android app listens in the background and rings like a phone call
- Themes (default Spatial, 6 more + pick-any-colour), ring sounds (chime default), call connect/end/join/leave sounds

## Versions
- v1.6 group-call robustness, v1.7 UI features, v1.8 permissions, v1.9 native hooks + android/
- v1.10 spatial look + custom colour, v1.11 ring sounds + call sounds, CI APK build
- v1.16 one app per person: `android/people.json` [{id,name}] -> CI builds `com.shebi.talk.<id>` "Talk with <name>" (installs next to Shebi's), opens site with `?me=<name>` (own identity, no admin password), links carry `&h=<name>`; releases `android-<id>-v<code>` (not marked latest); each app updates from its own tag prefix
- v1.15 disabled/expired link never rings (guest pings ntfy only if the host page didn't reply in 3 s; app gets live link list via `TwsNative.setLinks` and ignores others); group guest sends `bye` so tiles go at once
- v1.14 call fixes: guest Cancel now really cancels (and stops Shebi's ring, web + app via ntfy clear); host acks with "ringing", guest redials after 8 s without ack; app Answer answers a call already on the page
- v1.13 self-hosted Android releases: signed APK on GitHub Releases, download button, in-app update notice
- v1.12 TURN relay switch (on/off in My links screen) + monthly relay limit

## TURN relay (v1.12)
- Free TURN: Open Relay by Metered (https://www.metered.ca/tools/openrelay/), 20 GB/month free, needs free signup + API key.
  Shebi's own Metered static TURN login is in `CUSTOM_TURN` (global.relay.metered.ca). It is visible in the public page source,
  so others could use the quota; if usage looks odd, rotate the credential in the Metered dashboard and update `CUSTOM_TURN`.
- Switch: "Relay server (TURN)" checkbox on the host's My links screen, saved per phone (`tws_turn`, default on).
- Limit: TURN only gets used when a direct path fails (normal ICE). Relayed minutes are counted per phone per month
  (`tws_turn_use`); after `TURN_MONTH_MIN` (300) new calls are direct-only until next month. Call screen shows "· relay".
- A call relays if EITHER side allows TURN, so the switch only fully stops relay when guests' phones are also capped/off.

## Gotchas
- PeerJS fires no "close" for a MediaConnection that was never answered, on either side. Never rely on it to end ringing;
  the guest sends `{t:"gcancel"}` over a data connection instead.
- Test calls locally (full 1:1 + group script was used for v1.15): run a PeerJS server (`npm i peer`) on 127.0.0.1:9000 and point `newPeer` at it in a scratch copy.

## To do
- Test native app on more phones; fix anything found
- Maybe later: custom domain, iOS app (needs Apple Developer account + Mac)
- Ideas: hold, noise suppression toggle, connection-quality indicator, photo in chat, scheduled calls
