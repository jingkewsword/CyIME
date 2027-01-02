#!/usr/bin/env python3
"""Build or inspect the arm64 no-INTERNET offline-full variant (CyIME 1.16.14)."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
from urllib.error import URLError
from urllib.request import urlopen
from zipfile import ZipFile

ORIGIN = "https://github.com/Cyletix/CyIME/releases/download/models/"
MIRROR = "https://www.modelscope.cn/models/Cyletix/cyime-model/resolve/master/models/sentence/"
RIME = "app/src/main/assets/rime_chinese"
BUNDLED_IDS = ("sensevoice-multilingual-int8", "paraformer-zh-en-int8", "ochwpro")
HANDWRITING = {
    "ochwpro.onnx": (7001270, "8a6095f9ccd222fa391d4e98e2795f478d3d88daaa62d4844677fac18c7acb02"),
    "char_index.json": (51317, "171cf2ac23731428ac9dd28f64be82dece5f66a0ca3d674ffb3b567b51532176"),
}
# Pinned to the upstream recommended v11b-67m-r7pro candidate package.
MODELS = {
    "t9_ngram.lm": ("t9_ngram-v11b-67m-v3.c3.lm", 66694056, "aa5cad923d3486de6f4b630d70efe3037aac37a8eec5f6d15ed3677ab105fc71"),
    "t9_rerank.onnx": ("t9_rerank-r7-pro.onnx", 33757851, "a6d042e0c99086bf1bd489dbb7bf49d02b1c9d3f83364e0c3e333a6aa54c9727"),
    "t9_rerank.vocab": ("t9_rerank-v1.vocab", 32005, "19dcc77a208c458ef8a17593e642fb2ab560e6f2bbbef6f3190acbcb7826da43"),
}

def matches(path, size, digest):
    if not path.is_file() or path.stat().st_size != size:
        return False
    with path.open("rb") as src:
        return hashlib.file_digest(src, "sha256").hexdigest() == digest

def get_model(cache, asset, size, digest):
    path = cache / asset
    if matches(path, size, digest):
        return path
    cache.mkdir(parents=True, exist_ok=True)
    errors = []
    for origin in (ORIGIN, MIRROR):
        with tempfile.NamedTemporaryFile(dir=cache, prefix=asset + ".", delete=False) as tmp:
            pending = Path(tmp.name)
            try:
                print(f"Downloading {asset} from {origin}", flush=True)
                with urlopen(origin + asset, timeout=120) as src:
                    shutil.copyfileobj(src, tmp)
                tmp.close()
                if not matches(pending, size, digest):
                    raise ValueError(f"Model failed size/hash validation: {asset}")
                pending.replace(path)
                return path
            except (URLError, OSError, ValueError) as exc:
                errors.append(f"{origin}: {exc}")
            finally:
                pending.unlink(missing_ok=True)
    raise RuntimeError(f"Unable to get verified {asset}: {errors}")

def verify_bundled_models(archive):
    root = "assets/bundled-models/"
    manifest = json.loads(archive.read(root + "manifest.json"))
    models = {model["id"]: model for model in manifest}
    if len(manifest) != len(BUNDLED_IDS) or set(models) != set(BUNDLED_IDS):
        raise ValueError("Unexpected bundled model list")
    expected = [root + "manifest.json"]
    for model_id, model in models.items():
        files = model.get("files")
        if not files or len({f["name"] for f in files}) != len(files):
            raise ValueError(f"Missing or duplicate bundled files: {model_id}")
        if model_id == "ochwpro":
            listed = {f["name"]: (f["size"], f["sha256"]) for f in files}
            if model.get("version") != "v1.2" or listed != HANDWRITING:
                raise ValueError("Unexpected handwriting model manifest")
        for file in files:
            name = f"{root}{model_id}/{file['name']}"
            expected.append(name)
            if archive.getinfo(name).file_size != file["size"]:
                raise ValueError(f"Wrong bundled asset size: {name}")
            with archive.open(name) as stream:
                if hashlib.file_digest(stream, "sha256").hexdigest() != file["sha256"]:
                    raise ValueError(f"Wrong bundled asset digest: {name}")
    actual = [p for p in archive.namelist() if p.startswith(root) and not p.endswith("/")]
    if sorted(actual) != sorted(expected):
        raise ValueError("Bundled directory does not match manifest")

def verify_assets(apk):
    with ZipFile(apk) as archive:
        receipt = archive.read("assets/rime-bundled-manifest.tsv").decode("utf-8").splitlines()
        index = set(archive.namelist())
        for dest, (_, size, digest) in MODELS.items():
            entry = "rime_chinese/" + dest
            if archive.getinfo("assets/" + entry).file_size != size:
                raise ValueError(f"Wrong model size: {entry}")
            with archive.open("assets/" + entry) as model:
                if hashlib.file_digest(model, "sha256").hexdigest() != digest:
                    raise ValueError(f"Wrong model digest: {entry}")
            if f"{digest}\t{size}\t{entry}\t{dest}" not in receipt:
                raise ValueError(f"Model not in runtime extraction manifest: {entry}")
        verify_bundled_models(archive)
        if not any(name.startswith("lib/arm64-v8a/") for name in index):
            raise ValueError("arm64-v8a native libraries missing")

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--gradle", default=os.environ.get("GRADLE_BIN", "./gradlew"),
                   help="Optional path to an already-verified Gradle distribution executable")
    p.add_argument("--repo", type=Path, default=Path.cwd())
    p.add_argument("--apk", type=Path, help="Verify this already-built APK without modifying checkout")
    p.add_argument("--expected-id", required=True, help="Fork-specific Android applicationId")
    p.add_argument("--stage-only", action="store_true", help="Download and verify model cache; do not build")
    p.add_argument("--unsigned", action="store_true", help="Build/verify an unsigned archive for later signing; not installable")
    p.add_argument("--expected-certificate", default="576193eccd4a76d8d4e083c3e3fb9552f07f6384311276d4cb4c49dba7334588")
    args = p.parse_args()
    repo = args.repo.resolve()
    if args.expected_id == "com.cyletix.cyime":
        p.error("Use a fork-specific applicationId rather than upstream's")
    if args.apk:
        apk = args.apk.resolve()
    elif args.stage_only:
        for model in MODELS.values():
            get_model(repo / ".gradle/offline-full-model-cache", *model)
        return
    else:
        manifest = (repo / "app/build.gradle.kts").read_text()
        offline_id = re.search(r'variant\.applicationId\.set\("([^"]+)"\)', manifest)
        if not offline_id or offline_id[1] != args.expected_id:
            raise ValueError("Set the expected offline variant applicationId before building")
        created = []
        try:
            for dest, model in MODELS.items():
                path = repo / RIME / dest
                if path.exists():
                    if not matches(path, *model[1:]):
                        raise ValueError(f"Refusing to overwrite unexpected model: {path}")
                else:
                    source = get_model(repo / ".gradle/offline-full-model-cache", *model)
                    with path.open("xb") as out:
                        created.append(path)
                        with source.open("rb") as src:
                            shutil.copyfileobj(src, out)
            subprocess.run([args.gradle, ":app:assembleOffline", "-I", "scripts/phone-release-abi.gradle",
                            "-PbundleModels=true", "-PbundledModelIds=" + ",".join(BUNDLED_IDS),
                            *(["-PjkswordUnsigned=true"] if args.unsigned else []),
                            f"-PpythonExecutable={sys.executable}", "--no-daemon", "--max-workers=2"],
                           cwd=repo, check=True)
            candidates = list((repo / "app/build/outputs/apk/offline").glob("*-full-offline-arm64-v8a.apk"))
            if len(candidates) != 1:
                raise ValueError(f"Expected exactly one offline full arm64 APK, found {candidates}")
            apk = candidates[0]
        finally:
            for path in created:
                path.unlink()
    android_home = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    sdk = Path(android_home) if android_home else None
    analyzer = shutil.which("apkanalyzer") or (sdk / "cmdline-tools/latest/bin/apkanalyzer" if sdk else "apkanalyzer")
    signers = sorted((sdk / "build-tools").glob("*/apksigner")) if sdk else []
    signer = shutil.which("apksigner") or (signers[-1] if signers else "apksigner")
    pkg = subprocess.check_output([analyzer, "manifest", "application-id", apk], text=True).strip()
    if pkg != args.expected_id:
        raise ValueError(f"Incorrect package id: {pkg}")
    perms = subprocess.check_output([analyzer, "manifest", "permissions", apk], text=True)
    if "android.permission.INTERNET" in perms:
        raise ValueError("The final merged manifest still declares INTERNET")
    verify_assets(apk)
    result = subprocess.run([signer, "verify", "--print-certs", apk], text=True, capture_output=True)
    if args.unsigned:
        if result.returncode == 0:
            raise ValueError("Expected an unsigned archive, but APK signature verification succeeded")
        print("UNSIGNED: archive checks passed; signing is required before installation")
    else:
        result.check_returncode()
        certificates = re.findall(r"certificate SHA-256 digest: ([0-9a-f]+)", result.stdout)
        if certificates != [args.expected_certificate.lower()]:
            raise ValueError("APK does not use the expected upgrade signing certificate")
    with apk.open("rb") as f:
        print("SHA256", hashlib.file_digest(f, "sha256").hexdigest(), apk)

if __name__ == "__main__":
    main()
