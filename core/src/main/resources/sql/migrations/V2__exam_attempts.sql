CREATE TABLE IF NOT EXISTS ExamAttempt (
    attemptId INTEGER PRIMARY KEY AUTOINCREMENT,
    playerUuid BLOB NOT NULL,
    examId TEXT NOT NULL,
    outcome TEXT NOT NULL,
    percent REAL NOT NULL,
    startedTime INTEGER NOT NULL,
    finishedTime INTEGER NOT NULL
);

-- A player's latest attempts, for /exams history.
CREATE INDEX IF NOT EXISTS idx_exam_attempt_player ON ExamAttempt (playerUuid, finishedTime);
-- One summary per exam, and each exam's latest outcome, when a player joins.
CREATE INDEX IF NOT EXISTS idx_exam_attempt_player_exam ON ExamAttempt (playerUuid, examId, finishedTime);
