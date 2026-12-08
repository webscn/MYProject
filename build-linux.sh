#!/usr/bin/env bash
# Function: 在 Linux 上打中国象棋的 app-image 包。
#
# 为什么不能在 Windows 上交叉打: jpackage/jlink 只能生成当前平台的产物,
# 所以 Linux 包必须在 Linux 机器上跑这个脚本。
#
# 用法:
#   ./build-linux.sh
# 前置:
#   1. JDK 17+ (带 jpackage, 推荐 JDK 21/25)
#   2. 已把 Pikafish 的 Linux 二进制放进 tools/pikafish/
#      —— 从 https://github.com/official-pikafish/Pikafish/releases 下载
#         pikafish-bmi2 / pikafish-avx2 之类, 连同 pikafish.nnue 一起放进去
#         (引擎按 "Pikafish" 前缀扫描, 文件名不必完全一致, 但要 chmod +x)

set -euo pipefail
cd "$(dirname "$0")"

APP_NAME="中国象棋"
APP_VERSION="1.0.0"
MAIN_CLASS="chess.ChessApp"

# 1. 编译
rm -rf out
mkdir -p out
find src -name '*.java' > out/_sources.txt
javac -encoding UTF-8 -d out @out/_sources.txt
rm -f out/_sources.txt

# 2. 打 jar
rm -rf temp/stage
mkdir -p temp/stage
cp -r out/. temp/stage/
jar --create --file temp/stage/xiangqi.jar --main-class "$MAIN_CLASS" -C temp/stage .
rm -rf temp/stage/chess temp/stage/framework

# 3. 组装 jpackage 输入目录: jar + 音效 + 引擎
rm -rf temp/appin dist
mkdir -p temp/appin/tools/pikafish
cp temp/stage/xiangqi.jar temp/appin/
cp sound_*.wav temp/appin/ 2>/dev/null || true
if ! compgen -G "tools/pikafish/*" > /dev/null; then
  echo "警告: tools/pikafish/ 是空的, 打出来的包里人机对战不可用。" >&2
  echo "      请先放入 Pikafish 的 Linux 二进制和 pikafish.nnue。" >&2
else
  cp tools/pikafish/* temp/appin/tools/pikafish/
  chmod +x temp/appin/tools/pikafish/Pikafish* 2>/dev/null || true
fi

# 4. 打包 (便携目录, 不生成 deb/rpm, 免装打包工具)
jpackage \
  --type app-image \
  --input temp/appin \
  --dest dist \
  --name "$APP_NAME" \
  --main-jar xiangqi.jar \
  --main-class "$MAIN_CLASS" \
  --java-options '-Dchess.home=$APPDIR' \
  --app-version "$APP_VERSION"

# 5. 确保引擎可执行 (jpackage 有时会丢权限位)
if [ -d "dist/$APP_NAME/tools/pikafish" ]; then
  chmod +x "dist/$APP_NAME/tools/pikafish/"Pikafish* 2>/dev/null || true
fi

echo
echo "完成: dist/$APP_NAME/"
echo "启动: ./dist/$APP_NAME/bin/$APP_NAME"
