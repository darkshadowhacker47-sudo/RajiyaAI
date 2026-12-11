package com.rajiya.ai.data.chat

import android.content.Context
import java.io.File
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Saves the single current conversation as JSON in app-private storage (filesDir). */
class ConversationStore(context: Context) {
    private val dir = context.applicationContext.filesDir
    private val file = File(dir, "conversation.json")
    private val tmp = File(dir, "conversation.json.tmp")

    fun load(): List<ChatMessage> {
        if (!file.exists()) return emptyList()
        return try {
            val array = JSONObject(file.readText(Charsets.UTF_8)).getJSONArray("messages")
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    val role = ChatRole.fromApiName(o.optString("role")) ?: continue
                    val text = o.optString("text")
                    if (text.isEmpty()) continue
                    add(ChatMessage(o.getString("id"), role, text, o.optLong("timestamp")))
                }
            }
        } catch (e: JSONException) {
            emptyList()
        } catch (e: java.io.IOException) {
            emptyList()
        }
    }

    fun save(messages: List<ChatMessage>) {
        val array = JSONArray()
        messages.forEach { m ->
            array.put(
                JSONObject()
                    .put("id", m.id)
                    .put("role", m.role.apiName)
                    .put("text", m.text)
                    .put("timestamp", m.timestamp)
            )
        }
        val json = JSONObject().put("version", 1).put("messages", array).toString()
        try {
            tmp.writeText(json, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        } catch (e: java.io.IOException) {
            // Disk full or similar: keep the in-memory conversation; the next save retries.
        }
    }
}
