import subprocess
import time
from PIL import Image, ImageDraw

SCREENSHOTS_DIR = r"C:\Users\b\.gemini\antigravity\brain\6206194a-4011-4cb4-ba79-15c7d13d8d4a\screenshots"
ADB = r"C:\Users\b\AppData\Local\Android\Sdk\platform-tools\adb.exe"

def adb_cmd(args):
    return subprocess.run([ADB] + args, capture_output=True, text=True)

def wait_for_ui_text(expected_substring, timeout_sec=10):
    deadline = time.time() + timeout_sec
    while time.time() < deadline:
        adb_cmd(["shell", "uiautomator", "dump", "/sdcard/ui.xml"])
        res = adb_cmd(["shell", "cat", "/sdcard/ui.xml"])
        if expected_substring in res.stdout:
            return res.stdout
        time.sleep(0.5)
    print(f"[WARN] Timeout waiting for '{expected_substring}' in UI dump")
    return ""

def capture_and_convert(raw_name, final_name):
    adb_cmd(["shell", "screencap", "-p", "/sdcard/s.png"])
    local_raw = f"{SCREENSHOTS_DIR}\\{raw_name}"
    adb_cmd(["pull", "/sdcard/s.png", local_raw])
    
    im = Image.open(local_raw).convert('RGBA')
    w, h = im.size
    
    # 4x supersampling anti-aliasing circular mask
    scale = 4
    mask = Image.new('L', (w * scale, h * scale), 0)
    draw = ImageDraw.Draw(mask)
    draw.ellipse((0, 0, w * scale - 1, h * scale - 1), fill=255)
    mask = mask.resize((w, h), Image.Resampling.LANCZOS)
    
    # Watch Bezel styling (Graphite Titanium Pixel Watch Bezel)
    bezel_padding = 22
    outer_w = w + bezel_padding * 2
    outer_h = h + bezel_padding * 2
    
    watch = Image.new('RGBA', (outer_w, outer_h), (0, 0, 0, 0))
    w_draw = ImageDraw.Draw(watch)
    
    # Outer dark titanium bezel
    w_draw.ellipse((0, 0, outer_w - 1, outer_h - 1), fill=(30, 32, 35, 255), outline=(65, 70, 75, 255), width=3)
    # Inner display rim
    w_draw.ellipse(
        (bezel_padding - 2, bezel_padding - 2, outer_w - bezel_padding + 1, outer_h - bezel_padding + 1),
        fill=(10, 10, 10, 255),
        outline=(20, 20, 22, 255),
        width=1
    )
    
    # Screen cut into circle
    circular_screen = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    circular_screen.paste(im, (0, 0), mask=mask)
    
    watch.paste(circular_screen, (bezel_padding, bezel_padding), mask=mask)
    dst_path = f"{SCREENSHOTS_DIR}\\{final_name}"
    watch.save(dst_path, format="PNG")
    print(f"[OK] Generated: {final_name}")

def run():
    print("--- 0. Setup Wear OS 454x454 display & install wear APK ---")
    adb_cmd(["shell", "wm", "dismiss-keyguard"])
    adb_cmd(["shell", "input", "keyevent", "82"])
    adb_cmd(["shell", "input", "keyevent", "4"])
    adb_cmd(["shell", "input", "keyevent", "3"])
    adb_cmd(["shell", "wm size 454x454; wm density 320; pm disable-user com.google.android.apps.nexuslauncher"])
    adb_cmd(["install", "-r", "-d", r"C:\Users\b\WatchMyMoney\wear\build\outputs\apk\debug\wear-debug.apk"])
    time.sleep(1)

    print("--- 1. Launch Ticker with sample portfolio ---")
    adb_cmd(["shell", "am", "start", "-S", "-n", "com.watchmymoney/.MainActivity", "--ez", "mock_sample_portfolio", "true"])
    wait_for_ui_text("$9,312", timeout_sec=12)
    
    # Scroll up to top to center Item 0 (Ticker)
    adb_cmd(["shell", "input", "swipe", "227", "120", "227", "380", "350"])
    time.sleep(0.8)
    wait_for_ui_text("You earned", timeout_sec=5)
    capture_and_convert("raw_01_ticker.png", "01_wear_round_ticker_live.png")
    
    print("--- 2. Scroll to Portfolio Hero Card ---")
    adb_cmd(["shell", "input", "swipe", "227", "360", "227", "150", "350"])
    time.sleep(0.8)
    wait_for_ui_text("$9,312", timeout_sec=5)
    capture_and_convert("raw_02_hero.png", "02_wear_round_portfolio_hero.png")
    
    print("--- 3. Scroll to Holdings (NVDA & 2330.TW) ---")
    adb_cmd(["shell", "input", "swipe", "227", "380", "227", "80", "400"])
    time.sleep(0.8)
    adb_cmd(["shell", "input", "swipe", "227", "350", "227", "200", "300"])
    time.sleep(0.8)
    wait_for_ui_text("2330.TW", timeout_sec=5)
    capture_and_convert("raw_03_holdings.png", "03_wear_round_holdings_stocks.png")
    
    print("--- 4. Open Settings ---")
    adb_cmd(["shell", "am", "start", "-S", "-n", "com.watchmymoney/.MainActivity", "--es", "route", "settings"])
    wait_for_ui_text("Settings", timeout_sec=8)
    time.sleep(0.8)
    capture_and_convert("raw_04_settings.png", "04_wear_round_settings.png")
    
    print("--- 5. Open Onboarding Numpad ---")
    adb_cmd(["shell", "am", "start", "-S", "-n", "com.watchmymoney/.MainActivity", "--es", "route", "onboarding"])
    wait_for_ui_text("1", timeout_sec=8)
    time.sleep(0.8)
    capture_and_convert("raw_05_onboarding.png", "05_wear_round_onboarding.png")

if __name__ == "__main__":
    run()
