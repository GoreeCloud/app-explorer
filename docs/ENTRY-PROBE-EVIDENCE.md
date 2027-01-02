# Entry probe evidence

Document revision: rev.1 | Edition: 0.1.0 (development evidence) | Last edited: 2026-12-26T14:49:07+00:00 | Status: Partial verification only | Location: docs/ENTRY-PROBE-EVIDENCE.md

Observed 2026-12-26 UTC. JDK 21 host, Java 17 compilation target. Fixed HTTPS endpoint fetches, no redirect following, 20-second timeout and 8 MiB transfer cap. Pins sourced separately from fetched JAR contents; publication-source corroboration, not independent out-of-band identity proof. No APK retrieved, installed or redistributed. Each line is an authenticated entry.json digest, not a full catalog or safety certification.

| Source | Entry endpoint | Published SHA-256 pin (hex) | Entry bytes | Entry SHA-256 | Pin source |
|---|---|---|---:|---|---|
| F-Droid | https://f-droid.org/repo/entry.jar | 43238D512C1E5EB2D6569F4A3AFBF5523418B82E0A3ED1552770ABB9A9C9CCAB | 1937 | d7555d517e26ece0b49a5449be9b0d77010c26911696dd02fa28cb0b5e1fb9ab | https://f-droid.org/docs/Release_Channels_and_Signing_Keys/ |
| IzzyOnDroid | https://apt.izzysoft.de/fdroid/repo/entry.jar | 3BF0D6ABFEAE2F401707B6D966BE743BF0EEE49C2561B9BA39073711F628937A | 1558 | f924d44a89e50f24bf587ee46c6436749ae7d51b40f06a7a75e64c0266bc0b40 | https://android.izzysoft.de/repo/info |
| Guardian Project | https://guardianproject.github.io/fdroid-repo/fdroid/repo/entry.jar | B7C2EEFD8DAC7806AF67DFCD92EB18126BC08312A7F2D6F3862E46013C7A6135 | 1872 | 6a544484e643db1da97a2dfef801af6702dfe47fbfe52823ff8897860dcde845 | https://guardianproject.github.io/fdroid-repo/fdroid/repo/ |
| NewPipe | https://archive.newpipe.net/fdroid/repo/entry.jar | E2402C78F9B97C6C89E97DB914A2751FDA1D02FE2039CC0897A462BDB57E7501 | 1863 | 1ede88a3b3941b7a7c27a8a6d896d688ab12411d43aa859cac87369f23d4e957 | https://newpipe.net/FAQ/tutorials/install-add-fdroid-repo/ |
| Molly | https://molly.im/fdroid/repo/entry.jar | 3B7E93B1FE32C6E35A93D6DDFC5AFBEB1239A7C6EA6AF20FF33ED53CDC38B04A | 2238 | 8d911413e9417d1cc90f4b4d25ef9b9abad7db3a410a2aa8efc41662be1e28e0 | https://molly.im/fdroid/repo/ |
| SimpleX | https://app.simplex.chat/fdroid/repo/entry.jar | 9F358FF284D1F71656A2BFAF0E005DEAE6AA14143720E089F11FF2DDCFEB01BA | 1863 | 01613f6280f6c687f7fa5acf18bf6f77e05380501ff417de033ff3c63da7a220 | https://simplex.chat/bg/fdroid/ and https://app.simplex.chat/fdroid/repo/ |

Remaining fourteen candidates are unverified. Before any default activation, qualify full signed hash/size chain, timestamp/rollback, package identity and sample signer, maintenance, distribution rights, privacy, mirrors and independent pin enrollment. Preserve 20-source goal; substitute eligible candidates if necessary. Do not bundle these pins as trusted defaults yet.

Local test: 12/12 synthetic tests (valid and uppercase pin, wrong and malformed pin, unsigned, tampered, duplicate, extra, oversized, missing, symlink, truncated). Synthetic test key is ephemeral and has no production use.
