package com.devown.opportunity.dto;

public record OpportunityFilter(String q, String skill, String sector, Boolean remote, Long minBudget, Long maxBudget) {
}
