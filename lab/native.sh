#!/usr/bin/env bash
set -euo pipefail
abi=$1
cp lab/Mel.cs mel/src/Meltype.Core/
cp lab/Bridge.cs mel/src/Meltype.Core.CApi/
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/28.2.13676358"
# Use the pinned upstream NativeAOT recipe, one ABI per build.
sed -i '/^  IFS=: read -r ABI RID TRIPLE/a\  if [[ "$ABI" != "$LAB_ABI" ]]; then continue; fi' mel/android/tools/build-meltype-native.sh
sed -i "s/<InvariantGlobalization>false/<InvariantGlobalization>true/" mel/src/Meltype.Core.CApi/Meltype.Core.CApi.csproj
LAB_ABI=$abi bash mel/android/tools/build-meltype-native.sh
dest="sumire/app/src/main/jniLibs/$abi"
mkdir -p "$dest" sumire/app/src/main/assets/lab
cp "mel/android/app/prebuilt/$abi/libMeltypeNative.so" "$dest/"
nm -D "$dest/libMeltypeNative.so" > "$RUNNER_TEMP/exports.txt"
grep sumire_word "$RUNNER_TEMP/exports.txt"
cp mel/LICENSE sumire/app/src/main/assets/lab/GPL-3.txt
cp mel/android/THIRD-PARTY-NOTICES.md sumire/app/src/main/assets/lab/Meltype-notices.md
cp sumire/LICENSE sumire/app/src/main/assets/lab/Sumire-license.txt
triple=aarch64
if [[ "$abi" == x86_64 ]]; then triple=x86_64; fi
"$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/${triple}-linux-android26-clang" \
    -shared -fPIC -Wall -Wextra -Werror -Wl,-z,max-page-size=16384 -Wl,--no-undefined \
    lab/worker.c -L"$dest" -lMeltypeNative -o "$dest/libsumirejudge.so"
