package com.devown.moderation;

import com.devown.moderation.model.Report;
import com.devown.moderation.model.ReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ReportRepository extends MongoRepository<Report, String> {

    Page<Report> findByStatus(ReportStatus status, Pageable pageable);

    boolean existsByReporterIdAndTargetIdAndStatus(String reporterId, String targetId, ReportStatus status);
}
