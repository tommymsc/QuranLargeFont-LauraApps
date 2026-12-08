# Quran content provenance

Imported 2026-12-08. The app uses Tanzil Quran Text, Uthmani v1.1, Hafs reading, numbered UTF-8 text. Text is preserved verbatim, including its original copyright notice. Copyright (C) 2007-2021 Tanzil Project; CC BY 3.0, with Tanzil's no-change and attribution conditions.

Original source: https://tanzil.net/download/
License: https://tanzil.net/docs/text_license
Metadata source: https://tanzil.net/res/text/metadata/quran-data.xml

Direct network download was unavailable in the import environment. The text was retrieved from https://github.com/rzrizaldy/quran-turn/blob/main/data/quran-uthmani.txt (Git blob 9813920ae5afce9e50d2ac44562457e29bb4bfca). Its SHA-256 was computed on the received UTF-8 bytes and matched the published checksum in that repository and independent public references:
- https://github.com/rzrizaldy/quran-turn/blob/main/data/SHA256SUMS
- https://muslim.atomtech.ro/licenses
- https://scannerlesens.com/par-le-nom/

Text SHA-256: 6933e133dd56db778c801bf738848454e43648105a151e8d84d86a7cae39ec5f
Text size: 1,396,087 bytes.

Metadata XML retrieved from https://github.com/myquranapp/quran-data/blob/master/quran-data.xml (Git blob ef53c5df61d52b565e5a952316209971e67bb191).
Metadata SHA-256: 8867c1d88191472adec9db694b3cd9f135b1a2ef580574d32cf888dcb22c5c7a

Executed checks: exact sequence of 6,236 nonempty verse records across 114 surahs; per-surah counts; all chapter names, transliterations, cumulative offsets and 30 Juz starts compared against a separate Tanzil JavaScript metadata copy (https://github.com/rzrizaldy/quran-turn/blob/main/data/quran-data.js, SHA-256 9e9930c592aaa34b5c7a79ff4e99ffdc782263a266090bfe2c49e4ed4bac4ca4). After upload, both target Git blob IDs matched the source blob IDs. No Quranic text was generated or edited.

The automated build checks the pinned hashes and structure and copies the original text into app assets. The checks demonstrate integrity against the identified edition, not an independent religious certification. Review Arabic glyphs, diacritics, Basmala presentation, line wrapping and navigation on real devices before release. Direct upstream re-download and comparison remain recommended.
