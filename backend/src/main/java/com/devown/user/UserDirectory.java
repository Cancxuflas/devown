package com.devown.user;

import com.devown.user.dto.PersonDto;
import com.devown.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Resuelve en una sola consulta los nombres de varios usuarios (evita consultas repetidas). */
@Service
@RequiredArgsConstructor
public class UserDirectory {

    private final UserRepository users;

    public Map<String, PersonDto> byIds(Collection<String> ids) {
        Set<String> unique = ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (unique.isEmpty()) {
            return Map.of();
        }
        return users.findAllById(unique).stream()
                .collect(Collectors.toMap(User::getId, UserDirectory::toPerson));
    }

    public List<String> skills(String id) {
        return users.findById(id).map(User::getSkills).orElse(List.of());
    }

    public PersonDto one(String id) {
        return byIds(List.of(id)).getOrDefault(id, unknown(id));
    }

    public static PersonDto unknown(String id) {
        return new PersonDto(id, "Usuario no disponible", null, null);
    }

    public static PersonDto toPerson(User u) {
        return new PersonDto(u.getId(), u.getDisplayName(), u.getHeadline(), u.getAvatarFileId());
    }
}
