#!/usr/bin/env bash
#
# 发布后把“模板/示例/脚手架”的框架版本引用同步为已发布版本号, 消除 SNAPSHOT 硬伤(E15)。
#
# 用法:
#   ./tools/release/sync-template-version.sh 4.0.15
#   ./tools/release/sync-template-version.sh --check          # 仅校验一致性, 不改写
#
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
VERSION_FILE="$ROOT/templates/TEMPLATE-KIT-VERSION"
SCAFFOLD="$ROOT/tools/scaffold/ScaffoldGenerator.java"

MODE="${1:-}"

collect_poms() {
  for pom in "$ROOT"/templates/*/pom.xml "$ROOT/report-plugin/pom.xml"; do
    [ -f "$pom" ] && printf '%s\n' "$pom"
  done
}

current_version() {
  tr -d '[:space:]' < "$VERSION_FILE"
}

if [ "$MODE" = "--check" ]; then
  EXPECTED="$(current_version)"
  drift=0
  while IFS= read -r pom; do
    v="$(grep -oE '<brick-bootkit.version>[^<]+</brick-bootkit.version>' "$pom" | head -n1 | sed -E 's/<[^>]+>//g')"
    if [ "$v" != "$EXPECTED" ]; then
      echo "drift: $pom -> $v (expected $EXPECTED)"
      drift=1
    fi
  done < <(collect_poms)
  sc="$(grep -oE 'DEFAULT_KIT_VERSION = "[^"]+"' "$SCAFFOLD" | sed -E 's/.*= "([^"]+)"/\1/')"
  if [ "$sc" != "$EXPECTED" ]; then
    echo "drift: ScaffoldGenerator.DEFAULT_KIT_VERSION -> $sc (expected $EXPECTED)"
    drift=1
  fi
  if [ "$drift" -ne 0 ]; then
    echo "CHECK FAILED: template version drift detected"
    exit 1
  fi
  echo "CHECK OK: all template references = $EXPECTED"
  exit 0
fi

VERSION="$MODE"
if ! printf '%s' "$VERSION" | grep -Eq '^[0-9]+\.[0-9]+\.[0-9]+$'; then
  echo "usage: sync-template-version.sh <x.y.z> | --check" >&2
  echo "版本号必须为已发布形式(如 4.0.15), 不接受 SNAPSHOT。" >&2
  exit 2
fi

printf '%s\n' "$VERSION" > "$VERSION_FILE"
while IFS= read -r pom; do
  sed -i -E "s#<brick-bootkit.version>[^<]+</brick-bootkit.version>#<brick-bootkit.version>${VERSION}</brick-bootkit.version>#g" "$pom"
done < <(collect_poms)
sed -i -E "s#DEFAULT_KIT_VERSION = \"[^\"]+\"#DEFAULT_KIT_VERSION = \"${VERSION}\"#" "$SCAFFOLD"

echo "已同步模板/示例/脚手架版本引用 -> ${VERSION}"
