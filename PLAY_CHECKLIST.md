# Google Play checklist for Sona

Do these before you upload. Some of them take weeks of waiting.

## Account and files

- [ ] Developer account, 25 USD once, at play.google.com/console
- [ ] App name “Sona” checked for trademarks and existing apps
- [ ] App icon and screenshots, phone, 4 screens
- [ ] Short and long description
- [ ] Privacy policy at a public web address, use `PRIVACY.md`
- [ ] Data safety form filled, including what you collect, which is voice text and a random licence id, why you collect it, and whether it is shared
- [ ] Target SDK 36, already set in this project

## Permissions that Google will question

- [x] **QUERY_ALL_PACKAGES** — removed. “open <app>” uses a fixed list of popular apps, listed in `Actions.appList` and the manifest `<queries>`.
- [x] **READ_CALL_LOG** — removed, along with “who called last” and “block the last caller”.
- [ ] **ANSWER_PHONE_CALLS** — say plainly that Sona ends calls when you ask.
- [x] Microphone: the short notice shows on first start, before the permission ask.

## Rules that can block the app

- [ ] Do not use the accessibility service to press buttons. Play does not allow it.
- [ ] Always-listening needs a foreground service and a permanent notice. Say so in the listing.
- [ ] If you add a wake word, show the disclosure text Google asks for.

## Release

- [ ] Signing key created and backed up. Losing it means you cannot update the app.
- [ ] Release build, not debug.
- [ ] Internal test with 3 people, then closed test if Play asks.
- [ ] Review time: plan 2 to 4 weeks.

## Faster path, own distribution

- [ ] Put the APK on your own page with the privacy policy.
- [ ] Tell users to allow “install unknown apps”.
- [ ] Keep the signing key. You need it for every update.
- [ ] Do not share an APK that has your model key inside.

## Licence and money

- [ ] Licence server running with HTTPS, see `server/README.md`.
- [ ] One licence line per device in `licenses.txt`.
- [ ] Price per phone and a limit per month, to control model cost.
- [ ] Check cost: one answer uses a few hundred tokens. Multiply by answers per day.
- [ ] Release APK size is not measured yet. This build is about 8.8 MB debug.
