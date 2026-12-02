#!/bin/bash

set -e
set -o pipefail

DEST_DIR=${1:-"./dist"}
TEMP_TAG="temp-qdar-build-$(date +%s)"

# Local Maven repository on the host and the staging dir sent to the Docker build context
HOST_M2_REPO=${M2_REPO:-"$HOME/.m2/repository"}
LOCAL_M2_STAGING="./.local-m2"

cleanup_staging() {
    rm -rf "$LOCAL_M2_STAGING"
}
trap cleanup_staging EXIT

echo "Starting build with tag: $TEMP_TAG"

# 1. Stage locally compiled Maven artifacts (dependencies that need Java 17 to build)
#    The paths come from the "localM2" field of dependencies.json.
#    Build them on the host first, e.g.: ./dependencies.sh build <dir>
echo "Staging local Maven artifacts from $HOST_M2_REPO"
cleanup_staging
mkdir -p "$LOCAL_M2_STAGING"
for M2_PATH in $(jq -r '.dependencies[] | .localM2 // [] | .[]' dependencies.json); do
    if [ ! -d "$HOST_M2_REPO/$M2_PATH" ]; then
        echo "Error: $HOST_M2_REPO/$M2_PATH not found. Build it locally (mvn install) with Java 17 first."
        exit 1
    fi
    echo "  - $M2_PATH"
    mkdir -p "$LOCAL_M2_STAGING/$(dirname "$M2_PATH")"
    cp -R "$HOST_M2_REPO/$M2_PATH" "$LOCAL_M2_STAGING/$M2_PATH"
done
# Drop remote-tracking markers so Maven in the container treats them as locally installed
find "$LOCAL_M2_STAGING" \( -name "_remote.repositories" -o -name "*.lastUpdated" \) -delete

# 2. Build the image
#    --progress=plain prints every step's full output instead of the collapsed BuildKit view,
#    and the whole log is also saved to BUILD_LOG for inspection after a failure.
#    The npm config holding the GitHub Packages token is passed as a build secret
#    (mounted only during the build step, never stored in the image).
NPMRC_FILE=${NPMRC_FILE:-"$HOME/.npmrc"}
if [ ! -f "$NPMRC_FILE" ]; then
    echo "Error: $NPMRC_FILE not found. It must contain the GitHub Packages token:"
    echo "  //npm.pkg.github.com/:_authToken=<token with read:packages scope>"
    exit 1
fi
BUILD_LOG=${BUILD_LOG:-"./docker-build.log"}
echo "Full build log: $BUILD_LOG"
DOCKER_BUILDKIT=1 docker build --progress=plain \
    --secret id=npmrc,src="$NPMRC_FILE" \
    --target qdar-builder \
    -t "$TEMP_TAG" . 2>&1 | tee "$BUILD_LOG"

# 3. Create a temporary container to copy files out
echo "Extracting artifacts to $DEST_DIR"
mkdir -p "$DEST_DIR"
CONTAINER_ID=$(docker create "$TEMP_TAG")
docker cp "$CONTAINER_ID":/output/. "$DEST_DIR"
docker rm "$CONTAINER_ID"

# 4. Cleanup to prevent registry pollution
echo "Cleaning up..."
docker rmi "$TEMP_TAG"

echo "Files are in $DEST_DIR"
