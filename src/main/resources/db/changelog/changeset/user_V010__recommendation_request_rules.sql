-- There is no recommendation yet when someone asks for it
ALTER TABLE recommendation_request ALTER COLUMN recommendation_id DROP NOT NULL;

-- One open request per person. Status 0 is PENDING.
CREATE UNIQUE INDEX recommendation_request_pending_idx ON recommendation_request (requester_id, receiver_id) WHERE status = 0;
CREATE INDEX recommendation_request_receiver_idx ON recommendation_request (receiver_id) WHERE status = 0;
ALTER TABLE recommendation_request ADD CONSTRAINT recommendation_request_not_for_yourself CHECK (requester_id <> receiver_id);

CREATE UNIQUE INDEX skill_request_request_skill_idx ON skill_request (request_id, skill_id);
