-- A goal can be a first goal, and it does not need a mentor
ALTER TABLE goal ALTER COLUMN parent_goal_id DROP NOT NULL;
ALTER TABLE goal ALTER COLUMN mentor_id DROP NOT NULL;

-- Keep one row per user and skill, then prevent duplicates
DELETE FROM user_skill a
    USING user_skill b
WHERE a.user_id = b.user_id
  AND a.skill_id = b.skill_id
  AND a.id > b.id;

ALTER TABLE user_skill
    ADD CONSTRAINT uq_user_skill_user_skill UNIQUE (user_id, skill_id);
