#!/usr/bin/env bash
# Builds release packages into desktop/dist/:
#   EPUB-Reader-<version>-macos.dmg        universal (Apple Silicon + Intel) .app in a DMG
#   EPUB-Reader-<version>-windows-x64.exe  portable Windows exe (cross-compiled with mingw-w64)
#   EPUB-Reader-<version>-windows-x64.zip  the exe plus the font licence, for sharing
#
# One-time setup on macOS:
#   rustup target add aarch64-apple-darwin x86_64-apple-darwin x86_64-pc-windows-gnu
#   brew install mingw-w64
#
# Usage: desktop/scripts/release.sh [mac|win|all]   (default: all)
set -euo pipefail

cd "$(dirname "$0")/.."
WHAT="${1:-all}"
VERSION="$(sed -n 's/^version = "\(.*\)"/\1/p' app/Cargo.toml | head -1)"
NAME="EPUB Reader"
BIN="epub-reader"
DIST="dist"
mkdir -p "$DIST"

build_mac() {
  echo "==> macOS $VERSION"
  cargo build --release -p app --target aarch64-apple-darwin
  cargo build --release -p app --target x86_64-apple-darwin

  local stage app
  stage="$(mktemp -d)"
  app="$stage/$NAME.app"
  mkdir -p "$app/Contents/MacOS" "$app/Contents/Resources"
  lipo -create -output "$app/Contents/MacOS/$BIN" \
    "target/aarch64-apple-darwin/release/$BIN" \
    "target/x86_64-apple-darwin/release/$BIN"
  cp app/assets/icon/AppIcon.icns "$app/Contents/Resources/AppIcon.icns"
  # The bundled fonts are OFL: their licence must ship with every copy.
  cp app/assets/fonts/OFL.txt "$app/Contents/Resources/Fonts-OFL.txt"
  cp app/assets/fonts/OFL.txt "$stage/Fonts-OFL.txt"
  cat > "$app/Contents/Info.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>CFBundleName</key><string>$NAME</string>
  <key>CFBundleDisplayName</key><string>$NAME</string>
  <key>CFBundleIdentifier</key><string>dev.epubreader.EpubReader</string>
  <key>CFBundleExecutable</key><string>$BIN</string>
  <key>CFBundleIconFile</key><string>AppIcon</string>
  <key>CFBundlePackageType</key><string>APPL</string>
  <key>CFBundleShortVersionString</key><string>$VERSION</string>
  <key>CFBundleVersion</key><string>$VERSION</string>
  <key>LSMinimumSystemVersion</key><string>11.0</string>
  <key>LSApplicationCategoryType</key><string>public.app-category.books</string>
  <key>NSHighResolutionCapable</key><true/>
</dict>
</plist>
PLIST
  # Ad-hoc signature: required for the arm64 slice to launch; not a Developer ID signature.
  codesign --force --deep --sign - "$app"
  ln -s /Applications "$stage/Applications"

  local dmg="$DIST/EPUB-Reader-$VERSION-macos.dmg"
  rm -f "$dmg"
  hdiutil create -volname "$NAME" -srcfolder "$stage" -ov -format UDZO "$dmg" >/dev/null
  rm -rf "$stage"
  echo "    $dmg"
}

build_win() {
  echo "==> Windows $VERSION"
  cargo build --release -p app --target x86_64-pc-windows-gnu
  local exe="$DIST/EPUB-Reader-$VERSION-windows-x64.exe"
  cp "target/x86_64-pc-windows-gnu/release/$BIN.exe" "$exe"
  echo "    $exe"
  # Zip with the font licence (the OFL must travel with the fonts embedded in the exe).
  local zip="$DIST/EPUB-Reader-$VERSION-windows-x64.zip" stage
  stage="$(mktemp -d)"
  cp "$exe" "$stage/EPUB Reader.exe"
  cp app/assets/fonts/OFL.txt "$stage/Fonts-OFL.txt"
  rm -f "$zip"
  (cd "$stage" && zip -q -9 "$OLDPWD/$zip" "EPUB Reader.exe" Fonts-OFL.txt)
  rm -rf "$stage"
  echo "    $zip"
}

case "$WHAT" in
  mac) build_mac ;;
  win) build_win ;;
  all) build_mac; build_win ;;
  *) echo "usage: $0 [mac|win|all]" >&2; exit 2 ;;
esac
