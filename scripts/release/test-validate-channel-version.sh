#!/usr/bin/env bash

set -euo pipefail

script_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
validator="$script_dir/validate-channel-version.sh"

expect_failure() {
    if bash "$validator" "$@" >/dev/null 2>&1; then
        printf 'Expected validation to fail: %s\n' "$*" >&2
        exit 1
    fi
}

bash "$validator" stable 0.10.8 >/dev/null
bash "$validator" eap 0.10.8-eap.1 0.10.7 >/dev/null
bash "$validator" eap 1.0.0-eap.12 0.10.7 >/dev/null

expect_failure stable 0.10.8-eap.1
expect_failure eap 0.10.8 0.10.7
expect_failure eap 0.10.7-eap.1 0.10.7
expect_failure eap 0.10.6-eap.2 0.10.7
expect_failure eap 0.10.8-eap.0 0.10.7
expect_failure beta 0.10.8-beta.1 0.10.7
expect_failure eap 0.010.8-eap.1 0.10.7

printf 'Release channel/version guard tests passed.\n'
