-- The files are in MinIO. Every upload gets a new ID, so browsers can keep a picture until it changes.
ALTER TABLE users ADD COLUMN picture_id UUID;
