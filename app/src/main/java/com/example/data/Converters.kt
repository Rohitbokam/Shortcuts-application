package com.example.data

import androidx.room.TypeConverter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class Converters {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
        
    private val listMyType = Types.newParameterizedType(List::class.java, Action::class.java)
    private val jsonAdapter = moshi.adapter<List<Action>>(listMyType)

    @TypeConverter
    fun stringToActions(value: String?): List<Action> {
        if (value == null) return emptyList()
        return try {
            jsonAdapter.fromJson(value) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    @TypeConverter
    fun actionsToString(list: List<Action>?): String {
        return jsonAdapter.toJson(list ?: emptyList())
    }
}
