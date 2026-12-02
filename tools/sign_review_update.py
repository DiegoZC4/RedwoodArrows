"""Sign a GitHub Review kit locally. Never creates a key, clears data, or contacts a phone."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile

PACKAGE = "org.redwoodarrows.review"
CERT = "d9fd51dbec1985f92fc61c874205bd7c4c72b0c4998a862326510b265f6898bf"
REPO = "DiegoZC4/RedwoodArrows"


def sdk_tools(override):
    if override:
        return override.resolve()
    roots = [Path(os.environ[key]) for key in ("ANDROID_HOME","ANDROID_SDK_ROOT") if os.environ.get(key)]
    if os.environ.get("LOCALAPPDATA"):
        roots.append(Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk")
    roots.extend([Path.home() / "Library/Android/sdk", Path.home() / "Android/Sdk"])
    for root in roots:
        versions=[p for p in (root / "build-tools").glob("*") if re.fullmatch(r"\d+(\.\d+)*",p.name)
                  and (p/"lib/apksigner.jar").is_file()]
        if versions:
            return max(versions,key=lambda p: tuple(map(int,p.name.split("."))))
    raise ValueError("Android build-tools not found; pass --build-tools PATH")


def package_check(aapt, apk, handoff):
    badge=subprocess.check_output([aapt,"dump","badging",apk],text=True,encoding="utf-8")
    expected=f"name='{PACKAGE}' versionCode='{handoff['versionCode']}' versionName='{handoff['versionName']}'"
    if not badge.startswith("package: "+expected+" ") or "application-debuggable" in badge.splitlines():
        raise ValueError("Not the expected non-debuggable Review package/version")


def signer_check(apksigner, apk):
    verified=subprocess.check_output([*apksigner,"verify","--print-certs",apk],text=True)
    if re.findall(r"(?m)^Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]+)\s*$",verified) != [CERT]:
        raise ValueError("Not the existing Redwood Review signer. Nothing was published; do not uninstall.")


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--keystore",type=Path,required=True,help="Your EXISTING signing/review.jks")
    parser.add_argument("--build-tools",type=Path)
    parser.add_argument("--publish",action="store_true",help="Also attach the verified installer to its GitHub release")
    args=parser.parse_args()
    kit=Path(__file__).resolve().parent
    handoff=json.loads((kit/"handoff.json").read_text(encoding="utf-8"))
    if not re.fullmatch(r"v\d+\.\d+\.\d+",handoff["tag"]) or handoff["versionName"]!=handoff["tag"][1:]+"-review" or not re.fullmatch(r"[1-9]\d*",str(handoff["versionCode"])):
        raise ValueError("Invalid release/version in the kit")
    source=kit/"Review-unsigned.apk"
    if hashlib.sha256(source.read_bytes()).hexdigest()!=handoff["sha256"]:
        raise ValueError("Review kit failed its checksum")
    key=args.keystore.expanduser().resolve(strict=True)
    if not key.is_file(): raise ValueError("Missing existing Review keystore")
    build=sdk_tools(args.build_tools)
    aapt=build/("aapt.exe" if os.name=="nt" else "aapt")
    java=Path(os.environ["JAVA_HOME"])/"bin"/("java.exe" if os.name=="nt" else "java") if os.environ.get("JAVA_HOME") else (shutil.which("java") or "java")
    signer=[java,"-jar",build/"lib/apksigner.jar"]
    package_check(aapt,source,handoff)
    output=kit/"RedwoodReview.apk"
    if output.exists():
        raise FileExistsError("RedwoodReview.apk already exists. Use a freshly extracted kit; nothing overwritten.")
    with tempfile.TemporaryDirectory(dir=kit) as stage:
        tmp=Path(stage)/"signed.apk"
        subprocess.run([*signer,"sign","--ks",key,"--ks-key-alias","review","--out",tmp,source],check=True)
        signer_check(signer,tmp)
        package_check(aapt,tmp,handoff)
        with tmp.open("rb") as src, output.open("xb") as dest:
            shutil.copyfileobj(src,dest)
    print("Verified in-place Redwood Review update:",output,flush=True)
    print("SHA-256:",hashlib.sha256(output.read_bytes()).hexdigest(),flush=True)
    if args.publish:
        subprocess.run(["gh","release","upload",handoff["tag"],output,"--repo",REPO],check=True)


if __name__=="__main__":
    main()
