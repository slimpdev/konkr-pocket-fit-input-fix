"""Disposable CI emulator only. Never runs against a connected handheld."""
from pathlib import Path
import subprocess
import time
import xml.etree.ElementTree as ET
import re

out = Path(__file__).resolve().parents[1] / "build"
pkg = "dev.slimp.konkrmcu"


def adb(*args):
    return subprocess.check_output(["adb", "-e", *map(str, args)], timeout=45)


def shell(*args):
    return adb("shell", *args).decode().strip()


def capture(name):
    (out / ("screen-" + name + ".png")).write_bytes(adb("exec-out", "screencap", "-p"))


def screen(label):
    for _ in range(5):
        time.sleep(1)
        shell("uiautomator", "dump", "/data/local/tmp/ui.xml")
        tree = ET.fromstring(shell("cat", "/data/local/tmp/ui.xml"))
        labels = {n.get("text"): n for n in tree.iter("node")}
        if any(value and value.casefold()==label.casefold() for value in labels):
            assert "Support development" not in labels
            return labels
    capture("error")
    raise AssertionError(list(labels))


def tap(node):
    x, y, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    shell("input", "tap", (x+x2)//2, (y+y2)//2)


def start():
    shell("am", "start", "-W", "-n", pkg+"/.MainActivity")
    return screen("Check compatibility")


assert shell("getprop", "ro.kernel.qemu") == "1"
adb("install", "-r", out/"KONKR-MCU-Flasher-0.1.0-alpha.apk")
shell("cmd","locale","set-app-locales",pkg,"--user","0","--locales","ru-RU")
locale = shell("cmd","locale","get-app-locales",pkg,"--user","0")
print("App locale requested by Android",locale)
assert "ru-RU" in locale
shell("wm","size","1080x1920")
shell("wm","density","270")
shell("settings", "put", "system", "accelerometer_rotation", "0")
shell("settings", "put", "system", "user_rotation", "0")
shell("input","keyevent","KEYCODE_WAKEUP")
shell("wm","dismiss-keyguard")
tap(start()["Check compatibility"])
time.sleep(4)
capture("portrait")
shell("settings", "put", "system", "user_rotation", "1")
time.sleep(2)
labels = screen("Install community firmware")
for label in ("Install community firmware","Restore original firmware"):
    assert labels[label].get("enabled") == "false"
assert any("Unsupported platform" in label for label in labels if label)
capture("landscape")
shell("input", "keyevent", "KEYCODE_SLEEP")
time.sleep(2)
shell("input", "keyevent", "KEYCODE_WAKEUP")
shell("wm","dismiss-keyguard")
screen("Check compatibility")
shell("input", "swipe", "800", "900", "800", "100", "220")
tap(screen("Test controller")["Test controller"])
screen("Controller test")
capture("controller")
shell("input","keyevent","KEYCODE_BACK")
tap(screen("About")["About"])
screen("Close")
capture("about")
shell("am","force-stop",pkg)
start()
print("PASS install, English labels, blocked actions, rotation, sleep, test screen and cold restart")
