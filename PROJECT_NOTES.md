# Talk with Shebi – project notes

Free link-based calling app (admin password for the owner, callers need no login, no server cost). Owner: Shabeer PK.

## Where things are
- Live site: https://call.kl10mallu.com/ (Vercel). The old address https://shabeer-pk.github.io/Talk-with-shabee/ (GitHub Pages) forwards only while the repo is public; see Address
- Repo: https://github.com/shabeer-pk/Talk-with-shabee
- Web app: `index.html` (single file) + `sw.js`, `manifest.webmanifest`, icons
- Android app: `android/` (Kotlin WebView + call alert listener). Not on Play Store (owner's choice): CI builds a signed APK
  and publishes it on GitHub Releases (tag `android-v<versionCode>`, versionCode = 100 + run number).
  The repo is meant to be private: only the owner, signed in, can download it there. No public download link, no in-app update notice (removed in v1.24).
  Signing key in GitHub Secrets `SIGN_KEYSTORE_B64` + `SIGN_STORE_PASS` (alias `shebi`); see android/README.md

## How it works
- WebRTC via PeerJS; 1:1 and group calls (up to 4, host + guests mesh)
- Incoming-call alerts through Firebase (see Cloud); Android app listens in the background and rings like a phone call
- Themes (default Spatial, 6 more + pick-any-colour), ring sounds (chime default), call connect/end/join/leave sounds

## Versions
- v1.6 group-call robustness, v1.7 UI features, v1.8 permissions, v1.9 native hooks + android/
- v1.10 spatial look + custom colour, v1.11 ring sounds + call sounds, CI APK build
- v1.24 ready for a private repo: no download button or update notice; new installs of the app start on call.kl10mallu.com directly
- v1.23 Firebase instead of ntfy: call alerts, messages and link state (see Cloud); messages also show in Call history
- v1.22 calls ring while the app is minimised (see Gotchas), list of live links, the open app picks up new versions by itself
- v1.21 a disabled, used or expired link says "Link not available" as soon as it is opened (see Dead links)
- v1.20 admin only: opening the site asks for the admin username + password; "type your name" (v1.16) is gone. Callers with a link still need no password (see Access)
- v1.19 own domain: https://call.kl10mallu.com/ (see Address)
- v1.18 fix: host page stuck on "Reconnecting…" / no calls after switching apps (see Gotchas); camera switch button + double tap on the own picture, without a gap for the other side
- v1.17 new look (Figtree font self-hosted, labelled control dock, full-height home screens on phones, chat beside the call on computers, tap the picture to hide the bars),
  screen sharing in group calls too, short links, "Call Shebi" WhatsApp card, full screen while calling, direct call for returning callers
- v1.16 one app for everyone: a new phone first asks "Your name" (saved as `tws_me`, own identity, no password; "Shebi? Sign in here" for the owner); name editable via "Change" on the links screen; links carry `&h=<name>` so callers see "Call <name>". Owner's links unchanged (no h).
- v1.15 disabled/expired link never rings (guest pings ntfy only if the host page didn't reply in 3 s; app gets live link list via `TwsNative.setLinks` and ignores others); group guest sends `bye` so tiles go at once
- v1.14 call fixes: guest Cancel now really cancels (and stops Shebi's ring, web + app via ntfy clear); host acks with "ringing", guest redials after 8 s without ack; app Answer answers a call already on the page
- v1.13 self-hosted Android releases: signed APK on GitHub Releases, download button, in-app update notice
- v1.12 TURN relay switch (on/off in My links screen) + monthly relay limit

## Access (v1.20)
- Only Shebi (admin login) can open the home screen, make links and receive calls. Whoever holds an active link can call, also when it was forwarded; Disable, expiry or a PIN limits that.
- The page source holds only a salted PBKDF2 hash (`ADMIN_SALT`, `ADMIN_HASH`), never the password. Public hash = the password must stay long (12+).
- There is no server, so the login is checked in the browser. Somebody technical can bypass it on their own device, but that only gives them an empty app with their own id, never Shebi's links or calls.
- Phones set up with a name before v1.20 show the login. Their saved links stay and work again if the admin signs in there. `u/` and `&h=` stay only for links they sent.

## Cloud (v1.23)
- Firebase Realtime Database, project `talk-with-shebee` in Shabeer's account, free Spark plan. Plain REST from the page and from the Android app: no SDK, no server key. The database address is public; access is decided by `firebase-rules.json`,
  which Shabeer pastes by hand in the console (Realtime Database > Rules). Change that file and the console together; test rule changes with the database emulator.
- `keys/<code>`: host secret (`tws_box`), written once, unreadable. `state/<code>/<key>`: on/off + expiry, readable only when you know the key. `alerts/<code>/<key>/c|m`: call / message, accepted only while the link is on,
  readable only with the secret in the query (`endAt="~<secret>"`; a rule can check a query, not a header).
- Host writes: `proof/<code>/<secret> = now` in the same PATCH as the states, that is how the rules know the host.
- Call: the caller dials the page; no answer in 3 s = alert `c`; hanging up writes `e:true`. The Android `ListenerService` streams `alerts/<code>` and rings.
- Dead links: the caller page reads the state on opening and on every tap on Call, and shows "Link not available". A key the host never wrote (removed before v1.23) counts as dead once the host does not answer either.

## Address (v1.19)
- Two hosts serve the same files: Vercel at call.kl10mallu.com (main one) and GitHub Pages at the old address. DNS is at Hostinger; kl10mallu.com itself is another site of Shabeer's.
- Never set call.kl10mallu.com as the custom domain in GitHub Pages: GitHub would then redirect the old address itself, and phones that have not been opened since the move
  would lose their id and links (localStorage belongs to one address), which kills the links they have sent.
- The old address passes all `tws_*` data to the new one in `#mv=`; the new page accepts it only with a referrer from the old address.
- A private repo on the free GitHub plan has no Pages: the old address, call links on it, and apps from before the move stop working. The app then gets a 404 there and goes to the new address by itself (v1.24 app).
- Android apps from before the move (no `TwsNative.newHome`) stay on the old address; newer ones start there once, then go straight to the new one (`homeReady`).

## Links (v1.17)
- `?<host code 10><key 6>[.<colour><flags G/P>][&h=name]`. Host code = first 10 chars of the phone's saved `tws_id`; the peer id is `tws-<code>`; the same code is the key in the cloud.
  No outside shortener: the old "Short link" button used is.gd, which some networks block (removed in v1.5).
- Older links (`?c=...` and `?r=...`) keep working: the guest page shortens the long id the same way, and falls back to the long id if that host still runs an older page.
- WhatsApp card: `call-shebi.png` + og tags in index.html. People using their own name get links through `u/`, with a neutral card (`call.png`). Cards are static files; the whole card is one tap target, the button is part of the picture.
- Direct call: name saved + mic already allowed + fresh open = 3 s countdown, then it calls. Never on reload/Back, never for PIN or group links.

## Screen sharing
- Browsers with a working getDisplayMedia only: computers and iOS 27+. Android browsers and Android WebView have none, so the button is hidden there (they can still watch).
  Sharing from the Android app would need MediaProjection in Kotlin.
- 1:1 swaps the camera track; groups send it as a `gvideo` call with `metadata.share`. `{t:"gv"}` tells the others when a picture goes off.

## TURN relay (v1.12)
- Free TURN: Open Relay by Metered (https://www.metered.ca/tools/openrelay/), 20 GB/month free, needs free signup + API key.
  Shebi's own Metered static TURN login is in `CUSTOM_TURN` (global.relay.metered.ca). It is visible in the public page source,
  so others could use the quota; if usage looks odd, rotate the credential in the Metered dashboard and update `CUSTOM_TURN`.
- Switch: "Relay server (TURN)" checkbox on the host's My links screen, saved per phone (`tws_turn`, default on).
- Limit: TURN only gets used when a direct path fails (normal ICE). Relayed minutes are counted per phone per month
  (`tws_turn_use`); after `TURN_MONTH_MIN` (300) new calls are direct-only until next month. Call screen shows "· relay".
- A call relays if EITHER side allows TURN, so the switch only fully stops relay when guests' phones are also capped/off.

- Old apps (up to 1.12.15) only listen to ntfy, so closed they never ring any more: they must be updated. The page calls `TwsNative.setBox(code, secret)` for new ones.

## Gotchas
- ntfy.sh (used until v1.22) refuses posts from web pages since about 2026-12-22 (403 `blocked`), so it was replaced by Firebase (see Cloud). Do not go back to it.
- A minimised page still receives calls and answers "ringing", so the caller sends no cloud alert and the phone stayed silent (until the 20 s reminder). Since v1.22 a hidden host page makes the phone ring itself (`ringHost`):
  `TwsNative.ring` in new apps (the WebView also stays "visible" while minimised so its timers are not slowed down; the page asks `isFront()`), nothing else otherwise (a plain browser cannot be woken). Decline on the ring screen presses Decline on the page (new apps).
- One phone can have two host pages alive (Android rebuilds the activity and the old WebView keeps running, or two tabs). They share one peer id, so the server told the
  new one "taken" forever. Since v1.18: the page last in front owns the id (`tws_page`), others stand down, the PeerJS token is fixed per phone (`tws_tok`) so the id is handed over at once,
  and coming back after 4+ s in the background opens a fresh signalling socket (`hostBack`), because the old one is often dead without a close event.
- PeerJS fires no "close" for a MediaConnection that was never answered, on either side. Never rely on it to end ringing;
  the guest sends `{t:"gcancel"}` over a data connection instead.
- Test calls locally (full 1:1 + group script was used for v1.15): run a PeerJS server (`npm i peer`) on 127.0.0.1:9000 and point `newPeer` at it in a scratch copy.

## To do
- Test native app on more phones; fix anything found
- Maybe later: iOS app (needs Apple Developer account + Mac)
- Ideas: hold, noise suppression toggle, connection-quality indicator, photo in chat, scheduled calls
