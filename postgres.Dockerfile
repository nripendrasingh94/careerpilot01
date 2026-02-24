FROM pgvector/pgvector:pg16

# Copy custom init script that runs first (numbered 00 to run before init-db.sql)
COPY init-pgvector-template1.sql /docker-entrypoint-initdb.d/00-enable-pgvector-template1.sql
