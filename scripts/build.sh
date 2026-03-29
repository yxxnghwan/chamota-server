#!/bin/bash
# chamota-server: 빌드 + 테스트
# Usage: ./scripts/build.sh [build|jar]

set -e
cd "$(dirname "$0")/.."

MODE=${1:-build}

case "$MODE" in
  build)
    echo "🔨 [BE] 빌드 + 테스트 실행"
    ./gradlew build
    echo "✅ [BE] 빌드 성공 (테스트 포함)"
    ;;
  jar)
    echo "🔨 [BE] 배포용 fat jar 생성"
    ./gradlew bootJar
    echo "✅ [BE] jar 생성 완료 → build/libs/"
    ls -lh build/libs/*.jar 2>/dev/null || true
    ;;
  *)
    echo "Usage: $0 [build|jar]"
    exit 1
    ;;
esac
