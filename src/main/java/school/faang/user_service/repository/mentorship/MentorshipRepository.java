package school.faang.user_service.repository.mentorship;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;
import school.faang.user_service.entity.User;

import java.util.List;
import java.util.UUID;

@Repository
public interface MentorshipRepository extends CrudRepository<User, UUID> {

    @Query("SELECT m.id FROM User u JOIN u.mentors m WHERE u.id = :menteeId ORDER BY m.name, m.id")
    List<UUID> findMentorIds(UUID menteeId);

    @Query("SELECT u.id FROM User u JOIN u.mentors m WHERE m.id = :mentorId ORDER BY u.name, u.id")
    List<UUID> findMenteeIds(UUID mentorId);

    @Query(nativeQuery = true, value = """
            SELECT EXISTS(SELECT 1 FROM mentorship WHERE mentor_id = :mentorId AND mentee_id = :menteeId)
            """)
    boolean isMentorOf(UUID mentorId, UUID menteeId);

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO mentorship (mentor_id, mentee_id) VALUES (:mentorId, :menteeId) ON CONFLICT DO NOTHING
            """)
    void start(UUID mentorId, UUID menteeId);

    /** Returns 0 when there was no such mentorship. */
    @Modifying
    @Query(nativeQuery = true, value = """
            DELETE FROM mentorship WHERE mentor_id = :mentorId AND mentee_id = :menteeId
            """)
    int end(UUID mentorId, UUID menteeId);
}
