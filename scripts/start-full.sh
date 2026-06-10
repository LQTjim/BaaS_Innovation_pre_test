#!/usr/bin/env sh
set -eu

PORT=8080

if command -v lsof >/dev/null 2>&1; then
  PIDS="$(lsof -tiTCP:${PORT} -sTCP:LISTEN || true)"
  if [ -n "${PIDS}" ]; then
    echo "錯誤：localhost:${PORT} 已被佔用。"
    echo "請先 shutdown / 停止佔用此 port 的進程，再重新啟動一鍵 Docker stack。"
    echo
    lsof -nP -iTCP:${PORT} -sTCP:LISTEN || true
    echo
    echo "如果是舊的一鍵啟動容器，請執行："
    echo "  docker compose -f compose.full.yaml down"
    echo
    echo "如果是本機 Spring Boot 或其他程式，請關閉該程式，或使用："
    echo "  kill <PID>"
    exit 1
  fi
else
  echo "提醒：找不到 lsof，無法預先檢查 localhost:${PORT} 是否被佔用。"
fi

docker compose -f compose.full.yaml up --build
