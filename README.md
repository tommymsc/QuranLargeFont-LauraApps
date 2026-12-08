# QuranLargeFont-LauraApps
Modern offline Quran reader with adjustable large Arabic fonts, accessible reading and personalized experience by LauraApps.

## Project status
Initial native Android reader source is implemented: Arabic/English, RTL, adjustable 24–64 sp, light/dark/sepia themes, searchable surahs, Juz navigation, bookmarks and local resume. The original Quran text and metadata are not yet included. The build intentionally fails until independently reviewed source files and their checksum are present. See [build instructions](docs/BUILD.md).

## Release gates
- Original Tanzil Uthmani text and metadata, verified provenance and attribution.
- Compile and test APK on Android devices, including Arabic glyphs, diacritics, accessibility and offline behavior.
- Integrate app-specific AdMob test configuration and required consent, then verify production signing. No credentials in this public repository.
