#!/usr/bin/env bash
set -euo pipefail

PORT=6000
HOST=127.0.0.1
TEST_SCRIPT="test-script.txt"

# Extra args for the other apps
COMMAND_CENTER_ARGS=""
MOTION_ARGS=""
DOOR_ARGS=""

PIDS=()

cleanup() {
  echo "Shutting down..."
  for pid in "${PIDS[@]:-}"; do
    [ -n "$pid" ] || continue
    pkill -P "$pid" 2>/dev/null || true
    kill "$pid" 2>/dev/null || true
  done
}
trap cleanup EXIT INT TERM

# Build and install all modules
mvn clean install -DskipTests

# Software Bus
mvn -pl :Software_Bus exec:java \
  -Dexec.mainClass=SoftwareBus.SBMain \
  "-Dexec.args=$PORT" &
PIDS+=($!)
sleep 3

# Command Center
mvn -pl :command-center javafx:run "-Djavafx.args=$COMMAND_CENTER_ARGS" &
PIDS+=($!)

# Elevator Motion
mvn -pl :Elevator_Motion javafx:run "-Djavafx.args=$MOTION_ARGS" &
PIDS+=($!)

# Elevator Door Assembly
mvn -pl :Elevator_Door_Assembly javafx:run "-Djavafx.args=$DOOR_ARGS" &
PIDS+=($!)
sleep 3

# Passenger panels
mvn -pl :Passenger_Devices javafx:run \
  "-Djavafx.args=$HOST $PORT $TEST_SCRIPT"