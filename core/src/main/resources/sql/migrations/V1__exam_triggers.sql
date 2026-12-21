CREATE TABLE IF NOT EXISTS ExamTrigger (
    worldUuid BLOB NOT NULL,
    x INTEGER NOT NULL,
    y INTEGER NOT NULL,
    z INTEGER NOT NULL,
    examId TEXT NOT NULL,
    createdTime INTEGER NOT NULL,
    PRIMARY KEY (worldUuid, x, y, z)
);
