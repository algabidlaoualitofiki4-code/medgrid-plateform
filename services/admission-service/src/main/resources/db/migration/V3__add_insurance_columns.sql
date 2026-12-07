ALTER TABLE admissions ADD COLUMN mutual_number        VARCHAR(50);
ALTER TABLE admissions ADD COLUMN mutual_code          VARCHAR(50);
ALTER TABLE admissions ADD COLUMN mutual_status        VARCHAR(30);
ALTER TABLE admissions ADD COLUMN idempotency_key      VARCHAR(100) UNIQUE;
ALTER TABLE admissions ADD COLUMN insurance_checked_at TIMESTAMP;
ALTER TABLE admissions ADD COLUMN insurance_message    VARCHAR(500);

CREATE INDEX idx_admissions_idempotency ON admissions(idempotency_key);
CREATE INDEX idx_admissions_mutual_status ON admissions(mutual_status);