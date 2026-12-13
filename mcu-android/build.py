"""Build only test artifacts. Never stage firmware in the APK tree."""
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import zipfile
from importlib.metadata import version

os.chdir(Path(__file__).resolve().parent)
SDK = Path(os.environ.get("ANDROID_HOME", os.environ.get("ANDROID_SDK_ROOT", ".")))
BT = Path(os.environ.get("MCU_BUILD_TOOLS", SDK / "build-tools/35.0.0"))
JAR = SDK / "platforms/android-35/android.jar"
OUT = Path("build")
SRC = Path("src/dev/slimp/konkrmcu")
APK = OUT / "KONKR-MCU-Flasher-0.1.0-alpha.apk"


def run(*args):
    subprocess.run([str(x) for x in args], check=True)


def tool(name):
    return BT / (name + ((".bat" if name in ("apksigner", "d8") else ".exe") if os.name == "nt" else ""))


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def native(folder):
    assert version("ziglang") == "0.14.1"
    for name in ("alpha6", "stock"):
        exe = folder / name
        zig = [sys.executable, "-m", "ziglang"]
        run(*zig, "cc", "-target", "aarch64-linux-gnu", "-mcpu=baseline", "-O2",
            "-g0", "-ffreestanding", "-fno-stack-protector", "-fno-sanitize=all",
            "-fno-builtin", "-fno-pic", "-fno-pie", "-nostdlib",
            *([] if name == "alpha6" else ["-DRESTORE_STOCK"]),
            "-c", "native/engine.c", "-o", folder/"engine.o")
        run(*zig, "ld.lld", "-m", "aarch64elf", "-static", "-s", "-z",
            "max-page-size=65536", "-e", "_start", folder/"engine.o", "-o", exe)
        data = exe.read_bytes()
        if data[:6] != b"\x7fELF\x02\x01" or data[16:20] != b"\x02\x00\xb7\x00":
            raise ValueError("Expected a little-endian ARM64 executable")
        print(name, sha(exe))
        shutil.copyfile(exe, OUT/name)


def audit(apk, folder):
    allowed = {"AndroidManifest.xml", "classes.dex", "resources.arsc", "res/drawable/icon.xml", "res/drawable/heart.xml",
               "assets/alpha6", "assets/stock", "assets/session.sh",
               "META-INF/MANIFEST.MF", "META-INF/TEST.SF", "META-INF/TEST.RSA"}
    with zipfile.ZipFile(apk) as z:
        if set(z.namelist()) - allowed or len(z.namelist()) != len(set(z.namelist())):
            raise ValueError("Unexpected APK entries: " + repr(set(z.namelist()) - allowed))
        for name in z.namelist():
            blob = z.read(name)
            if len(blob) == 58568 or b"\xa0\x58\x00\x20\x9d\xc1\x00\x08" in blob:
                raise ValueError("Possible firmware in " + name)
        for name in ("alpha6", "stock"):
            if z.read("assets/"+name) != (folder/name).read_bytes():
                raise ValueError("Helper mismatch")


def build(folder):
    tests, classes, dex = [folder/p for p in ("tests", "classes", "dex")]
    for p in (tests, classes, dex):
        p.mkdir()
    javac = ["javac", "-encoding", "UTF-8", "--release", "8", "-Xlint:-options"]
    run(*javac, "-d", tests, *(SRC/(x+".java") for x in ("FirmwarePatch", "TransferReport", "Session", "StockImport")),
        *Path("tests").glob("*.java"))
    run("java", "-cp", tests, "OfflineTest", *sys.argv[1:])
    run("java", "-cp", tests, "SessionTest")
    run('java', '-cp', tests, 'ImportTest', *sys.argv[1:])
    native(folder)
    if os.environ.get("MCU_NATIVE_ONLY"):
        return
    run(*javac, "-classpath", JAR, "-d", classes, *SRC.glob("*.java"))
    run(tool("d8"), "--min-api", "26", "--lib", JAR, "--output", dex, *classes.rglob("*.class"))
    run(tool("aapt2"), "compile", "--dir", "res", "-o", folder/"res.zip")
    raw, aligned = folder/"raw.apk", folder/"aligned.apk"
    run(tool("aapt2"), "link", "-I", JAR, "--manifest", "AndroidManifest.xml",
        "-o", raw, folder/"res.zip")
    with zipfile.ZipFile(raw, "a", compression=zipfile.ZIP_DEFLATED) as z:
        z.write(dex/"classes.dex", "classes.dex")
        z.writestr("assets/session.sh", Path("assets/session.sh").read_text(encoding="utf8"))
        for name in ("alpha6", "stock"):
            z.write(folder/name, "assets/"+name)
    run(tool("zipalign"), "-f", "-p", "4", raw, aligned)
    key = OUT/"test.jks"
    if not key.exists():
        run("keytool", "-genkeypair", "-keystore", key, "-storepass", "android", "-keypass",
            "android", "-alias", "test", "-keyalg", "RSA", "-keysize", "2048",
            "-validity", "3650", "-dname", "CN=KONKR MCU Local Test", "-noprompt")
    run(tool("apksigner"), "sign", "--ks", key, "--ks-key-alias", "test",
        "--ks-pass", "pass:android", "--key-pass", "pass:android", "--out", APK, aligned)
    run(tool("apksigner"), "verify", "--verbose", APK)
    audit(APK, folder)
    (OUT/"SHA256SUMS").write_bytes(f"{sha(APK)}  {APK.name}\n".encode())
    print(sha(APK), APK)


if __name__ == "__main__":
    OUT.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir=OUT) as tmp:
        build(Path(tmp))
