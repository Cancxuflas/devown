package com.devown.post.dto;

import com.devown.user.dto.PersonDto;

import java.time.Instant;

public record CommentDto(String id, PersonDto author, String content, boolean mine, Instant createdAt) {
}
