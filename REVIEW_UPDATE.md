# Updating Redwood Review

If your app is **Redwood Review**, install **RedwoodReview.apk** from the [release](https://github.com/DiegoZC4/RedwoodArrows/releases/latest) when it is listed. Choose **Update**; do not uninstall, clear storage, or switch to RedwoodArrows.apk. An in-place update keeps your offline library and sign-in.

If the release only lists **RedwoodReview-signing-kit.zip**, the Review installer is **not ready yet**. The ZIP is for the maintainer who already holds the Review key, not something to install on a phone.

## For the Review key holder (Iris or her local helper)

1. Download the signing kit from the release, check its SHA-256 against that release's `SHA256SUMS.txt`, and extract it on the computer that already has your original `signing/review.jks`.
2. From the extracted folder run `py sign_review_update.py --keystore "C:\path\to\signing\review.jks" --publish` (use `python3` on Mac/Linux). Requires Android SDK build-tools, Java and, for publishing, GitHub CLI signed in with release write access. Enter the existing keystore password locally if prompted. Never send or upload the key or password.
3. The helper checks the package, version and original Review signing certificate before it creates or uploads **RedwoodReview.apk**. Omit `--publish` for a local-only install; with ADB use `adb install -r RedwoodReview.apk`. If Android offers **Install** rather than **Update** for an already installed app, stop and check which app you opened.

Review package: `org.redwoodarrows.review`. Required certificate SHA-256: `d9fd51dbec1985f92fc61c874205bd7c4c72b0c4998a862326510b265f6898bf`. No replacement key works for an ordinary in-place update.
