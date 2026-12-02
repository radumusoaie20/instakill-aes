
#!/usr/bin/env bash

set -Eeuo pipefail

# --------------------------------------------------
# Configuration
# --------------------------------------------------

LLM_PORT=12345

# --------------------------------------------------
# Resolve project directories
# --------------------------------------------------

SCRIPT_PATH="$(realpath "${BASH_SOURCE[0]}")"
SCRIPT_DIR="$(dirname "$SCRIPT_PATH")"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"

BACKEND_DIR="$PROJECT_DIR/backend"
FRONTEND_DIR="$PROJECT_DIR/frontend"

LOG_DIR="$PROJECT_DIR/logs"
mkdir -p "$LOG_DIR"

# --------------------------------------------------
# Network configuration
# --------------------------------------------------

WSL_IP_ADDRESS="$(hostname -I | awk '{print $1}')"
WINDOWS_IP_ADDRESS="$(ip route show default | awk 'NR==1 {print $3}')"

echo "WSL at IP address: $WSL_IP_ADDRESS"
echo "Windows at IP address: $WINDOWS_IP_ADDRESS"
echo "Project located at: $PROJECT_DIR"

# --------------------------------------------------
# Environment configuration
# --------------------------------------------------

export LOCAL_LLM_HOST="$WINDOWS_IP_ADDRESS"
export LOCAL_LLM_PORT="$LLM_PORT"

export BACKEND_IP="$WSL_IP_ADDRESS"
export BACKEND_PORT=8080

# --------------------------------------------------
# Services
# --------------------------------------------------

postgres() {
    echo "Starting PostgreSQL..."
    sudo service postgresql start
}

backend() {
    echo "Starting Spring Boot backend..."

    cd "$BACKEND_DIR"

    exec ./gradlew bootRun \
        --args='--spring.profiles.active=postgres'
}

frontend() {
    echo "Starting Vite frontend..."

    cd "$FRONTEND_DIR"

    exec npm run dev -- --host 0.0.0.0
}

# --------------------------------------------------
# Process management
# --------------------------------------------------

PIDS=()

cleanup() {
    echo
    echo "Stopping development services..."

    for pid in "${PIDS[@]}"; do
        kill "$pid" 2>/dev/null || true
    done

    for pid in "${PIDS[@]}"; do
        wait "$pid" 2>/dev/null || true
    done

    echo "Development services stopped."
}

trap cleanup EXIT INT TERM

# --------------------------------------------------
# Startup
# --------------------------------------------------

postgres

echo "Local LLM at $LOCAL_LLM_HOST:$LOCAL_LLM_PORT"

echo "Launching backend..."
backend > "$LOG_DIR/backend.log" 2>&1 &
PIDS+=("$!")

echo "Launching frontend..."
frontend > "$LOG_DIR/frontend.log" 2>&1 &
PIDS+=("$!")

echo
echo "=========================================="
echo " Development environment started!"
echo "=========================================="
echo " Backend:  http://localhost:8080"
echo " Frontend: http://localhost:5173"
echo " Logs:     $LOG_DIR"
echo
echo "Press Ctrl+C to stop both processes."

# --------------------------------------------------
# Keep the launcher alive
# --------------------------------------------------

wait -n "${PIDS[@]}"
