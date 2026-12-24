package com.devown.opportunity.model;

public enum OpportunityStatus {
    OPEN,
    /** Todas las plazas ocupadas. Vuelve a OPEN si queda una libre. */
    FILLED,
    CLOSED,
    /** Retirada por moderación. */
    REMOVED
}
