package com.zhiyuxue.app.data.jw

import com.squareup.moshi.FromJson
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.ToJson

/** titleDetail/cellDetail 元素可能是字符串，也可能是 {color,text} 对象。 */
class JwTextLineAdapter {
    @FromJson
    fun fromJson(reader: JsonReader): JwTextLine {
        val token = reader.peek()
        if (token == JsonReader.Token.STRING) {
            return JwTextLine(text = reader.nextString())
        }
        if (token == JsonReader.Token.NULL) {
            reader.nextNull<Unit>()
            return JwTextLine()
        }
        if (token == JsonReader.Token.BEGIN_OBJECT) {
            var color: String? = null
            var text: String? = null
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "color" -> color = readOptionalString(reader)
                    "text" -> text = readOptionalString(reader)
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            return JwTextLine(color = color, text = text)
        }
        reader.skipValue()
        return JwTextLine()
    }

    @ToJson
    fun toJson(writer: JsonWriter, value: JwTextLine?) {
        if (value == null) {
            writer.nullValue()
            return
        }
        writer.beginObject()
        writer.name("color").value(value.color)
        writer.name("text").value(value.text)
        writer.endObject()
    }

    private fun readOptionalString(reader: JsonReader): String? {
        val token = reader.peek()
        return when {
            token == JsonReader.Token.NULL -> {
                reader.nextNull<Unit>()
                null
            }
            token == JsonReader.Token.STRING -> reader.nextString()
            token == JsonReader.Token.NUMBER -> reader.nextString()
            token == JsonReader.Token.BOOLEAN -> reader.nextBoolean().toString()
            else -> {
                reader.skipValue()
                null
            }
        }
    }
}
