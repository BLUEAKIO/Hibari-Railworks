#!/usr/bin/env bash
# Build every selected pair before the trusted uploader gets any files.
set -euo pipefail
staging="$PWD/release-jars"
mapfile -t targets < <(jq -r '.builds[].target' <<< "$BUILD_SPEC")
for TARGET in "${targets[@]}"; do (
  MOD_VERSION=$(jq -er --arg target "$TARGET" '.builds[] | select(.target == $target) | .version' <<< "$BUILD_SPEC")
  echo "::group::Build $TARGET $MOD_VERSION"
  cd source
  sed -i -E '/^loom_(libraries_base|resources_base|version_manifests)[[:space:]]*=/d' gradle.properties
  python3 -m pip install --user -r scripts/requirements-modeling.txt
  chmod +x ./gradlew
  gradle_args=("-Pmod_version=$MOD_VERSION")
  checks=()
  api_check=scripts/check_ymtr_compat.py
  case "$TARGET" in
    ymtr)
      output=build/libs
      suffix=YMTR
      game=1.20.1
      if [[ "$REPAIR_TAG" == 1.20.1-* ]]; then
        export RELEASE_TAG="$REPAIR_TAG"
      fi
      ;;
    mtr3)
      python3 scripts/fetch_mtr_1182.py
      output=build/1.18.2/libs
      suffix=MTR3
      game=1.18.2
      gradle_args+=("-Pminecraft_version=$game")
      checks+=(--legacy)
      ;;
    mtr4|mtr4_1204)
      suffix=MTR4
      game=1.20.1
      if [[ "$TARGET" == mtr4_1204 ]]; then game=1.20.4; fi
      python3 scripts/fetch_mtr_405.py "$game"
      output="build/$game-mtr4/libs"
      gradle_args+=("-Pminecraft_version=$game" "-Pmtr4=true")
      ;;
    *) exit 1 ;;
  esac
  # ForgeGradle retains project services in a reused daemon when changing Minecraft versions.
  ./gradlew --no-daemon --project-cache-dir "$PWD/.gradle/ci-$TARGET" build "${gradle_args[@]}"
  if [[ "$suffix" != MTR4 ]]; then
    if [[ "$REPAIR_TAG" != 1.20.1-* ]]; then
      checks+=(--mod-version "$MOD_VERSION")
    fi
    python3 scripts/check_extshape_compat.py "${checks[@]}"
    python3 "$api_check" "${checks[@]}"
  fi
  for loader in Fabric Forge; do
    dir="${loader,,}/$output"
    name="HibariRail-MTRAddons-${loader}-$game-$MOD_VERSION-$suffix.jar"
    jar="$dir/$name"
    # A repair may build a tag whose Gradle scripts still emit -MTR.jar.
    if [[ "$TARGET" == mtr3 && -n "$REPAIR_TAG" && ! -f "$jar" ]]; then
      jar="$dir/${name%-MTR3.jar}-MTR.jar"
    fi
    if [[ "$REPAIR_TAG" == 1.20.1-* && ! -f "$jar" ]]; then
      jar="$dir/Hibari-Railworks-${loader}-1.20.1-$MOD_VERSION.jar"
    fi
    if [[ "$suffix" == MTR4 ]]; then
      python3 scripts/check_mtr_405.py "${loader,,}" "$jar" "$game"
    fi
    cp "$jar" "$staging/$name"
  done
  echo '::endgroup::'
); done
