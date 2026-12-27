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
                bank_type TEXT NOT NULL DEFAULT '',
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
                sort_order INTEGER NOT NULL DEFAULT 0,
                cover_image TEXT,
                category TEXT NOT NULL DEFAULT '',
                isbn TEXT NOT NULL DEFAULT '',
                updated_at TEXT NOT NULL DEFAULT '',
                edition TEXT NOT NULL DEFAULT '',
                series_id TEXT NOT NULL DEFAULT ''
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
                sections TEXT NOT NULL DEFAULT '[]',
                part_title TEXT NOT NULL DEFAULT '',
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
            CREATE TABLE book_modules (
                book_id TEXT NOT NULL,
                module_id TEXT NOT NULL,
                title TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                ord INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (book_id, module_id),
                FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE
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
                unit_id TEXT,
                content TEXT NOT NULL DEFAULT '',
                difficulty_index INTEGER NOT NULL DEFAULT 0,
                path TEXT NOT NULL DEFAULT '[]',
                importance TEXT NOT NULL DEFAULT '基础',
                priority INTEGER NOT NULL DEFAULT 1,
                key_points TEXT NOT NULL DEFAULT '[]',
                source_excerpt TEXT NOT NULL DEFAULT '',
                related_knowledge_points TEXT NOT NULL DEFAULT '[]',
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
                additional_images TEXT NOT NULL DEFAULT '[]',
                options TEXT NOT NULL,
                answer TEXT NOT NULL,
                difficulty INTEGER NOT NULL DEFAULT 2,
                difficulty_index INTEGER NOT NULL DEFAULT 0,
                exam_types TEXT NOT NULL,
                unit_id TEXT NOT NULL,
                modules TEXT NOT NULL,
                knowledge_points TEXT NOT NULL DEFAULT '[]',
                explanation TEXT NOT NULL,
                tip TEXT,
                variant TEXT NOT NULL DEFAULT 'standard',
                reference_answer TEXT NOT NULL DEFAULT '',
                scoring_points TEXT NOT NULL DEFAULT '[]',
                source_ref TEXT NOT NULL DEFAULT '',
                exam_source TEXT NOT NULL DEFAULT '',
                FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE knowledge_directory (
                uid TEXT PRIMARY KEY,
                book_id TEXT NOT NULL,
                local_id TEXT NOT NULL,
                source_id TEXT NOT NULL DEFAULT '',
                title TEXT NOT NULL,
                part_id TEXT NOT NULL DEFAULT '',
                part_title TEXT NOT NULL DEFAULT '',
                chapter_ids TEXT NOT NULL DEFAULT '[]',
                chapter_titles TEXT NOT NULL DEFAULT '[]',
                section_titles TEXT NOT NULL DEFAULT '[]',
                level TEXT NOT NULL DEFAULT '',
                summary TEXT NOT NULL DEFAULT '',
                key_points TEXT NOT NULL DEFAULT '[]',
                common_confusions TEXT NOT NULL DEFAULT '[]',
                evidence_boundaries TEXT NOT NULL DEFAULT '',
                details TEXT NOT NULL DEFAULT '[]',
                atom_count INTEGER NOT NULL DEFAULT 0,
                sort_order INTEGER NOT NULL DEFAULT 0,
                modules TEXT NOT NULL DEFAULT '[]',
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
                total_time_ms INTEGER NOT NULL DEFAULT 0,
                appearance_index INTEGER NOT NULL DEFAULT 100,
                mistake_index INTEGER NOT NULL DEFAULT 0,
                unresolved_wrong_count INTEGER NOT NULL DEFAULT 0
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
                status TEXT NOT NULL,
                answer_mode TEXT NOT NULL DEFAULT 'IMMEDIATE',
                timer_seconds INTEGER NOT NULL DEFAULT 15,
                endless INTEGER NOT NULL DEFAULT 0,
                pool_uids TEXT NOT NULL DEFAULT '[]',
                auto_next_on_select INTEGER NOT NULL DEFAULT 0,
                total_time_minutes INTEGER NOT NULL DEFAULT 0,
                prioritize_unseen INTEGER NOT NULL DEFAULT 1,
                boost_wrong_questions INTEGER NOT NULL DEFAULT 1,
                display_mode TEXT NOT NULL DEFAULT 'ONE_PER_PAGE'
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE session_items (
                session_id TEXT NOT NULL,
                idx INTEGER NOT NULL,
                question_uid TEXT NOT NULL,
                selected TEXT NOT NULL DEFAULT '[]',
                status TEXT NOT NULL DEFAULT 'unseen',
                is_correct INTEGER,
                elapsed_ms INTEGER NOT NULL DEFAULT 0,
                updated_at INTEGER NOT NULL DEFAULT 0,
                appeared INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (session_id, idx),
                FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        createIndexes(db)
    }

    private fun createIndexes(db: SQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_questions_book ON questions(book_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_questions_unit ON questions(book_id, unit_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_book_modules_book ON book_modules(book_id, ord)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_knowledge_directory_book ON knowledge_directory(book_id, sort_order)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_attempts_question ON attempts(question_uid)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_attempts_session ON attempts(session_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_attempts_time ON attempts(answered_at)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sessions_status ON sessions(status)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_session_items_session ON session_items(session_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_session_items_question ON session_items(question_uid)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS book_modules (
                book_id TEXT NOT NULL,
                module_id TEXT NOT NULL,
                title TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                ord INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (book_id, module_id),
                FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        if (oldVersion < 2) {
            addColumnIfMissing(db, "books", "cover_image", "TEXT")
            addColumnIfMissing(db, "books", "category", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "books", "isbn", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "units", "sections", "TEXT NOT NULL DEFAULT '[]'")
            addColumnIfMissing(db, "units", "part_title", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "knowledge_points", "unit_id", "TEXT")
            addColumnIfMissing(db, "knowledge_points", "content", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "knowledge_points", "difficulty_index", "INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "questions", "difficulty_index", "INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "sessions", "answer_mode", "TEXT NOT NULL DEFAULT 'IMMEDIATE'")
            addColumnIfMissing(db, "sessions", "timer_seconds", "INTEGER NOT NULL DEFAULT 15")
            addColumnIfMissing(db, "sessions", "endless", "INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "sessions", "pool_uids", "TEXT NOT NULL DEFAULT '[]'")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS session_items (
                    session_id TEXT NOT NULL,
                    idx INTEGER NOT NULL,
                    question_uid TEXT NOT NULL,
                    selected TEXT NOT NULL DEFAULT '[]',
                    status TEXT NOT NULL DEFAULT 'unseen',
                    is_correct INTEGER,
                    elapsed_ms INTEGER NOT NULL DEFAULT 0,
                    updated_at INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY (session_id, idx),
                    FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            createIndexes(db)
        }
        if (oldVersion < 3) {
            addColumnIfMissing(db, "books", "updated_at", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "knowledge_points", "path", "TEXT NOT NULL DEFAULT '[]'")
            addColumnIfMissing(db, "knowledge_points", "importance", "TEXT NOT NULL DEFAULT '基础'")
            addColumnIfMissing(db, "knowledge_points", "priority", "INTEGER NOT NULL DEFAULT 1")
            addColumnIfMissing(db, "knowledge_points", "key_points", "TEXT NOT NULL DEFAULT '[]'")
            addColumnIfMissing(db, "knowledge_points", "source_excerpt", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "knowledge_points", "related_knowledge_points", "TEXT NOT NULL DEFAULT '[]'")
            addColumnIfMissing(db, "questions", "additional_images", "TEXT NOT NULL DEFAULT '[]'")
            addColumnIfMissing(db, "questions", "variant", "TEXT NOT NULL DEFAULT 'standard'")
            addColumnIfMissing(db, "sessions", "auto_next_on_select", "INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "sessions", "total_time_minutes", "INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 4) {
            addColumnIfMissing(db, "sessions", "total_time_minutes", "INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "questions", "reference_answer", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "questions", "scoring_points", "TEXT NOT NULL DEFAULT '[]'")
        }
        if (oldVersion < 5) {
            addColumnIfMissing(db, "books", "bank_type", "TEXT NOT NULL DEFAULT ''")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS knowledge_directory (
                    uid TEXT PRIMARY KEY,
                    book_id TEXT NOT NULL,
                    local_id TEXT NOT NULL,
                    source_id TEXT NOT NULL DEFAULT '',
                    title TEXT NOT NULL,
                    part_id TEXT NOT NULL DEFAULT '',
                    part_title TEXT NOT NULL DEFAULT '',
                    chapter_ids TEXT NOT NULL DEFAULT '[]',
                    chapter_titles TEXT NOT NULL DEFAULT '[]',
                    section_titles TEXT NOT NULL DEFAULT '[]',
                    level TEXT NOT NULL DEFAULT '',
                    summary TEXT NOT NULL DEFAULT '',
                    key_points TEXT NOT NULL DEFAULT '[]',
                    common_confusions TEXT NOT NULL DEFAULT '[]',
                    evidence_boundaries TEXT NOT NULL DEFAULT '',
                    details TEXT NOT NULL DEFAULT '[]',
                    atom_count INTEGER NOT NULL DEFAULT 0,
                    sort_order INTEGER NOT NULL DEFAULT 0,
                    FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            createIndexes(db)
        }
        if (oldVersion < 6) {
            addColumnIfMissing(db, "books", "edition", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "books", "series_id", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "knowledge_directory", "modules", "TEXT NOT NULL DEFAULT '[]'")
            addColumnIfMissing(db, "questions", "source_ref", "TEXT NOT NULL DEFAULT ''")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS book_modules (
                    book_id TEXT NOT NULL,
                    module_id TEXT NOT NULL,
                    title TEXT NOT NULL,
                    description TEXT NOT NULL DEFAULT '',
                    ord INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY (book_id, module_id),
                    FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            createIndexes(db)
        }
        if (oldVersion < 7) {
            addColumnIfMissing(db, "progress", "appearance_index", "INTEGER NOT NULL DEFAULT 100")
            addColumnIfMissing(db, "progress", "mistake_index", "INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "progress", "unresolved_wrong_count", "INTEGER NOT NULL DEFAULT 0")
            // Existing session items were only persisted after the question had been opened.
            addColumnIfMissing(db, "session_items", "appeared", "INTEGER NOT NULL DEFAULT 1")
            addColumnIfMissing(db, "sessions", "prioritize_unseen", "INTEGER NOT NULL DEFAULT 1")
            addColumnIfMissing(db, "sessions", "boost_wrong_questions", "INTEGER NOT NULL DEFAULT 1")
        }
        if (oldVersion < 8) {
            addColumnIfMissing(db, "sessions", "display_mode", "TEXT NOT NULL DEFAULT 'ONE_PER_PAGE'")
        }
        if (oldVersion < 9) {
            addColumnIfMissing(db, "questions", "exam_source", "TEXT NOT NULL DEFAULT ''")
        }
    }

    private fun addColumnIfMissing(db: SQLiteDatabase, table: String, column: String, definition: String) {
        val exists = db.rawQuery("PRAGMA table_info($table)", null).use { c ->
            var found = false
            val nameIndex = c.getColumnIndex("name")
            while (c.moveToNext()) {
                if (nameIndex >= 0 && c.getString(nameIndex) == column) {
                    found = true
                    break
                }
            }
            found
        }
        if (!exists) {
            db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
        }
    }

    companion object {
        private const val DB_NAME = "arthistory.db"
        private const val DB_VERSION = 9
    }
}
