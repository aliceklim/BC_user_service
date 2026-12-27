-- One recommendation per person, which its author can edit
CREATE UNIQUE INDEX recommendation_author_receiver_idx ON recommendation (author_id, receiver_id);
ALTER TABLE recommendation ADD CONSTRAINT recommendation_not_for_yourself CHECK (author_id <> receiver_id);
CREATE INDEX recommendation_receiver_idx ON recommendation (receiver_id, created_at DESC);

-- A recommendation confirms each skill once
CREATE UNIQUE INDEX skill_offer_recommendation_skill_idx ON skill_offer (recommendation_id, skill_id);
