#!/usr/bin/env python3
"""Archive older release versions from the live R2 bucket to an archive bucket.

For a given platform (default: android), this script:
1. Scans ``loveace/releases/<platform>/`` in the source bucket and groups keys
   by semantic version directory.
2. Reads ``loveace/manifest_v2.json`` and protects every version referenced by
   the manifest so active download/OTA URLs are never broken.
3. Keeps the latest ``--keep`` semantic versions (default: 3).
4. For each older, unprotected version:
   - Checks whether ``<platform>/<version>/loveace-<platform>-<version>.tar.zst``
     already exists in the archive bucket with a non-zero size (idempotent).
   - Otherwise downloads all files for that version, packs them into a POSIX
     tar archive, compresses losslessly with ``zstd -19 --long=31 -T0``,
     verifies integrity with ``zstd -t --long=31``, uploads to the archive
     bucket, and verifies the remote object size matches the local archive.
   - Only after archive verification succeeds, deletes the old version's keys
     from the source bucket.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import tarfile
import tempfile
from dataclasses import dataclass
from pathlib import Path
from typing import Iterable
from urllib.error import HTTPError
from urllib.parse import quote, urlencode, urlsplit
from urllib.request import Request, urlopen

import opendal

from config import get_settings


MANIFEST_V2_KEY = "loveace/manifest_v2.json"
SEMVER_RE = re.compile(
    r"^v?(?P<major>\d+)"
    r"(?:\.(?P<minor>\d+))?"
    r"(?:\.(?P<patch>\d+))?"
    r"(?:-(?P<prerelease>[0-9A-Za-z.-]+))?"
    r"(?:\+(?P<build>[0-9A-Za-z.-]+))?$"
)


@dataclass(frozen=True)
class StorageConfig:
    endpoint: str
    access_key: str
    secret_key: str
    region: str
    source_bucket: str
    archive_bucket: str
    cf_account_id: str | None = None
    cf_api_token: str | None = None

    @property
    def has_s3_credentials(self) -> bool:
        return bool(self.endpoint and self.access_key and self.secret_key)

    @property
    def has_cf_rest_credentials(self) -> bool:
        return bool(self.cf_account_id and self.cf_api_token)


@dataclass(frozen=True)
class _RestMetadata:
    content_length: int
    is_file: bool = True


@dataclass(frozen=True)
class _RestEntry:
    path: str
    metadata: _RestMetadata


class CloudflareR2RestOperator:
    """Minimal operator backed by Cloudflare's R2 REST API (v4).

    Allows accessing any R2 bucket using an account-wide ``CLOUDFLARE_API_TOKEN``
    (Workers R2 Storage: Edit) even when S3 keys are scoped to a single bucket.
    """

    def __init__(self, account_id: str, api_token: str, bucket: str, timeout: int = 300):
        self.account_id = account_id
        self.api_token = api_token
        self.bucket = bucket
        self.timeout = timeout
        self._base_url = (
            f"https://api.cloudflare.com/client/v4/accounts/"
            f"{quote(account_id, safe='')}/r2/buckets/{quote(bucket, safe='')}/objects"
        )

    def _headers(self, extra: dict[str, str] | None = None) -> dict[str, str]:
        headers = {"Authorization": f"Bearer {self.api_token}"}
        if extra:
            headers.update(extra)
        return headers

    def _object_url(self, key: str) -> str:
        return f"{self._base_url}/{quote(key.lstrip('/'), safe='/')}"

    def _list_page(self, prefix: str, *, per_page: int = 1000, cursor: str | None = None) -> dict:
        params: dict[str, str] = {"prefix": prefix, "per_page": str(per_page)}
        if cursor:
            params["cursor"] = cursor
        url = f"{self._base_url}?{urlencode(params)}"
        req = Request(url, headers=self._headers(), method="GET")
        with urlopen(req, timeout=self.timeout) as resp:
            payload = json.loads(resp.read().decode("utf-8"))
        if not payload.get("success", False):
            raise RuntimeError(f"Cloudflare R2 list failed for {self.bucket}/{prefix}: {payload.get('errors')}")
        return payload

    def stat(self, key: str) -> _RestMetadata:
        # Cloudflare R2 REST API does not support HEAD on /objects/{key} (405);
        # query the list endpoint with exact key as prefix instead.
        normalized = key.lstrip("/")
        cursor: str | None = None
        while True:
            payload = self._list_page(normalized, per_page=100, cursor=cursor)
            for item in payload.get("result") or []:
                if item.get("key") == normalized:
                    return _RestMetadata(content_length=int(item.get("size", 0)), is_file=True)
            result_info = payload.get("result_info") or {}
            if not result_info.get("is_truncated") or not result_info.get("cursor"):
                break
            cursor = str(result_info["cursor"])
        raise opendal.exceptions.NotFound(f"Object not found in {self.bucket}: {normalized}")

    def scan(self, prefix: str) -> list[_RestEntry]:
        entries: list[_RestEntry] = []
        cursor: str | None = None
        while True:
            payload = self._list_page(prefix, per_page=1000, cursor=cursor)
            for item in payload.get("result") or []:
                key = item.get("key")
                if not isinstance(key, str):
                    continue
                entries.append(
                    _RestEntry(
                        path=key,
                        metadata=_RestMetadata(
                            content_length=int(item.get("size", 0)),
                            is_file=not key.endswith("/"),
                        ),
                    )
                )
            result_info = payload.get("result_info") or {}
            if not result_info.get("is_truncated") or not result_info.get("cursor"):
                break
            cursor = str(result_info["cursor"])
        return entries

    def read(self, key: str) -> bytes:
        req = Request(self._object_url(key), headers=self._headers(), method="GET")
        try:
            with urlopen(req, timeout=self.timeout) as resp:
                return resp.read()
        except HTTPError as exc:
            if exc.code == 404:
                raise opendal.exceptions.NotFound(f"Object not found in {self.bucket}: {key}") from exc
            body = exc.read().decode("utf-8", errors="replace")
            raise RuntimeError(f"Cloudflare R2 GET {self.bucket}/{key} failed ({exc.code}): {body}") from exc

    def write(self, key: str, data: bytes, *, content_type: str = "application/octet-stream") -> None:
        headers = self._headers(
            {
                "Content-Type": content_type,
                "Content-Length": str(len(data)),
            }
        )
        req = Request(self._object_url(key), data=data, headers=headers, method="PUT")
        try:
            with urlopen(req, timeout=self.timeout) as resp:
                resp.read()
        except HTTPError as exc:
            body = exc.read().decode("utf-8", errors="replace")
            raise RuntimeError(f"Cloudflare R2 PUT {self.bucket}/{key} failed ({exc.code}): {body}") from exc

    def delete(self, key: str) -> None:
        req = Request(self._object_url(key), headers=self._headers(), method="DELETE")
        try:
            with urlopen(req, timeout=self.timeout) as resp:
                resp.read()
        except HTTPError as exc:
            if exc.code == 404:
                return
            body = exc.read().decode("utf-8", errors="replace")
            raise RuntimeError(f"Cloudflare R2 DELETE {self.bucket}/{key} failed ({exc.code}): {body}") from exc


@dataclass(frozen=True)
class SelectionResult:
    kept_latest: list[str]
    protected_by_manifest: list[str]
    to_archive: list[str]
    ignored_non_semver: list[str]


def parse_semver_key(version: str) -> tuple[int, int, int, int, tuple[tuple[int, int | str], ...]] | None:
    """Return a SemVer 2.0 comparable sort key, or None if not a valid semver."""
    match = SEMVER_RE.match(version.strip())
    if not match:
        return None
    major = int(match.group("major"))
    minor = int(match.group("minor") or 0)
    patch = int(match.group("patch") or 0)
    prerelease = match.group("prerelease")
    if prerelease is None:
        # Stable release sorts higher than any prerelease of the same core version.
        return (major, minor, patch, 1, ())
    identifiers: list[tuple[int, int | str]] = []
    for part in prerelease.split("."):
        if part.isdigit():
            # Numeric identifiers have lower precedence than non-numeric per SemVer 2.0.
            identifiers.append((0, int(part)))
        else:
            identifiers.append((1, part))
    return (major, minor, patch, 0, tuple(identifiers))


def extract_manifest_protected_versions(manifest_data: dict | None, platform: str) -> set[str]:
    """Extract all versions for ``platform`` referenced anywhere in manifest_v2.json."""
    protected: set[str] = set()
    if not manifest_data:
        return protected

    prefix = f"/loveace/releases/{platform}/"

    platforms = manifest_data.get("platforms")
    if isinstance(platforms, dict):
        platform_manifest = platforms.get(platform)
        if isinstance(platform_manifest, dict):
            releases = platform_manifest.get("releases")
            if isinstance(releases, list):
                for release in releases:
                    if not isinstance(release, dict):
                        continue
                    version = release.get("version")
                    if isinstance(version, str) and version.strip():
                        protected.add(version.strip())
                    artifacts = release.get("artifacts")
                    if isinstance(artifacts, list):
                        for artifact in artifacts:
                            if not isinstance(artifact, dict):
                                continue
                            url = artifact.get("url")
                            if not isinstance(url, str):
                                continue
                            path = urlsplit(url).path
                            if path.startswith(prefix):
                                remainder = path[len(prefix):]
                                version_seg = remainder.split("/", 1)[0].strip()
                                if version_seg:
                                    protected.add(version_seg)

    return protected


def group_keys_by_version(keys: Iterable[str], platform: str) -> dict[str, list[str]]:
    """Group object keys under ``loveace/releases/<platform>/<version>/...`` by version."""
    prefix = f"loveace/releases/{platform}/"
    grouped: dict[str, list[str]] = {}
    for key in keys:
        if key.endswith("/") or not key.startswith(prefix):
            continue
        remainder = key[len(prefix):]
        if "/" not in remainder:
            # Stray file directly under loveace/releases/<platform>/; do not touch.
            continue
        version, _ = remainder.split("/", 1)
        if not version:
            continue
        grouped.setdefault(version, []).append(key)
    for version in grouped:
        grouped[version].sort()
    return grouped


def select_versions_to_archive(
    versions: Iterable[str],
    keep: int,
    protected_versions: set[str],
) -> SelectionResult:
    """Split discovered versions into kept, manifest-protected, and archive candidates."""
    if keep < 1:
        raise ValueError(f"--keep must be >= 1, got {keep}")

    semver_versions: list[tuple[tuple, str]] = []
    ignored_non_semver: list[str] = []

    for version in set(versions):
        key = parse_semver_key(version)
        if key is None:
            ignored_non_semver.append(version)
        else:
            semver_versions.append((key, version))

    # Sort descending (newest first).
    semver_versions.sort(key=lambda item: item[0], reverse=True)
    ordered_versions = [version for _, version in semver_versions]

    kept_latest = ordered_versions[:keep]
    kept_set = set(kept_latest)

    protected_by_manifest: list[str] = []
    to_archive: list[str] = []
    for version in ordered_versions[keep:]:
        if version in protected_versions:
            protected_by_manifest.append(version)
        else:
            to_archive.append(version)

    ignored_non_semver.sort()
    return SelectionResult(
        kept_latest=kept_latest,
        protected_by_manifest=protected_by_manifest,
        to_archive=to_archive,
        ignored_non_semver=ignored_non_semver,
    )


def build_archive_key(platform: str, version: str) -> str:
    return f"{platform}/{version}/loveace-{platform}-{version}.tar.zst"


def resolve_storage_config(
    source_bucket: str | None,
    archive_bucket: str,
) -> StorageConfig:
    """Resolve S3/R2 and optional Cloudflare R2 REST credentials from env vars (with .env fallback)."""
    settings = get_settings()

    endpoint = (
        os.environ.get("S3_ENDPOINT")
        or os.environ.get("R2_ENDPOINT")
        or settings.s3_endpoint
        or ""
    )
    access_key = (
        os.environ.get("S3_ACCESS_KEY")
        or os.environ.get("R2_ACCESS_KEY_ID")
        or settings.s3_access_key
        or ""
    )
    secret_key = (
        os.environ.get("S3_SECRET_KEY")
        or os.environ.get("R2_SECRET_ACCESS_KEY")
        or settings.s3_secret_key
        or ""
    )
    region = (
        os.environ.get("S3_REGION")
        or os.environ.get("R2_REGION")
        or settings.s3_region
        or "auto"
    )
    resolved_source = (
        source_bucket
        or os.environ.get("S3_BUCKET")
        or os.environ.get("R2_BUCKET")
        or settings.s3_bucket
        or ""
    )
    cf_account_id = os.environ.get("CLOUDFLARE_ACCOUNT_ID") or None
    cf_api_token = os.environ.get("CLOUDFLARE_API_TOKEN") or None

    has_s3 = bool(endpoint and access_key and secret_key)
    has_cf_rest = bool(cf_account_id and cf_api_token)

    missing = []
    if not has_s3 and not has_cf_rest:
        if not endpoint:
            missing.append("S3_ENDPOINT / R2_ENDPOINT")
        if not access_key:
            missing.append("S3_ACCESS_KEY / R2_ACCESS_KEY_ID")
        if not secret_key:
            missing.append("S3_SECRET_KEY / R2_SECRET_ACCESS_KEY")
        missing.append("(or CLOUDFLARE_ACCOUNT_ID + CLOUDFLARE_API_TOKEN)")
    if not resolved_source:
        missing.append("--source-bucket / S3_BUCKET / R2_BUCKET")
    if not archive_bucket:
        missing.append("--archive-bucket")
    if missing:
        raise ValueError(f"Missing required storage configuration: {', '.join(missing)}")

    if resolved_source == archive_bucket:
        raise ValueError(
            f"Source bucket and archive bucket must be different (both are {resolved_source!r})"
        )

    return StorageConfig(
        endpoint=endpoint,
        access_key=access_key,
        secret_key=secret_key,
        region=region,
        source_bucket=resolved_source,
        archive_bucket=archive_bucket,
        cf_account_id=cf_account_id,
        cf_api_token=cf_api_token,
    )


def create_operator(
    config: StorageConfig,
    bucket: str,
    *,
    prefer_cf_rest: bool = False,
) -> opendal.Operator | CloudflareR2RestOperator:
    if prefer_cf_rest and config.has_cf_rest_credentials:
        assert config.cf_account_id is not None and config.cf_api_token is not None
        return CloudflareR2RestOperator(
            account_id=config.cf_account_id,
            api_token=config.cf_api_token,
            bucket=bucket,
        )
    if config.has_s3_credentials:
        return opendal.Operator(
            "s3",
            endpoint=config.endpoint,
            access_key_id=config.access_key,
            secret_access_key=config.secret_key,
            bucket=bucket,
            region=config.region,
        )
    if config.has_cf_rest_credentials:
        assert config.cf_account_id is not None and config.cf_api_token is not None
        return CloudflareR2RestOperator(
            account_id=config.cf_account_id,
            api_token=config.cf_api_token,
            bucket=bucket,
        )
    raise ValueError("No valid storage credentials configured")


def stat_size(op: opendal.Operator, key: str) -> int | None:
    """Return remote object byte size, or None if the object does not exist."""
    try:
        meta = op.stat(key)
    except opendal.exceptions.NotFound:
        return None
    return meta.content_length


def list_platform_keys(source_op: opendal.Operator, platform: str) -> list[str]:
    """List all file keys under ``loveace/releases/<platform>/``."""
    prefix = f"loveace/releases/{platform}/"
    keys: list[str] = []
    try:
        entries = source_op.scan(prefix)
    except opendal.exceptions.NotFound:
        return []
    for entry in entries:
        if entry.metadata.is_file and not entry.path.endswith("/"):
            keys.append(entry.path)
    return keys


def read_manifest_v2(source_op: opendal.Operator) -> dict | None:
    """Read ``loveace/manifest_v2.json`` from the source bucket."""
    try:
        raw = source_op.read(MANIFEST_V2_KEY)
    except opendal.exceptions.NotFound:
        return None
    return json.loads(raw.decode("utf-8"))


def pack_and_compress_zstd(source_dir: Path, version: str, archive_path: Path) -> None:
    """Create a POSIX tar of ``source_dir`` under root ``<version>/`` and compress with zstd -19 --long=31."""
    if shutil.which("zstd") is None:
        raise RuntimeError("zstd binary not found in PATH")

    tar_path = archive_path.with_suffix("")  # .tar.zst -> .tar
    with tarfile.open(tar_path, mode="w", format=tarfile.PAX_FORMAT) as tf:
        for file_path in sorted(source_dir.rglob("*")):
            if not file_path.is_file():
                continue
            rel = file_path.relative_to(source_dir)
            tf.add(file_path, arcname=f"{version}/{rel.as_posix()}", recursive=False)

    subprocess.run(
        [
            "zstd",
            "-19",
            "--long=31",
            "-T0",
            "--force",
            "--rm",
            str(tar_path),
            "-o",
            str(archive_path),
        ],
        check=True,
    )

    # Verify archive integrity; --long=31 is required so zstd allows >128 MiB windows.
    subprocess.run(
        ["zstd", "-t", "--long=31", str(archive_path)],
        check=True,
    )


def archive_version(
    *,
    source_op: opendal.Operator,
    archive_op: opendal.Operator,
    platform: str,
    version: str,
    keys: list[str],
    dry_run: bool = False,
) -> dict[str, object]:
    """Archive one version to ``archive_op`` and delete its keys from ``source_op``."""
    archive_key = build_archive_key(platform, version)
    existing_size = stat_size(archive_op, archive_key)

    if dry_run:
        if existing_size is not None and existing_size > 0:
            print(
                f"[dry-run] {version}: archive already exists at {archive_key} "
                f"({existing_size} bytes); would delete {len(keys)} source key(s)"
            )
            return {
                "version": version,
                "archive_key": archive_key,
                "action": "dry_run_already_archived",
                "archive_size": existing_size,
                "source_keys": len(keys),
            }
        print(
            f"[dry-run] {version}: would archive {len(keys)} file(s) -> {archive_key} "
            f"and delete {len(keys)} source key(s)"
        )
        return {
            "version": version,
            "archive_key": archive_key,
            "action": "dry_run_archive",
            "archive_size": None,
            "source_keys": len(keys),
        }

    if existing_size is not None and existing_size > 0:
        print(
            f"[skip-upload] {version}: archive already exists at {archive_key} "
            f"({existing_size} bytes)"
        )
        archive_size = existing_size
        action = "already_archived_deleted_source"
    else:
        prefix = f"loveace/releases/{platform}/{version}/"
        with tempfile.TemporaryDirectory(prefix=f"loveace-archive-{platform}-{version}-") as tmpdir:
            tmp_root = Path(tmpdir)
            staging_dir = tmp_root / "staging"
            staging_dir.mkdir(parents=True, exist_ok=True)

            for key in keys:
                if not key.startswith(prefix):
                    raise ValueError(f"Key {key!r} does not start with expected prefix {prefix!r}")
                rel_path = key[len(prefix):]
                dest = staging_dir / rel_path
                dest.parent.mkdir(parents=True, exist_ok=True)
                data = source_op.read(key)
                expected_obj_size = stat_size(source_op, key)
                if expected_obj_size is not None and len(data) != expected_obj_size:
                    raise RuntimeError(
                        f"Downloaded size mismatch for {key}: got {len(data)}, expected {expected_obj_size}"
                    )
                dest.write_bytes(data)

            archive_path = tmp_root / f"loveace-{platform}-{version}.tar.zst"
            print(f"[compress] {version}: packing {len(keys)} file(s) with zstd -19 --long=31 -T0")
            pack_and_compress_zstd(staging_dir, version, archive_path)

            archive_size = archive_path.stat().st_size
            if archive_size <= 0:
                raise RuntimeError(f"Generated archive is empty: {archive_path}")

            print(f"[upload] {version}: uploading {archive_size} bytes -> {archive_key}")
            archive_op.write(
                archive_key,
                archive_path.read_bytes(),
                content_type="application/zstd",
            )

        verified_size = stat_size(archive_op, archive_key)
        if verified_size is None or verified_size != archive_size or verified_size <= 0:
            raise RuntimeError(
                f"Archive verification failed for {archive_key}: "
                f"remote size={verified_size}, expected={archive_size}"
            )
        print(f"[verified] {version}: {archive_key} ({verified_size} bytes)")
        action = "archived_and_deleted_source"

    # Only delete from source after archive exists and is verified.
    for key in keys:
        source_op.delete(key)
    print(f"[deleted] {version}: removed {len(keys)} key(s) from source bucket")

    return {
        "version": version,
        "archive_key": archive_key,
        "action": action,
        "archive_size": archive_size,
        "source_keys": len(keys),
    }


def run_archive(
    *,
    source_op: opendal.Operator,
    archive_op: opendal.Operator,
    platform: str,
    keep: int,
    dry_run: bool = False,
) -> list[dict[str, object]]:
    """Run the full archive workflow for a platform."""
    keys = list_platform_keys(source_op, platform)
    grouped = group_keys_by_version(keys, platform)

    if not grouped:
        print(f"No release versions found under loveace/releases/{platform}/")
        return []

    manifest_data = read_manifest_v2(source_op)
    protected_versions = extract_manifest_protected_versions(manifest_data, platform)

    selection = select_versions_to_archive(
        versions=grouped.keys(),
        keep=keep,
        protected_versions=protected_versions,
    )

    print(f"Platform: {platform} | Keep latest: {keep} | Dry run: {dry_run}")
    print(f"  Kept (latest {keep}): {selection.kept_latest}")
    if selection.protected_by_manifest:
        print(f"  Protected (referenced in manifest_v2.json): {selection.protected_by_manifest}")
    if selection.ignored_non_semver:
        print(f"  Ignored (non-semver directory): {selection.ignored_non_semver}")
    print(f"  Eligible to archive: {selection.to_archive}")

    results: list[dict[str, object]] = []
    for version in selection.to_archive:
        result = archive_version(
            source_op=source_op,
            archive_op=archive_op,
            platform=platform,
            version=version,
            keys=grouped[version],
            dry_run=dry_run,
        )
        results.append(result)
    return results


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Archive older LoveACE releases to R2 archive bucket with zstd -19 --long=31."
    )
    parser.add_argument(
        "--platform",
        default="android",
        help="Target platform under loveace/releases/<platform>/ (default: android)",
    )
    parser.add_argument(
        "--keep",
        type=int,
        default=3,
        help="Number of latest semver versions to retain in the live bucket (default: 3)",
    )
    parser.add_argument(
        "--source-bucket",
        default=None,
        help="Live release bucket name (defaults to S3_BUCKET / R2_BUCKET)",
    )
    parser.add_argument(
        "--archive-bucket",
        default="loveace-release-archive",
        help="Archive bucket name (default: loveace-release-archive)",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="Print what would be archived/deleted without modifying any bucket",
    )
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    config = resolve_storage_config(
        source_bucket=args.source_bucket,
        archive_bucket=args.archive_bucket,
    )
    source_op = create_operator(config, config.source_bucket)
    archive_op = create_operator(config, config.archive_bucket, prefer_cf_rest=True)
    run_archive(
        source_op=source_op,
        archive_op=archive_op,
        platform=args.platform,
        keep=args.keep,
        dry_run=args.dry_run,
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
