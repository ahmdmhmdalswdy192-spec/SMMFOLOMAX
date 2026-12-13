package com.maxcode.studio.data.local

import androidx.room.TypeConverter
import org.json.JSONArray

class ProjectConverters {
    @TypeConverter
    fun fromTopics(topics: List<String>): String =
        JSONArray().apply { topics.forEach { put(it) } }.toString()

    @TypeConverter
    fun toTopics(value: String): List<String> {
        val json = JSONArray(value)
        return List(json.length()) { index -> json.getString(index) }
    }
}
