import hashlib
import json
import tempfile
import unittest
from pathlib import Path
from unittest import mock

from typer.testing import CliRunner

import cli

from cli import (
    LEGACY_MANIFEST_KEY,
    MANIFEST_V2_KEY,
    load_manifest_v2,
    save_manifest_outputs,
)
from manifest import (
    Announcement,
    ArtifactChecksums,
    ChangelogEntry,
    SemesterDataFile,
    LoveACEManifest,
    ManifestV2,
    OTA,
    PlatformManifest,
    PlatformRelease,
    Release,
    ReleaseArtifact,
    SemesterEntry,
    SemesterManifest,
)


def semester_data() -> SemesterDataFile:
    return SemesterDataFile(
        version=1,
        updated_at="2026-07-23T00:00:00+08:00",
        semesters=[
            SemesterEntry(
                code="2026-2027-1",
                name="2026-2027学年第一学期",
                start_date="2026-08-31",
                weeks=18,
            )
        ],
    )


class FakeClient:
    def __init__(self, objects=None):
        self.objects = objects or {}
        self.uploaded_files = {}

    def upload_file(self, local_path, key):
        self.uploaded_files[key] = Path(local_path).read_bytes()
        return f"https://release.loveace.top/{key}"

    def get_json(self, key, *, missing_ok=False):
        value = self.objects.get(key)
        if value is None and not missing_ok:
            raise FileNotFoundError(key)
        return value

    def upload_content(self, content, key):
        self.objects[key] = json.loads(content)
        return f"https://release.loveace.top/{key}"


class ManifestTests(unittest.TestCase):
    def test_legacy_announcement_serializes_md5(self):
        announcement = Announcement(title="Title", content="Body")
        payload = json.loads(announcement.model_dump_json())
        self.assertEqual(payload["md5"], announcement.md5)

    def test_migration_rewrites_native_release_to_canonical_cdn(self):
        legacy = LoveACEManifest(
            ota=OTA(
                content="Update",
                changelog=[ChangelogEntry(version="1.2.3", changes="Fixed")],
                android=PlatformRelease(
                    version="1.2.3",
                    url=(
                        "https://release-oss.loveace.tech/loveace/releases/"
                        "android/1.2.3/app-release.apk"
                    ),
                    md5="abc",
                ),
            )
        )
        manifest = ManifestV2.from_legacy(legacy, semester_data())
        release = manifest.platforms["android"].releases[0]
        self.assertEqual(
            release.artifacts[0].url,
            (
                "https://release.loveace.top/loveace/releases/"
                "android/1.2.3/app-release.apk"
            ),
        )
        self.assertEqual(release.changelog, ["Fixed"])

    def test_v2_projects_platform_release_to_legacy(self):
        manifest = ManifestV2(
            semester=SemesterManifest.from_data_file(semester_data()),
            platforms={
                "android": PlatformManifest(
                    minimum_supported_build=10203,
                    releases=[
                        Release(
                            id="android-1.2.3-10203",
                            version="1.2.3",
                            build=10203,
                            published_at="2026-07-23T00:00:00Z",
                            summary="Update now",
                            changelog=["Fixed Android"],
                            artifacts=[
                                ReleaseArtifact(
                                    type="apk",
                                    arch="universal",
                                    url=(
                                        "https://release.loveace.top/loveace/releases/"
                                        "android/1.2.3/10203/app.apk"
                                    ),
                                    checksums=ArtifactChecksums(
                                        sha256="sha", md5="md5"
                                    ),
                                )
                            ],
                        )
                    ],
                )
            },
        )
        legacy = manifest.to_legacy_manifest()
        self.assertEqual(legacy.ota.android.version, "1.2.3")
        self.assertTrue(legacy.ota.android.force_ota)
        self.assertEqual(legacy.ota.android.md5, "md5")
        self.assertEqual(legacy.ota.changelog[0].version, "Android 1.2.3")

    def test_save_outputs_share_one_v2_snapshot(self):
        client = FakeClient()
        manifest = ManifestV2(
            semester=SemesterManifest.from_data_file(semester_data())
        )
        urls = save_manifest_outputs(client, manifest)
        self.assertEqual(set(urls), {"v2", "legacy_ota"})
        self.assertEqual(
            client.objects[MANIFEST_V2_KEY]["revision"], manifest.revision
        )
        self.assertIn("ota", client.objects[LEGACY_MANIFEST_KEY])

    def test_load_bootstraps_from_legacy(self):
        client = FakeClient(
            {
                LEGACY_MANIFEST_KEY: LoveACEManifest(
                    announcement=Announcement(title="Hello", content="World")
                ).model_dump(mode="json", exclude_none=True)
            }
        )
        manifest, migrated = load_manifest_v2(client)
        self.assertTrue(migrated)
        self.assertEqual(manifest.announcements[0].title, "Hello")


class NativeReleaseTests(unittest.TestCase):
    def publish(self, client, platform, filenames, build=20000):
        with tempfile.TemporaryDirectory() as tmp:
            args = [
                "release", "--platform", platform, "--version", "2.0.0",
                "--build", str(build), "--arch", "x86_64",
            ]
            for filename in filenames:
                path = Path(tmp) / filename
                path.write_bytes(filename.encode())
                args.extend(["--file", str(path)])
            with mock.patch.object(cli, "S3Client", return_value=client):
                return CliRunner().invoke(cli.app, args)

    def test_linux_release_contains_all_three_packages(self):
        names = [
            "LoveACE-Go-2.0.0-x86_64.AppImage",
            "loveace-go_2.0.0_amd64.deb",
            "loveace-go-2.0.0-1.x86_64.rpm",
        ]
        client = FakeClient()
        result = self.publish(client, "linux", names)
        self.assertEqual(result.exit_code, 0, result.output)
        linux = client.objects[MANIFEST_V2_KEY]["platforms"]["linux"]
        self.assertEqual(len(linux["releases"]), 1)
        release = linux["releases"][0]
        self.assertEqual(release["id"], "linux-2.0.0-20000")
        self.assertEqual(
            [a["type"] for a in release["artifacts"]], ["appimage", "deb", "rpm"]
        )
        for artifact, name in zip(release["artifacts"], names):
            payload = name.encode()
            digest = hashlib.sha256(payload).hexdigest()
            key = f"loveace/releases/linux/2.0.0/20000/{digest}/{name}"
            self.assertEqual(client.uploaded_files[key], payload)
            self.assertEqual(artifact["url"], f"https://release.loveace.top/{key}")
            self.assertEqual(artifact["arch"], "x86_64")
            self.assertEqual(artifact["size"], len(payload))
            self.assertEqual(artifact["checksums"]["sha256"], hashlib.sha256(payload).hexdigest())
            self.assertEqual(artifact["checksums"]["md5"], hashlib.md5(payload).hexdigest())
        legacy = client.objects[LEGACY_MANIFEST_KEY]["ota"]["linux"]
        self.assertEqual(legacy["url"], release["artifacts"][0]["url"])
        self.assertFalse(legacy["force_ota"])

    def test_linux_partial_upload_does_not_change_published_manifest_or_artifacts(self):
        client = FakeClient()
        names = ["app.AppImage", "app.deb", "app.rpm"]
        self.assertEqual(self.publish(client, "linux", names).exit_code, 0)
        old_objects = json.loads(json.dumps(client.objects))
        old_uploads = dict(client.uploaded_files)
        original = client.upload_file
        calls = 0

        def fail_second(local_path, key):
            nonlocal calls
            calls += 1
            if calls == 2:
                raise RuntimeError("injected upload failure")
            return original(local_path, key)

        with tempfile.TemporaryDirectory() as tmp:
            paths = []
            for name in names:
                file = Path(tmp) / name
                file.write_bytes(b"changed " + name.encode())
                paths.extend(["--file", str(file)])
            with mock.patch.object(cli, "S3Client", return_value=client), mock.patch.object(
                client, "upload_file", side_effect=fail_second
            ):
                result = CliRunner().invoke(cli.app, [
                    "release", "--platform", "linux", "--version", "2.0.0",
                    "--build", "20001", *paths,
                ])
        self.assertEqual(calls, 2)
        self.assertNotEqual(result.exit_code, 0)
        self.assertEqual(client.objects, old_objects)
        for key, payload in old_uploads.items():
            self.assertEqual(client.uploaded_files[key], payload)

    def test_linux_requires_newer_build_before_any_upload(self):
        client = FakeClient()
        self.assertEqual(self.publish(client, "linux", ["app.deb"]).exit_code, 0)
        before = json.loads(json.dumps(client.objects))
        with mock.patch.object(client, "upload_file") as upload:
            for build in (20000, 19999):
                result = self.publish(client, "linux", ["app.deb"], build=build)
                self.assertEqual(result.exit_code, 2, result.output)
            upload.assert_not_called()
        self.assertEqual(before, client.objects)

    def test_single_file_release_remains_supported(self):
        client = FakeClient()
        result = self.publish(client, "windows", ["setup.exe"])
        self.assertEqual(result.exit_code, 0, result.output)
        release = client.objects[MANIFEST_V2_KEY]["platforms"]["windows"]["releases"][0]
        self.assertEqual([a["type"] for a in release["artifacts"]], ["exe"])

    def test_invalid_or_duplicate_file_does_not_publish(self):
        for filenames in (["app.AppImage", "app.txt"], ["app.rpm", "app.rpm"]):
            with self.subTest(filenames=filenames):
                client = FakeClient()
                result = self.publish(client, "linux", filenames)
                self.assertEqual(result.exit_code, 2, result.output)
                self.assertEqual(client.uploaded_files, {})
                self.assertEqual(client.objects, {})


if __name__ == "__main__":
    unittest.main()
