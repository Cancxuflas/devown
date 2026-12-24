package com.devown.post.dto;

import com.devown.post.model.PostType;
import com.devown.user.model.Visibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreatePostRequest(@NotBlank @Size(max = 2000) String content, PostType type, Visibility visibility) {
}
