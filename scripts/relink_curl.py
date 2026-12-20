"""Link the official curl-impersonate CLI to its pinned full static library."""
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import io
import os
import re
import subprocess
import tarfile
import tempfile

TARGETS = {"arm64-v8a":"aarch64", "armeabi-v7a":"armv7a", "x86":"i686", "x86_64":"x86_64"}


def checkout(root, repo, tag, commit):
    dest = root / repo.split("/")[-1]
    subprocess.run(["git", "-c", "core.autocrlf=false", "clone", "--quiet", "--depth=1",
                    "--branch", tag, "https://github.com/"+repo+".git", str(dest)], check=True)
    if subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=dest, text=True).strip() != commit:
        raise ValueError("Native source revision mismatch")
    return dest


def sources(root, manifest):
    src = checkout(root, "curl/curl", "curl-8_23_0", manifest["cli_commit"])
    patch = checkout(root, "lexiforest/curl-impersonate", "v"+manifest["version"], manifest["source_commit"])
    subprocess.run(["git", "apply", "--whitespace=nowarn", "--include=src/*.c", "--include=src/*.h",
                    "--include=include/*.h", "--include=lib/*.h", str(patch/"patches/curl.patch")], cwd=src, check=True)
    return src


def build(src, abi, record, cache):
    from package_native_curl import obtain_archive, read_member, elf_info
    ndk = Path(Path(os.environ["ANDROID_HOME"])/"ndk/28.2.13676358" if "ANDROID_HOME" in os.environ else os.environ["ANDROID_NDK_HOME"])
    tools = next((ndk/"toolchains/llvm/prebuilt").glob("*/bin"))
    clang = tools / ("clang.exe" if os.name=="nt" else "clang")
    archive = "lib"+record["archive"]
    pin = dict(archive=archive, url=record["url"].replace(record["archive"], archive),
               archive_sha256=record["static_sha256"])
    data = obtain_archive(pin, cache, 20*1024*1024)
    target = "--target="+TARGETS[abi]+"-linux-android"+("eabi" if abi=="armeabi-v7a" else "")+"24"
    makefile = (src/"src/Makefile.inc").read_text()
    files = re.findall(r"[\w/.-]+\.c\b", makefile.split("\nCURL_CFILES =")[1].split("\n\n")[0])
    files += ["toolx/tool_time.c"]
    with tempfile.TemporaryDirectory() as tmp:
        tmp = Path(tmp)
        lib = tmp/"libcurl.a"
        with tarfile.open(fileobj=io.BytesIO(data),mode="r:gz") as tar:
            lib.write_bytes(read_member(tar, "libcurl-impersonate.a", 80*1024*1024))
        def compile_file(name):
            obj = tmp/(Path(name).stem+".o")
            subprocess.run([clang, target, "-I"+str(Path(__file__).resolve().parent), "-I../include", "-I../lib", "-I.",
                            "-DCURL_STATICLIB", "-DHAVE_CONFIG_H", "-DNDEBUG", "-D_FORTIFY_SOURCE=2",
                            "-Os", "-fPIE", "-ffunction-sections", "-fdata-sections", "-fstack-protector-strong",
                            "-c", name, "-o", obj], cwd=src/"src", check=True)
            return obj
        with ThreadPoolExecutor(max_workers=5) as pool:
            objects = list(pool.map(compile_file, files))
        out = tmp/"curl"
        subprocess.run([clang, target, "-pie", "-Wl,-z,max-page-size=16384,-z,relro,-z,now,--gc-sections",
                        "-s", *objects, lib, "-lc++_shared", "-lm", "-ldl", "-o", out],check=True)
        binary = out.read_bytes()
        info = elf_info(binary)
        if not info["supports_16k"] or info["elf_machine"] != record["elf_machine"] or info["minimum_android_api"] != 24:
            raise ValueError("Unexpected linked CLI ABI, API or page size")
        return binary, info
