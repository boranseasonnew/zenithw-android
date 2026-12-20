"""Build the five Android shared libraries embedded in FFmpeg 0.18.1."""
import argparse
import os
import shutil
import subprocess
from pathlib import Path

ABIS = ("arm64-v8a", "x86_64", "armeabi-v7a", "x86")
LIBS = ("webp", "webpdecoder", "webpdemux", "webpmux", "sharpyuv")
COMMIT = "4fa21912338357f89e4fd51cf2368325b59e9bd9"
NDK = "28.2.13676358"
OUTPUT = Path(__file__).resolve().parents[1] / ".cache/webp"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sdk", default=os.getenv("ANDROID_HOME") or os.getenv("ANDROID_SDK_ROOT"), type=Path)
    parser.add_argument("--work", type=Path, default=OUTPUT.parent / "webp-build")
    args = parser.parse_args()
    if not args.sdk or not shutil.which("ninja"):
        parser.error("Set ANDROID_HOME and install Ninja, CMake and Android NDK " + NDK)
    ndk = args.sdk.resolve() / "ndk" / NDK
    strip = next((ndk / "toolchains/llvm/prebuilt").glob("*/bin/llvm-strip" + (".exe" if os.name == "nt" else "")))
    source = args.work.resolve() / "webp"
    if not source.exists():
        subprocess.check_call(["git", "clone", "--depth=1", "--branch", "v1.6.0",
                               "https://github.com/webmproject/libwebp.git", source])
    git = ["git", "-C", source]
    if (subprocess.check_output(git + ["rev-parse", "HEAD"], text=True).strip() != COMMIT
            or subprocess.check_output(git + ["status", "--porcelain"])):
        raise SystemExit("Expected a clean libwebp v1.6.0 source tree at " + str(source))
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for notice in ("COPYING", "PATENTS"):
        shutil.copyfile(source / notice, OUTPUT / notice)
    for abi in ABIS:
        build = args.work.resolve() / ("wp-" + abi)
        subprocess.check_call([
            "cmake", "-S", source, "-B", build, "-G", "Ninja",
            "-DCMAKE_MAKE_PROGRAM=" + Path(shutil.which("ninja")).as_posix(),
            "-DCMAKE_TOOLCHAIN_FILE=" + (ndk / "build/cmake/android.toolchain.cmake").as_posix(),
            "-DANDROID_ABI=" + abi, "-DANDROID_PLATFORM=android-24",
            "-DBUILD_SHARED_LIBS=ON", "-DCMAKE_BUILD_TYPE=Release",
            "-DCMAKE_SHARED_LINKER_FLAGS=-Wl,-z,max-page-size=16384",
        ])
        subprocess.check_call(["cmake", "--build", build, "--parallel", "6", "--target",
                               "webp", "webpdecoder", "webpdemux", "libwebpmux", "sharpyuv"])
        (OUTPUT / abi).mkdir(exist_ok=True)
        for lib in LIBS:
            name = f"lib{lib}.so"
            subprocess.check_call([strip, "--strip-unneeded", "-o", OUTPUT / abi / name, build / name])


if __name__ == "__main__":
    main()
