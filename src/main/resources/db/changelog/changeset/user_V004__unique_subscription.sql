-- Keep one row per follower and followee, then prevent duplicates
DELETE FROM subscription a
    USING subscription b
WHERE a.follower_id = b.follower_id
  AND a.followee_id = b.followee_id
  AND a.id > b.id;

ALTER TABLE subscription
    ADD CONSTRAINT uq_subscription_follower_followee UNIQUE (follower_id, followee_id);
