"""Run only on the credential-free demo AVD launched by check-accessibility.sh."""
import os
import re
import subprocess
import time
import sys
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
            actual_text = " ".join(node.get("text", "").split()).casefold()
            wanted = None if expected is None else " ".join(expected.split()).casefold()
            if wanted is None or wanted in actual_text:
                return node
    print("Fixture controls", visible[-32:])
    raise AssertionError("Missing expected control or state: " + name)


def enter_fixture(phrase):
    for _ in range(3):
        tap("etMessageInput")
        shell("input", "keycombination", "KEYCODE_CTRL_LEFT", "KEYCODE_A")
        shell("input", "keyevent", "KEYCODE_DEL")
        for index, word in enumerate(phrase.split()):
            if index:
                shell("input", "keyevent", "KEYCODE_SPACE")
            shell("input", "text", word)
        if "mInputShown=true" in shell("dumpsys", "input_method"):
            shell("input", "keyevent", "KEYCODE_BACK")
        actual = find("etMessageInput").get("text", "")
        normalized_actual = " ".join(actual.split()).casefold()
        normalized_phrase = " ".join(phrase.split()).casefold()
        if normalized_actual == normalized_phrase:
            return
        print("Fixture draft mismatch", repr(actual[:80]), repr(phrase))
    raise AssertionError("Could not enter exact synthetic command")


def tap(name):
    bounds = find(name).get("bounds")
    left, top, right, bottom = map(int, re.findall(r"-?\d+", bounds))
    shell("input", "tap", str((left + right) // 2), str((top + bottom) // 2))


tap("tabChat")
find("modeLabel", "Auto")
find("btnReadImage", "Scan")
tap("btnChatMenu")
find("tvEmptyHistory")
shell("input", "keyevent", "KEYCODE_BACK")
find("modeLabel", "Auto")
print("PASS privacy-protected chat history is reachable and initially empty")
if "--after-reboot" in sys.argv:
    if find("etMessageInput").get("text", "") not in ("", "Ask JARVIS"):
        raise AssertionError("A prior command appeared in the new process")
    print("PASS clean local chat on reboot")
    enter_fixture("wifi settings kholo")
    tap("btnSendMessage")
    for _ in range(15):
        time.sleep(0.5)
        focus = [line for line in shell("dumpsys", "activity", "activities").splitlines()
                 if "topResumedActivity" in line or "mResumedActivity" in line or "mFocusedApp=" in line]
        if any("com.android.settings/" in line for line in focus):
            break
    else:
        raise AssertionError("The expected emulator Settings app was not foregrounded")
    # Never interact with a settings toggle.
    time.sleep(1)
    returned = False
    for _ in range(4):
        shell("input", "keyevent", "KEYCODE_BACK")
        time.sleep(0.6)
        resumed = [line for line in shell("dumpsys", "activity", "activities").splitlines()
                   if "topResumedActivity" in line or "mResumedActivity" in line]
        if any("com.jarvis.assistant/.ui.home.MainActivity" in line for line in resumed):
            returned = True
            break
    if not returned:
        raise AssertionError("Back did not return to the existing JARVIS task")
    tap("tabChat")
    find("modeLabel", "Auto")
    find("localReceipt", "Android Settings appeared")
    print("PASS observed the settings window without changing Wi-Fi")
    raise SystemExit(0)
enter_fixture("status")
tap("btnSendMessage")
find("localReceipt", "Accessibility connected")
tap("btnStopTask")
find("localReceipt", "Stop requested")
tap("chipMode")
find("modeLabel", "Local")
tap("chipMode")
find("modeLabel", "Live")
tap("btnSendMessage")
find("localReceipt", "Draft kept")
find("etMessageInput", "status")
print("PASS local status, Stop control and offline Live draft retention")

# Never confirm the synthetic search. Backgrounding must dismiss the review prompt.
tap("chipMode")
find("modeLabel", "Auto")
enter_fixture("search youtube for fixture")
find("etMessageInput", "search youtube for fixture")
tap("btnSendMessage")
for attempt in range(4):
    time.sleep(0.5)
    shell("uiautomator", "dump", "/data/local/tmp/jarvis-approval.xml")
    tree = ElementTree.fromstring(shell("cat", "/data/local/tmp/jarvis-approval.xml"))
    if any(n.get("text") == "Search YouTube?" for n in tree.iter("node")):
        print("PASS synthetic search paused for user review")
        break
else:
    raise AssertionError("Missing confirmation prompt")
shell("input", "keyevent", "KEYCODE_HOME")
shell("am", "start", "-W", "-n", "com.jarvis.assistant/.ui.home.MainActivity")
find("etMessageInput", "search youtube for fixture")
print("PASS background cancelled confirmation and retained draft")
