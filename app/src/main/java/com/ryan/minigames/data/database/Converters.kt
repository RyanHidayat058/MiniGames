package com.ryan.minigames.data.database

import androidx.room.TypeConverter
import org.json.JSONArray

class Converters {

    @TypeConverter
    fun fromStringList(list: List<String>?): String {
        if (list == null) return ""
        val jsonArray = JSONArray()
        list.forEach { jsonArray.put(it) }
        return jsonArray.toString()
    }

    @TypeConverter
    fun toStringList(data: String?): List<String> {
        if (data.isNullOrEmpty()) return emptyList()
        val result = mutableListOf<String>()
        val jsonArray = JSONArray(data)
        for (i in 0 until jsonArray.length()) {
            result.add(jsonArray.getString(i))
        }
        return result
    }

    @TypeConverter
    fun fromIntList(list: List<Int>?): String {
        if (list == null) return ""
        return list.joinToString(",")
    }

    @TypeConverter
    fun toIntList(data: String?): List<Int> {
        if (data.isNullOrEmpty()) return emptyList()
        return data.split(",").filter { it.isNotEmpty() }.map { it.toInt() }
    }

    @TypeConverter
    fun fromPencilNotes(notes: List<List<Int>>?): String {
        if (notes == null) return ""
        val outer = JSONArray()
        notes.forEach { cellNotes ->
            val inner = JSONArray()
            cellNotes.forEach { inner.put(it) }
            outer.put(inner)
        }
        return outer.toString()
    }

    @TypeConverter
    fun toPencilNotes(data: String?): List<List<Int>> {
        if (data.isNullOrEmpty()) return emptyList()
        val result = mutableListOf<List<Int>>()
        val outer = JSONArray(data)
        for (i in 0 until outer.length()) {
            val inner = outer.getJSONArray(i)
            val cellList = mutableListOf<Int>()
            for (j in 0 until inner.length()) {
                cellList.add(inner.getInt(j))
            }
            result.add(cellList)
        }
        return result
    }
}
