package com.devown.chat.model;

public enum ConversationStatus {
    /** Solicitud de mensaje: quien la envía no puede escribir más hasta que se acepte. */
    REQUEST,
    ACTIVE,
    DECLINED
}
