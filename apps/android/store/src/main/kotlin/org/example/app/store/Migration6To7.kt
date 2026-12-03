package org.example.app.store

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Version 6 to 7: two local flags on `chats` (marked unread, hidden), both off for every existing chat. Only adds columns. */
object Migration6To7 : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `chats` ADD COLUMN `marked_unread` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `chats` ADD COLUMN `hidden` INTEGER NOT NULL DEFAULT 0")
    }
}
