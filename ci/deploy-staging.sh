#!/usr/bin/env bash
set -euo pipefail
umask 077
[[ $(aws sts get-caller-identity --query Account --output text) == 546788838555 ]]
aws s3api head-bucket --bucket "${BUCKET#s3://}" --expected-bucket-owner 546788838555
tmp=$(mktemp -d)
trap 'rm -f "$tmp/config.json" "$tmp/task.json" "$tmp/page"; rmdir "$tmp" || true' EXIT
export DOCKER_CONFIG="$tmp"
service() {
  aws ecs describe-services --cluster "$CLUSTER" --services "$SERVICE" --output json |
    jq -e '.services[0] | select(.status=="ACTIVE" and .desiredCount>0 and
      .runningCount==.desiredCount and (.deployments|length)==1 and
      .deployments[0].rolloutState=="COMPLETED")'
}
previous=$(service | jq -er .taskDefinition)
echo "Previous revision $previous"
aws ecs describe-task-definition --task-definition "$previous" --output json |
  jq -e --arg image "$IMAGE" '
    .taskDefinition
    | select(.family=="ecomm-backend" and
      (.runtimePlatform.cpuArchitecture // "X86_64")=="X86_64" and
      ([.containerDefinitions[] | select(.name=="ecomm-backend")]|length)==1)
    | del(.taskDefinitionArn,.revision,.status,.requiresAttributes,.compatibilities,
          .registeredAt,.registeredBy,.deregisteredAt)
    | (.containerDefinitions[] | select(.name=="ecomm-backend").image) = $image
  ' > "$tmp/task.json"

aws ecr get-login-password | docker login --username AWS --password-stdin "$REGISTRY"
docker push "$IMAGE"
revision=$(aws ecs register-task-definition --cli-input-json "file://$tmp/task.json"   --query taskDefinition.taskDefinitionArn --output text)
[[ "$revision" == arn:aws:ecs:ap-south-1:546788838555:task-definition/ecomm-backend:* ]]
[[ $(service | jq -er .taskDefinition) == "$previous" ]]
aws ecs update-service --cluster "$CLUSTER" --service "$SERVICE"   --task-definition "$revision" --query service.taskDefinition --output text
aws ecs wait services-stable --cluster "$CLUSTER" --services "$SERVICE"
[[ $(service | jq -er .taskDefinition) == "$revision" ]] || {
  echo 'Deployment rolled back or another revision is active' >&2
  exit 1
}
fetch() {
  curl --fail --silent --show-error --max-time 20 --retry 3 "$1"
}
fetch "$SITE/api/products" | jq -e 'type=="array" or type=="object"' >/dev/null
aws s3 sync test-ecomm/dist/ "$BUCKET/" --exclude index.html --only-show-errors
aws s3 cp test-ecomm/dist/index.html "$BUCKET/index.html"   --cache-control no-cache --content-type text/html --only-show-errors
fetch "$SITE/" > "$tmp/page"
asset=$(grep -oE '/staging/assets/[^"]+\.js"' test-ecomm/dist/index.html | head -1 | tr -d '"')
grep -Fq "$asset" "$tmp/page"
fetch "${SITE%/staging}$asset" | cmp - "test-ecomm/dist/${asset#/staging/}"
echo "Verified $revision and $SITE/"
