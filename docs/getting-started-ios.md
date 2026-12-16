# Arcane Pixel Dungeon on iPhone

(Last updated December 2026)

The `arcane` branch already contains a working iOS module. To play on an iPhone you only need to
build an `.ipa` and sign it with an Apple ID.

| Item | Value |
| --- | --- |
| App name | Arcane Pixel Dungeon |
| Bundle ID | `io.github.omagatokisan.arcanepixeldungeon` |
| Version | Arcane-1.0.0 (code 667) |
| Minimum iOS | 13.0, arm64 |
| Engine | libGDX 1.14.2, RoboVM 2.3.26 |

## Path A: Windows PC, no Mac

1. On GitHub open **Actions > Arcane builds > Run workflow** (branch `arcane`). Pushing to `arcane` also starts it.
2. When the run is green, download the **arcane-ios-unsigned-ipa** artifact and unzip it.
   If the iOS job says "not acquired by Runner", GitHub's Macs were busy: click **Re-run failed jobs**.
3. Install **iTunes** and **iCloud** from Apple's website (not the Microsoft Store), then **Sideloadly** from https://sideloadly.io.
4. Connect the iPhone by USB, unlock it, tap **Trust This Computer**.
5. In Sideloadly enter your Apple ID, drag in `ArcanePixelDungeon-unsigned.ipa`, keep the bundle ID unchanged, click **Start**.
6. On the iPhone: **Settings > General > VPN & Device Management > (your Apple ID) > Trust**.
7. iOS 16+: **Settings > Privacy & Security > Developer Mode** on, restart, confirm **Turn On**.

### Limits

| | Free Apple ID | Paid developer account |
| --- | --- | --- |
| Install keeps opening for | 7 days | 1 year |
| Sideloaded apps at once | 3 | no limit |
| New App IDs | 10 per 7 days | no practical limit |

Renew by repeating step 5 with the same `.ipa`, Apple ID and bundle ID. Sideloadly installs over the
old copy and the saves stay. Never delete the app to fix an expired signature: that deletes the saves.

## Path B: Mac with Xcode

Prerequisites: Xcode (opened once, licence accepted), `xcode-select --install`, JDK 17.

```bash
git clone https://github.com/omagatokisan/shattered-pixel-dungeon.git
cd shattered-pixel-dungeon
git checkout arcane
./gradlew ios:launchIPhoneSimulator      # simulator test, first build 10-20 min
./gradlew ios:launchIOSDevice            # connected iPhone
./gradlew ios:createIPA -Punsigned       # unsigned .ipa for Sideloadly/AltStore
```

Signing on the Mac: add your Apple ID in Xcode > Settings > Accounts and create an Apple Development
certificate. Create the provisioning profile by running an empty Xcode app with the bundle ID
`io.github.omagatokisan.arcanepixeldungeon` on the phone once. If RoboVM picks the wrong identity:

```bash
./gradlew ios:launchIOSDevice \
  -PiosSignIdentity="Apple Development: Your Name (TEAMID)" \
  -PiosProvisioningProfile="iOS Team Provisioning Profile: io.github.omagatokisan.arcanepixeldungeon"
```

## Releasing an update

1. Change code on `arcane`, run `./gradlew :tests:test`.
2. Raise `appVersionCode` in `build.gradle` by one and set `appVersionName`.
3. Add an entry to `ExpPDChanges.java`.
4. Push; install the new `.ipa` over the old app with the same bundle ID.

## Distribution notes

- TestFlight needs a paid account: up to 10,000 external testers, builds expire after 90 days.
- The App Store is not recommended: the game is GPLv3 with many contributors, and Apple rejects copies of
  existing apps. Anyone you give a build to must also be able to get the source (this public fork).

## Files

| File | Purpose |
| --- | --- |
| `build.gradle` | name, bundle ID, version |
| `ios/build.gradle` | RoboVM, arm64, signing properties |
| `ios/Info.plist` | minimum iOS, orientations, display name |
| `ios/robovm.xml` | bundled assets, reflection keep-list |
| `ios/assets/Assets.xcassets` | icon and launch banner |
| `.github/workflows/arcane-builds.yml` | cloud build of tests, desktop JAR and unsigned IPA |
