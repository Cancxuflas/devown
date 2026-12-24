package com.devown.network.dto;

import com.devown.user.dto.PersonDto;

import java.time.Instant;

public record ContactRequestDto(PersonDto person, boolean received, Instant createdAt) {
}
