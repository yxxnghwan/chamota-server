#!/bin/bash
# chamota-server: 환경별 서버 실행
# Usage: ./scripts/start.sh [local|dev|prod]

set -e
cd "$(dirname "$0")/.."

ENV=${1:-local}

case "$ENV" in
  local)
    echo "🖥️ [BE] local 프로필로 실행 (H2, localhost:8080)"
    ./gradlew bootRun
    ;;
  dev)
    echo "🖥️ [BE] dev 프로필로 실행 (0.0.0.0 바인딩)"
    ./gradlew bootRun --args='--spring.profiles.active=dev'
    ;;
  prod)
    echo "========================================="
    echo "  [BE] prod 모드는 jar 직접 실행이 필요합니다"
    echo ""
    echo "  1. 먼저 빌드: ./scripts/build.sh jar"
    echo "  2. 실행:"
    echo ""
    echo "  DB_HOST=your-db-host \\"
    echo "  DB_PORT=3306 \\"
    echo "  DB_NAME=chamota \\"
    echo "  DB_USERNAME=chamota \\"
    echo "  DB_PASSWORD=your-password \\"
    echo "  TOSS_CERT_PATH=/path/to/client-cert.pem \\"
    echo "  TOSS_KEY_PATH=/path/to/client-key.pem \\"
    echo "  TOSS_PROMOTION_CODE=your-promotion-code \\"
    echo "  TOSS_CLIENT_ID=your-client-id \\"
    echo "  java -jar build/libs/chamota-*.jar \\"
    echo "    --spring.profiles.active=prod"
    echo ""
    echo "========================================="
    exit 0
    ;;
  *)
    echo "Usage: $0 [local|dev|prod]"
    exit 1
    ;;
esac
