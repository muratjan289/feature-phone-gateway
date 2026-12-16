#!/usr/bin/env bash

set -e

cd "$(dirname "$0")"

set -a
source .env
set +a

: "${TDLIB_NATIVE_PATH:?TDLIB_NATIVE_PATH is not configured}"

exec mvn spring-boot:run \
  -Dspring-boot.run.jvmArguments="-Djava.library.path=${TDLIB_NATIVE_PATH}"