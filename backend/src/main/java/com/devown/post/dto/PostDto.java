package com.devown.post.dto;

import com.devown.post.model.PostType;
import com.devown.user.dto.PersonDto;
import com.devown.user.model.Visibility;

import java.time.Instant;

public record PostDto(String id, PersonDto author, PostType type, Visibility visibility, String content,
                      int likes, boolean liked, long comments, boolean mine, Instant createdAt) {
}
