package com.devown.opportunity.model;

public enum ApplicationState {
    PENDING,
    ACCEPTED,
    REJECTED,
    CANCELLED,
    /** Fue aceptada, pero la persona ya no forma parte del equipo. */
    ENDED
}
