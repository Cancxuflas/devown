package com.devown.user;

import com.devown.user.dto.MeResponse;
import com.devown.user.dto.ProfileResponse;
import com.devown.user.model.User;

public final class UserMapper {

    private UserMapper() {
    }

    public static MeResponse toMe(User u) {
        return new MeResponse(
                u.getId(), u.getEmail(), u.getDisplayName(), u.getHeadline(), u.getBio(), u.getLocation(), u.getAvatarFileId(),
                u.getSkills(), u.getPortfolio(), u.getConnections(), u.getCvFileId() != null,
                u.getProfileVisibility(), u.getCvVisibility(), u.getRole(), u.getPlan(), u.getPasswordHash() != null, u.getCreatedAt());
    }

    public static ProfileResponse toProfile(User u, boolean cvAvailable) {
        return new ProfileResponse(
                u.getId(), u.getDisplayName(), u.getHeadline(), u.getBio(), u.getLocation(), u.getAvatarFileId(),
                u.getSkills(), u.getPortfolio(), u.getConnections(), cvAvailable, u.getCreatedAt());
    }
}
