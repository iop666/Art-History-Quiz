package com.arthistoryquiz.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class AppDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE books (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                subtitle TEXT NOT NULL DEFAULT '',
                authors TEXT NOT NULL DEFAULT '[]',
                publisher TEXT NOT NULL DEFAULT '',
                year TEXT NOT NULL DEFAULT '',
                description TEXT NOT NULL DEFAULT '',
                color_from INTEGER NOT NULL,
                color_to INTEGER NOT NULL,
                is_default INTEGER NOT NULL DEFAULT 0,
                source TEXT NOT NULL DEFAULT 'imported',
                repo_url TEXT,
                version TEXT,
                installed_at INTEGER NOT NULL DEFAULT 0,
                sort_order INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE units (
                book_id TEXT NOT NULL,
                id TEXT NOT NULL,
                title TEXT NOT NULL,
                ord INTEGER NOT NULL DEFAULT 0,
                summary TEXT NOT NULL DEFAULT '',
                modules TEXT NOT NULL DEFAULT '[]',
                PRIMARY KEY (book_id, id),
                FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE modules (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                ord INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE knowledge_points (
                uid TEXT PRIMARY KEY,
                book_id TEXT NOT NULL,
                local_id TEXT NOT NULL,
                title TEXT NOT NULL,
                summary TEXT NOT NULL DEFAULT '',
                modules TEXT NOT NULL DEFAULT '[]',
                keywords TEXT NOT NULL DEFAULT '[]',
                FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE questions (
                uid TEXT PRIMARY KEY,
                book_id TEXT NOT NULL,
                local_id TEXT NOT NULL,
                type TEXT NOT NULL,
                stem TEXT NOT NULL,
                image TEXT,
                options TEXT NOT NULL,
                answer TEXT NOT NULL,
                difficulty INTEGER NOT NULL DEFAULT 2,
                exam_types TEXT NOT NULL,
                unit_id TEXT NOT NULL,
                modules TEXT NOT NULL,
                knowledge_points TEXT NOT NULL DEFAULT '[]',
                explanation TEXT NOT NULL,
                tip TEXT,
                FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE progress (
                question_uid TEXT PRIMARY KEY,
                attempts INTEGER NOT NULL DEFAULT 0,
                correct_count INTEGER NOT NULL DEFAULT 0,
                last_correct INTEGER NOT NULL DEFAULT 0,
                last_answered_at INTEGER NOT NULL DEFAULT 0,
                total_time_ms INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE favorites (
                question_uid TEXT PRIMARY KEY,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE attempts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                question_uid TEXT NOT NULL,
                selected TEXT NOT NULL,
                is_correct INTEGER NOT NULL,
                elapsed_ms INTEGER NOT NULL DEFAULT 0,
                session_id TEXT NOT NULL,
                mode TEXT NOT NULL,
                answered_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE sessions (
                id TEXT PRIMARY KEY,
                mode TEXT NOT NULL,
                title TEXT NOT NULL,
                subtitle TEXT NOT NULL DEFAULT '',
                question_uids TEXT NOT NULL,
                current_index INTEGER NOT NULL DEFAULT 0,
                correct_count INTEGER NOT NULL DEFAULT 0,
                total INTEGER NOT NULL DEFAULT 0,
                started_at INTEGER NOT NULL,
                finished_at INTEGER,
                status TEXT NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        db.execSQL("CREATE INDEX idx_questions_book ON questions(book_id)")
        db.execSQL("CREATE INDEX idx_questions_unit ON questions(book_id, unit_id)")
        db.execSQL("CREATE INDEX idx_attempts_question ON attempts(question_uid)")
        db.execSQL("CREATE INDEX idx_attempts_session ON attempts(session_id)")
        db.execSQL("CREATE INDEX idx_attempts_time ON attempts(answered_at)")
        db.execSQL("CREATE INDEX idx_sessions_status ON sessions(status)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 is the initial schema. Future migrations should be additive.
    }

    companion object {
        private const val DB_NAME = "arthistory.db"
        private const val DB_VERSION = 1
    }
}
