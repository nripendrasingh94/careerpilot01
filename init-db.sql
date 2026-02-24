-- Enable pgvector extension in template1 first so all new databases inherit it
\connect template1
CREATE EXTENSION IF NOT EXISTS vector;

-- Reconnect to careeragent database
\connect careeragent

-- Create databases for each service
CREATE DATABASE auth_service;
CREATE DATABASE resume_service;
CREATE DATABASE matching_service;
CREATE DATABASE application_service;
CREATE DATABASE audit_service;
CREATE DATABASE analytics_service;

-- Grant privileges
GRANT ALL PRIVILEGES ON DATABASE auth_service TO careeragent;
GRANT ALL PRIVILEGES ON DATABASE resume_service TO careeragent;
GRANT ALL PRIVILEGES ON DATABASE matching_service TO careeragent;
GRANT ALL PRIVILEGES ON DATABASE application_service TO careeragent;
GRANT ALL PRIVILEGES ON DATABASE audit_service TO careeragent;
GRANT ALL PRIVILEGES ON DATABASE analytics_service TO careeragent;
