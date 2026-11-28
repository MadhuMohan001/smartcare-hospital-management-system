-- SmartCare Phase V queue migration.
-- Apply manually after backing up the database. Requires MySQL 8+.

ALTER TABLE queue_entries
    ADD COLUMN queue_date DATE NULL,
    ADD COLUMN started_at DATETIME NULL;

UPDATE queue_entries qe
JOIN appointments a ON a.id = qe.appointment_id
SET qe.queue_date = a.appointment_date
WHERE qe.queue_date IS NULL;

-- Review this query before applying the unique key below. If it returns rows,
-- resolve duplicate legacy numbers while preserving their intended order.
SELECT doctor_id, queue_date, queue_number, COUNT(*) AS duplicate_count
FROM queue_entries
GROUP BY doctor_id, queue_date, queue_number
HAVING COUNT(*) > 1;

ALTER TABLE queue_entries
    MODIFY COLUMN queue_date DATE NOT NULL,
    ADD CONSTRAINT uk_queue_entries_doctor_date_number
        UNIQUE (doctor_id, queue_date, queue_number),
    ADD INDEX idx_queue_entries_doctor_date_status
        (doctor_id, queue_date, status, priority, checked_in_at),
    ADD INDEX idx_queue_entries_patient_date
        (patient_id, queue_date);

CREATE TABLE queue_priority_audits (
    id BIGINT NOT NULL AUTO_INCREMENT,
    queue_entry_id BIGINT NOT NULL,
    previous_priority INT NOT NULL,
    new_priority INT NOT NULL,
    changed_by_user_id BIGINT NOT NULL,
    changed_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_queue_priority_audits_entry_time (queue_entry_id, changed_at),
    CONSTRAINT fk_queue_priority_audits_entry
        FOREIGN KEY (queue_entry_id) REFERENCES queue_entries (id),
    CONSTRAINT fk_queue_priority_audits_user
        FOREIGN KEY (changed_by_user_id) REFERENCES users (id)
);
