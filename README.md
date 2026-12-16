# Arcane Pixel Dungeon

Arcane Pixel Dungeon is a traditional roguelike dungeon crawler. It combines:

- **[Experienced Pixel Dungeon Redone](https://github.com/TrashboxBobylev/Experienced-Pixel-Dungeon-Redone) 2.19** by Trashbox Bobylev, kept in full: cycles, 64-bit stats, fishing, treasure bags, perks, the Rat King and the rest of its content
- **[Shattered Pixel Dungeon](https://github.com/00-Evan/shattered-pixel-dungeon) 4.0.3's engine** by Evan Debenham (libGDX 1.14.2, RoboVM 2.3.26, notch-aware layout)
- **Shattered's Cleric hero**: the Holy Tome, the Priest and Paladin subclasses, and the Ascended Form, Trinity and Power of Many abilities. It is adapted to Experienced's numbers and has Experienced-style class perks.
- **Shattered's Cracked Spyglass** trinket

All of these are based on [Pixel Dungeon](https://github.com/00-Evan/pixel-dungeon-gradle) by Watabou.

## Building

| Target | Command | Notes |
|---|---|---|
| Desktop JAR | `./gradlew desktop:release` | Output in `desktop/build/libs`. Needs Java 17+ |
| Run on desktop | `./gradlew desktop:debug` | Debug build, which includes Experienced's Scroll of Debug |
| Tests | `./gradlew :tests:test` | Headless tests of the game logic |
| iPhone, unsigned IPA | `./gradlew :ios:createIPA -Punsigned` | Needs a Mac with Xcode, or use the GitHub Actions workflow |
| Android | `./gradlew android:assembleDebug` | Needs an Android SDK (the module is skipped without one) |

The **Arcane builds** workflow in `.github/workflows` runs the tests, builds the desktop JAR, and builds an unsigned iPhone IPA on GitHub's macOS servers. See [docs/getting-started-ios.md](docs/getting-started-ios.md) for how to put it on an iPhone.

## Licence

GNU GPL v3. See [LICENSE.txt](LICENSE.txt). If you distribute a modified version, you must publish its source code under the same licence. The copyright notices of Watabou, Evan Debenham and Trashbox Bobylev are kept in the source files.
