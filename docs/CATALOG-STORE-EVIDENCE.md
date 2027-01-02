# Catalog store evidence — checkpoint 03

Document revision: rev.1 | Edition: 0.1.0 (development evidence) | Last edited: 2026-12-26T21:11:11+00:00 | Status: Partial host qualification | Location: docs/CATALOG-STORE-EVIDENCE.md

Observed 2026-12-26 UTC. Six new fixed HTTPS publisher endpoints checked with separately published certificate pins, bounded transfer and no redirect following. The previous ten signed files were reused from checkpoint 02, reauthenticated and revalidated against local time. No APK downloaded. New evidence:

| Source | Base URL | Pin | Publisher documentation | Signed timestamp ms | Entry SHA-256 | Declared index SHA-256 | Store result |
|---|---|---|---|---:|---|---|---|
| Briar | https://briarproject.org/fdroid/repo | 1FB874BEE7276D28ECB2C9B06E8A122EC4BCB4008161436CE474C257CBF49BD6 | https://briarproject.org/fdroid/repo/ | 1793372248000 | 347b786a22b60f01c1e2b9159922d78e695b00762f212a2f37b9b41377888d83 | 9dac38f4cf598e3dad7272f2ed8897eebe6bf805197fc77bc729691c3195dbfe | rejected |
| Fedilab | https://fdroid.fedilab.app/repo | 11F0A69910A4280E2CD3CCC3146337D006BE539B18E1A9FEACE15FF757A94FEB | https://fedilab.app/docs/fedilab/faq/ | 1798305473000 | 9b5ec57ccccb6134bcb5fa1d536c8b4005906a214803fde8a9a30fcf2d89cfd7 | 053135e0ded374a00969460577c9d81cd741c65c464f2290bb8c3921078524ec | accepted |
| MM20 | https://fdroid.mm20.de/repo | 156FBAB952F6996415F198F3F29628D24B30E725B0F07A2B49C3A9B5161EEE1A | https://fdroid.mm20.de/repo/ | 1798258457000 | 8eba2d4c63bce8d92d2dd742f2b47690957a3236ce7061e23a2f279c6d859fdc | 142031895625e17e322c83727a4ff175cf17c4900e81f98fe44f4fe8f0d003a9 | accepted |
| FUTO | https://app.futo.org/fdroid/repo | 39D47869D29CBFCE4691D9F7E6946A7B6D7E6FF4883497E6E675744ECDFA6D6D | https://app.futo.org/fdroid/repo/ | 1798042925000 | c0af8de09bcd7a2a3b732376fbd7b53b90b9f69b2ac011cc1aecb819db5ed5b8 | f9781c97a5deac7aaf6e019b328df34abb3caecf9786fb375b2d3efa3f3e8755 | accepted |
| Session | https://fdroid.getsession.org/fdroid/repo | DB0E5297EB65CC22D6BD93C869943BDCFCB6A07DC69A48A0DD8C7BA698EC04E6 | https://sessionapp.zendesk.com/hc/en-us/articles/4416517564185-Is-Session-available-on-F-Droid | 1797546868000 | fac48c2ea3d7414592f74a54b3c0add518213d57cde3043898238b9174e38ec0 | 77825ade28e06a169e283f7d388030b8b5bd1b3e7ed9b35bd7bced5c9e01244c | accepted |
| SpiritCroc | https://s2.spiritcroc.de/fdroid/repo | 6612ADE7E93174A589CF5BA26ED3AB28231A789640546C8F30375EF045BC9242 | https://www.spiritcroc.de/android/fdroid/ | 1798102652255 | 6f6726d12431ac89386dd8ac78ba657ae98609133d7c437da9e8a95a5d94ccde | 8f3e7a35b5475e5f832b2a6ff28b0c885d4992a218ea5aab712a2a286cc12a95 | accepted |

Private disposable validation store results after Fedilab non-APK compatibility correction:

| Source | Result | Android package rows | Release rows | Non-APK records | Rejection reason |
|---|---|---:|---:|---:|---|
| FDroid | accepted | 5169 | 16315 | 0 | — |
| IzzyOnDroid | accepted | 1406 | 2998 | 0 | — |
| Guardian | accepted | 15 | 41 | 0 | — |
| NewPipe | rejected | — | — | — | expired entry |
| Molly | accepted | 1 | 3 | 0 | — |
| SimpleX | accepted | 1 | 72 | 0 | — |
| KDE | accepted | 4 | 16 | 0 | — |
| Thunderbird | rejected | — | — | — | expired entry |
| Cryptomator | accepted | 1 | 1 | 0 | — |
| cgeo | accepted | 1 | 3 | 0 | — |
| Briar | rejected | — | — | — | expired entry |
| Fedilab | accepted | 5 | 76 | 1 | — |
| MM20 | accepted | 8 | 25 | 0 | — |
| FUTO | accepted | 5 | 12 | 0 | — |
| Session | accepted | 1 | 20 | 0 | — |
| SpiritCroc | accepted | 6 | 23 | 0 | — |

Totals: 6623 source-package rows; 6122 distinct package IDs; 19605 source-specific release rows; 181 package IDs with more than one declared signer set (may reflect legitimate differences); 1 separately stored generic file. SQLite integrity check ok and zero foreign-key errors. Scratch database 104185856 bytes. No catalog or database committed. Test totals: 12+22+18=52. First validation rejected Fedilab's SHA-256-keyed categories.txt record; fixed with separate evidence table, official generic-file contract and two regression tests. Final stricter application-ID syntax was checked against all 6,122 distinct IDs (zero exceptions); exact local regression suite rerun. No full APK signature proof, source activation, mobile qualification, release or deployment.
