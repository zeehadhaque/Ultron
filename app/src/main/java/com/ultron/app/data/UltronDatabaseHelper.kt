package com.ultron.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.ultron.app.model.CallNoteRecord
import com.ultron.app.model.ChatMessage
import com.ultron.app.model.MemoryFact
import org.json.JSONArray

class UltronDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE memories (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                fact TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE call_notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                transcript TEXT NOT NULL,
                summary TEXT NOT NULL,
                action_items_json TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE chat_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                is_user INTEGER NOT NULL,
                text TEXT NOT NULL,
                remembered_fact TEXT,
                is_error INTEGER NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS memories")
        db.execSQL("DROP TABLE IF EXISTS call_notes")
        db.execSQL("DROP TABLE IF EXISTS chat_history")
        onCreate(db)
    }

    fun getAllMemories(): List<MemoryFact> {
        val list = mutableListOf<MemoryFact>()
        readableDatabase.rawQuery(
            "SELECT id, fact, created_at, updated_at FROM memories ORDER BY updated_at DESC, id DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    MemoryFact(
                        id = cursor.getLong(0),
                        fact = cursor.getString(1),
                        createdAt = cursor.getLong(2),
                        updatedAt = cursor.getLong(3)
                    )
                )
            }
        }
        return list
    }

    fun insertMemory(fact: String): MemoryFact? {
        val cleaned = fact.trim()
        if (cleaned.isBlank()) return null
        val existing = getAllMemories().firstOrNull { it.fact.equals(cleaned, ignoreCase = true) }
        if (existing != null) return existing

        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("fact", cleaned)
            put("created_at", now)
            put("updated_at", now)
        }
        val id = writableDatabase.insert("memories", null, values)
        if (id <= 0) return null
        return MemoryFact(id = id, fact = cleaned, createdAt = now, updatedAt = now)
    }

    fun updateMemory(id: Long, newFact: String): Boolean {
        val cleaned = newFact.trim()
        if (cleaned.isBlank()) return false
        val values = ContentValues().apply {
            put("fact", cleaned)
            put("updated_at", System.currentTimeMillis())
        }
        return writableDatabase.update("memories", values, "id = ?", arrayOf(id.toString())) > 0
    }

    fun deleteMemory(id: Long): Boolean {
        return writableDatabase.delete("memories", "id = ?", arrayOf(id.toString())) > 0
    }

    fun deleteMostRecentMemory(): MemoryFact? {
        val latest = getAllMemories().firstOrNull() ?: return null
        deleteMemory(latest.id)
        return latest
    }

    fun deleteMemoriesMatching(query: String): List<MemoryFact> {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return emptyList()

        val all = getAllMemories()
        val phrasePattern = wordBoundaryRegex(cleanQuery)
        val phraseMatches = all.filter { phrasePattern.containsMatchIn(it.fact) }
        val matched = if (phraseMatches.isNotEmpty()) {
            phraseMatches
        } else {
            val tokens = cleanQuery.lowercase()
                .split(Regex("\\s+"))
                .map { it.trim(',', '.', '!', '?', '"', '\'') }
                .filter { it.length >= 3 && it !in STOP_WORDS }
                .distinct()
            if (tokens.isEmpty()) {
                emptyList()
            } else {
                val tokenPatterns = tokens.map(::wordBoundaryRegex)
                all.filter { item ->
                    tokenPatterns.all { pattern -> pattern.containsMatchIn(item.fact) }
                }
            }
        }
        matched.forEach { deleteMemory(it.id) }
        return matched
    }

    private fun wordBoundaryRegex(term: String): Regex {
        return Regex(
            """(?<![\p{L}\p{N}_])${Regex.escape(term)}(?![\p{L}\p{N}_])""",
            RegexOption.IGNORE_CASE
        )
    }

    fun clearAllMemories() {
        writableDatabase.delete("memories", null, null)
    }

    fun insertCallNote(transcript: String, summary: String, actionItems: List<String>): CallNoteRecord {
        val now = System.currentTimeMillis()
        val jsonArray = JSONArray()
        actionItems.forEach { jsonArray.put(it) }
        val values = ContentValues().apply {
            put("transcript", transcript)
            put("summary", summary)
            put("action_items_json", jsonArray.toString())
            put("created_at", now)
        }
        val id = writableDatabase.insert("call_notes", null, values)
        return CallNoteRecord(
            id = id,
            transcript = transcript,
            summary = summary,
            actionItems = actionItems,
            createdAt = now
        )
    }

    fun getAllCallNotes(): List<CallNoteRecord> {
        val list = mutableListOf<CallNoteRecord>()
        readableDatabase.rawQuery(
            "SELECT id, transcript, summary, action_items_json, created_at FROM call_notes ORDER BY created_at DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val items = mutableListOf<String>()
                try {
                    val arr = JSONArray(cursor.getString(3))
                    for (i in 0 until arr.length()) {
                        items.add(arr.optString(i))
                    }
                } catch (_: Exception) {
                }
                list.add(
                    CallNoteRecord(
                        id = cursor.getLong(0),
                        transcript = cursor.getString(1),
                        summary = cursor.getString(2),
                        actionItems = items,
                        createdAt = cursor.getLong(4)
                    )
                )
            }
        }
        return list
    }

    fun deleteCallNote(id: Long) {
        writableDatabase.delete("call_notes", "id = ?", arrayOf(id.toString()))
    }

    fun insertChatMessage(msg: ChatMessage) {
        val values = ContentValues().apply {
            put("is_user", if (msg.isUser) 1 else 0)
            put("text", msg.text)
            put("remembered_fact", msg.rememberedFact)
            put("is_error", if (msg.isError) 1 else 0)
            put("created_at", msg.id)
        }
        writableDatabase.insert("chat_history", null, values)
        writableDatabase.execSQL(
            "DELETE FROM chat_history WHERE id NOT IN (SELECT id FROM chat_history ORDER BY id DESC LIMIT 40)"
        )
    }

    fun getRecentChatMessages(): List<ChatMessage> {
        val list = mutableListOf<ChatMessage>()
        readableDatabase.rawQuery(
            "SELECT created_at, is_user, text, remembered_fact, is_error FROM chat_history ORDER BY id ASC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    ChatMessage(
                        id = cursor.getLong(0),
                        isUser = cursor.getInt(1) == 1,
                        text = cursor.getString(2),
                        rememberedFact = cursor.getString(3),
                        isError = cursor.getInt(4) == 1
                    )
                )
            }
        }
        return list
    }

    fun clearChatHistory() {
        writableDatabase.delete("chat_history", null, null)
    }

    companion object {
        private const val DB_NAME = "ultron.db"
        private const val DB_VERSION = 1
        private val STOP_WORDS = setOf(
            "the", "for", "and", "are", "was", "you", "our", "all", "any", "can", "did", "not", "but",
            "that", "this", "about", "please", "ultron", "forget", "remember",
            "have", "with", "from", "like", "just", "mera", "meri", "mere",
            "fact", "memory", "into", "your", "what", "when", "where",
            "hai", "aur", "kya", "bhi", "nahi"
        )
    }
}
