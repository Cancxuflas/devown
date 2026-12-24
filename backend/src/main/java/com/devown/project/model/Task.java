package com.devown.project.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.time.LocalDate;

@Document("tasks")
@CompoundIndex(name = "project_state", def = "{'projectId': 1, 'state': 1}")
@Getter
@Setter
@NoArgsConstructor
public class Task {

    @Id
    private String id;
    private String projectId;
    private String assigneeId;
    private String title;
    private String description;
    private TaskState state = TaskState.TODO;
    private LocalDate dueDate;

    @CreatedDate
    private Instant createdAt;
}
