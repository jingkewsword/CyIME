#!/usr/bin/env python3
"""Build or inspect the arm64 no-INTERNET offline-full variant (CyIME 1.16.11)."""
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
MIRROR = "https://www.modelscope.cn/models/Cyletix/cyime-model/resolve/master/"
RIME = "app/src/main/assets/rime_chinese"
# Pinned to upstream v10d-dr5pro in CandidateModelCatalog.kt at 28f5281.
MODELS = {
    "t9_ngram.lm": ("t9_ngram-model-v10d-p1e-08.c3.lm", 190158296, "1e213c5513247a14eac69d4c18e1d14838caba7700840ffbf8ada6635e8ce751"),
    "t9_rerank.onnx": ("t9_rerank-dr5-pro.onnx", 17021836, "2755e269e578482e6c826a7d9e2316e50782d966ed150d234e69df1418110a06"),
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
        manifest = json.loads(archive.read("assets/bundled-models/manifest.json"))
        models = {m["id"]: m for m in manifest}
        for model_id in ("sensevoice-multilingual-int8", "paraformer-zh-en-int8"):
            files = models.get(model_id, {}).get("files")
            if not files:
                raise ValueError(f"Bundled ASR model missing: {model_id}")
            for file in files:
                name = f"assets/bundled-models/{model_id}/{file['name']}"
                if archive.getinfo(name).file_size != file["size"]:
                    raise ValueError(f"Wrong ASR asset size: {name}")
                with archive.open(name) as model:
                    if hashlib.file_digest(model, "sha256").hexdigest() != file["sha256"]:
                        raise ValueError(f"Wrong ASR asset digest: {name}")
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
        base = re.search(r'applicationId\s*=\s*"([^"]+)"', manifest)
        offline = manifest.split('create("offline") {', 1)
        block = offline[1].split("}", 1)[0] if len(offline) == 2 else ""
        suffix = re.search(r'applicationIdSuffix\s*=\s*"([^"]+)"', block)
        if not base or base[1] + (suffix[1] if suffix else "") != args.expected_id:
            raise ValueError("Set the expected fork applicationId / offline applicationIdSuffix before building")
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
                            "-PbundleModels=true", f"-PpythonExecutable={sys.executable}", "--no-daemon"],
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
    subprocess.run([signer, "verify", "--print-certs", apk], check=True)
    with apk.open("rb") as f:
        print("SHA256", hashlib.file_digest(f, "sha256").hexdigest(), apk)

if __name__ == "__main__":
    main()
