"""Inspect PT_LOAD alignment in Android APKs and all nested ZIP payloads."""
import io
import struct
import sys
from pathlib import Path
from zipfile import ZipFile

PAGE = 16384


def check_elf(data, name):
    # Android supports 16 KiB pages on 64-bit ABIs. Still parse all ELF32
    # headers, but retain the 4 KiB requirement for legacy 32-bit devices.
    if data[4] not in (1, 2) or data[5] != 1:
        raise ValueError(f"{name}: unsupported ELF format")
    wide = data[4] == 2
    page = PAGE if wide else 4096
    phoff, = struct.unpack_from("<Q" if wide else "<I", data, 32 if wide else 28)
    size, count = struct.unpack_from("<HH", data, 54 if wide else 42)
    loads = 0
    for i in range(count):
        pos = phoff + i * size
        if wide:
            kind, _, offset, address, _, _, _, align = struct.unpack_from("<II6Q", data, pos)
        else:
            kind, offset, address, _, _, _, _, align = struct.unpack_from("<8I", data, pos)
        if kind == 1:
            loads += 1
            if align < page or align & (align - 1) or (address - offset) % page:
                return f"{name}: PT_LOAD[{i}] align={align} offset={offset} vaddr={address}"
    if not loads:
        return f"{name}: no PT_LOAD segments"


def inspect(archive, path, errors):
    count = 0
    with ZipFile(archive) as z:
        for entry in z.infolist():
            name = f"{path}!{entry.filename}"
            with z.open(entry) as stream:
                magic = stream.read(4)
                if magic == b'\x7fELF':
                    count += 1
                    error = check_elf(magic + stream.read(), name)
                    if error:
                        errors.append(error)
                elif magic == b'PK\x03\x04':
                    count += inspect(io.BytesIO(magic + stream.read()), name, errors)
                elif entry.filename.endswith(".zip.so"):
                    errors.append(f"{name}: expected nested ZIP")
                elif entry.filename.endswith("/libzenithcurl.so"):
                    errors.append(f"{name}: expected ELF executable")
    return count


if __name__ == "__main__":
    if len(sys.argv) < 2:
        raise SystemExit("Usage: python scripts/check_apk_elf.py APK [APK ...]")
    errors = []
    for arg in sys.argv[1:]:
        count = inspect(Path(arg), arg, errors)
        print(f"{arg}: inspected {count} ELF files")
        if not count:
            errors.append(f"{arg}: no native libraries")
    if errors:
        raise SystemExit("\n".join(errors))
