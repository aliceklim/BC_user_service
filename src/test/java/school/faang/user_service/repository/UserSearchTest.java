package school.faang.user_service.repository;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UserSearchTest {

    @Test
    void treatsSpecialCharactersAsNormalText() {
        assertEquals("%java%", UserSearch.toPattern("java"));
        assertEquals("%100\\%%", UserSearch.toPattern("100%"));
        assertEquals("%a\\_b%", UserSearch.toPattern("a_b"));
        assertEquals("%c\\\\d%", UserSearch.toPattern("c\\d"));
    }
}
