#!/usr/bin/env python3
"""
Upload Android App Bundle (.aab) to Google Play Internal App Sharing.
"""

import os
import sys
import argparse
import glob
from pathlib import Path

# Fix Windows console UTF-8 output
if sys.platform == "win32":
    try:
        sys.stdout.reconfigure(encoding="utf-8", errors="replace")
        sys.stderr.reconfigure(encoding="utf-8", errors="replace")
    except Exception:
        pass

try:
    import requests
    from google.oauth2 import service_account
    import google.auth.transport.requests
except ImportError:
    print("Error: Required Python packages not found. Please run:")
    print("  pip install google-auth requests")
    sys.exit(1)

DEFAULT_PACKAGE_NAME = "com.watchmymoney"
SCOPE = "https://www.googleapis.com/auth/androidpublisher"
UPLOAD_URL_TEMPLATE = (
    "https://androidpublisher.googleapis.com/upload/androidpublisher/v3/"
    "applications/internalappsharing/{package_name}/artifacts/bundle?uploadType=media"
)

# Potential default key file locations
CANDIDATE_KEYS = [
    os.environ.get("GOOGLE_APPLICATION_CREDENTIALS"),
    str(Path.home() / "my-project-play-store-490116-361a10b14618.json"),
    str(Path.home() / "Wealth-Manager" / "play-console-key.json"),
]

def find_default_key() -> str:
    for candidate in CANDIDATE_KEYS:
        if candidate and os.path.isfile(candidate):
            return candidate
    return ""

def find_default_aab() -> str:
    patterns = [
        "wear/build/outputs/bundle/release/*.aab",
        "phone/build/outputs/bundle/release/*.aab",
        "app/build/outputs/bundle/release/*.aab",
    ]
    for pattern in patterns:
        matches = glob.glob(pattern)
        if matches:
            # Sort by last modified
            matches.sort(key=os.path.getmtime, reverse=True)
            return matches[0]
    return ""

def main():
    parser = argparse.ArgumentParser(description="Upload .aab to Google Play Internal App Sharing")
    parser.add_argument("--aab", help="Path to .aab file (defaults to latest bundle in wear/build/...)")
    parser.add_argument("--key", help="Path to Service Account JSON key file")
    parser.add_argument("--package", default=DEFAULT_PACKAGE_NAME, help=f"Package name (default: {DEFAULT_PACKAGE_NAME})")

    args = parser.parse_args()

    aab_path = args.aab or find_default_aab()
    if not aab_path or not os.path.isfile(aab_path):
        print(f"❌ Error: AAB file not found: {aab_path or 'No .aab specified or found in build directories'}")
        print("Please specify --aab <path/to/app-release.aab>")
        sys.exit(1)

    key_path = args.key or find_default_key()
    if not key_path or not os.path.isfile(key_path):
        print("❌ Error: Service Account JSON key not found.")
        print("Please specify --key <path/to/key.json> or set GOOGLE_APPLICATION_CREDENTIALS.")
        sys.exit(1)

    file_size_mb = os.path.getsize(aab_path) / (1024 * 1024)
    print(f"📦 Target AAB: {aab_path} ({file_size_mb:.2f} MB)")
    print(f"🔑 Using Service Account Key: {key_path}")
    print(f"📱 Package Name: {args.package}")

    print("\n⏳ Authenticating with Google Cloud...")
    try:
        creds = service_account.Credentials.from_service_account_file(
            key_path,
            scopes=[SCOPE]
        )
        request = google.auth.transport.requests.Request()
        creds.refresh(request)
        token = creds.token
    except Exception as e:
        print(f"❌ Authentication failed: {e}")
        sys.exit(1)

    upload_url = UPLOAD_URL_TEMPLATE.format(package_name=args.package)
    headers = {
        "Authorization": f"Bearer {token}",
        "Content-Type": "application/octet-stream"
    }

    print(f"🚀 Uploading {os.path.basename(aab_path)} to Google Play Internal App Sharing...")
    try:
        with open(aab_path, "rb") as f:
            resp = requests.post(
                upload_url,
                headers=headers,
                data=f,
                timeout=300
            )

        if resp.status_code == 200:
            result = resp.json()
            download_url = result.get("downloadUrl", "")
            sha256 = result.get("sha256", "")
            cert_fp = result.get("certificateFingerprint", "")

            print("\n" + "=" * 60)
            print("🎉 Upload Succeeded!")
            print("=" * 60)
            print(f"🔗 Download URL: {download_url}")
            if cert_fp:
                print(f"🛡️  Certificate Fingerprint: {cert_fp}")
            if sha256:
                print(f"🔑 SHA256: {sha256}")
            print("=" * 60)
            print("\nTip: Open the Download URL on your test device (or Wear OS browser) to install immediately.")
        else:
            print(f"\n❌ Upload failed with status {resp.status_code}:")
            print(resp.text)
            sys.exit(1)
    except Exception as e:
        print(f"\n❌ Upload error: {e}")
        sys.exit(1)

if __name__ == "__main__":
    main()
