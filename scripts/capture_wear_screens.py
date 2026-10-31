import subprocess
import time
from PIL import Image, ImageDraw

SCREENSHOTS_DIR = r"C:\Users\b\.gemini\antigravity\brain\6206194a-4011-4cb4-ba79-15c7d13d8d4a\screenshots"
ADB = r"C:\Users\b\AppData\Local\Android\Sdk\platform-tools\adb.exe"

def adb(cmd):
    return subprocess.run([ADB] + cmd.split(), capture_output=True, text=True)

def capture_screen(raw_filename):
    adb("shell screencap -p /sdcard/temp_screen.png")
    local_raw = f"{SCREENSHOTS_DIR}\\{raw_filename}"
    subprocess.run([ADB, "pull", "/sdcard/temp_screen.png", local_raw], capture_output=True)
    return local_raw

def convert_to_circular_watch(src_path, dst_path):
    im = Image.open(src_path).convert('RGBA')
    w, h = im.size
    
    # 4x supersampled mask for ultra-smooth anti-aliasing
    scale = 4
    mask = Image.new('L', (w * scale, h * scale), 0)
    draw = ImageDraw.Draw(mask)
    draw.ellipse((0, 0, w * scale - 1, h * scale - 1), fill=255)
    mask = mask.resize((w, h), Image.Resampling.LANCZOS)
    
    # Watch Bezel dimensions (Pixel Watch / Galaxy Watch style)
    bezel_padding = 20
    outer_w = w + bezel_padding * 2
    outer_h = h + bezel_padding * 2
    
    # Create final image with transparent background
    watch = Image.new('RGBA', (outer_w, outer_h), (0, 0, 0, 0))
    w_draw = ImageDraw.Draw(watch)
    
    # Outer watch case bezel (dark graphite titanium)
    w_draw.ellipse((0, 0, outer_w - 1, outer_h - 1), fill=(26, 28, 30, 255), outline=(55, 60, 65, 255), width=3)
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
    watch.save(dst_path, format="PNG")
    print(f"[OK] Generated circular watch: {dst_path}")

def run_suite():
    print("--- 1. Capture Live 60fps Microsecond Ticker ---")
    adb("shell am start -S -n com.watchmymoney/.MainActivity --ez mock_sample_portfolio true")
    time.sleep(2)
    # Scroll up to top to ensure Ticker is centered
    adb("shell input swipe 227 120 227 380 350")
    time.sleep(1)
    raw = capture_screen("raw_01_ticker.png")
    convert_to_circular_watch(raw, f"{SCREENSHOTS_DIR}\\01_wear_round_ticker_live.png")

    print("--- 2. Capture Portfolio Hero Card ---")
    # Scroll from ticker down to hero card
    adb("shell input swipe 227 380 227 100 300")
    time.sleep(1.2)
    raw = capture_screen("raw_02_hero.png")
    convert_to_circular_watch(raw, f"{SCREENSHOTS_DIR}\\02_wear_round_portfolio_hero.png")
    
    print("--- 3. Capture Holdings List (NVDA & 2330.TW) ---")
    # Scroll all the way down to display both NVDA and 2330.TW holdings
    adb("shell input swipe 227 380 227 120 300")
    time.sleep(0.8)
    adb("shell input swipe 227 350 227 210 250")
    time.sleep(1.2)
    raw = capture_screen("raw_03_holdings.png")
    convert_to_circular_watch(raw, f"{SCREENSHOTS_DIR}\\03_wear_round_holdings_stocks.png")

    print("--- 4. Capture Settings Screen ---")
    adb("shell am start -S -n com.watchmymoney/.MainActivity --es route settings")
    time.sleep(1.5)
    raw = capture_screen("raw_04_settings.png")
    convert_to_circular_watch(raw, f"{SCREENSHOTS_DIR}\\04_wear_round_settings.png")

    print("--- 5. Capture Onboarding Screen (Empty Salary Numpad) ---")
    adb("shell am start -S -n com.watchmymoney/.MainActivity --es route onboarding")
    time.sleep(1.5)
    raw = capture_screen("raw_05_onboarding.png")
    convert_to_circular_watch(raw, f"{SCREENSHOTS_DIR}\\05_wear_round_onboarding.png")

if __name__ == "__main__":
    run_suite()
