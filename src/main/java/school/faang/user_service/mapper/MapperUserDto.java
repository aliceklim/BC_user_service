package school.faang.user_service.mapper;

import java.util.UUID;
import org.mapstruct.*;
import school.faang.user_service.dto.user.UserDto;
import school.faang.user_service.entity.User;

import java.util.List;
import java.util.stream.Collectors;

@Mapper(componentModel = "spring", uses = {GoalMapper.class, SkillMapper.class},
        unmappedTargetPolicy = org.mapstruct.ReportingPolicy.IGNORE, injectionStrategy = InjectionStrategy.CONSTRUCTOR)
public interface MapperUserDto {

    @Mapping(target = "followerIds", source = "followers", qualifiedByName = "mapToIdList")
    @Mapping(target = "followeeIds", source = "followees", qualifiedByName = "mapToIdList")
    @Mapping(target = "mentors", expression = "java(user.getMentors().stream().map(men -> men.getId()).toList())")
    @Mapping(target = "mentees", expression = "java(user.getMentees().stream().map(men -> men.getId()).toList())")
    @Mapping(target = "email", ignore = true)
    @Mapping(target = "phone", ignore = true)
    UserDto toDto(User user);

    /** Includes the email and phone, so only use it to show users their own profile. */
    @Named("withContacts")
    @Mapping(target = "followerIds", source = "followers", qualifiedByName = "mapToIdList")
    @Mapping(target = "followeeIds", source = "followees", qualifiedByName = "mapToIdList")
    @Mapping(target = "mentors", expression = "java(user.getMentors().stream().map(men -> men.getId()).toList())")
    @Mapping(target = "mentees", expression = "java(user.getMentees().stream().map(men -> men.getId()).toList())")
    UserDto toDtoWithContacts(User user);

    @Mapping(target = "followers", source = "followerIds", qualifiedByName = "mapToUserList")
    @Mapping(target = "followees", source = "followeeIds", qualifiedByName = "mapToUserList")
    @Mapping(target = "mentors", expression = "java(userDto.mentors().stream().map(menId -> User.builder().id(menId).build()).toList())")
    @Mapping(target = "mentees", expression = "java(userDto.mentees().stream().map(menId -> User.builder().id(menId).build()).toList())")
    User toEntity(UserDto userDto);

    List<UserDto> toDto(List<User> userList);
    List<User> toEntity(List<UserDto> userDtoList);

    @Named("mapToIdList")
    default List<UUID> mapToIdList(List<User> users) {
        return users.stream()
                .map(User::getId)
                .collect(Collectors.toList());
    }

    @Named("mapToUserList")
    default List<User> mapToUserList(List<UUID> userIds) {
        return userIds.stream()
                .map(userId -> User.builder().id(userId).build())
                .collect(Collectors.toList());
    }
}