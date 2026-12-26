package io.scenecapture.core.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Base SQLite local en modo WAL (sin KSP/annotation processors en Fase 1).
 * Almacena entidades `user.*` (parches RFC 7396 o definiciones completas) y kits.
 */
class SceneCaptureSqliteHelper(
    context: Context,
    databaseName: String = DATABASE_NAME,
) : SQLiteOpenHelper(
    context.applicationContext,
    databaseName,
    null,
    DATABASE_VERSION,
) {
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_USER_ENTITIES (
                id TEXT PRIMARY KEY,
                kind TEXT NOT NULL,
                brand TEXT NOT NULL,
                model TEXT NOT NULL,
                based_on TEXT,
                schema_version INTEGER NOT NULL,
                payload_json TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX idx_user_entities_kind ON $TABLE_USER_ENTITIES(kind)"
        )
        db.execSQL(
            "CREATE INDEX idx_user_entities_brand_model ON $TABLE_USER_ENTITIES(brand, model)"
        )
        db.execSQL(
            """
            CREATE TABLE $TABLE_USER_KITS (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                camera_id TEXT NOT NULL,
                payload_json TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Sin migraciones pendientes en v1.
    }

    companion object {
        const val DATABASE_NAME = "scene_capture_local.db"
        const val DATABASE_VERSION = 1
        const val TABLE_USER_ENTITIES = "user_entities"
        const val TABLE_USER_KITS = "user_kits"
    }
}
