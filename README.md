# QuranLargeFont-LauraApps
Modern offline Quran reader with adjustable large Arabic fonts, accessible reading and personalized experience by LauraApps.

## Project status
Initial native Android reader source is implemented: Arabic/English, RTL, adjustable 24–64 sp, light/dark/sepia themes, searchable surahs, Juz navigation, bookmarks and local resume. The complete Tanzil Uthmani v1.1 text and metadata are now included and verified for structural and byte integrity. Builds fail on checksum or structural mismatch. See [content provenance](content/PROVENANCE.md). See [build instructions](docs/BUILD.md).

## Release gates
- Original Tanzil Uthmani text and metadata imported; structural and hash checks completed. Independent religious and rendering review still pending.
- Compile and test APK on Android devices, including Arabic glyphs, diacritics, accessibility and offline behavior.
- Integrate app-specific AdMob test configuration and required consent, then verify production signing. No credentials in this public repository.
