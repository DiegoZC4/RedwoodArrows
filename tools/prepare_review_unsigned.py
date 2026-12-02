"""Package the freshly built app for Iris's existing Review signer. No signing key needed or generated."""
import hashlib
import json
import os
import re
import shutil
import subprocess
import tempfile
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

from check_apk_budget import check

ROOT = Path(__file__).resolve().parents[1]
NS = "http://schemas.android.com/apk/res/android"
ET.register_namespace("android", NS)


def main():
    sdk = Path(os.environ["ANDROID_HOME"])
    tools = sdk / "build-tools" / "36.1.0"
    suffix = ".exe" if os.name == "nt" else ""
    aapt, align = (str(tools / (name + suffix)) for name in ("aapt", "zipalign"))
    android = sdk / "platforms/android-34/android.jar"
    original = ROOT / "build/beta/RedwoodArrows.apk"
    xml = ET.parse(ROOT / "AndroidManifest.xml")
    manifest = xml.getroot()
    version = manifest.get(f"{{{NS}}}versionName")
    code = manifest.get(f"{{{NS}}}versionCode")
    badging = subprocess.check_output([aapt, "dump", "badging", str(original)], text=True).splitlines()[0]
    if f"name='org.redwoodarrows' versionCode='{code}' versionName='{version}'" not in badging:
        raise ValueError("First build the matching original APK with tools/build_beta.sh")
    # Read the same Review identity/version defaults used by Iris's Windows build.
    ps = (ROOT / "tools/build_review.ps1").read_text()
    review_code = re.search(r"\[int\]\$VersionCode = (\d+)", ps).group(1)
    review_name = re.search(r"\[string\]\$VersionName = '([\w.\-]+)'", ps).group(1)
    manifest.set("package", "org.redwoodarrows.review")
    manifest.set(f"{{{NS}}}versionCode", review_code)
    manifest.set(f"{{{NS}}}versionName", review_name)
    app = manifest.find("application")
    for key, value in (("label", "Redwood Review"), ("icon", "@drawable/review_launcher"), ("roundIcon", "@drawable/review_launcher"), ("debuggable", "false")):
        app.set(f"{{{NS}}}{key}", value)
    for node in manifest.iter():
        name = node.get(f"{{{NS}}}name", "")
        if name.startswith("."):
            node.set(f"{{{NS}}}name", "org.redwoodarrows" + name)
    out = ROOT / "build/cadence-handoff"
    out.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=out) as tmp:
        tmp = Path(tmp)
        xml.write(tmp / "AndroidManifest.xml", encoding="utf-8", xml_declaration=True)
        apk = tmp / "unsigned.apk"
        subprocess.run([aapt, "package", "-M", tmp / "AndroidManifest.xml", "-I", android,
                        "-A", ROOT / "assets", "-S", ROOT / "res", "-F", apk], check=True)
        with zipfile.ZipFile(original) as src, zipfile.ZipFile(apk, "a") as dst:
            for entry in src.infolist():
                if re.fullmatch(r"classes\d*\.dex|lib/arm64-v8a/[^/]+\.so", entry.filename):
                    # zipfile's write API preserves the compression method set in ZipInfo.
                    with src.open(entry) as read, dst.open(entry, "w") as write:
                        shutil.copyfileobj(read, write)
        aligned = tmp / "aligned.apk"
        subprocess.run([align, "4", apk, aligned], check=True)
        check(aligned)
        dest = out / f"RedwoodReview-{review_name}-UNSIGNED.apk"
        os.replace(aligned, dest)
        handoff = tmp / "RedwoodReview-signing-kit.zip"
        with zipfile.ZipFile(handoff, "w") as bundle:
            bundle.write(dest, "Review-unsigned.apk")
            bundle.write(ROOT / "tools/sign_review_update.py", "sign_review_update.py")
            bundle.write(ROOT / "REVIEW_UPDATE.md", "README.md")
            bundle.writestr("handoff.json", json.dumps(dict(sha256=hashlib.sha256(dest.read_bytes()).hexdigest(),
                versionName=review_name, versionCode=review_code, tag="v"+version), indent=2)+"\n")
        os.replace(handoff, out / handoff.name)
        print(f"Ready for the EXISTING Review signing key; not installable yet: {dest}")


if __name__ == "__main__":
    main()
