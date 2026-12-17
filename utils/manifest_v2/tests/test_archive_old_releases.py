import io
import json
import os
import subprocess
import tarfile
import tempfile
import unittest
from pathlib import Path
from unittest import mock

import opendal

import archive_old_releases as aor


class SemverAndSelectionTests(unittest.TestCase):
    def test_semver_sorting_handles_multidigit_and_prerelease(self):
        versions = [
            "1.1.9",
            "1.1.11",
            "1.1.10",
            "1.2.0-beta.2",
            "1.2.0-beta.10",
            "1.2.0",
            "0.9.5",
            "notes",
        ]
        selection = aor.select_versions_to_archive(
            versions=versions,
            keep=3,
            protected_versions={"1.1.9"},
        )
        self.assertEqual(selection.kept_latest, ["1.2.0", "1.2.0-beta.10", "1.2.0-beta.2"])
        self.assertEqual(selection.protected_by_manifest, ["1.1.9"])
        self.assertEqual(selection.to_archive, ["1.1.11", "1.1.10", "0.9.5"])
        self.assertEqual(selection.ignored_non_semver, ["notes"])

    def test_extract_manifest_protected_versions(self):
        manifest_data = {
            "schema_version": 2,
            "platforms": {
                "android": {
                    "releases": [
                        {
                            "version": "1.1.11",
                            "artifacts": [
                                {
                                    "type": "apk",
                                    "url": "https://release.loveace.top/loveace/releases/android/1.1.11/111/app-release.apk",
                                }
                            ],
                        },
                        {
                            "version": "1.1.10",
                            "artifacts": [
                                {
                                    "type": "apk",
                                    "url": "https://release.loveace.top/loveace/releases/android/1.1.9/109/app-release.apk",
                                }
                            ],
                        },
                    ]
                },
                "macos": {
                    "releases": [
                        {
                            "version": "0.1.0",
                            "artifacts": [
                                {
                                    "type": "dmg",
                                    "url": "https://release.loveace.top/loveace/releases/macos/0.1.0/1/LoveACE.dmg",
                                }
                            ],
                        }
                    ]
                },
            },
        }
        protected = aor.extract_manifest_protected_versions(manifest_data, "android")
        self.assertEqual(protected, {"1.1.11", "1.1.10", "1.1.9"})

    def test_group_keys_by_version_ignores_stray_files(self):
        keys = [
            "loveace/releases/android/1.0.0/10/app-release.apk",
            "loveace/releases/android/1.0.0/10/checksum.txt",
            "loveace/releases/android/1.0.1/11/app-release.apk",
            "loveace/releases/android/README.txt",
            "loveace/releases/ios/1.0.0/10/app.ipa",
        ]
        grouped = aor.group_keys_by_version(keys, "android")
        self.assertEqual(
            grouped,
            {
                "1.0.0": [
                    "loveace/releases/android/1.0.0/10/app-release.apk",
                    "loveace/releases/android/1.0.0/10/checksum.txt",
                ],
                "1.0.1": [
                    "loveace/releases/android/1.0.1/11/app-release.apk",
                ],
            },
        )


class StorageConfigTests(unittest.TestCase):
    def test_resolve_storage_config_supports_r2_fallback(self):
        env = {
            "R2_ENDPOINT": "https://example.r2.cloudflarestorage.com",
            "R2_ACCESS_KEY_ID": "r2-key",
            "R2_SECRET_ACCESS_KEY": "r2-secret",
            "R2_BUCKET": "loveace-release",
        }
        with mock.patch.dict(os.environ, env, clear=True):
            with mock.patch.object(aor, "get_settings") as mock_settings:
                mock_settings.return_value = mock.Mock(
                    s3_endpoint="",
                    s3_access_key="",
                    s3_secret_key="",
                    s3_bucket="",
                    s3_region="",
                )
                cfg = aor.resolve_storage_config(None, "loveace-release-archive")
        self.assertEqual(cfg.endpoint, "https://example.r2.cloudflarestorage.com")
        self.assertEqual(cfg.access_key, "r2-key")
        self.assertEqual(cfg.secret_key, "r2-secret")
        self.assertEqual(cfg.source_bucket, "loveace-release")
        self.assertEqual(cfg.archive_bucket, "loveace-release-archive")
        self.assertEqual(cfg.region, "auto")

    def test_resolve_storage_config_rejects_same_bucket(self):
        env = {
            "S3_ENDPOINT": "https://example.r2.cloudflarestorage.com",
            "S3_ACCESS_KEY": "key",
            "S3_SECRET_KEY": "secret",
            "S3_BUCKET": "loveace-release",
            "S3_REGION": "auto",
        }
        with mock.patch.dict(os.environ, env, clear=True):
            with self.assertRaises(ValueError):
                aor.resolve_storage_config("loveace-release", "loveace-release")

    def test_resolve_storage_config_allows_cf_rest_only(self):
        env = {
            "CLOUDFLARE_ACCOUNT_ID": "acct-123",
            "CLOUDFLARE_API_TOKEN": "token-abc",
        }
        with mock.patch.dict(os.environ, env, clear=True):
            with mock.patch.object(aor, "get_settings") as mock_settings:
                mock_settings.return_value = mock.Mock(
                    s3_endpoint="",
                    s3_access_key="",
                    s3_secret_key="",
                    s3_bucket="",
                    s3_region="",
                )
                cfg = aor.resolve_storage_config("loveace-release", "loveace-release-archive")
        self.assertFalse(cfg.has_s3_credentials)
        self.assertTrue(cfg.has_cf_rest_credentials)
        source_op = aor.create_operator(cfg, cfg.source_bucket)
        archive_op = aor.create_operator(cfg, cfg.archive_bucket, prefer_cf_rest=True)
        self.assertIsInstance(source_op, aor.CloudflareR2RestOperator)
        self.assertIsInstance(archive_op, aor.CloudflareR2RestOperator)

    def test_create_operator_prefers_cf_rest_for_archive_when_both_present(self):
        cfg = aor.StorageConfig(
            endpoint="https://example.r2.cloudflarestorage.com",
            access_key="key",
            secret_key="secret",
            region="auto",
            source_bucket="loveace-release",
            archive_bucket="loveace-release-archive",
            cf_account_id="acct-123",
            cf_api_token="token-abc",
        )
        archive_op = aor.create_operator(cfg, cfg.archive_bucket, prefer_cf_rest=True)
        self.assertIsInstance(archive_op, aor.CloudflareR2RestOperator)
        self.assertEqual(archive_op.bucket, "loveace-release-archive")


class ArchiveWorkflowTests(unittest.TestCase):
    def _seed_source(self) -> tuple[opendal.Operator, opendal.Operator]:
        source_op = opendal.Operator("memory")
        archive_op = opendal.Operator("memory")

        # 5 Android versions: 1.1.7, 1.1.8, 1.1.9, 1.1.10, 1.1.11
        for idx, ver in enumerate(["1.1.7", "1.1.8", "1.1.9", "1.1.10", "1.1.11"], start=107):
            payload = (f"apk-bytes-for-{ver}-" * 200).encode("utf-8")
            source_op.write(f"loveace/releases/android/{ver}/{idx}/app-release.apk", payload)

        # Protect 1.1.8 via manifest_v2.json (alongside latest 3: 1.1.11, 1.1.10, 1.1.9).
        # Only 1.1.7 should be archived!
        manifest = {
            "schema_version": 2,
            "platforms": {
                "android": {
                    "releases": [
                        {
                            "version": "1.1.11",
                            "artifacts": [
                                {
                                    "type": "apk",
                                    "url": "https://release.loveace.top/loveace/releases/android/1.1.11/111/app-release.apk",
                                }
                            ],
                        },
                        {
                            "version": "1.1.8",
                            "artifacts": [
                                {
                                    "type": "apk",
                                    "url": "https://release.loveace.top/loveace/releases/android/1.1.8/108/app-release.apk",
                                }
                            ],
                        },
                    ]
                }
            },
        }
        source_op.write(aor.MANIFEST_V2_KEY, json.dumps(manifest).encode("utf-8"))
        return source_op, archive_op

    def test_dry_run_makes_no_changes(self):
        source_op, archive_op = self._seed_source()
        results = aor.run_archive(
            source_op=source_op,
            archive_op=archive_op,
            platform="android",
            keep=3,
            dry_run=True,
        )
        self.assertEqual(len(results), 1)
        self.assertEqual(results[0]["version"], "1.1.7")
        self.assertEqual(results[0]["action"], "dry_run_archive")
        # Source file still exists, archive does not.
        self.assertIsNotNone(aor.stat_size(source_op, "loveace/releases/android/1.1.7/107/app-release.apk"))
        self.assertIsNone(aor.stat_size(archive_op, "android/1.1.7/loveace-android-1.1.7.tar.zst"))

    def test_end_to_end_archive_and_lossless_restore(self):
        source_op, archive_op = self._seed_source()
        original_bytes = source_op.read("loveace/releases/android/1.1.7/107/app-release.apk")

        results = aor.run_archive(
            source_op=source_op,
            archive_op=archive_op,
            platform="android",
            keep=3,
            dry_run=False,
        )
        self.assertEqual(len(results), 1)
        self.assertEqual(results[0]["version"], "1.1.7")
        self.assertEqual(results[0]["action"], "archived_and_deleted_source")

        archive_key = "android/1.1.7/loveace-android-1.1.7.tar.zst"
        archived_bytes = archive_op.read(archive_key)
        self.assertGreater(len(archived_bytes), 0)

        # Decompress with zstd and verify tar contents match original bytes losslessly.
        with tempfile.TemporaryDirectory() as tmpdir:
            zst_path = Path(tmpdir) / "archive.tar.zst"
            tar_path = Path(tmpdir) / "archive.tar"
            zst_path.write_bytes(archived_bytes)
            subprocess.run(
                ["zstd", "-d", "--long=31", str(zst_path), "-o", str(tar_path)],
                check=True,
            )
            with tarfile.open(tar_path, "r") as tf:
                names = tf.getnames()
                self.assertEqual(names, ["1.1.7/107/app-release.apk"])
                extracted = tf.extractfile("1.1.7/107/app-release.apk").read()
                self.assertEqual(extracted, original_bytes)

        # Verify 1.1.7 was deleted from source, while 1.1.8..1.1.11 remain.
        self.assertIsNone(aor.stat_size(source_op, "loveace/releases/android/1.1.7/107/app-release.apk"))
        for idx, ver in enumerate(["1.1.8", "1.1.9", "1.1.10", "1.1.11"], start=108):
            self.assertIsNotNone(
                aor.stat_size(source_op, f"loveace/releases/android/{ver}/{idx}/app-release.apk")
            )

    def test_idempotent_when_archive_already_exists(self):
        source_op, archive_op = self._seed_source()
        archive_key = "android/1.1.7/loveace-android-1.1.7.tar.zst"
        archive_op.write(archive_key, b"existing-valid-archive-bytes")

        results = aor.run_archive(
            source_op=source_op,
            archive_op=archive_op,
            platform="android",
            keep=3,
            dry_run=False,
        )
        self.assertEqual(len(results), 1)
        self.assertEqual(results[0]["action"], "already_archived_deleted_source")
        self.assertEqual(archive_op.read(archive_key), b"existing-valid-archive-bytes")
        self.assertIsNone(aor.stat_size(source_op, "loveace/releases/android/1.1.7/107/app-release.apk"))

    def test_source_not_deleted_when_verification_fails(self):
        source_op, archive_op = self._seed_source()
        real_stat_size = aor.stat_size

        def fake_stat_size(op, key):
            if op is archive_op and key.endswith(".tar.zst"):
                # First call (pre-check): None; second call (post-upload verify): wrong size
                if fake_stat_size.calls == 0:
                    fake_stat_size.calls += 1
                    return None
                return 1
            return real_stat_size(op, key)

        fake_stat_size.calls = 0

        with mock.patch.object(aor, "stat_size", side_effect=fake_stat_size):
            with self.assertRaises(RuntimeError):
                aor.run_archive(
                    source_op=source_op,
                    archive_op=archive_op,
                    platform="android",
                    keep=3,
                    dry_run=False,
                )

        # Source file must still exist!
        self.assertIsNotNone(
            real_stat_size(source_op, "loveace/releases/android/1.1.7/107/app-release.apk")
        )


if __name__ == "__main__":
    unittest.main()
