#!/bin/bash
# Builds libsbthumb.so (the seek bar's pictures) for Android: tools/seekthumb/build.sh [abi ...]  (default: armeabi-v7a arm64-v8a)
# Output: app/src/main/jniLibs/<abi>/libsbthumb.so. The same minimal FFmpeg 7.1.1 (LGPL 2.1+) and dav1d 1.5.1 (BSD 2-Clause) that
# Stremio Origin's thumbnails use (~/repos/stremio-origin-webos/tools/thumb/build.sh), built with the Android NDK instead.
# Sources come from $ORIGIN_BUILD/ffmpeg-thumb (Origin's build fetches them); build folders are per ABI and per configuration, and
# nothing is ever deleted: a changed configuration builds in a new folder.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
ORIGIN_BUILD="${ORIGIN_BUILD:-$HOME/origin-build}"; W="${FFMPEG_WORK:-$ORIGIN_BUILD/ffmpeg-thumb}"
NDK="${ANDROID_NDK:-$HOME/Library/Android/sdk/ndk/29.0.14206865}"; TCH="$NDK/toolchains/llvm/prebuilt/darwin-x86_64"; API=24
MESON="${MESON:-$ORIGIN_BUILD/venv/bin/meson}"; NINJA="${NINJA:-$ORIGIN_BUILD/venv/bin/ninja}"
FF=7.1.1; DAV1D=1.5.1; SRC="$W/ffmpeg-$FF"; DSRC="$W/dav1d-$DAV1D"
[ -f "$SRC/configure" ] && [ -f "$DSRC/meson.build" ] || { echo "run Origin's tools/thumb/build.sh once first (it fetches the sources)"; exit 1; }
CONF="--disable-everything --enable-libdav1d --enable-decoder=h264,hevc,libdav1d,vp9,vp8,mpeg4,msmpeg4v3,msmpeg4v2,h263,mpeg2video,mpeg1video,vc1,wmv3 --enable-demuxer=matroska,mov,avi,mpegts,mpegps,flv,asf --enable-parser=h264,hevc,av1,vp9,vp8,mpeg4video,mpegvideo,vc1,h263 --disable-autodetect --enable-zlib --disable-shared --enable-static --enable-pic --disable-programs --disable-doc --disable-debug --disable-network --disable-avdevice --disable-avfilter --disable-postproc --disable-iconv --disable-swresample --enable-swscale --enable-avcodec --enable-avformat --enable-avutil"
build_abi() {
  local ABI="$1" TRIPLE ARCH CPU_FAMILY CPU EXTRA
  case "$ABI" in
    armeabi-v7a) TRIPLE=armv7a-linux-androideabi; ARCH=arm; CPU_FAMILY=arm; CPU=armv7; EXTRA="-march=armv7-a -mfpu=neon -mfloat-abi=softfp";;
    arm64-v8a)   TRIPLE=aarch64-linux-android;    ARCH=aarch64; CPU_FAMILY=aarch64; CPU=aarch64; EXTRA="";;
    *) echo "unknown abi $ABI"; exit 1;;
  esac
  local CC="$TCH/bin/${TRIPLE}${API}-clang" A="$W/android-$ABI"; local P="$A/prefix" T="$A/tc"; mkdir -p "$P" "$T"
  if [ ! -f "$P/lib/libdav1d.a" ]; then
    echo "== dav1d $DAV1D ($ABI)"
    local CARGS="'-fPIC'"; for f in $EXTRA; do CARGS="$CARGS, '$f'"; done
    printf "[binaries]\nc = '%s'\nar = '%s/bin/llvm-ar'\nranlib = '%s/bin/llvm-ranlib'\nstrip = '%s/bin/llvm-strip'\n[built-in options]\nc_args = [%s]\n[host_machine]\nsystem = 'android'\ncpu_family = '%s'\ncpu = '%s'\nendian = 'little'\n" \
      "$CC" "$TCH" "$TCH" "$TCH" "$CARGS" "$CPU_FAMILY" "$CPU" > "$T/cross.ini"
    local DB="$A/dav1d-build-$(date +%s)"
    PATH="$(dirname "$NINJA"):$PATH" "$MESON" setup "$DB" "$DSRC" --cross-file "$T/cross.ini" --prefix "$P" --libdir lib --buildtype release --default-library static \
      -Denable_tools=false -Denable_tests=false -Denable_examples=false -Denable_docs=false >/dev/null
    "$NINJA" -C "$DB" install >/dev/null
  fi
  printf '#!/bin/sh\ncase "$*" in *--cflags*) echo "-I%s/include";; *--libs*) echo "-L%s/lib -ldav1d -lm";; *--modversion*) echo %s;; esac\nexit 0\n' "$P" "$P" "$DAV1D" > "$T/pkg-config"; chmod 755 "$T/pkg-config"
  local CSIG; CSIG="$(printf '%s' "$CONF $DAV1D $ABI $EXTRA" | shasum | cut -c1-12)"
  if [ ! -f "$P/lib/libavformat.a" ] || [ "$(cat "$P/conf.sig" 2>/dev/null)" != "$CSIG" ]; then
    echo "== FFmpeg $FF ($ABI)"; local B="$A/build-$CSIG-$(date +%s)"; mkdir -p "$B"
    local NEON=""; [ "$ARCH" = arm ] && NEON="--cpu=armv7-a --enable-neon"
    (cd "$B" && "$SRC/configure" --prefix="$P" $CONF --pkg-config="$T/pkg-config" --enable-cross-compile --target-os=android --arch=$ARCH $NEON \
      --cc="$CC" --ar="$TCH/bin/llvm-ar" --ranlib="$TCH/bin/llvm-ranlib" --strip="$TCH/bin/llvm-strip" --nm="$TCH/bin/llvm-nm" \
      --extra-cflags="-O2 -fPIC $EXTRA" >/dev/null && make -j"${FFMPEG_JOBS:-8}" >/dev/null && make install >/dev/null && echo "$CSIG" > "$P/conf.sig")
  fi
  local OUT="$ROOT/app/src/main/jniLibs/$ABI/libsbthumb.so"; mkdir -p "$(dirname "$OUT")"
  "$CC" -std=c11 -O2 -fPIC -shared -fvisibility=hidden -D_GNU_SOURCE -DSBT_DAV1D=\"$DAV1D\" $EXTRA -I"$P/include" -I"$ROOT/tools/seekthumb" \
    "$ROOT/tools/seekthumb/sbthumb_jni.c" "$P/lib/libavformat.a" "$P/lib/libavcodec.a" "$P/lib/libswscale.a" "$P/lib/libavutil.a" "$P/lib/libdav1d.a" \
    -Wl,--gc-sections -Wl,--exclude-libs,ALL -Wl,-z,max-page-size=16384 -Wl,-soname,libsbthumb.so -llog -lz -lm -o "$OUT"
  "$TCH/bin/llvm-strip" --strip-unneeded "$OUT"; ls -l "$OUT" | awk '{printf "%s  %.1f MB\n", $NF, $5/1048576}'
}
ABIS=("$@"); [ ${#ABIS[@]} -gt 0 ] || ABIS=(armeabi-v7a arm64-v8a)
for abi in "${ABIS[@]}"; do build_abi "$abi"; done
