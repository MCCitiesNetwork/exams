CREATE TABLE IF NOT EXISTS ExamAttempt (
    attemptId INTEGER PRIMARY KEY AUTOINCREMENT,
    playerUuid BLOB NOT NULL,
    examId TEXT NOT NULL,
    outcome TEXT NOT NULL,
    percent REAL NOT NULL,
    startedTime INTEGER NOT NULL,
    finishedTime INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_exam_attempt_player ON ExamAttempt (playerUuid, examId, finishedTime);
