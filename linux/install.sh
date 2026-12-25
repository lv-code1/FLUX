#!/bin/sh
set -eu
SOURCE="$(dirname "$(readlink -f "$0")")"
: "${HOME:?HOME is not set}"
DATA="${XDG_DATA_HOME:-$HOME/.local/share}"
TARGET="$HOME/.local/opt/flux"
BIN="$HOME/.local/bin"
DESKTOP="$DATA/applications/flux.desktop"
ICON="$DATA/icons/hicolor/256x256/apps/flux.png"
MIME="$DATA/mime/packages/flux.xml"

refresh() {
    if command -v update-desktop-database >/dev/null 2>&1; then update-desktop-database -q "$DATA/applications" 2>/dev/null || true; fi
    if command -v update-mime-database >/dev/null 2>&1; then update-mime-database "$DATA/mime" >/dev/null 2>&1 || true; fi
    if command -v gtk-update-icon-cache >/dev/null 2>&1; then gtk-update-icon-cache -q -t "$DATA/icons/hicolor" >/dev/null 2>&1 || true; fi
}

case "${1:-}" in
    --uninstall)
        rm -rf "$TARGET" "${XDG_CACHE_HOME:-$HOME/.cache}/flux"
        rm -f "$DESKTOP" "$ICON" "$MIME"
        if [ -L "$BIN/flux" ]; then rm -f "$BIN/flux"; fi
        refresh
        echo "FLUX was removed. Your projects stay in ${XDG_DATA_HOME:-$HOME/.local/share}/flux."
        exit 0
        ;;
    "") ;;
    *)
        echo "usage: $0 [--uninstall]" >&2
        exit 2
        ;;
esac

if [ ! -x "$SOURCE/bin/FLUX" ]; then
    echo "Run install.sh from the unpacked FLUX folder." >&2
    exit 1
fi
case "$TARGET" in
    *[\"\`\$\\%]*)
        echo "Your home folder path has a character a menu entry cannot hold. Start FLUX with $SOURCE/bin/flux.sh instead." >&2
        exit 1
        ;;
esac

if [ "$SOURCE" != "$TARGET" ]; then
    mkdir -p "$(dirname "$TARGET")"
    rm -rf "$TARGET.new"
    cp -a "$SOURCE" "$TARGET.new"
    rm -rf "$TARGET"
    mv "$TARGET.new" "$TARGET"
fi
chmod 755 "$TARGET/bin/FLUX" "$TARGET/bin/flux.sh" "$TARGET/install.sh"

mkdir -p "$(dirname "$DESKTOP")" "$(dirname "$ICON")" "$(dirname "$MIME")" "$BIN"
cp "$TARGET/lib/FLUX.png" "$ICON"
cat > "$DESKTOP" <<EOF
[Desktop Entry]
Type=Application
Name=FLUX
Comment=Video and motion graphics editor
Exec="$TARGET/bin/flux.sh" %F
Icon=$ICON
Categories=AudioVideo;Video;
MimeType=application/x-flux-project;
StartupWMClass=app-flux-pc-MainKt
Terminal=false
EOF
cat > "$MIME" <<'EOF'
<?xml version="1.0" encoding="UTF-8"?>
<mime-info xmlns="http://www.freedesktop.org/standards/shared-mime-info">
  <mime-type type="application/x-flux-project">
    <comment>FLUX project</comment>
    <glob pattern="*.absproj"/>
    <glob pattern="*.amproj"/>
  </mime-type>
</mime-info>
EOF
ln -sf "$TARGET/bin/flux.sh" "$BIN/flux"
refresh

echo "FLUX is installed in $TARGET."
echo "Start it from your app menu, or run: $BIN/flux"
echo "Remove it with: $TARGET/install.sh --uninstall"
