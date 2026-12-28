CREATE UNIQUE INDEX mentorship_mentor_mentee_idx ON mentorship (mentor_id, mentee_id);
CREATE INDEX mentorship_mentee_idx ON mentorship (mentee_id);
ALTER TABLE mentorship ADD CONSTRAINT mentorship_not_with_yourself CHECK (mentor_id <> mentee_id);

-- One open request per person. Status 0 is PENDING.
CREATE UNIQUE INDEX mentorship_request_pending_idx ON mentorship_request (requester_id, receiver_id) WHERE status = 0;
CREATE INDEX mentorship_request_receiver_idx ON mentorship_request (receiver_id) WHERE status = 0;
ALTER TABLE mentorship_request ADD CONSTRAINT mentorship_request_not_for_yourself CHECK (requester_id <> receiver_id);
