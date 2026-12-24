package com.devown.network.dto;

public record RelationDto(boolean following, ContactRelation contact, boolean blockedByMe) {
}
