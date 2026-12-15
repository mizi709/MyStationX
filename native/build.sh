#!/bin/bash
set -eu
base=$(cd "$(dirname "$0")";pwd)
export PATH=$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH
d=$PWD/objects
mkdir -p "$d"; cd "$d"
test -d ffmpeg-8.1.4 || tar xf "$base/ffmpeg-8.1.4.tar.xz"
src=$d/ffmpeg-8.1.4
cp "$src/COPYING.LGPLv2.1" "$base"
for abi in x86 arm64-v8a armeabi-v7a x86_64; do
 opt=
 case $abi in
 x86) t=i686;arch=x86;opt=--disable-asm;;
 x86_64) t=x86_64;arch=x86_64;opt=--disable-asm;;
 arm64-v8a) t=aarch64;arch=aarch64;;
 armeabi-v7a) t=armv7a;arch=arm;opt='--cpu=armv7-a --enable-neon';;
 esac
 cc=$t-linux-android21-clang
 if [ "$arch" = arm ];then cc=armv7a-linux-androideabi21-clang;fi
 mkdir -p "$d/$abi";cd "$d/$abi"
 test -f config.h || "$src/configure" --cc=$cc --ld=$cc --ar=llvm-ar --ranlib=llvm-ranlib --nm=llvm-nm --strip=llvm-strip --enable-cross-compile --arch=$arch --target-os=android --sysroot="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/sysroot" --disable-everything --disable-autodetect --disable-doc --disable-programs --disable-avfilter --disable-avformat --disable-avdevice --disable-swresample --disable-network --disable-debug --enable-static --enable-pic --enable-pthreads --enable-avcodec --enable-swscale --enable-decoder=h264,vp8 --enable-small --extra-cflags="-Os -ffunction-sections -fdata-sections -fvisibility=hidden" $opt
 make -j7 >compile.log 2>&1
 dest=$base/../app/src/main/jniLibs/$abi
 mkdir -p "$dest"
 if test -e "$base/bridge.c";then
 $cc -Os -fPIC -shared -I. -I"$src" -Wl,-z,max-page-size=16384 -Wl,-soname,libsonapixel.so -Wl,--no-undefined -Wl,--gc-sections -Wl,--exclude-libs,ALL "$base/bridge.c" libavcodec/libavcodec.a libswscale/libswscale.a libavutil/libavutil.a -lm -ljnigraphics -llog -o "$dest/libsonapixel.so"
 llvm-strip --strip-unneeded "$dest/libsonapixel.so"
 fi
done
