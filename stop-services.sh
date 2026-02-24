#!/bin/bash

echo "Stopping CareerAgent AI Services..."

for pid_file in /tmp/*-service.pid; do
    if [ -f "$pid_file" ]; then
        pid=$(cat "$pid_file")
        service_name=$(basename "$pid_file" .pid)
        echo "Stopping $service_name (PID: $pid)..."
        kill $pid 2>/dev/null
        rm -f "$pid_file"
    fi
done

echo "All services stopped!"
