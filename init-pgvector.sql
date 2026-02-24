-- Enable pgvector extension in each database that needs it
DO $$
BEGIN
    -- Enable in resume_service
    EXECUTE 'CREATE EXTENSION IF NOT EXISTS vector';
EXCEPTION WHEN OTHERS THEN
    RAISE NOTICE 'Could not create vector extension: %', SQLERRM;
END $$;
