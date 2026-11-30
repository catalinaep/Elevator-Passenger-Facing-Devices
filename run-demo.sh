#!/usr/bin/env bash
set -euo pipefail

HOST=127.0.0.1
PORT=6000
TEST_SCRIPT="test-script.txt"

mkdir -p logs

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

# Build and install
mvn clean install

# Software Bus
mvn -pl :Software_Bus exec:java \
  -Dexec.mainClass=SoftwareBus.SBMain "-Dexec.args=$PORT" \
  > logs/bus.log 2>&1 &
PIDS+=($!)
sleep 3

# Command Center
mvn -pl :command-center javafx:run \
  "-Djavafx.args=--connect $HOST $PORT" \
  > logs/command-center.log 2>&1 &
PIDS+=($!)

# Elevator Motion
mvn -pl :Elevator_Motion javafx:run \
  "-Djavafx.args=--bus=$HOST:$PORT" \
  > logs/motion.log 2>&1 &
PIDS+=($!)

# Elevator Door Assembly (DoorGUI)
mvn -pl :Elevator_Door_Assembly javafx:run \
  > logs/door.log 2>&1 &
PIDS+=($!)
sleep 3

# Passenger panels
mvn -pl :Passenger_Devices javafx:run \
  "-Djavafx.args=$HOST $PORT $TEST_SCRIPT"