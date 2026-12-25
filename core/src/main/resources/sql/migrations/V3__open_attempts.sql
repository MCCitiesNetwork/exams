-- Attempts still open, so they carry on after a restart. One per player: a player has at most one
-- open attempt. A row is written as the attempt starts and after each answer, and deleted when it ends.
CREATE TABLE IF NOT EXISTS OpenAttempt (
    playerUuid BLOB PRIMARY KEY,
    examId TEXT NOT NULL,
    examName TEXT NOT NULL,
    fingerprint TEXT NOT NULL,
    feeAccount TEXT,
    fee REAL NOT NULL,
    passPercentage REAL NOT NULL,
    draw TEXT NOT NULL,
    questionCount INTEGER NOT NULL,
    questionIndex INTEGER NOT NULL,
    correctAnswers INTEGER NOT NULL,
    startedTime INTEGER NOT NULL,
    timeLeftMillis INTEGER
);
