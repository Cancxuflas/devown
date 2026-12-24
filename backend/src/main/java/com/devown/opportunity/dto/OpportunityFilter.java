package com.devown.opportunity.dto;

public record OpportunityFilter(String q, java.util.List<String> skills, String sector, Boolean remote, Long minBudget, Long maxBudget) {
}
