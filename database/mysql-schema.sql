CREATE DATABASE IF NOT EXISTS kyu_campus_grade
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE kyu_campus_grade;

CREATE TABLE IF NOT EXISTS students (
    student_id VARCHAR(64) NOT NULL,
    student_name VARCHAR(200) NOT NULL,
    PRIMARY KEY (student_id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS grades (
    student_id VARCHAR(64) NOT NULL,
    unit_code VARCHAR(64) NOT NULL,
    mark SMALLINT UNSIGNED NOT NULL,
    PRIMARY KEY (student_id, unit_code),
    CONSTRAINT chk_grades_mark CHECK (mark BETWEEN 0 AND 100),
    CONSTRAINT fk_grades_student
        FOREIGN KEY (student_id) REFERENCES students (student_id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS grade_import (
    import_row_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    student_id VARCHAR(64) NOT NULL,
    student_name VARCHAR(200) NOT NULL,
    unit_code VARCHAR(64) NOT NULL,
    mark SMALLINT UNSIGNED NOT NULL,
    PRIMARY KEY (import_row_id)
) ENGINE = InnoDB;
