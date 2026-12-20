"""Replace only the five WebP libraries. Preserve Unix permissions and symlinks."""
import hashlib
import io
import sys
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile, ZipInfo

from build_webp import ABIS, LIBS, OUTPUT

SHA256 = "0a87ffa6cf912b0fe76c1a99b9107f543ee2f247935fae2c71f0822eb7bc5f49"


def patch(data, abi):
    replacements = {f"usr/lib/lib{name}.so": OUTPUT / abi / f"lib{name}.so" for name in LIBS}
    result = io.BytesIO()
    with ZipFile(io.BytesIO(data)) as source, ZipFile(result, "w") as target:
        for entry in source.infolist():
            path = replacements.pop(entry.filename, None)
            target.writestr(entry, path.read_bytes() if path else source.read(entry))
    if replacements:
        raise ValueError(f"Missing WebP entries in {abi}: {list(replacements)}")
    return result.getvalue()


def package(aar, destination):
    if not (OUTPUT / "COPYING").is_file():
        raise SystemExit("Run python scripts/build_webp.py first")
    with aar.open("rb") as stream:
        digest = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    if digest.hexdigest() != SHA256:
        raise ValueError("Unexpected FFmpeg 0.18.1 AAR digest")
    archives = {f"jni/{abi}/libffmpeg.zip.so": abi for abi in ABIS}
    destination.parent.mkdir(parents=True, exist_ok=True)
    temp = destination.with_suffix(".tmp")
    with ZipFile(aar) as source, ZipFile(temp, "w") as target:
        for entry in source.infolist():
            data = source.read(entry)
            abi = archives.pop(entry.filename, None)
            if abi:
                data = patch(data, abi)
                entry.compress_type = ZIP_STORED
            target.writestr(entry, data)
        for name in ("COPYING", "PATENTS"):
            info = ZipInfo(f"assets/third_party/libwebp/{name}")
            target.writestr(info, (OUTPUT / name).read_bytes(), ZIP_DEFLATED)
    if archives:
        raise ValueError(f"Missing FFmpeg archives: {list(archives)}")
    temp.replace(destination)


if __name__ == "__main__":
    package(Path(sys.argv[1]), Path(sys.argv[2]))
