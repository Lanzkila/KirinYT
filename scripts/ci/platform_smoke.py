#!/usr/bin/env python3
"""Host-side smoke checks for the Android-bundled yt-dlp and helper APKs.

The Android emulator on standard GitHub Linux runners uses software TCG. Running
the full Python runtime there makes startup/unpacking so slow that the test
measures emulator performance rather than KirinYT's yt-dlp integration.
This script inspects the actual APK payloads, then runs the exact yt-dlp
resource extracted from the built APK on the host to exercise extractors,
public page probes, native HTTP, and aria2c without an emulator.
"""
from __future__ import annotations

import argparse
import concurrent.futures
import io
import json
import os
import pathlib
import subprocess
import sys
import tempfile
import threading
import zipfile
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

EXPECTED_EXTRACTORS = (
    "Youtube",
    "Instagram",
    "BiliBili",
    "TikTok",
    "Twitter",
    "Facebook",
    "Twitch",
    "Vimeo",
    "Soundcloud",
    "Reddit",
)

SAMPLES = (
    ("YouTube", "https://www.youtube.com/watch?v=BaW_jenozKc"),
    ("Bilibili", "https://www.bilibili.com/video/BV13x41117TL"),
    ("Instagram", "https://www.instagram.com/reel/Chunk8-jurw/"),
    ("TikTok", "https://www.tiktok.com/@leenabhushan/video/6748451240264420610"),
    ("X", "https://twitter.com/starwars/status/665052190608723968"),
    ("Facebook", "https://www.facebook.com/WatchESLOne/videos/359649331226507/"),
    ("Twitch", "https://www.twitch.tv/videos/635475444"),
    ("Vimeo", "https://vimeo.com/160743502/abd0e13fb4"),
    ("SoundCloud", "https://soundcloud.com/jaimemf/youtube-dl-test-video-a-y-baw/s-8Pjrp"),
    ("Reddit", "https://www.reddit.com/r/videos/comments/6rrwyj/that_small_heart_attack/"),
)


def log(message: str) -> None:
    print(message, flush=True)


def run(command: list[str], *, timeout: int, cwd: pathlib.Path | None = None) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        command,
        cwd=cwd,
        text=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        timeout=timeout,
        check=False,
    )


def read_zip_member(archive: zipfile.ZipFile, candidates: tuple[str, ...]) -> bytes | None:
    names = set(archive.namelist())
    for candidate in candidates:
        if candidate in names:
            return archive.read(candidate)
    return None


def find_android_apk(apk_dir: pathlib.Path) -> pathlib.Path:
    apks = sorted(apk_dir.rglob("*.apk"))
    if not apks:
        raise RuntimeError(f"No Android APK artifact found under {apk_dir}")

    for apk in apks:
        try:
            with zipfile.ZipFile(apk) as archive:
                names = set(archive.namelist())
                # Python is a zipped runtime; aria2c 3.1.0 is a standalone
                # static executable and intentionally has no .zip.so payload.
                has_python = (
                    "lib/x86_64/libpython.so" in names
                    and "lib/x86_64/libpython.zip.so" in names
                )
                has_aria = "lib/x86_64/libaria2c.so" in names
                has_ytdlp = any(
                    name == "res/raw/ytdlp"
                    or name == "res/raw/ytdlp.py"
                    or name.startswith("res/raw/ytdlp.")
                    for name in names
                )
                if has_python and has_aria and has_ytdlp:
                    return apk
        except (OSError, zipfile.BadZipFile):
            continue

    inspected = ", ".join(apk.name for apk in apks)
    raise RuntimeError(
        "No built APK contains res/raw/ytdlp, the x86_64 Python runtime and the static aria2c executable. "
        f"Inspected: {inspected}"
    )


def check_elf_x86_64(data: bytes, label: str) -> None:
    if len(data) < 20 or data[:4] != b"\x7fELF":
        raise RuntimeError(f"{label} is not an ELF executable")
    if data[5] != 1:
        raise RuntimeError(f"{label} is not little-endian ELF")
    machine = int.from_bytes(data[18:20], "little")
    if machine != 62:
        raise RuntimeError(f"{label} has ELF machine={machine}, expected x86_64 (62)")


def check_zip_payload(data: bytes, label: str) -> None:
    try:
        with zipfile.ZipFile(io.BytesIO(data)) as payload:
            if not payload.namelist():
                raise RuntimeError(f"{label} ZIP archive is empty")
    except zipfile.BadZipFile as error:
        raise RuntimeError(f"{label} is not a valid ZIP runtime archive") from error


def validate_runtime_apk(apk_path: pathlib.Path, runtime: str) -> None:
    executable = f"lib/x86_64/lib{runtime}.so"
    payload = f"lib/x86_64/lib{runtime}.zip.so"
    with zipfile.ZipFile(apk_path) as archive:
        names = set(archive.namelist())
        if executable not in names:
            raise RuntimeError(f"{apk_path.name} is missing executable: {executable}")
        check_elf_x86_64(archive.read(executable), f"{apk_path.name}:{executable}")

        # Python's standard library is delivered in libpython.zip.so.
        # aria2c 3.1.0 is statically linked and only ships libaria2c.so.
        payload_present = payload in names
        if runtime == "python" and not payload_present:
            raise RuntimeError(f"{apk_path.name} is missing Python runtime archive: {payload}")
        if payload_present:
            check_zip_payload(archive.read(payload), f"{apk_path.name}:{payload}")

    payload_status = "present" if payload_present else "not-required-static-runtime"
    log(
        f"APK_RUNTIME_PASS name={apk_path.name} runtime={runtime} "
        f"abi=x86_64 payload={payload_status}"
    )

def extract_bundled_ytdlp(apk_path: pathlib.Path, destination: pathlib.Path) -> pathlib.Path:
    with zipfile.ZipFile(apk_path) as archive:
        resource = read_zip_member(
            archive,
            ("res/raw/ytdlp", "res/raw/ytdlp.py"),
        )
        if resource is None:
            candidates = [
                name for name in archive.namelist()
                if name.endswith("/raw/ytdlp") or name.startswith("res/raw/ytdlp.")
            ]
            if candidates:
                resource = archive.read(candidates[0])
        if resource is None:
            raise RuntimeError("The built APK does not contain the R.raw.ytdlp resource")
    if not resource or len(resource) < 100_000:
        raise RuntimeError("The extracted R.raw.ytdlp resource is empty or unexpectedly small")
    destination.write_bytes(resource)
    log(f"YTDLP_RESOURCE_PASS apk={apk_path.name} bytes={len(resource)}")
    return destination


def run_ytdlp(script: pathlib.Path, *arguments: str, timeout: int = 30) -> subprocess.CompletedProcess[str]:
    return run(
        [sys.executable, str(script), "--ignore-config", *arguments],
        timeout=timeout,
        cwd=script.parent,
    )


def check_extractor_inventory(script: pathlib.Path) -> None:
    version = run_ytdlp(script, "--version", timeout=20)
    if version.returncode != 0 or not version.stdout.strip():
        raise RuntimeError(
            "Bundled yt-dlp --version failed: "
            + (version.stderr or version.stdout).strip()[:1000]
        )
    log(f"YTDLP_VERSION_PASS version={version.stdout.strip()}")

    result = run_ytdlp(script, "--list-extractors", "--no-warnings", timeout=60)
    if result.returncode != 0:
        raise RuntimeError(
            "Bundled yt-dlp --list-extractors failed: "
            + (result.stderr or result.stdout).strip()[:1000]
        )

    extractors = [line.strip() for line in result.stdout.splitlines() if line.strip()]
    missing = [
        expected for expected in EXPECTED_EXTRACTORS
        if not any(expected.casefold() in extractor.casefold() for extractor in extractors)
    ]
    log(f"EXTRACTOR_COUNT={len(extractors)}")
    if len(extractors) <= 500 or missing:
        raise RuntimeError(
            f"Extractor inventory invalid; count={len(extractors)}, missing={missing}"
        )
    log(f"EXTRACTOR_INVENTORY_PASS platforms={','.join(EXPECTED_EXTRACTORS)}")


def probe_one(script: pathlib.Path, name: str, url: str) -> tuple[str, bool, str]:
    try:
        result = run_ytdlp(
            script,
            "--dump-single-json",
            "--skip-download",
            "--no-playlist",
            "--no-warnings",
            "--quiet",
            "--socket-timeout", "12",
            "--retries", "0",
            "--extractor-retries", "0",
            url,
            timeout=18,
        )
        if result.returncode != 0:
            reason = (result.stderr or result.stdout).replace("\n", " ").strip()[:300]
            return name, False, reason or f"yt-dlp exit {result.returncode}"
        media = None
        for line in reversed(result.stdout.splitlines()):
            try:
                candidate = json.loads(line)
                if isinstance(candidate, dict) and candidate.get("id"):
                    media = candidate
                    break
            except json.JSONDecodeError:
                continue
        if media is None:
            return name, False, "No media JSON returned"
        extractor = media.get("extractor_key") or media.get("extractor") or "unknown"
        return name, True, f"{extractor}/{media.get('id', 'unknown')}"
    except subprocess.TimeoutExpired:
        return name, False, "probe exceeded 18s"


def check_public_platforms(script: pathlib.Path) -> None:
    passed = 0
    with concurrent.futures.ThreadPoolExecutor(max_workers=5) as executor:
        futures = [
            executor.submit(probe_one, script, name, url)
            for name, url in SAMPLES
        ]
        for future in concurrent.futures.as_completed(futures):
            name, ok, detail = future.result()
            if ok:
                passed += 1
                log(f"PROBE_PASS platform={name} result={detail}")
            else:
                log(f"PROBE_FAIL platform={name} reason={detail}")
    log(f"PROBE_SUMMARY passed={passed} total={len(SAMPLES)}")
    if passed == 0:
        log("::warning::No public sample endpoint was reachable from this runner; runtime, extractor inventory and local downloader checks remain the CI gates")


def check_downloaders(script: pathlib.Path, workdir: pathlib.Path) -> None:
    media = (
        b"\x00\x00\x00\x18ftypisom\x00\x00\x02\x00isomiso2"
        + (b"KirinYT platform smoke payload\n" * 4096)
    )

    class Handler(BaseHTTPRequestHandler):
        def do_HEAD(self) -> None:
            self.send_response(200)
            self.send_header("Content-Type", "video/mp4")
            self.send_header("Content-Length", str(len(media)))
            self.send_header("Accept-Ranges", "bytes")
            self.end_headers()

        def do_GET(self) -> None:
            start, end = 0, len(media) - 1
            range_header = self.headers.get("Range")
            if range_header and range_header.startswith("bytes="):
                raw = range_header.removeprefix("bytes=").split("-", 1)
                start = int(raw[0] or 0)
                end = min(int(raw[1]) if raw[1] else end, len(media) - 1)
                self.send_response(206)
                self.send_header("Content-Range", f"bytes {start}-{end}/{len(media)}")
            else:
                self.send_response(200)
            body = media[start:end + 1]
            self.send_header("Content-Type", "video/mp4")
            self.send_header("Content-Length", str(len(body)))
            self.send_header("Accept-Ranges", "bytes")
            self.end_headers()
            self.wfile.write(body)

        def log_message(self, _format: str, *_args: object) -> None:
            return

    server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    url = f"http://127.0.0.1:{server.server_port}/sample.mp4"
    try:
        modes = (
            ("native", "http,https:native"),
            ("aria2c", "aria2c"),
        )
        for label, downloader in modes:
            destination = workdir / f"{label}-sample.mp4"
            destination.unlink(missing_ok=True)
            result = run_ytdlp(
                script,
                "--force-generic-extractor",
                "--no-playlist",
                "--no-warnings",
                "--quiet",
                "--no-part",
                "--downloader", downloader,
                "-f", "best",
                "-o", str(destination),
                url,
                timeout=30,
            )
            if result.returncode != 0:
                raise RuntimeError(
                    f"{label} downloader failed: "
                    + (result.stderr or result.stdout).replace("\n", " ")[:800]
                )
            if not destination.exists() or destination.read_bytes() != media:
                raise RuntimeError(f"{label} downloader did not reproduce the test media payload")
            log(f"TRANSFER_PASS downloader={label} bytes={destination.stat().st_size}")
    finally:
        server.shutdown()
        server.server_close()


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk-dir", type=pathlib.Path, required=True)
    parser.add_argument("--python-apk", type=pathlib.Path, required=True)
    parser.add_argument("--aria2-apk", type=pathlib.Path, required=True)
    args = parser.parse_args()

    for path in (args.apk_dir, args.python_apk, args.aria2_apk):
        if not path.exists():
            raise RuntimeError(f"Required CI input does not exist: {path}")

    app_apk = find_android_apk(args.apk_dir)
    validate_runtime_apk(app_apk, "python")
    validate_runtime_apk(app_apk, "aria2c")
    validate_runtime_apk(args.python_apk, "python")
    validate_runtime_apk(args.aria2_apk, "aria2c")

    with tempfile.TemporaryDirectory(prefix="kirinyt-platform-smoke-") as temporary:
        workdir = pathlib.Path(temporary)
        script = extract_bundled_ytdlp(app_apk, workdir / "yt-dlp")
        check_extractor_inventory(script)
        check_downloaders(script, workdir)
        check_public_platforms(script)

    log("PLATFORM_SMOKE_SUCCESS")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as error:
        log(f"::error::{error}")
        raise SystemExit(1)
