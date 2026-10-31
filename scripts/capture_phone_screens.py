import subprocess
import time
import xml.etree.ElementTree as ET
import re

SCREENSHOTS_DIR = r"C:\Users\b\.gemini\antigravity\brain\6206194a-4011-4cb4-ba79-15c7d13d8d4a\screenshots"
ADB = r"C:\Users\b\AppData\Local\Android\Sdk\platform-tools\adb.exe"

def adb_cmd(args):
    return subprocess.run([ADB, "-s", "emulator-5554"] + args, capture_output=True, text=True)

def dump_xml():
    adb_cmd(["shell", "rm", "-f", "/sdcard/ui.xml"])
    for _ in range(5):
        adb_cmd(["shell", "uiautomator", "dump", "/sdcard/ui.xml"])
        res = adb_cmd(["shell", "cat", "/sdcard/ui.xml"])
        if res.stdout and "<hierarchy" in res.stdout:
            return res.stdout
        time.sleep(0.4)
    return ""

def wait_for_text(substr, timeout=12):
    deadline = time.time() + timeout
    while time.time() < deadline:
        xml_str = dump_xml()
        if substr in xml_str:
            return xml_str
        time.sleep(0.5)
    print(f"[WARN] Timeout waiting for '{substr}'")
    return dump_xml()

def find_bounds_center(xml_str, text=None, desc=None, index_match=0):
    if not xml_str or "<hierarchy" not in xml_str:
        return None
    xml_clean = xml_str[xml_str.index("<hierarchy"):]
    root = ET.fromstring(xml_clean)
    matches = []
    for node in root.iter("node"):
        t = node.attrib.get("text", "")
        d = node.attrib.get("content-desc", "")
        b = node.attrib.get("bounds", "")
        if text is not None and text in t:
            matches.append(b)
        elif desc is not None and desc in d:
            matches.append(b)
    if len(matches) > index_match:
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", matches[index_match])
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            return ((x1 + x2) // 2, (y1 + y2) // 2)
    return None

def tap_element(xml_str, text=None, desc=None, index_match=0):
    pt = find_bounds_center(xml_str, text=text, desc=desc, index_match=index_match)
    if pt:
        adb_cmd(["shell", "input", "tap", str(pt[0]), str(pt[1])])
        return True
    print(f"[WARN] Could not find element text={text} desc={desc}")
    return False

def capture_phone(filename):
    adb_cmd(["shell", "screencap", "-p", "/sdcard/p.png"])
    local_path = f"{SCREENSHOTS_DIR}\\{filename}"
    adb_cmd(["pull", "/sdcard/p.png", local_path])
    print(f"[OK] Captured phone screenshot: {filename}")

def run():
    print("--- Resetting display to 1080x2400 phone resolution & installing phone APK ---")
    adb_cmd(["shell", "wm", "dismiss-keyguard"])
    adb_cmd(["shell", "input", "keyevent", "82"])
    adb_cmd(["shell", "input", "keyevent", "4"])
    adb_cmd(["shell", "wm size reset; wm density reset; pm enable com.google.android.apps.nexuslauncher"])
    adb_cmd(["install", "-r", "-d", r"C:\Users\b\WatchMyMoney\phone\build\outputs\apk\debug\phone-debug.apk"])
    adb_cmd(["shell", "pm", "clear", "com.watchmymoney"])
    time.sleep(1)

    print("--- 1. Empty Portfolio ---")
    adb_cmd(["shell", "am", "start", "-S", "-n", "com.watchmymoney/com.watchmymoney.phone.MainActivity"])
    xml_str = wait_for_text("No holdings yet", timeout=15)
    time.sleep(0.8)
    capture_phone("01_phone_empty_portfolio.png")

    print("--- 2. Settings Dialog ---")
    tap_element(xml_str, desc="Settings")
    xml_str = wait_for_text("Base Valuation Currency", timeout=8)
    time.sleep(0.5)
    capture_phone("02_phone_settings_dialog.png")
    tap_element(xml_str, text="Cancel")
    xml_str = wait_for_text("No holdings yet", timeout=8)

    print("--- 3. Add Holding Sheet ---")
    if not tap_element(xml_str, text="Add Holding"):
        adb_cmd(["shell", "input", "tap", "842", "2284"])
    xml_str = wait_for_text("Verify Quote", timeout=8)
    time.sleep(0.5)
    capture_phone("03_phone_add_holding_sheet.png")

    print("--- 4. Verify Quote (NVDA) ---")
    tap_element(xml_str, text="Symbol")
    time.sleep(0.4)
    adb_cmd(["shell", "input", "text", "NVDA"])
    time.sleep(0.5)
    xml_str = dump_xml()
    tap_element(xml_str, text="Verify Quote")
    xml_str = wait_for_text("NVIDIA Corporation:", timeout=15)
    adb_cmd(["shell", "input", "tap", "64", "2350"]) # Dismiss soft keyboard cleanly
    time.sleep(0.6)
    capture_phone("04_phone_verify_quote.png")

    print("--- 5. Save NVDA Holding ---")
    xml_str = dump_xml()
    tap_element(xml_str, text="Shares")
    time.sleep(0.4)
    adb_cmd(["shell", "input", "text", "10"])
    time.sleep(0.4)
    xml_str = dump_xml()
    tap_element(xml_str, text="Avg Cost")
    time.sleep(0.4)
    adb_cmd(["shell", "input", "text", "120"])
    time.sleep(0.5)
    xml_str = dump_xml()
    tap_element(xml_str, text="Save")
    xml_str = wait_for_text("10 sh @ USD 120.00", timeout=15)
    time.sleep(1.0)
    capture_phone("05_phone_holding_saved.png")

    print("--- 6. Add Second Holding (2330.TW) ---")
    if not tap_element(xml_str, text="Add Holding"):
        adb_cmd(["shell", "input", "tap", "842", "2284"])
    xml_str = wait_for_text("Verify Quote", timeout=8)
    tap_element(xml_str, text="Symbol")
    time.sleep(0.4)
    adb_cmd(["shell", "input", "text", "2330.TW"])
    time.sleep(0.5)
    xml_str = dump_xml()
    tap_element(xml_str, text="Verify Quote")
    xml_str = wait_for_text("TWD", timeout=15)
    tap_element(xml_str, text="Shares")
    time.sleep(0.4)
    adb_cmd(["shell", "input", "text", "100"])
    time.sleep(0.4)
    xml_str = dump_xml()
    tap_element(xml_str, text="Avg Cost")
    time.sleep(0.4)
    adb_cmd(["shell", "input", "text", "900"])
    time.sleep(0.5)
    xml_str = dump_xml()
    tap_element(xml_str, text="Save")
    xml_str = wait_for_text("2330.TW", timeout=15)
    time.sleep(1.5)
    capture_phone("06_phone_add_second_holding.png")

    print("--- 7. Switch to 1D Horizon ---")
    xml_str = dump_xml()
    tap_element(xml_str, text="1D")
    time.sleep(1.0)
    capture_phone("07_phone_horizon_1d.png")

if __name__ == "__main__":
    run()
