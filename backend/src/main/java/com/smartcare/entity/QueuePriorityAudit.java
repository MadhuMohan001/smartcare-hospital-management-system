package com.smartcare.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity
@Table(
        name = "queue_priority_audits",
        indexes = @Index(name = "idx_queue_priority_audits_entry_time", columnList = "queue_entry_id, changed_at")
)
public class QueuePriorityAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "queue_entry_id", nullable = false)
    private QueueEntry queueEntry;

    @Column(name = "previous_priority", nullable = false)
    private Integer previousPriority;

    @Column(name = "new_priority", nullable = false)
    private Integer newPriority;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by_user_id", nullable = false)
    private User changedBy;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private LocalDateTime changedAt;

    protected QueuePriorityAudit() {
    }

    public QueuePriorityAudit(
            QueueEntry queueEntry,
            Integer previousPriority,
            Integer newPriority,
            User changedBy
    ) {
        this.queueEntry = queueEntry;
        this.previousPriority = previousPriority;
        this.newPriority = newPriority;
        this.changedBy = changedBy;
        this.changedAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    public Long getId() {
        return id;
    }

    public QueueEntry getQueueEntry() {
        return queueEntry;
    }

    public Integer getPreviousPriority() {
        return previousPriority;
    }

    public Integer getNewPriority() {
        return newPriority;
    }

    public User getChangedBy() {
        return changedBy;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }
}
