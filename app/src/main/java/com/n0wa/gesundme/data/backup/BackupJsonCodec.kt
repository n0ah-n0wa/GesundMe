package com.n0wa.gesundme.data.backup

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.MissingFieldException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/**
 * Isolated JSON codec for backup format version 1.
 *
 * Policy:
 * - Required keys have no defaults. `data.settings` is the only optional field.
 * - Unknown keys are ignored after `format` and `formatVersion` are accepted.
 * - Export JSON is pretty-printed UTF-8.
 * - A leading UTF-8 BOM is accepted and ignored on decode.
 * - Syntax and structure errors stay separate from later domain validation.
 * - Domain rules such as finite positive weight are not applied here.
 */
@OptIn(ExperimentalSerializationApi::class)
class BackupJsonCodec : BackupDocumentEncoder {
    private val json = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
        ignoreUnknownKeys = true
        isLenient = false
        encodeDefaults = true
        explicitNulls = false
        allowSpecialFloatingPointValues = false
    }

    fun encode(document: BackupDocumentDto): String = json.encodeToString(BackupDocumentDto.serializer(), document)

    override fun encodeToUtf8(document: BackupDocumentDto): ByteArray = encode(document).toByteArray(Charsets.UTF_8)

    fun decode(utf8: ByteArray): BackupDecodeResult {
        val text = decodeUtf8(utf8) ?: return BackupDecodeResult.Failure(BackupCodecError.MalformedJson)
        return decode(text)
    }

    fun decode(text: String): BackupDecodeResult {
        val normalized = text.removePrefix("\uFEFF")
        val root = try {
            json.parseToJsonElement(normalized)
        } catch (_: SerializationException) {
            return BackupDecodeResult.Failure(BackupCodecError.MalformedJson)
        } catch (_: IllegalArgumentException) {
            return BackupDecodeResult.Failure(BackupCodecError.MalformedJson)
        }
        val obj = root as? JsonObject ?: return BackupDecodeResult.Failure(BackupCodecError.MalformedJson)
        val format = obj.stringField("format") ?: return missingOrMalformed(obj, "format")
        if (format != BackupFormat.IDENTIFIER) {
            return BackupDecodeResult.Failure(BackupCodecError.WrongFormat)
        }
        val version = obj.intField("formatVersion") ?: return missingOrMalformed(obj, "formatVersion")
        if (version != BackupFormat.VERSION) {
            return BackupDecodeResult.Failure(BackupCodecError.UnsupportedVersion)
        }
        return try {
            BackupDecodeResult.Success(json.decodeFromJsonElement(BackupDocumentDto.serializer(), obj))
        } catch (_: MissingFieldException) {
            BackupDecodeResult.Failure(BackupCodecError.MissingRequiredField)
        } catch (_: SerializationException) {
            BackupDecodeResult.Failure(BackupCodecError.MalformedJson)
        } catch (_: IllegalArgumentException) {
            BackupDecodeResult.Failure(BackupCodecError.MalformedJson)
        }
    }

    private fun decodeUtf8(utf8: ByteArray): String? {
        val payload = if (
            utf8.size >= 3 &&
            utf8[0] == 0xEF.toByte() &&
            utf8[1] == 0xBB.toByte() &&
            utf8[2] == 0xBF.toByte()
        ) {
            utf8.copyOfRange(3, utf8.size)
        } else {
            utf8
        }
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(payload))
                .toString()
        } catch (_: CharacterCodingException) {
            null
        }
    }

    private fun missingOrMalformed(obj: JsonObject, key: String): BackupDecodeResult.Failure = if (obj.containsKey(key)) {
        BackupDecodeResult.Failure(BackupCodecError.MalformedJson)
    } else {
        BackupDecodeResult.Failure(BackupCodecError.MissingRequiredField)
    }

    private fun JsonObject.stringField(key: String): String? {
        val value = this[key] as? JsonPrimitive ?: return null
        return if (value.isString) value.contentOrNull else null
    }

    private fun JsonObject.intField(key: String): Int? {
        val value = this[key] as? JsonPrimitive ?: return null
        return if (value.isString) null else value.intOrNull
    }
}

sealed class BackupDecodeResult {
    data class Success(val document: BackupDocumentDto) : BackupDecodeResult()

    data class Failure(val error: BackupCodecError) : BackupDecodeResult()
}

enum class BackupCodecError {
    MalformedJson,
    WrongFormat,
    UnsupportedVersion,
    MissingRequiredField,
}
