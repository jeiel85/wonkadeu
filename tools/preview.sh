#!/bin/bash
# Draws the screens without a device: tools/preview.sh <folder for the pictures> ["Name Name"]
# (the previews are in app/src/debug/.../ui/Previews.kt; needs the Android CLI, `android`)
set -e
cd "$(dirname "$0")/.."
out="${1:?where to put the pictures}"; mkdir -p "$out"
P=com.jeiel85.wonkadeu.ui.PreviewsKt
android preview render --output "$(cygpath -w "$out" 2>/dev/null || echo "$out")" \
  $(for name in ${2:-First Attack NoWay Named Theirs Joker Suit Won Lost Paused Rules Wide Small Mark Menu MenuGoing HowTo Setting SettingSale SettingOwned Credit MenuWide MenuSmall MenuLarge MenuTablet}; do echo "--fqn $P.$name"; done) :app
