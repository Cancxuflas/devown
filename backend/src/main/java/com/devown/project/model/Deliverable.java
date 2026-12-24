package com.devown.project.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("deliverables")
@CompoundIndex(name = "project_date", def = "{'projectId': 1, 'createdAt': -1}")
@Getter
@Setter
@NoArgsConstructor
public class Deliverable {

    @Id
    private String id;
    private String projectId;
    private String taskId;
    private String authorId;
    private String title;
    private String note;
    private String fileId;
    private DeliverableState state = DeliverableState.SUBMITTED;
    private String reviewComment;
    private String reviewedBy;

    @CreatedDate
    private Instant createdAt;
}
