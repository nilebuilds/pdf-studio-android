# Google Play release checklist
1. Play Console developer account (one-time registration fee, verify current amount at signup). New personal accounts must run a closed test with 12 testers for 14 days before production access.
2. Build `gradle bundleRelease`, upload the .aab, enrol in Play App Signing (keep the upload key safe).
3. targetSdk must be 36 for new apps and updates since Aug 31, 2026 (already set).
4. Fill the store listing (docs/STORE_LISTING.md), host the privacy policy and paste its URL, complete Data safety (docs/DATA_SAFETY.md), content rating, target audience.
5. Add at least 2 phone screenshots (7-inch/10-inch tablet screenshots recommended).
6. Test on a real phone: camera capture, scanner crop, ID mode, password PDF opens in Google Drive/Adobe, merge, split.
