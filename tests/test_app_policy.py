import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
ANDROID = "{http://schemas.android.com/apk/res/android}"


class AppPolicyTests(unittest.TestCase):
    def test_manifest_has_no_boot_jobs_or_privileged_permissions(self):
        root = ET.parse(ROOT / "app/AndroidManifest.xml").getroot()
        self.assertEqual({p.get(ANDROID + "name") for p in root.findall("uses-permission")},
                         {"android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
                          # User-confirmed uninstall from the app menu (Android shows its own dialog).
                          "android.permission.REQUEST_DELETE_PACKAGES"})
        app = root.find("application")
        self.assertEqual(app.get(ANDROID + "allowBackup"), "false")
        self.assertEqual(app.get(ANDROID + "usesCleartextTraffic"), "false")
        self.assertNotEqual(app.get(ANDROID + "debuggable"), "true")
        self.assertEqual(app.findall("receiver"), [])
        # Screensaver, (empty) media listener and the Settings-key service, each bound by the system alone.
        self.assertEqual({s.get(ANDROID + "permission") for s in app.findall("service")},
                         {"android.permission.BIND_DREAM_SERVICE",
                          "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
                          "android.permission.BIND_ACCESSIBILITY_SERVICE"})
        self.assertEqual(len(app.findall("service")), 3)

    def test_accessibility_service_sees_keys_only(self):
        config = ET.parse(ROOT / "app/res/xml/remote_keys_service.xml").getroot()
        self.assertEqual(config.get(ANDROID + "canRetrieveWindowContent"), "false")
        self.assertEqual(config.get(ANDROID + "accessibilityFlags"), "flagRequestFilterKeyEvents")
        self.assertEqual(config.get(ANDROID + "accessibilityEventTypes"), "typeWindowStateChanged")

    def test_no_app_side_shell_or_adb(self):
        for path in (ROOT / "app/src").rglob("*.java"):
            for forbidden in ("new Socket(", "new ProcessBuilder(", "Runtime.getRuntime()", "pm disable-user",
                              "127.0.0.1", "class Adb", "WRITE_SECURE_SETTINGS"):
                self.assertNotIn(forbidden, path.read_text(encoding="utf-8"), str(path))

    def test_network_boundaries_with_real_jvm(self):
        self.run_java_tests("network")

    def test_core_without_android_or_network(self):
        self.run_java_tests("core")

    def run_java_tests(self, layer):
        local = next((p for p in (Path.home() / ".local/share/hestia/jdk17",
                                  Path.home() / ".local/share/free-my-tv/jdk17") if p.exists()),
                     Path.home() / ".local/share/hestia/jdk17")
        java_home = Path(os.environ.get("JAVA_HOME", str(local)))
        javac = str(java_home / "bin/javac") if (java_home / "bin/javac").exists() else shutil.which("javac")
        java = str(java_home / "bin/java") if (java_home / "bin/java").exists() else shutil.which("java")
        self.assertTrue(javac and java, f"JDK required for {layer} tests")
        sources = sorted((ROOT / "app/src" / layer).glob("*.java"))
        tests = sorted(p for p in (ROOT / "tests/java").glob("*Test.java")
                       if p.read_text(encoding="utf-8").startswith(f"package io.hestia.tv.{layer};"))
        self.assertTrue(sources and tests)
        with tempfile.TemporaryDirectory() as directory:
            # Empty classpath prevents an accidental dependency on Android, another layer or old builds.
            subprocess.run([javac, "--release", "8", "-encoding", "UTF-8", "-classpath", directory,
                            "-d", directory, *sources], check=True)
            subprocess.run([javac, "-encoding", "UTF-8", "-classpath", directory, "-d", directory, *tests],
                           check=True)
            for test in tests:
                with self.subTest(suite=test.stem):
                    result = subprocess.run([java, "-cp", directory, f"io.hestia.tv.{layer}.{test.stem}"],
                                            check=True, stdout=subprocess.PIPE, text=True)
                    self.assertIn("checks passed", result.stdout)


if __name__ == "__main__":
    unittest.main()
