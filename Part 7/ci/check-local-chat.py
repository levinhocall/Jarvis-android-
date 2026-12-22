"""Run only on the credential-free demo AVD launched by check-accessibility.sh."""
import os
import re
import subprocess
import time
from xml.etree import ElementTree

if os.environ.get("GITHUB_ACTIONS") != "true" or os.environ.get("ANDROID_SERIAL") != "emulator-5560":
    raise SystemExit("Disposable CI emulator required")


def shell(*args):
    return subprocess.check_output(["adb", "shell", *args], text=True, timeout=25).strip()


if shell("getprop", "ro.kernel.qemu") != "1":
    raise SystemExit("Only the CI emulator is supported")


def find(name, expected=None):
    visible = []
    for attempt in range(4):
        time.sleep(0.7)
        dump = shell("uiautomator", "dump", "/data/local/tmp/jarvis-local.xml")
        if "dumped" not in dump.lower():
            continue
        root = ElementTree.fromstring(shell("cat", "/data/local/tmp/jarvis-local.xml"))
        visible = [n.get("resource-id") for n in root.iter("node") if n.get("resource-id")]
        for node in root.iter("node"):
            if node.get("resource-id") != "com.jarvis.assistant:id/" + name:
                continue
            if expected is None or expected in node.get("text", ""):
                return node
    print("Fixture controls", visible[-32:])
    raise AssertionError("Missing expected control or state: " + name)


def tap(name):
    bounds = find(name).get("bounds")
    left, top, right, bottom = map(int, re.findall(r"-?\d+", bounds))
    shell("input", "tap", str((left + right) // 2), str((top + bottom) // 2))


tap("tabChat")
find("modeLabel", "Local")
tap("etMessageInput")
shell("input", "text", "status")
if "mInputShown=true" in shell("dumpsys", "input_method"):
    shell("input", "keyevent", "KEYCODE_BACK")
tap("btnSendMessage")
find("localReceipt", "Accessibility connected")
tap("btnStopTask")
find("localReceipt", "Stop requested")
tap("chipMode")
find("modeLabel", "Live")
tap("btnSendMessage")
find("localReceipt", "Draft kept")
find("etMessageInput", "status")
print("PASS local status, Stop control and offline Live draft retention")
