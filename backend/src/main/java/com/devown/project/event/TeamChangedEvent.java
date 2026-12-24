package com.devown.project.event;

import com.devown.project.model.Project;

/** Ha cambiado la lista de miembros activos. */
public record TeamChangedEvent(Project project) {
}
