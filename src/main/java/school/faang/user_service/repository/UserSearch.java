package school.faang.user_service.repository;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import school.faang.user_service.entity.Skill;
import school.faang.user_service.entity.User;

import java.util.Arrays;
import java.util.Locale;

/**
 * Finds people by name, city, country or skill. Every word has to match, so "bob java" finds Bobs who know Java.
 * Never add email or phone here: searching would reveal contacts that profiles hide.
 */
public final class UserSearch {
    private static final char ESCAPE = '\\';

    private UserSearch() {
    }

    public static Specification<User> matching(String search) {
        String[] words = search.trim().toLowerCase(Locale.ROOT).split("\\s+");
        return (user, query, cb) -> cb.and(Arrays.stream(words)
                .distinct()
                .map(word -> matchesWord(user, query, cb, toPattern(word)))
                .toArray(Predicate[]::new));
    }

    /** People can type % and _, which have a special meaning in SQL. */
    static String toPattern(String word) {
        return "%" + word.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    private static Predicate matchesWord(Root<User> user, CriteriaQuery<?> query, CriteriaBuilder cb, String pattern) {
        Subquery<Integer> skills = query.subquery(Integer.class);
        Expression<String> skillTitle = skills.correlate(user).<User, Skill>join("skills").get("title");
        skills.select(cb.literal(1)).where(contains(cb, skillTitle, pattern));

        return cb.or(
                contains(cb, user.get("name"), pattern),
                contains(cb, user.get("surname"), pattern),
                contains(cb, user.get("city"), pattern),
                contains(cb, user.join("country", JoinType.LEFT).get("title"), pattern),
                cb.exists(skills));
    }

    private static Predicate contains(CriteriaBuilder cb, Expression<String> text, String pattern) {
        return cb.like(cb.lower(text), pattern, ESCAPE);
    }
}
