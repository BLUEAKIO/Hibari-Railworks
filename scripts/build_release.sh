#!/usr/bin/env bash
set -euo pipefail
staging="$PWD/release-jars"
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
  mtr3|mtr3_1171|mtr3_1194)
    suffix=MTR3
    case "$TARGET" in
      mtr3) game=1.18.2 ;;
      mtr3_1171)
        game=1.17.1
        if ! grep -q 'gradle-9[.]' gradle/wrapper/gradle-wrapper.properties; then
          gradle_args+=("-Porg.gradle.java.installations.paths=${JDK16_HOME:?Missing Forge 1.17.1 toolchain}")
        fi
        ;;
      mtr3_1194) game=1.19.4 ;;
    esac
    legacy_args=()
    if [[ "$TARGET" != mtr3 ]]; then legacy_args+=("$game"); fi
    fetch=scripts/fetch_mtr_3.py
    if [[ ! -f "$fetch" ]]; then fetch=scripts/fetch_mtr_1182.py; fi
    python3 "$fetch" "${legacy_args[@]}"
    output="build/$game/libs"
    gradle_args+=("-Pminecraft_version=$game")
    checks+=(--legacy "${legacy_args[@]}")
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
