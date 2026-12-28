#!/usr/bin/env bash
# L3 流程层（TK-005）：真实 MySQL 8.0 + Redis 持久化集成测试（AuthPersistenceIT + S3PersistenceIT + S4PersistenceIT + M2PersistenceIT + ImPersistenceIT + ServingPersistenceIT + EvaluationPersistenceIT + ListenPersistenceIT + WalletPersistenceIT + NotifyPersistenceIT + AssessmentPersistenceIT）。
# 本地依赖未启动时自动用 scripts/dev-deps.sh 起 3307/6380（不碰本机 3306/6379）。
set -euo pipefail
cd "$(dirname "$0")/.."
status="$(./scripts/dev-deps.sh status)"
echo "$status"
if grep -q "DOWN" <<<"$status"; then
  ./scripts/dev-deps.sh start
  ./scripts/dev-deps.sh init-db
fi
cd backend
ZHISHAN_S1_IT=true mvn -B -q -pl ruoyi-admin -am -Dtest=AuthPersistenceIT,S3PersistenceIT,S4PersistenceIT,M2PersistenceIT,ImPersistenceIT,ServingPersistenceIT,EvaluationPersistenceIT,ListenPersistenceIT,WalletPersistenceIT,NotifyPersistenceIT,AssessmentPersistenceIT,ContentPersistenceIT,AdminPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
echo "L3_INTEGRATION_PASS"
