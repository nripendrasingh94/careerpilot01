#!/bin/bash

# Colors for output
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

echo -e "${YELLOW}Starting CareerAgent AI Services...${NC}"

# Set JAVA_HOME
export JAVA_HOME=/opt/homebrew/Cellar/openjdk@21/21.0.9/libexec/openjdk.jdk/Contents/Home

# Database configuration
export DB_URL=jdbc:postgresql://localhost:5432/careeragent
export DB_USERNAME=careeragent
export DB_PASSWORD=careeragent123
export REDIS_HOST=localhost
export REDIS_PORT=6379
export JWT_SECRET=careeragent-jwt-secret-key-for-local-development-only

# Function to start a service
start_service() {
    local service_name=$1
    local service_port=$2
    local jar_path=$3
    
    echo -e "${YELLOW}Starting $service_name on port $service_port...${NC}"
    
    java -jar \
        -Dserver.port=$service_port \
        -Dspring.datasource.url=$DB_URL \
        -Dspring.datasource.username=$DB_USERNAME \
        -Dspring.datasource.password=$DB_PASSWORD \
        -Dspring.redis.host=$REDIS_HOST \
        -Dspring.redis.port=$REDIS_PORT \
        -Dapp.jwt.secret=$JWT_SECRET \
        $jar_path > /tmp/$service_name.log 2>&1 &
    
    local pid=$!
    echo $pid > /tmp/$service_name.pid
    echo -e "${GREEN}$service_name started with PID $pid${NC}"
}

# Start services
start_service "auth-service" "8081" "backend/auth-service/target/auth-service-1.0.0-SNAPSHOT.jar"
sleep 2

start_service "resume-service" "8082" "backend/resume-service/target/resume-service-1.0.0-SNAPSHOT.jar"
sleep 2

start_service "matching-service" "8083" "backend/matching-service/target/matching-service-1.0.0-SNAPSHOT.jar"
sleep 2

start_service "application-service" "8084" "backend/application-service/target/application-service-1.0.0-SNAPSHOT.jar"
sleep 2

start_service "audit-service" "8085" "backend/audit-service/target/audit-service-1.0.0-SNAPSHOT.jar"
sleep 2

start_service "analytics-service" "8086" "backend/analytics-service/target/analytics-service-1.0.0-SNAPSHOT.jar"

echo ""
echo -e "${GREEN}All services started!${NC}"
echo ""
echo "Services running on:"
echo "  - Auth Service:      http://localhost:8081"
echo "  - Resume Service:    http://localhost:8082"
echo "  - Matching Service:  http://localhost:8083"
echo "  - Application Svc:   http://localhost:8084"
echo "  - Audit Service:     http://localhost:8085"
echo "  - Analytics Service: http://localhost:8086"
echo ""
echo "Logs are in /tmp/*-service.log"
echo ""
echo "To stop all services, run: ./stop-services.sh"
