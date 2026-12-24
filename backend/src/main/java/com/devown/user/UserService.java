package com.devown.user;

import com.devown.file.FileService;
import com.devown.user.model.UserPlan;
import com.devown.common.exception.ApiException;
import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.user.dto.MeResponse;
import com.devown.user.dto.PortfolioLinkRequest;
import com.devown.user.dto.ProfileResponse;
import com.devown.user.dto.UpdateProfileRequest;
import com.devown.user.model.ConnectionType;
import com.devown.user.model.PortfolioLink;
import com.devown.user.model.User;
import com.devown.user.model.UserStatus;
import com.devown.user.model.Visibility;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository users;
    private final MongoTemplate mongo;
    private final ContactChecker contacts;
    private final FileService files;

    public User getOrThrow(String id) {
        return users.findById(id)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Usuario no encontrado"));
    }

    public MeResponse me(String userId) {
        return UserMapper.toMe(getOrThrow(userId));
    }

    public MeResponse updateMe(String userId, UpdateProfileRequest req) {
        User u = getOrThrow(userId);

        if (req.displayName() != null) u.setDisplayName(req.displayName().trim());
        if (req.headline() != null) u.setHeadline(req.headline().trim());
        if (req.bio() != null) u.setBio(req.bio().trim());
        if (req.location() != null) u.setLocation(req.location().trim());
        if (req.skills() != null) u.setSkills(normalizeSkills(req.skills()));
        if (req.portfolio() != null) {
            List<PortfolioLink> links = new ArrayList<>();
            for (PortfolioLinkRequest l : req.portfolio()) {
                links.add(new PortfolioLink(l.title().trim(), l.url().trim()));
            }
            u.setPortfolio(links);
        }
        if (req.profileVisibility() != null) u.setProfileVisibility(req.profileVisibility());
        if (req.cvVisibility() != null) u.setCvVisibility(req.cvVisibility());

        return UserMapper.toMe(users.save(u));
    }

    /**
     * Perfil de otro usuario respetando su visibilidad. Si no se puede ver, responde 404
     * para no revelar que el usuario existe.
     */
    public ProfileResponse getProfile(String targetId, String viewerId) {
        User target = requireVisible(targetId, viewerId);
        boolean cvAvailable = target.getCvFileId() != null && canSee(target.getCvVisibility(), target, viewerId);
        return UserMapper.toProfile(target, cvAvailable);
    }

    public User requireActive(String id) {
        return users.findById(id)
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Usuario no encontrado"));
    }

    public User requireVisible(String targetId, String viewerId) {
        User target = requireActive(targetId);
        if (!canSee(target.getProfileVisibility(), target, viewerId)) {
            throw ApiException.notFound("USER_NOT_FOUND", "Usuario no encontrado");
        }
        return target;
    }

    public MeResponse setConnection(String userId, ConnectionType type, String value) {
        String url = type.profileUrl(value).orElseThrow(() -> ApiException.badRequest("INVALID_CONNECTION",
                "Ese enlace no es de un perfil de este sitio. Revísalo o escribe solo tu usuario"));
        User u = getOrThrow(userId);
        u.getConnections().put(type, url);
        return UserMapper.toMe(users.save(u));
    }

    public MeResponse removeConnection(String userId, ConnectionType type) {
        User u = getOrThrow(userId);
        u.getConnections().remove(type);
        return UserMapper.toMe(users.save(u));
    }

    /** Sustituye el currículum (o lo quita, con null) y borra el archivo anterior. */
    public MeResponse replaceCv(String userId, String fileId) {
        User u = getOrThrow(userId);
        String previous = u.getCvFileId();
        u.setCvFileId(fileId);
        u = users.save(u);
        if (previous != null) {
            files.delete(previous);
        }
        return UserMapper.toMe(u);
    }

    /** Sustituye la foto de perfil (o la quita, con null) y borra la anterior. */
    public MeResponse replaceAvatar(String userId, String fileId) {
        User u = getOrThrow(userId);
        String previous = u.getAvatarFileId();
        u.setAvatarFileId(fileId);
        u = users.save(u);
        if (previous != null) {
            files.delete(previous);
        }
        return UserMapper.toMe(u);
    }

    /** La foto la ve quien puede ver el perfil. */
    public String visibleAvatarFileId(String targetId, String viewerId) {
        User target = requireVisible(targetId, viewerId);
        if (target.getAvatarFileId() == null) {
            throw ApiException.notFound("AVATAR_NOT_AVAILABLE", "No hay foto de perfil");
        }
        return target.getAvatarFileId();
    }

    public String visibleCvFileId(String targetId, String viewerId) {
        User target = requireVisible(targetId, viewerId);
        if (target.getCvFileId() == null || !canSee(target.getCvVisibility(), target, viewerId)) {
            throw ApiException.notFound("CV_NOT_AVAILABLE", "El currículum no está disponible");
        }
        return target.getCvFileId();
    }

    public MeResponse changePlan(String userId, UserPlan plan) {
        User u = getOrThrow(userId);
        u.setPlan(plan);
        return UserMapper.toMe(users.save(u));
    }

    /** Búsqueda de profesionales (RF04): solo perfiles activos y públicos. */
    public PageResponse<ProfileResponse> search(String viewerId, String q, List<String> skill, PageParams params) {
        Criteria c = Criteria.where("status").is(UserStatus.ACTIVE)
                .and("profileVisibility").is(Visibility.PUBLIC)
                .and("_id").nin(contacts.blockedWith(viewerId));

        List<String> skills = normalizeSkills(skill);
        if (!skills.isEmpty()) {
            c = c.and("skills").all(skills);
        }
        if (q != null && !q.isBlank()) {
            String regex = Pattern.quote(q.trim());
            c = c.orOperator(
                    Criteria.where("displayName").regex(regex, "i"),
                    Criteria.where("headline").regex(regex, "i"));
        }

        Query query = new Query(c);
        long total = mongo.count(query, User.class);
        query.with(PageRequest.of(params.page(), params.size(), Sort.by("displayName")));

        List<ProfileResponse> content = mongo.find(query, User.class).stream()
                .map(u -> UserMapper.toProfile(u, false))
                .toList();
        return PageResponse.of(content, params, total);
    }

    private boolean canSee(Visibility visibility, User owner, String viewerId) {
        if (owner.getId().equals(viewerId)) {
            return true;
        }
        if (contacts.isBlocked(owner.getId(), viewerId)) {
            return false;
        }
        return switch (visibility) {
            case PUBLIC -> true;
            case CONTACTS -> contacts.areContacts(owner.getId(), viewerId);
            case PRIVATE -> false;
        };
    }

    public static List<String> normalizeSkills(List<String> raw) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (String s : raw) {
            String n = s.trim().toLowerCase(Locale.ROOT);
            if (!n.isEmpty()) {
                set.add(n);
            }
        }
        return new ArrayList<>(set);
    }
}
