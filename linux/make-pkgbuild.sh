#!/bin/sh
# Writes linux/PKGBUILD for the release that is on GitHub right now.
#   sh linux/make-pkgbuild.sh <version> <commit-of-that-release>
# The files are fetched from that exact commit, so the checksums stay valid. Run it inside a checkout of that commit. Run `makepkg -si` in the folder afterwards.
set -e
[ $# -eq 2 ] || { echo "usage: make-pkgbuild.sh VERSION COMMIT"; exit 1; }
cd "$(dirname "$0")"
VER=$1; COMMIT=$2
BASE=https://raw.githubusercontent.com/cu186br/achievement-tracker-desktop/$COMMIT
# The checksums come from this checkout, which must be the same commit that is on GitHub.
S() { case "$1" in achievement-tracker.jar) f=../release/achievement-tracker.jar;; *) f=./$1;; esac; sha256sum "$f" | cut -d' ' -f1; }
cat > PKGBUILD <<EOF
# Maintainer: cu186br
pkgname=achievement-tracker-bin
pkgver=$VER
pkgrel=1
pkgdesc='Track Steam and RetroAchievements progress, levels, badges and friends (desktop app)'
arch=('any')
url='https://github.com/cu186br/achievement-tracker-desktop'
license=('custom')
depends=('java-runtime>=21' 'xdg-utils')
optdepends=('libnotify: desktop notifications' 'steam: start games and see what is running')
provides=('achievement-tracker')
conflicts=('achievement-tracker')
options=('!strip')
source=("achievement-tracker-\$pkgver.jar::$BASE/release/achievement-tracker.jar"
        "achievement-tracker::$BASE/linux/achievement-tracker"
        "achievement-tracker.desktop::$BASE/linux/achievement-tracker.desktop"
        "achievement-tracker.png::$BASE/linux/achievement-tracker.png")
noextract=("achievement-tracker-\$pkgver.jar")
sha256sums=('$(S achievement-tracker.jar)'
            '$(S achievement-tracker)'
            '$(S achievement-tracker.desktop)'
            '$(S achievement-tracker.png)')

package() {
  install -Dm644 "achievement-tracker-\$pkgver.jar" "\$pkgdir/usr/share/java/achievement-tracker/achievement-tracker.jar"
  install -Dm755 achievement-tracker "\$pkgdir/usr/bin/achievement-tracker"
  install -Dm644 achievement-tracker.desktop "\$pkgdir/usr/share/applications/achievement-tracker.desktop"
  install -Dm644 achievement-tracker.png "\$pkgdir/usr/share/icons/hicolor/256x256/apps/achievement-tracker.png"
}
EOF
echo "Wrote linux/PKGBUILD for $VER ($COMMIT). Now: cd linux && makepkg -si"
