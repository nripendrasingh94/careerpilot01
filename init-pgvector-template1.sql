-- Enable pgvector extension in template1 so all new databases inherit it
\c template1
CREATE EXTENSION IF NOT EXISTS vector;
